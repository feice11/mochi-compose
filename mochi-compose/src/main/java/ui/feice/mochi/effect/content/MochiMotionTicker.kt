// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.HalfPi
import ui.feice.mochi.utils.smoothstep

/** 轴向运动模糊里程表默认参数。 */
public object MochiMotionTickerDefaults {
    /** 高速翻滚时的纵向运动模糊上限。 */
    public val MaxBlur: Dp = 8.dp
}

/**
 * 轴向运动模糊里程表：数字翻滚时施加纯纵向快门动态模糊与纵向微拉伸，支持手指垂直拖动直接拨轮调值。
 *
 * @param value 当前数值
 * @param modifier 外层修饰符
 * @param onValueChange 非空时启用垂直手势拨轮调数与整格微震反馈
 * @param range 手势拨轮允许的数值范围
 * @param maxBlur 高速翻滚时的最大纵向模糊半径
 * @param color 文本颜色
 * @param style 文本样式（强制启用等宽数字 `tnum`）
 * @param format 数值格式化函数
 */
@Composable
public fun MochiMotionTicker(
    value: Long,
    modifier: Modifier = Modifier,
    onValueChange: ((Long) -> Unit)? = null,
    range: LongRange = 0L..999_999L,
    maxBlur: Dp = MochiMotionTickerDefaults.MaxBlur,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    format: (Long) -> String = { it.toString() },
) {
    val ink = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> LocalContentColor.current
    }
    val digitsStyle = remember(style, ink) {
        style.merge(TextStyle(color = ink, fontFeatureSettings = "tnum", textMotion = style.textMotion ?: TextMotion.Animated))
    }
    val glyphs = rememberDigitGlyphs(digitsStyle)
    val lastVal = remember { mutableLongStateOf(value) }
    val direction = remember(value) {
        val d = value.compareTo(lastVal.longValue)
        lastVal.longValue = value
        d
    }

    val currentVal by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(range)
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)
    val scope = rememberCoroutineScope()

    val formatted = format(value)
    val scrubModifier = if (onValueChange != null) {
        Modifier.pointerInput(range) {
            val stepPx = 18.dp.toPx().coerceAtLeast(6f)
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                // 按触点所在的横向位置决定步进倍率（右侧个位 ×1，往左依次 ×10、×100）
                val totalW = size.width.toFloat().coerceAtLeast(1f)
                val fromRight = ((totalW - down.position.x) / glyphs.width.coerceAtLeast(1)).toInt().coerceIn(0, 4)
                var placeStep = 1L
                repeat(fromRight) { placeStep *= 10L }

                tracker.resetTracking()
                tracker.addPosition(down.uptimeMillis, down.position)
                var accDy = 0f
                verticalDrag(down.id) { change ->
                    val dy = change.positionChange().y
                    tracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    accDy -= dy
                    val steps = (accDy / stepPx).toInt()
                    if (steps != 0) {
                        accDy -= steps * stepPx
                        val next = (currentVal + steps * placeStep).coerceIn(currentRange.first, currentRange.last)
                        if (next != currentVal) {
                            currentFeedback.tick(velocity = 0.42f, sharpness = 0.62f)
                            currentOnValueChange?.invoke(next)
                        }
                    }
                }
                val vy = -tracker.calculateVelocity().y
                val flingSteps = (vy / (stepPx * 14f)).roundToLong()
                if (abs(flingSteps) >= 1L) {
                    scope.launch {
                        val goal = (currentVal + flingSteps * placeStep).coerceIn(currentRange.first, currentRange.last)
                        if (goal != currentVal) {
                            currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Settle)
                            currentOnValueChange?.invoke(goal)
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .then(scrubModifier)
            .clearAndSetSemantics { this.text = AnnotatedString(formatted) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val len = formatted.length
        for (idx in 0 until len) {
            val placeFromRight = len - 1 - idx
            val ch = formatted[idx]
            key(placeFromRight) {
                if (ch in '0'..'9') {
                    DirectionalDrumCell(
                        digit = ch - '0',
                        direction = direction,
                        glyphs = glyphs,
                        maxBlur = maxBlur,
                    )
                } else {
                    MochiBlurCrossfade(ch, transition = MochiBlurTransitions.Subtle) { symbol ->
                        Text(symbol.toString(), color = ink, style = digitsStyle, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectionalDrumCell(digit: Int, direction: Int, glyphs: DigitGlyphs, maxBlur: Dp) {
    val reduceMotion = mochiReduceMotion()
    val currentReduce by rememberUpdatedState(reduceMotion)
    val track = remember { DrumTrack(digit) }
    val targetTurn = track.push(digit, direction)
    val roll = remember { Animatable(targetTurn.toFloat()) }
    var heldSpeed by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(targetTurn, reduceMotion) {
        val goal = targetTurn.toFloat()
        if (currentReduce) {
            heldSpeed = 0f
            roll.snapTo(goal)
            return@LaunchedEffect
        }
        val rem = goal - roll.value
        if (rem * roll.velocity < 0f) {
            heldSpeed = maxOf(heldSpeed, abs(roll.velocity))
        }
        val dist = abs(rem).coerceAtLeast(0.5f)
        // 阻尼比随跨度收紧至临界附近，杜绝回弹露出邻位数字
        val damping = if (dist > 2.5f) 0.92f else 0.84f
        val stiffness = (260f + dist * 42f).coerceAtMost(900f)
        roll.animateTo(goal, spring(dampingRatio = damping, stiffness = stiffness, visibilityThreshold = 0.002f))
        heldSpeed = 0f
    }

    LaunchedEffect(heldSpeed > 0f) {
        if (heldSpeed <= 0f) return@LaunchedEffect
        var lastNs = 0L
        while (heldSpeed > 0.4f) {
            val now = withFrameNanos { it }
            val dt = if (lastNs == 0L) 0.016f else ((now - lastNs) / 1e9f).coerceIn(1e-4f, 0.05f)
            lastNs = now
            if (abs(roll.velocity) >= heldSpeed) {
                heldSpeed = 0f
                break
            }
            heldSpeed *= exp(-dt / 0.14f)
        }
        heldSpeed = 0f
    }

    fun motionFraction(): Float {
        roll.value
        val v = abs(roll.velocity).let { if (it.isFinite()) maxOf(it, heldSpeed) else heldSpeed }
        return if (currentReduce) 0f else smoothstep(1.0f, 15.0f, v)
    }

    val density = LocalDensity.current
    val w = glyphs.width
    val h = glyphs.height
    val pitch = glyphs.pitch
    val maxBlurPx = with(density) { maxBlur.toPx() }
    val padY = ceil(pitch * 0.95f + maxBlurPx * 2f).toInt()
    val radiusYProvider = remember(maxBlur) { { maxBlur * motionFraction() } }

    Spacer(
        modifier = Modifier
            .layout { m, _ ->
                val pl = m.measure(Constraints.fixed(w, h + padY * 2))
                layout(w, h) { pl.place(0, -padY) }
            }
            .mochiAxisBlur(
                radiusX = ZeroAxisBlurRadius,
                radiusY = radiusYProvider,
            )
            .drawBehind {
                val pos = roll.value
                val m = motionFraction()
                val stretchY = 1f + 0.10f * m
                val alphaMul = 1f - 0.30f * m
                val cx = w / 2f
                val cy = padY + glyphs.inkCenter
                val base = floor(pos).toInt()
                for (offset in -2..2) {
                    val turn = base + offset
                    val u = turn - pos
                    val angle = u * DrumRadPerCell
                    if (angle <= -HalfPi || angle >= HalfPi) continue
                    val arc = sin(angle) / DrumRadPerCell
                    val fade = 1f - smoothstep(0.46f, 0.88f, abs(arc))
                    val alpha = (fade * alphaMul).coerceIn(0f, 1f)
                    if (alpha <= 0.01f) continue
                    val cosA = cos(angle).coerceAtLeast(0.15f)
                    withTransform({
                        translate(cx, cy + arc * pitch)
                        scale(1f, cosA * stretchY, pivot = Offset.Zero)
                    }) {
                        drawText(
                            textLayoutResult = glyphs.layouts[track.digitAt(turn)],
                            topLeft = Offset(-w / 2f, -glyphs.inkCenter),
                            alpha = alpha,
                        )
                    }
                }
            },
    )
}

private val ZeroAxisBlurRadius: () -> Dp = { 0.dp }

private class DrumTrack(var digit: Int) {
    var index: Int = 0

    fun push(nextDigit: Int, direction: Int): Int {
        if (nextDigit == digit) return index
        index += when {
            direction > 0 -> (nextDigit - digit + 10) % 10
            direction < 0 -> -((digit - nextDigit + 10) % 10)
            else -> ((nextDigit - digit + 15) % 10) - 5
        }
        digit = nextDigit
        return index
    }

    fun digitAt(turn: Int): Int = ((digit + turn - index) % 10 + 10) % 10
}

private val DrumRadPerCell: Float = (PI / 4.2).toFloat()
