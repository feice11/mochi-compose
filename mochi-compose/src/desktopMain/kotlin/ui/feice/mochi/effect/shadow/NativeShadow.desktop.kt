// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.shadow

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.theme.MochiGraphics

internal actual fun DrawScope.drawSoftShadow(path: Path, shadow: MochiMetaballShadow, color: Color) {
    drawFallbackShadowRings(path.getBounds(), shadow, color)
}

internal actual fun DrawScope.drawSoftRoundShadow(rect: Rect, r: Float, s: Float, dy: Float, color: Color) {
    drawRoundRect(color, rect.translate(0f, dy).topLeft, rect.size, CornerRadius(r))
}
