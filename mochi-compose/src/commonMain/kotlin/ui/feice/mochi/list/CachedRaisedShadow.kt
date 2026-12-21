// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.theme.MochiShadowLevel
import ui.feice.mochi.utils.PlatformBackdropRaster

/**
 * 拖拽排序拾起项的双层柔和阴影缓存：
 * - 抬起与落位的短暂过渡帧（`0 < visibility < 0.999`）直接按实时插值参数绘制原生 [drawMochiShadow]，不产生每帧离屏重录开销；
 * - 稳态跟手拖拽期间（`visibility >= 0.999`），尺寸、圆角、阴影档位与颜色均恒定不变，首次绘制在硬件加速 [GraphicsLayer]
 *   （`CompositingStrategy.Offscreen`，Android HWUI 直接驻留 GPU FBO 纹理）与 [PlatformBackdropRaster]（桌面端离屏纹理快照）中
 *   精确 1:1 烘焙一次，后续数百个平移帧直接采样纹理，消除每帧逐像素双层高斯积分着色器开销，且画面逐像素完全一致；
 * - 落位归零或节点卸载时立即释放离屏图层与纹理，静止列表零显存占用。
 */
internal class CachedRaisedShadow {
    private var resolvedLevel: MochiShadowLevel? = null
    private var resolvedDensity = Float.NaN
    private var resolvedDark = false
    private var resolvedVisibility = Float.NaN
    private var resolvedShadow: MochiMetaballShadow? = null

    private var offscreenLayer: GraphicsLayer? = null
    private var backdropRaster: PlatformBackdropRaster? = null
    private var hasBakedRaster = false

    private var bakedWidth = Float.NaN
    private var bakedHeight = Float.NaN
    private var bakedRadius = Float.NaN
    private var bakedLevel: MochiShadowLevel? = null
    private var bakedDark = false
    private var bakedColor = Color.Unspecified
    private var bakedOpaque = false
    private var bakedDensity = Float.NaN
    private var originX = 0f
    private var originY = 0f
    private var bakedLayerW = 0f
    private var bakedLayerH = 0f

    private fun obtainResolved(scope: DrawScope, level: MochiShadowLevel, dark: Boolean, visibility: Float): MochiMetaballShadow {
        val existing = resolvedShadow
        if (existing != null &&
            resolvedLevel == level &&
            resolvedDensity == scope.density &&
            resolvedDark == dark &&
            resolvedVisibility == visibility
        ) {
            return existing
        }
        return level.resolve(scope, dark, visibility).also {
            resolvedLevel = level
            resolvedDensity = scope.density
            resolvedDark = dark
            resolvedVisibility = visibility
            resolvedShadow = it
        }
    }

    fun draw(
        scope: DrawScope,
        graphicsContext: GraphicsContext,
        width: Float,
        height: Float,
        cornerRadius: Float,
        level: MochiShadowLevel,
        isDark: Boolean,
        visibility: Float,
        shadowColor: Color,
        opaqueInterior: Boolean,
    ) {
        if (visibility <= 0.001f || shadowColor.alpha <= 0.001f || width <= 0f || height <= 0f) {
            release(graphicsContext)
            return
        }
        if (visibility < 0.999f) {
            val shadow = obtainResolved(scope, level, isDark, visibility)
            scope.drawMochiShadow(
                rect = Rect(0f, 0f, width, height),
                cornerRadius = cornerRadius,
                shadow = shadow,
                color = shadowColor,
                opaqueInterior = opaqueInterior,
            )
            return
        }

        val steadyVisibility = 1f
        val shadow = obtainResolved(scope, level, isDark, steadyVisibility)
        if (shadow.ambientAlpha <= 0.001f && shadow.keyAlpha <= 0.001f) return

        val cacheHit = offscreenLayer != null &&
            bakedWidth == width &&
            bakedHeight == height &&
            bakedRadius == cornerRadius &&
            bakedLevel == level &&
            bakedDark == isDark &&
            bakedColor == shadowColor &&
            bakedOpaque == opaqueInterior &&
            bakedDensity == scope.density

        if (!cacheHit) {
            val maxInset = (min(width, height) / 2f - 0.5f).coerceAtLeast(0f)
            val inset = shadow.ambientInset.coerceIn(0f, maxInset)
            val aReach = max(shadow.ambientSigma, 0.5f) * 3f
            val kReach = max(shadow.keySigma, 0.5f) * 3f
            val rawL = min(inset - aReach, -kReach)
            val rawT = min(inset + shadow.ambientOffset - aReach, shadow.keyOffset - kReach)
            val rawR = max(width - inset + aReach, width + kReach)
            val rawB = max(height - inset + shadow.ambientOffset + aReach, height + shadow.keyOffset + kReach)
            val oL = floor(rawL) - 2f
            val oT = floor(rawT) - 2f
            val oR = ceil(rawR) + 2f
            val oB = ceil(rawB) + 2f
            val layerW = (oR - oL).toInt().coerceAtLeast(1)
            val layerH = (oB - oT).toInt().coerceAtLeast(1)

            val layer = offscreenLayer ?: graphicsContext.createGraphicsLayer().apply {
                compositingStrategy = CompositingStrategy.Offscreen
            }.also { offscreenLayer = it }

            layer.record(
                density = scope,
                layoutDirection = scope.layoutDirection,
                size = IntSize(layerW, layerH),
            ) {
                translate(-oL, -oT) {
                    drawMochiShadow(
                        rect = Rect(0f, 0f, width, height),
                        cornerRadius = cornerRadius,
                        shadow = shadow,
                        color = shadowColor,
                        opaqueInterior = opaqueInterior,
                    )
                }
            }
            val raster = backdropRaster ?: PlatformBackdropRaster().also { backdropRaster = it }
            hasBakedRaster = raster.record(scope, layer, layerW, layerH)

            bakedWidth = width
            bakedHeight = height
            bakedRadius = cornerRadius
            bakedLevel = level
            bakedDark = isDark
            bakedColor = shadowColor
            bakedOpaque = opaqueInterior
            bakedDensity = scope.density
            originX = oL
            originY = oT
            bakedLayerW = layerW.toFloat()
            bakedLayerH = layerH.toFloat()
        }

        scope.translate(originX, originY) {
            val drawn = if (hasBakedRaster) backdropRaster?.draw(this, bakedLayerW, bakedLayerH) == true else false
            if (!drawn) {
                offscreenLayer?.let { drawLayer(it) }
            }
        }
    }

    fun release(graphicsContext: GraphicsContext?) {
        backdropRaster?.release()
        backdropRaster = null
        hasBakedRaster = false
        val layer = offscreenLayer
        if (layer != null) {
            offscreenLayer = null
            graphicsContext?.releaseGraphicsLayer(layer)
        }
        bakedWidth = Float.NaN
    }
}
