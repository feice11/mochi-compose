// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer

internal expect fun Modifier.systemGestureExclusion(): Modifier

internal expect fun DrawScope.canDrawRuntimeShader(): Boolean

internal expect class MochiRuntimeShader(source: String) {
    val shader: Shader
    fun glShader(scope: DrawScope, left: Float, top: Float, right: Float, bottom: Float): Shader?
    fun setFloatUniform(name: String, vararg values: Float)
    fun setIntUniform(name: String, value: Int)
    fun setColorUniform(name: String, color: Int)
    fun renderEffect(child: String): RenderEffect
}

internal class RuntimeBrush(private val program: MochiRuntimeShader) {
    private var current: Shader? = null
    private var cached: ShaderBrush? = null

    fun forBounds(scope: DrawScope, rect: Rect): ShaderBrush? = forBounds(scope, rect.left, rect.top, rect.right, rect.bottom)

    fun forBounds(scope: DrawScope, l: Float, t: Float, r: Float, b: Float): ShaderBrush? = when {
        usesDirectGl -> program.glShader(scope, l, t, r, b)?.let { ShaderBrush(it) }
        scope.canDrawRuntimeShader() -> brush
        else -> null
    }

    val brush: ShaderBrush
        get() {
            val next = program.shader
            if (next !== current) {
                cached = ShaderBrush(next)
                current = next
            }
            return checkNotNull(cached)
        }
}

internal expect fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float): RenderEffect

internal expect val legacyFrostedGlass: Boolean
internal expect val glFrostedBlur: Boolean
internal expect val usesGlsl: Boolean
internal expect val usesDirectGl: Boolean
internal expect val needsGlBlur: Boolean
internal expect fun glBlurEffect(radiusX: Float, radiusY: Float, tileMode: TileMode, saturation: Float = 1f): RenderEffect
internal expect fun DrawScope.snapshotBlurSource(layer: GraphicsLayer, radius: Float = 0f, generation: Int = 0): ImageBitmap?

internal expect fun DrawScope.drawFilteredLayer(layer: GraphicsLayer, effect: RenderEffect?)
internal expect fun DrawScope.drawGlGlass(
    layer: GraphicsLayer,
    shader: MochiRuntimeShader,
    width: Int,
    height: Int,
    generation: Int,
    blurRadius: Float = 0f,
): Boolean
