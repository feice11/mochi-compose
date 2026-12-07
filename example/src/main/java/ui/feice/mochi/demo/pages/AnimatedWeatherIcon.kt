// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.sin
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon

@Composable
internal fun AnimatedWeatherIcon(condition: String, iconSize: Dp, tint: Color, modifier: Modifier = Modifier) {
    val cycleMillis = when (condition) {
        "snow" -> 1550
        "rain", "mix" -> 1100
        "rain_heavy", "hail" -> 840
        "thunder" -> 2800
        else -> 4200
    }
    val phase = if (!mochiReduceMotion()) {
        rememberInfiniteTransition(label = "weather").animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(cycleMillis, easing = LinearEasing)),
            label = condition,
        )
    } else {
        null
    }

    // Read the animated value only when drawing. Text and card layout stay still.
    fun progress() = phase?.value ?: 0.24f
    fun sway() = sin(progress() * 2.0 * PI).toFloat()
    Box(modifier.size(iconSize), contentAlignment = Alignment.Center) {
        when (condition) {
            "rain", "rain_heavy", "snow", "hail", "mix", "thunder", "fog" -> {
                MochiIonicon(
                    "cloud",
                    Modifier.align(Alignment.TopCenter),
                    MochiIconStyle.Filled,
                    tint = tint,
                    size = iconSize * 0.84f,
                    optical = false,
                )
                when (condition) {
                    "thunder" -> MochiIonicon(
                        "flash",
                        Modifier.align(Alignment.BottomCenter).graphicsLayer {
                            // A single slow pulse; the cloud and the card keep their brightness.
                            alpha = 0.55f + 0.45f * (1f - kotlin.math.abs(progress() * 2f - 1f))
                            translationY = sway() * size.height * 0.07f
                        },
                        MochiIconStyle.Filled,
                        tint = tint,
                        size = iconSize * 0.39f,
                        optical = false,
                    )

                    "fog" -> Canvas(Modifier.matchParentSize()) {
                        repeat(2) { row ->
                            val drift = sway() * 0.075f * if (row == 0) 1 else -1
                            val y = size.height * (0.75f + row * 0.15f)
                            drawLine(
                                tint,
                                Offset(size.width * (0.16f + drift), y),
                                Offset(size.width * (0.84f + drift), y),
                                size.width * 0.065f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    else -> Canvas(Modifier.matchParentSize()) {
                        drawPrecipitation(condition, progress(), tint)
                    }
                }
            }

            "night" -> {
                MochiIonicon("moon", style = MochiIconStyle.Filled, tint = tint, size = iconSize * 0.84f)
                MochiIonicon(
                    "star",
                    Modifier.align(Alignment.TopEnd).graphicsLayer {
                        alpha = 0.65f + 0.35f * sway()
                        scaleX = 0.88f + 0.12f * sway()
                        scaleY = scaleX
                    },
                    MochiIconStyle.Filled,
                    tint = tint,
                    size = iconSize * 0.29f,
                    optical = false,
                )
            }

            "partly", "partly_night", "cloudy" -> {
                val name = when (condition) {
                    "partly" -> "partly-sunny"
                    "partly_night" -> "cloudy-night"
                    else -> "cloudy"
                }
                MochiIonicon(
                    name,
                    Modifier.graphicsLayer {
                        translationX = size.width * 0.055f * sway()
                    },
                    MochiIconStyle.Filled,
                    tint = tint,
                    size = iconSize * 0.87f,
                )
            }

            else -> MochiIonicon(
                "sunny",
                Modifier.graphicsLayer {
                    rotationZ = 45f * progress()
                },
                MochiIconStyle.Filled,
                tint = tint,
                size = iconSize * 0.88f,
            )
        }
    }
}

private fun DrawScope.drawPrecipitation(condition: String, phase: Float, tint: Color) {
    val count = if (condition == "rain_heavy") 6 else 4
    repeat(count) { index ->
        val progress = (phase + index * 0.37f) % 1f
        val opacity = minOf(progress * 6f, (1f - progress) * 5f, 1f)
        val lane = 0.25f + 0.45f * index / (count - 1)
        when {
            condition == "hail" -> {
                val drop = if (progress < 0.72f) progress / 0.72f else 1f - (progress - 0.72f) * 1.6f
                drawCircle(
                    tint,
                    size.width * 0.059f,
                    Offset(size.width * lane, size.height * (0.66f + 0.27f * drop)),
                    alpha = opacity,
                )
            }

            condition == "snow" || (condition == "mix" && index % 2 == 0) -> {
                drawCircle(
                    tint,
                    size.width * 0.043f,
                    Offset(
                        size.width * (lane + 0.055f * progress),
                        size.height * (0.65f + 0.29f * progress),
                    ),
                    alpha = opacity,
                )
            }

            else -> {
                val start = Offset(
                    size.width * (lane + 0.08f - 0.08f * progress),
                    size.height * (0.65f + 0.19f * progress),
                )
                drawLine(
                    tint,
                    start,
                    start + Offset(-size.width * 0.04f, size.height * 0.11f),
                    size.width * 0.048f,
                    cap = StrokeCap.Round,
                    alpha = opacity,
                )
            }
        }
    }
}
