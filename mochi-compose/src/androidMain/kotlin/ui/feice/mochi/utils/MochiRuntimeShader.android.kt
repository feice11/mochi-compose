// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidEffect
import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.systemGestureExclusion as excludeSystemGesture
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeRenderEffect

internal actual fun Modifier.systemGestureExclusion(): Modifier = excludeSystemGesture()

@RequiresApi(33)
internal actual class MochiRuntimeShader actual constructor(source: String) {
    private val program = RuntimeShader(source)
    actual val shader: Shader get() = program

    actual fun setFloatUniform(name: String, vararg values: Float) {
        program.setFloatUniform(name, values)
    }

    actual fun setIntUniform(name: String, value: Int) {
        program.setIntUniform(name, value)
    }

    actual fun setColorUniform(name: String, color: Int) {
        program.setColorUniform(name, color)
    }

    actual fun renderEffect(child: String): RenderEffect = AndroidEffect.createRuntimeShaderEffect(program, child).asComposeRenderEffect()
}

@RequiresApi(31)
internal actual fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float): RenderEffect {
    val blur = AndroidEffect.createBlurEffect(radiusX, radiusY, android.graphics.Shader.TileMode.CLAMP)
    if (saturation == 1f) return blur.asComposeRenderEffect()
    val matrix = ColorMatrix().apply { setSaturation(saturation) }
    val filter = AndroidEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
    return AndroidEffect.createChainEffect(filter, blur).asComposeRenderEffect()
}
