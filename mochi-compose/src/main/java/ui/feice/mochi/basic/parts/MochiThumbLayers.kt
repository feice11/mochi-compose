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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.roundToInt
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.barGlassSource
import ui.feice.mochi.effect.glass.glassFor
import ui.feice.mochi.effect.glass.mochiLayerBackdrop
import ui.feice.mochi.effect.glass.rememberMochiCombinedBackdrop
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalMochiLiquidThumbs
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp

@Composable
internal fun BoxScope.MochiThumbLayers(
    enabled: Boolean,
    press: () -> Float,
    bounds: Density.(Size) -> Rect,
    modifier: Modifier = Modifier,
    drawThumb: DrawScope.(Rect) -> Unit,
) {
    val thumb = Modifier.drawBehind {
        val rect = bounds(size)
        if (rect.width > 0f && rect.height > 0f) drawThumb(rect)
    }
    val showLens = if (enabled && usesLiquidThumb()) {
        val currentPress by rememberUpdatedState(press)
        val pressed by remember { derivedStateOf { currentPress() > 0.001f } }
        pressed
    } else {
        false
    }
    if (!showLens) {
        Spacer(Modifier.matchParentSize().then(modifier).then(thumb))
    } else {
        val track = rememberLayerBackdrop()
        Spacer(Modifier.matchParentSize().mochiLayerBackdrop(track).then(modifier))
        val background = MochiDefaults.groupedContainer()
        val surface = barGlassSource()?.layer ?: rememberCanvasBackdrop { drawRect(background) }
        val sampledTrack = rememberBackdrop(track) { drawTrack ->
            val progress = press().coerceIn(0f, 1f)
            scale(lerp(2f / 3f, 0.75f, progress), 0.75f * progress) { drawTrack() }
        }
        Spacer(
            Modifier.matchParentSize().layout { measurable, constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val rect = bounds(Size(width.toFloat(), height.toFloat()))
                val lensSize = Constraints.fixed(rect.width.roundToInt().coerceAtLeast(0), rect.height.roundToInt().coerceAtLeast(0))
                val lens = measurable.measure(lensSize)
                layout(width, height) { lens.place(rect.left.roundToInt(), rect.top.roundToInt()) }
            }
                .drawBackdrop(
                    backdrop = rememberMochiCombinedBackdrop(surface, sampledTrack),
                    shape = { MochiCapsule },
                    effects = {
                        val progress = press().coerceIn(0f, 1f)
                        blur(8.dp.toPx() * (1f - progress))
                        lens(5.dp.toPx() * progress, 10.dp.toPx() * progress, chromaticAberration = true)
                    },
                    highlight = {
                        Highlight.Ambient.copy(
                            width = Highlight.Ambient.width / 1.5f,
                            blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                            alpha = press().coerceIn(0f, 1f),
                        )
                    },
                    shadow = { Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.05f * press().coerceIn(0f, 1f))) },
                    innerShadow = {
                        val progress = press().coerceIn(0f, 1f)
                        InnerShadow(radius = 4.dp * progress, alpha = progress)
                    },
                ),
        )
        Spacer(Modifier.matchParentSize().graphicsLayer { alpha = 1f - press().coerceIn(0f, 1f) }.then(thumb))
    }
}

@Composable
internal fun usesLiquidThumb(): Boolean {
    if (!LocalMochiLiquidThumbs.current || !MochiGraphics.shaders) return false
    val material = MochiTheme.materials.glassFor(GlassRole.Control) ?: return false
    return material.style != MochiGlassStyle.Frosted
}
