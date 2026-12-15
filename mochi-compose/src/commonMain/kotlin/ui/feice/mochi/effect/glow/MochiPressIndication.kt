// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glow

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.gesture.TapPulseMillis
import ui.feice.mochi.theme.MochiControlDefaults

/**
 * 给 Foundation 的 clickable、toggleable 或 selectable 提供按压反馈。
 * [shape] 限定反馈范围，默认铺满矩形。[overlay] 用于按压、键盘焦点和悬停，[glow] 只在按下处点亮。
 * 将底色放在点击修饰符之前。需要拖动时高光跟随手指可改用 [mochiPressGlow]。
 */
@Composable
public fun mochiPressIndication(
    shape: Shape = RectangleShape,
    overlay: Color = MochiControlDefaults.colors().pressedOverlay,
    glow: Color = MochiGlowDefaults.spec().color,
): IndicationNodeFactory = remember(shape, overlay, glow) { PressIndication(shape, overlay, glow) }

private data class PressIndication(val shape: Shape, val overlay: Color, val glow: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource, this)
}

private class PressNode(private val source: InteractionSource, private val indication: PressIndication) :
    Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private var intensity = Animatable(0f)
    private var position by mutableStateOf(Offset.Unspecified)
    private var focused by mutableStateOf(false)
    private var hovered by mutableStateOf(false)

    override fun onAttach() {
        // clickable 已经处理了滚动容器的延迟。这里只补足快速轻点的显示时间。
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val presses = mutableListOf<PressInteraction.Press>()
            var started = TimeSource.Monotonic.markNow()
            var animation: Job? = null
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> {
                        presses.add(event)
                        position = event.pressPosition
                        started = TimeSource.Monotonic.markNow()
                        animation?.cancel()
                        animation = launch {
                            if (isReduceMotion()) intensity.snapTo(1f) else intensity.animateTo(1f, MochiMotionTokens.Fade)
                        }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val released = if (event is PressInteraction.Release) event.press else (event as PressInteraction.Cancel).press
                        if (!presses.remove(released)) return@collect
                        if (presses.isNotEmpty()) {
                            position = presses.last().pressPosition
                            return@collect
                        }
                        val previous = animation
                        val hold = if (event is PressInteraction.Release) TapPulseMillis - started.elapsedNow().inWholeMilliseconds else 0L
                        animation = launch {
                            if (hold > 0L) delay(hold)
                            previous?.cancel()
                            if (isReduceMotion()) intensity.snapTo(0f) else intensity.animateTo(0f, MochiMotionTokens.FadeOut)
                        }
                    }

                    is FocusInteraction.Focus -> focused = true

                    is FocusInteraction.Unfocus -> focused = false

                    is HoverInteraction.Enter -> hovered = true

                    is HoverInteraction.Exit -> hovered = false
                }
            }
        }
    }

    override fun onDetach() {
        intensity = Animatable(0f)
        position = Offset.Unspecified
        focused = false
        hovered = false
    }

    override fun ContentDrawScope.draw() {
        val press = intensity.value
        val strength = maxOf(
            press,
            if (focused) {
                1f
            } else if (hovered) {
                0.5f
            } else {
                0f
            },
        )
        if (strength > 0f) {
            val outline = indication.shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, indication.overlay, alpha = strength)
            if (press > 0f) {
                val center = if (position.isSpecified) position else size.center
                val radius = MochiGlowDefaults.radius(size, this) * (0.35f + 0.65f * press)
                drawGlowBody(outline, indication.glow, indication.glow.alpha * press, center, radius)
            }
        }
        drawContent()
    }
}
