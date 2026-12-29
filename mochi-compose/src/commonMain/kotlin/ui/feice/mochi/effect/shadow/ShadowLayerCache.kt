// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.shadow

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.utils.usesDirectGl

/**
 * 把不动的阴影存成一张图。
 *
 * 大块阴影要逐像素计算。它后面的内容一滚动，整个窗口都会重画，阴影自己没变也得跟着重算；
 * 存成图后，每帧只是贴一次。形状每帧都在变时反而多一趟绘制，所以动画途中传 `still = false` 直接画。
 */
internal class ShadowLayerCache(private val layer: GraphicsLayer) {
    private var rect = Rect.Zero
    private var radius = Float.NaN
    private var shadow: MochiMetaballShadow? = null
    private var color = Color.Unspecified

    fun DrawScope.draw(rect: Rect, radius: Float, shadow: MochiMetaballShadow, color: Color, opaqueInterior: Boolean, still: Boolean) {
        if (!still || usesDirectGl || rect.width <= 0f || rect.height <= 0f) {
            drawMochiShadow(rect, radius, shadow, color, opaqueInterior)
            return
        }
        if (layer.isReleased) return
        if (rect != this@ShadowLayerCache.rect || radius != this@ShadowLayerCache.radius ||
            shadow != this@ShadowLayerCache.shadow || color != this@ShadowLayerCache.color
        ) {
            this@ShadowLayerCache.rect = rect
            this@ShadowLayerCache.radius = radius
            this@ShadowLayerCache.shadow = shadow
            this@ShadowLayerCache.color = color
            val reach = max(
                shadow.ambientSigma * 3f + abs(shadow.ambientOffset),
                shadow.keySigma * 3f + abs(shadow.keyOffset),
            ) + 2f
            val bounds = rect.inflate(reach)
            val left = floor(bounds.left)
            val top = floor(bounds.top)
            layer.compositingStrategy = CompositingStrategy.Offscreen
            layer.topLeft = IntOffset(left.toInt(), top.toInt())
            val size = IntSize(ceil(bounds.right - left).toInt(), ceil(bounds.bottom - top).toInt())
            // 密度要传独立的一份：直接传外层绘制环境，录制时读密度会绕回自己，无限递归
            layer.record(Density(density, fontScale), layoutDirection, size) {
                translate(-left, -top) { drawMochiShadow(rect, radius, shadow, color, opaqueInterior) }
            }
        }
        drawLayer(layer)
    }
}
