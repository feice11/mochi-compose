// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.elastic.mochiClaimedPressDeform
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 长按确认按钮的颜色 */
@Immutable
public data class MochiHoldButtonColors(
    val container: Color,
    val content: Color,
    /** 按住时从左往右填满的那层 */
    val progress: Color,
)

/** 长按确认按钮的默认值 */
public object MochiHoldButtonDefaults {
    /** 按住多久执行 */
    public const val HoldMillis: Int = 1200

    public val Height: Dp = 52.dp

    /** 默认是危险操作的配色（删除、重置这类才需要长按确认） */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.error.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.22f else 0.12f),
        content: Color = Color.Unspecified,
        progress: Color = MochiTheme.colorScheme.error.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.4f else 0.24f),
    ): MochiHoldButtonColors {
        val cs = MochiTheme.colorScheme
        return remember(container, content, progress, cs) {
            val ink = if (content.isSpecified) content else holdButtonContentColor(container, progress, cs.surface, cs.error)
            MochiHoldButtonColors(container, ink, progress)
        }
    }
}

/**
 * 长按确认按钮：危险操作要按住 [holdMillis] 才执行。
 * - 按住时一层颜色从左往右匀速填满，每填满一成轻震一下；填满时重震、执行 [onConfirm]，随后退回
 * - 提前松手（或手指滑走）进度用弹簧退回，什么都不执行
 * - 按下时整颗按钮轻微形变（[mochiPressDeform]）
 */
@Composable
public fun MochiHoldButton(
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdMillis: Int = MochiHoldButtonDefaults.HoldMillis,
    colors: MochiHoldButtonColors = MochiHoldButtonDefaults.colors(
        content = if (enabled) Color.Unspecified else MochiTheme.colorScheme.error,
    ),
    content: @Composable RowScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val feedback = rememberMochiFeedback()
    val currentFeedback by rememberUpdatedState(feedback)
    val confirm by rememberUpdatedState(onConfirm)
    val reduce by rememberUpdatedState(mochiReduceMotion())
    val scope = rememberCoroutineScope()
    val capsuleCache = remember { G2PathCache() }
    val resetTracker = remember { HoldResetTracker() }
    MochiButtonContentRow(
        modifier = modifier
            .defaultMinSize(minHeight = MochiHoldButtonDefaults.Height)
            .then(if (enabled) Modifier.mochiClaimedPressDeform() else Modifier)
            .drawBehind {
                val path = capsuleCache.get(Rect(Offset.Zero, size), size.minDimension / 2f, 1f)
                drawPath(path, colors.container)
                val p = progress.value.coerceIn(0f, 1f)
                if (p > 0f) {
                    val w = size.width * p
                    val left = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
                    clipPath(path) {
                        drawRect(colors.progress, topLeft = Offset(left, 0f), size = Size(w, size.height))
                    }
                }
            }
            .semantics {
                role = Role.Button
                if (!enabled) {
                    disabled()
                } else {
                    onLongClick {
                        currentFeedback.perform(MochiSoundCue.Success)
                        confirm()
                        true
                    }
                }
            }
            .then(
                if (!enabled) {
                    Modifier
                } else {
                    Modifier.pointerInput(holdMillis) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val wasResetting = resetTracker.resetting
                            if (wasResetting) {
                                resetTracker.resetting = false
                                resetTracker.resetJob?.cancel()
                                resetTracker.resetJob = null
                            }
                            var confirmed = false
                            val safeHold = holdMillis.coerceAtLeast(1)
                            var job: Job? = null
                            job = scope.launch {
                                if (wasResetting || progress.value >= 0.999f) {
                                    if (reduce) {
                                        progress.snapTo(0f)
                                    } else {
                                        progress.animateTo(0f, tween(80))
                                    }
                                }
                                var nextMilestone = HoldChargeMilestones.indexOfFirst { it > progress.value }
                                    .let { if (it < 0) HoldChargeMilestones.size else it }
                                progress.animateTo(
                                    1f,
                                    tween(((1f - progress.value) * safeHold).toInt().coerceAtLeast(1), easing = LinearEasing),
                                ) {
                                    while (nextMilestone < HoldChargeMilestones.size && value >= HoldChargeMilestones[nextMilestone]) {
                                        nextMilestone++
                                        if (value < 0.995f) {
                                            currentFeedback.chargeTick(value)
                                        }
                                    }
                                }
                                confirmed = true
                                resetTracker.resetting = true
                                resetTracker.resetJob = job
                                try {
                                    currentFeedback.perform(MochiSoundCue.Success)
                                    confirm()
                                    delay(250)
                                    if (reduce) {
                                        progress.snapTo(0f)
                                    } else {
                                        progress.animateTo(0f, HoldResetSpring)
                                    }
                                } finally {
                                    if (resetTracker.resetJob === job) {
                                        resetTracker.resetting = false
                                        resetTracker.resetJob = null
                                    }
                                }
                            }
                            try {
                                // 按在按钮上的这一整下都归按钮：外层的滚动、面板拖动不接手，手指挪开也继续按住，松手才算
                                while (true) {
                                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    c.consume()
                                    if (!c.pressed) break
                                }
                            } finally {
                                if (!confirmed) {
                                    job.cancel()
                                    scope.launch {
                                        if (reduce) {
                                            progress.snapTo(0f)
                                        } else if (progress.value != 0f) {
                                            progress.animateTo(0f, HoldCancelSpring)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            )
            .then(DefaultElasticButtonPadding),
        horizontalSpacing = 8.dp,
        centerContent = true,
    ) {
        val textColor = if (enabled) colors.content else colors.content.copy(alpha = MochiDefaults.DisabledAlpha)
        CompositionLocalProvider(
            LocalContentColor provides textColor,
            LocalMochiSingleLineButtonText provides true,
        ) {
            content()
        }
    }
}

internal fun holdButtonContentColor(container: Color, progress: Color, surface: Color, preferred: Color): Color {
    val rest = container.compositeOver(surface)
    val held = progress.compositeOver(rest)
    val restContrast = contrastRatio(preferred.compositeOver(rest), rest)
    val heldContrast = contrastRatio(preferred.compositeOver(held), held)
    val face = if (heldContrast < restContrast) held else rest
    return buttonContentColor(face, preferred)
}

private class HoldResetTracker {
    var resetJob: Job? = null
    var resetting: Boolean = false
}

private val HoldChargeMilestones = floatArrayOf(0.16f, 0.32f, 0.46f, 0.58f, 0.69f, 0.78f, 0.86f, 0.92f, 0.97f)
private val HoldResetSpring = spring<Float>(dampingRatio = 1f, stiffness = 300f)
private val HoldCancelSpring = spring<Float>(dampingRatio = 1f, stiffness = 500f)
