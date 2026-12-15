// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

internal actual class MochiRuntimeShader actual constructor(source: String) {
    actual val shader: Shader get() = error("SkSL disabled")
    actual fun setFloatUniform(name: String, vararg values: Float) = Unit
    actual fun setIntUniform(name: String, value: Int) = Unit
    actual fun setColorUniform(name: String, color: Int) = Unit
    actual fun renderEffect(child: String): RenderEffect = error("SkSL disabled")
}

internal actual fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float): RenderEffect =
    BlurEffect(radiusX, radiusY, TileMode.Clamp)
