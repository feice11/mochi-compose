// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.mask

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.lerp

internal actual fun Color.gradientStopColor(): Color = convert(ColorSpaces.LinearExtendedSrgb)

internal actual fun smoothLinearGradient(from: Color, to: Color, start: Offset, end: Offset): Brush =
    colorManagedGradient(MochiSmoothGradient.stops(from, to), start, end)

internal actual fun colorManagedGradient(stops: Array<Pair<Float, Color>>, start: Offset, end: Offset): Brush =
    Brush.linearGradient(*stops, start = start, end = end)
