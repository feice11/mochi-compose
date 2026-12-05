// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.icons.rememberMochiIonicon

// Reuse the existing Flights Studio weather renderer, not invented glyph motion.
// Only existing Ionicons and Mochi animation APIs are used; no Apple assets.
private val Weather = mapOf(
    "rainy" to "rain", "snow" to "snow", "sunny" to "sunny",
    "thunderstorm" to "thunder", "moon" to "night",
)

private val StateFamilies = listOf(
    listOf("play", "pause"),
    listOf("play-circle", "pause-circle"),
    listOf("battery-dead", "battery-half", "battery-full", "battery-charging"),
    listOf("volume-off", "volume-low", "volume-medium", "volume-high"),
    listOf("mic", "mic-off"),
    listOf("lock-closed", "lock-open"),
    listOf("eye", "eye-off"),
)
private val Rotating = setOf("sync", "refresh", "reload", "disc", "settings", "cog")
private val Variable = setOf("cellular", "wifi")

internal fun hasAnimatedSymbol(name: String): Boolean =
    name in Weather || name in Rotating || name in Variable || StateFamilies.any { name in it }

@Composable
internal fun AnimatedSymbolIcon(
    name: String,
    style: MochiIconStyle,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    val weather = Weather[name]
    val reduced = mochiReduceMotion()
    if (reduced || !hasAnimatedSymbol(name)) {
        MochiIonicon(name, modifier, style = style, tint = tint, size = iconSize)
        return
    }
    if (weather != null) {
        AnimatedWeatherIcon(weather, iconSize, tint, modifier)
        return
    }
    val family = remember(name) { StateFamilies.firstOrNull { name in it } }
    val phase = rememberInfiniteTransition(label = "symbol").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (family != null) family.size * 1400 else 3200, easing = LinearEasing)),
        label = name,
    )
    when {
        family != null -> {
            val current by remember(name, family, phase) {
                derivedStateOf {
                    val start = family.indexOf(name).coerceAtLeast(0)
                    family[(start + (phase.value * family.size).toInt().coerceAtMost(family.lastIndex)) % family.size]
                }
            }
            val vector = rememberMochiIonicon(current, style, optical = false)
            if (vector != null) {
                MochiMorphIcon(vector, modifier, tint = tint, size = iconSize, blur = 0.dp)
            }
        }
        name in Variable -> {
            // Variable Color: animate actual closed contours, never a clipping mask.
            val vector = rememberMochiIonicon(name, MochiIconStyle.Filled, optical = false)
            val layers = remember(vector, name) { vector?.let { signalContours(it, name) }.orEmpty() }
            if (vector != null && layers.size >= 2) {
                Canvas(modifier.size(iconSize)) {
                    val factor = minOf(size.width / vector.viewportWidth, size.height / vector.viewportHeight)
                    val count = layers.size
                    val progress = (phase.value * 2f).let { if (it <= 1f) it else 2f - it }
                    scale(factor, factor, pivot = Offset.Zero) {
                        layers.forEachIndexed { index, path ->
                            val opacity = 0.18f + 0.82f * (progress * count - index).coerceIn(0f, 1f)
                            drawPath(path, tint, alpha = opacity)
                        }
                    }
                }
            } else {
                MochiIonicon(name, modifier, style = style, tint = tint, size = iconSize)
            }
        }
        else -> MochiIonicon(
            name,
            modifier.graphicsLayer { rotationZ = phase.value * 360f },
            style = style,
            tint = tint,
            size = iconSize,
        )
    }
}

private data class SignalContour(val path: Path, val bounds: RectF)

/** Extract original closed paths, ordered by horizontal position or arc width. */
private fun signalContours(vector: ImageVector, name: String): List<Path> {
    val result = mutableListOf<SignalContour>()
    fun collect(group: VectorGroup) {
        for (node in group) {
            when (node) {
                is VectorGroup -> collect(node)
                is VectorPath -> {
                    if (node.fill == null) continue
                    val source = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                    val measure = PathMeasure(source, true)
                    do {
                        if (measure.length <= 0f) continue
                        val contour = android.graphics.Path()
                        if (measure.getSegment(0f, measure.length, contour, true)) {
                            contour.close()
                            val bounds = RectF()
                            contour.computeBounds(bounds, true)
                            result += SignalContour(contour.asComposePath(), bounds)
                        }
                    } while (measure.nextContour())
                }
            }
        }
    }
    collect(vector.root)
    val ordered = if (name == "cellular") result.sortedBy { it.bounds.centerX() } else result.sortedBy { it.bounds.width() }
    return ordered.map { it.path }
}

internal fun animatedSymbolSample(name: String): String =
    "AnimatedSymbolIcon(\"$name\", MochiIconStyle.Filled, tint, 76.dp)"
