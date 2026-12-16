// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.skiaShader
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import ui.feice.mochi.effect.content.blurSigma

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

internal actual fun DrawScope.canDrawRuntimeShader(): Boolean = true

internal actual class MochiRuntimeShader actual constructor(source: String) {
    private val builder = RuntimeEffect.makeForShader(source).use { RuntimeShaderBuilder(it) }
    private var snapshot: Shader? = null

    actual val shader: Shader
        get() = snapshot ?: builder.makeShader().asComposeShader().also { snapshot = it }

    actual fun setFloatUniform(name: String, vararg values: Float) {
        builder.uniform(name, values)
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

    actual fun renderEffect(child: String): RenderEffect = ImageFilter.makeRuntimeShader(builder, child, null).asComposeRenderEffect()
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
