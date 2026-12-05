// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.parts

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.engine.GlassBody
import ui.feice.mochi.effect.glass.glassFor
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.theme.LocalMochiLiquidThumbs
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun BoxScope.MochiThumbLayers(
    enabled: Boolean,
    press: () -> Float,
    bounds: Density.(Size) -> Rect,
    modifier: Modifier = Modifier,
    drawThumb: DrawScope.(Rect) -> Unit,
) {
    val material = pressedThumbMaterial(enabled, press)
    val backdrop = if (material != null) rememberMochiBackdrop(MochiDefaults.groupedContainer()) else null
    val trackLayer = Modifier.matchParentSize().mochiBackdropSource(backdrop).then(modifier)
    val thumb = Modifier.drawBehind {
        val rect = bounds(size)
        if (rect.width > 0f && rect.height > 0f) drawThumb(rect)
    }
    if (backdrop == null || material == null) {
        Spacer(trackLayer.then(thumb))
    } else {
        Spacer(trackLayer)
        GlassBody(
            backdrop.layer,
            material,
            Modifier.matchParentSize().layout { measurable, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val rect = bounds(Size(width.toFloat(), height.toFloat()))
                val lensSize = Constraints.fixed(rect.width.roundToInt().coerceAtLeast(0), rect.height.roundToInt().coerceAtLeast(0))
                val lens = measurable.measure(lensSize)
                layout(width, height) { lens.place(rect.left.roundToInt(), rect.top.roundToInt()) }
            },
            faceBackdrop = backdrop.face,
            alpha = press,
        )
        Spacer(Modifier.matchParentSize().graphicsLayer { alpha = 1f - press().coerceIn(0f, 1f) }.then(thumb))
    }
}

@Composable
private fun pressedThumbMaterial(enabled: Boolean, press: () -> Float): MochiGlass? {
    if (!enabled || !LocalMochiLiquidThumbs.current || !MochiGraphics.shaders) return null
    val material = MochiTheme.materials.glassFor(GlassRole.Control) ?: return null
    if (material.style == MochiGlassStyle.Frosted) return null
    val currentPress by rememberUpdatedState(press)
    val pressed by remember { derivedStateOf { currentPress() > 0.001f } }
    return if (pressed) material else null
}
