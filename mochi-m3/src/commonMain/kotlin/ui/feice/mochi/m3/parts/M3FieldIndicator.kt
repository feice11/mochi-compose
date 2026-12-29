// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3.parts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.util.fastCoerceIn
import ui.feice.mochi.m3.M3TextFieldDefaults

/**
 * 填充式输入框底部的指示线：未聚焦时整条 1dp，聚焦时 2dp 从 [originX] 向两侧展开。
 *
 * @param originX 展开的起点，`null` 表示从中间展开。
 */
internal fun DrawScope.drawM3FieldIndicator(restColor: Color, focusColor: Color, focusProgress: Float, originX: Float?) {
    val baseWidth = M3TextFieldDefaults.UnfocusedOutlineWidth.toPx()
    drawRect(color = restColor, topLeft = Offset(0f, size.height - baseWidth), size = Size(size.width, baseWidth))
    if (focusProgress <= 0f) return
    val lineWidth = M3TextFieldDefaults.FocusedOutlineWidth.toPx()
    val origin = (originX ?: (size.width / 2f)).fastCoerceIn(0f, size.width)
    val left = origin * (1f - focusProgress)
    val right = origin + (size.width - origin) * focusProgress
    drawRect(color = focusColor, topLeft = Offset(left, size.height - lineWidth), size = Size(right - left, lineWidth))
}

/** 给 Mochi 输入框加上 Material 3 的底部指示线，自己记录手指按下的位置。线条不会超出 [shape]。 */
@Composable
internal fun m3FieldIndicator(
    enabled: Boolean,
    focused: Boolean,
    isError: Boolean,
    shape: Shape,
    restColor: Color,
    hoverColor: Color,
    focusColor: Color,
    errorColor: Color,
): Modifier {
    val reduce = m3ReduceMotion()
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val active = focused && enabled
    val press = remember { FieldPress() }
    // 按下时先记住位置，得到焦点后才从那里展开。失去焦点后不清掉，收回时仍回到原处
    LaunchedEffect(active) {
        if (active) press.origin = press.pending
        press.pending = null
    }
    val progress = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (reduce) snap() else tween(M3TextFieldDefaults.IndicatorAnimationDurationMillis, easing = M3StandardEasing),
        label = "focus",
    )
    val rest = animateColorAsState(
        when {
            isError -> errorColor
            hovered && enabled -> hoverColor
            else -> restColor
        },
        M3ColorSpring,
        label = "restIndicator",
    )
    val focus = animateColorAsState(if (isError) errorColor else focusColor, M3ColorSpring, label = "focusIndicator")
    return remember(shape, enabled) {
        Modifier
            .hoverable(hover, enabled)
            .pointerInput(Unit) {
                awaitEachGesture {
                    press.pending = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position.x
                    // 手指移走变成滚动时不会得到焦点，不留下旧位置
                    if (waitForUpOrCancellation(PointerEventPass.Final) == null) press.pending = null
                }
            }
            .drawWithCache {
                val clip = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
                onDrawBehind {
                    clipPath(clip) { drawM3FieldIndicator(rest.value, focus.value, progress.value, press.origin) }
                }
            }
    }
}

private class FieldPress {
    var pending: Float? = null
    var origin: Float? by mutableStateOf(null)
}
