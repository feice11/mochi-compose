// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.skiaShader
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Surface
import ui.feice.mochi.effect.content.blurSigma
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

internal actual fun DrawScope.canDrawRuntimeShader(): Boolean = true

internal actual class MochiRuntimeShader actual constructor(source: String) {
    private val builder = RuntimeEffect.makeForShader(source).use { RuntimeShaderBuilder(it) }
    private val atlas = if (source == LIQUID_COMBINED_AGSL) LiquidAtlasBounds() else null
    private var snapshot: Shader? = null

    actual val shader: Shader
        get() = snapshot ?: builder.makeShader().asComposeShader().also { snapshot = it }

    actual fun setFloatUniform(name: String, vararg values: Float) {
        builder.uniform(name, values)
        atlas?.update(name, values)
        snapshot = null
    }

    actual fun setIntUniform(name: String, value: Int) {
        builder.uniform(name, value)
        snapshot = null
    }

    actual fun setColorUniform(name: String, color: Int) {
        builder.uniform(
            name,
            ((color ushr 16) and 255) / 255f,
            ((color ushr 8) and 255) / 255f,
            (color and 255) / 255f,
            (color ushr 24) / 255f,
        )
        snapshot = null
    }

    actual fun glShader(scope: DrawScope, left: Float, top: Float, right: Float, bottom: Float): Shader? = shader

    fun setInputShader(name: String, input: Shader) {
        builder.child(name, input.skiaShader)
        snapshot = null
    }

    actual fun renderEffect(child: String): RenderEffect = atlas?.input().use { input ->
        ImageFilter.makeRuntimeShader(builder, child, input).asComposeRenderEffect()
    }
}

// 面板从底边滑入时，Skia 会按可见输出裁掉输入图集的第二行，玻璃就采到了透明黑。
// 平铺滤镜会请求完整的源矩形。第一块覆盖图集和全部输出，着色器只读这一块。
internal class LiquidAtlasBounds {
    private var width = 0
    private var height = 0
    private var maxLod = 0
    private var finishWidth = 0f
    private var finishHeight = 0f

    fun update(name: String, values: FloatArray) {
        when (name) {
            "uBackSize" -> {
                width = values[0].toInt()
                height = values[1].toInt()
            }

            "uMaxLod" -> maxLod = values[0].toInt()

            "uFinishW" -> finishWidth = values[0]

            "uFinishH" -> finishHeight = values[0]
        }
    }

    fun input(): ImageFilter {
        // 与 LiquidNode.packPyramidAtOrigin 对齐，第二行各级之间留 2px。
        val rowWidth = width - (width shr maxLod) + 2 * (maxLod - 1)
        val w = maxOf(finishWidth, maxOf(width, rowWidth).toFloat())
        val h = maxOf(finishHeight, (height + 2 + (height shr 1)).toFloat())
        return ImageFilter.makeTile(0f, 0f, w, h, 0f, 0f, 2f * w, 2f * h, null)
    }
}

internal actual fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float): RenderEffect {
    val blur = ImageFilter.makeBlur(blurSigma(radiusX), blurSigma(radiusY), FilterTileMode.CLAMP)
    if (saturation == 1f) return blur.asComposeRenderEffect()
    val colors = androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(saturation) }
    return blur.use {
        ColorFilter.makeMatrix(ColorMatrix(colors.values)).use { filter ->
            ImageFilter.makeColorFilter(filter, it, null).asComposeRenderEffect()
        }
    }
}

internal actual val legacyFrostedGlass: Boolean = false
internal actual val glFrostedBlur: Boolean = false
internal actual val usesGlsl: Boolean = false
internal actual val usesDirectGl: Boolean = false
internal actual val needsGlBlur: Boolean = false
internal actual fun glBlurEffect(radiusX: Float, radiusY: Float, tileMode: TileMode, saturation: Float): RenderEffect =
    error("Desktop uses Skia filters")

internal actual fun DrawScope.snapshotBlurSource(layer: GraphicsLayer, radius: Float, generation: Int): ImageBitmap? = null

internal actual fun DrawScope.drawFilteredLayer(layer: GraphicsLayer, effect: RenderEffect?) {
    layer.renderEffect = effect
    drawLayer(layer)
}

internal actual fun DrawScope.drawGlGlass(
    layer: GraphicsLayer,
    shader: MochiRuntimeShader,
    width: Int,
    height: Int,
    generation: Int,
    blurRadius: Float,
): Boolean = error("Desktop uses Skia filters")

internal actual class PlatformBackdropRaster actual constructor() {
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private val drawScope = CanvasDrawScope()
    private var snapshot: SkiaImage? = null

    actual fun record(scope: DrawScope, layer: GraphicsLayer, width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        var target = surface
        if (target == null || surfaceWidth != width || surfaceHeight != height) {
            target?.close()
            target = Surface.makeRasterN32Premul(width, height)
            surface = target
            surfaceWidth = width
            surfaceHeight = height
        }
        val skiaCanvas = target.canvas
        skiaCanvas.clear(0)
        drawScope.draw(
            density = scope,
            layoutDirection = scope.layoutDirection,
            canvas = skiaCanvas.asComposeCanvas(),
            size = Size(width.toFloat(), height.toFloat()),
        ) {
            drawLayer(layer)
        }
        val next = target.makeImageSnapshot()
        snapshot?.close()
        snapshot = next
        return true
    }

    actual fun draw(scope: DrawScope, width: Float, height: Float): Boolean {
        val img = snapshot ?: return false
        scope.drawContext.canvas.skiaCanvas.drawImage(img, 0f, 0f)
        return true
    }

    actual fun release() {
        snapshot?.close()
        snapshot = null
        surface?.close()
        surface = null
        surfaceWidth = 0
        surfaceHeight = 0
    }
}
