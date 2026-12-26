// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3.parts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.material3.M3TextFieldDefaults
import ui.feice.mochi.utils.rememberMochiHaptics

// 标签浮动的外层缓动：View 版 TextInputLayout 的 FAST_OUT_SLOW_IN（字号与位置在内部线性插值）
internal val M3LabelEasing: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

// 错误抖动弹簧：与 mochi-compose 内部 inputShake 同参数（低阻尼快速衰减）
private val M3FieldShakeSpec: SpringSpec<Float> = spring(dampingRatio = 0.16f, stiffness = 1100f)

/** 错误时抖一下（iOS 密码输错）：[trigger] 变为非空非 false 时左右衰减晃一次并轻震。减弱动态时只震不晃。 */
@Composable
internal fun rememberM3FieldShake(trigger: Any?): MochiSpringState {
    val offset = remember { MochiSpringState(0f) }
    val haptics = rememberMochiHaptics()
    val reduce = m3ReduceMotion()
    val previous = remember { arrayOf(trigger) }
    LaunchedEffect(trigger, reduce) {
        val changed = previous[0] != trigger
        previous[0] = trigger
        val error = trigger != null && trigger != false
        if (changed && error) haptics.reject()
        if (reduce || !error) {
            offset.snapTo(0f)
        } else if (changed) {
            // 同一次晃动中再次校验失败，保留位移与速度。静止后才重新给约 10dp 的冲量。
            val impulse = if (offset.value == 0f && offset.velocity == 0f) 360f else null
            offset.animateTo(0f, M3FieldShakeSpec, initialVelocity = impulse)
        }
    }
    return offset
}

/**
 * 占位文字的显示进度：官方节奏（淡入 [M3TextFieldDefaults.PlaceholderFadeDurationMillis]ms +
 * 延迟 [M3TextFieldDefaults.PlaceholderFadeInDelayMillis]ms，淡出同长无延迟）。
 */
@Composable
internal fun m3PlaceholderProgress(visible: Boolean): Float {
    val reduce = m3ReduceMotion()
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = when {
            reduce -> snap()

            visible -> tween(
                M3TextFieldDefaults.PlaceholderFadeDurationMillis,
                delayMillis = M3TextFieldDefaults.PlaceholderFadeInDelayMillis,
            )

            else -> tween(M3TextFieldDefaults.PlaceholderFadeDurationMillis)
        },
        label = "placeholder",
    )
    return progress
}

/** 视觉变换切换（如密码显隐）时的模糊过渡脉冲：变换类别变化就打一次 1→0 的脉冲，稳态为 0。 */
@Composable
internal fun rememberM3TransformationPulse(transformationClass: Any?): Float {
    val reduceMotion = m3ReduceMotion()
    val textPulse = remember { Animatable(0f) }
    var pulseGeneration by remember { mutableIntStateOf(0) }
    var previousTransformationClass by remember { mutableStateOf(transformationClass) }
    if (previousTransformationClass != transformationClass) {
        previousTransformationClass = transformationClass
        pulseGeneration++
    }
    LaunchedEffect(pulseGeneration, reduceMotion) {
        if (pulseGeneration > 0 && !reduceMotion) {
            textPulse.snapTo(1f)
            textPulse.animateTo(0f, tween(M3TextFieldDefaults.TransformationPulseMillis, easing = M3StandardEasing))
        } else {
            textPulse.snapTo(0f)
        }
    }
    return textPulse.value
}

/** 显示进度对应的模糊半径：几乎看不见（< 2%）时不模糊。 */
internal fun m3RevealBlur(visible: Float, blur: Dp): Dp {
    val v = visible.coerceIn(0f, 1f)
    return if (v < 0.02f) 0.dp else blur * (1f - v)
}

internal val PlaceholderBlur = 4.dp
