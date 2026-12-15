// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush

internal expect fun Modifier.systemGestureExclusion(): Modifier

internal expect class MochiRuntimeShader(source: String) {
    val shader: Shader
    fun setFloatUniform(name: String, vararg values: Float)
    fun setIntUniform(name: String, value: Int)
    fun setColorUniform(name: String, color: Int)
    fun renderEffect(child: String): RenderEffect
}

internal class RuntimeBrush(private val program: MochiRuntimeShader) {
    private var current: Shader? = null
    private var cached: ShaderBrush? = null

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
