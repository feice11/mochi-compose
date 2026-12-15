// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 景深门户模糊转场默认参数。 */
public object MochiBlurPortalDefaults {
    /** 转场峰值模糊半径。 */
    public val MaxBlur: Dp = 14.dp

    /** 远景退后缩放比例。 */
    public const val FarScale: Float = 0.92f

    /** 近景散焦缩放比例。 */
    public const val NearScale: Float = 1.06f
}

/**
 * 双向景深门户模糊转场容器：状态切换时旧内容模糊缩放淡出，新内容从散焦聚拢清晰；支持水平右滑跟手回退。
 *
 * @param targetState 当前目标状态
 * @param modifier 外层修饰符
 * @param forward 为 `true` 时按前进景深（旧层后退缩小、新层由近收束），为 `false` 时按返回景深镜像演进
 * @param maxBlur 隐去端的最大模糊半径
 * @param containerColor 多层交叉期间衬底色，防止半透明叠帧透底
 * @param spec 空间与模糊进度弹簧
 * @param swipeBackEnabled 是否允许水平右滑跟手回退至 [previousState]
 * @param previousState 右滑回退时预览的上一状态
 * @param onSwipeBack 右滑松手越过阈值确认回退时的回调
 * @param contentAlignment 内容对齐方式
 * @param content 状态内容插槽
 */
@Composable
public fun <T> MochiBlurPortal(
    targetState: T,
    modifier: Modifier = Modifier,
    forward: Boolean = true,
    maxBlur: Dp = MochiBlurPortalDefaults.MaxBlur,
    containerColor: Color = MochiDefaults.groupedBackground(),
    spec: FiniteAnimationSpec<Float> = MochiMotionTokens.Page,
    swipeBackEnabled: Boolean = false,
    previousState: T? = null,
    onSwipeBack: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable (T) -> Unit,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val currentForward by rememberUpdatedState(forward)
    val currentSpec by rememberUpdatedState(spec)
    val currentPrevious by rememberUpdatedState(previousState)
    val currentOnSwipeBack by rememberUpdatedState(onSwipeBack)
    val scope = rememberCoroutineScope()

    val slots = remember { mutableStateListOf(PortalSlot(targetState, initial = 1f)) }
    var scrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(targetState) {
        if (scrubbing) return@LaunchedEffect
        if (reduceMotion) {
            slots.toList().forEach { it.job?.cancel() }
            slots.removeAll { it.key != targetState }
            val active = slots.firstOrNull() ?: PortalSlot(targetState, 1f).also { slots.add(it) }
            active.leaving = false
            active.hiddenScale = 1f
            active.p.snapTo(1f)
            return@LaunchedEffect
        }
        val fwd = currentForward
        val exitHiddenScale = if (fwd) MochiBlurPortalDefaults.FarScale else MochiBlurPortalDefaults.NearScale
        val enterHiddenScale = if (fwd) MochiBlurPortalDefaults.NearScale else MochiBlurPortalDefaults.FarScale

        for (s in slots.toList()) {
            if (s.key == targetState) continue
            s.leaving = true
            if (s.p.value >= 0.98f) {
                s.hiddenScale = exitHiddenScale
            }
            s.job?.cancel()
            s.job = scope.launch {
                s.p.animateTo(0f, currentSpec) {
                    if (value < 0.008f) slots.remove(s)
                }
                slots.remove(s)
            }
        }
        val targetSlot = slots.firstOrNull { it.key == targetState }?.also {
            if (slots.lastOrNull() !== it) {
                slots.remove(it)
                slots.add(it)
            }
        } ?: PortalSlot(targetState, 0f).also {
            it.hiddenScale = enterHiddenScale
            slots.add(it)
        }
        targetSlot.leaving = false
        if (targetSlot.p.value <= 0.02f) {
            targetSlot.hiddenScale = enterHiddenScale
        }
        targetSlot.job?.cancel()
        targetSlot.job = scope.launch {
            targetSlot.p.animateTo(1f, currentSpec)
        }
    }

    val swipeModifier = if (swipeBackEnabled && previousState != null && onSwipeBack != null) {
        Modifier.pointerInput(targetState, previousState) {
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var overSlop = 0f
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                    if (over > 0f) {
                        change.consume()
                        overSlop = over
                    }
                } ?: return@awaitEachGesture
                if (overSlop <= 0f) return@awaitEachGesture
                val prevKey = currentPrevious ?: return@awaitEachGesture
                if (prevKey == targetState) return@awaitEachGesture

                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                scrubbing = true
                slots.toList().forEach { it.job?.cancel() }

                val curSlot = slots.firstOrNull { it.key == targetState }
                    ?: PortalSlot<T>(targetState, 1f).also { slots.add(it) }

                @Suppress("UNCHECKED_CAST")
                val typedPrev = prevKey as T
                val backSlot = slots.firstOrNull { it.key == typedPrev }
                    ?: PortalSlot<T>(typedPrev, 0f).also { slots.add(0, it) }

                curSlot.leaving = true
                if (curSlot.p.value >= 0.98f) {
                    curSlot.hiddenScale = MochiBlurPortalDefaults.NearScale
                }
                backSlot.leaving = false
                if (backSlot.p.value <= 0.02f) {
                    backSlot.hiddenScale = MochiBlurPortalDefaults.FarScale
                }

                tracker.resetTracking()
                tracker.addPosition(drag.uptimeMillis, drag.position)
                var dx = overSlop

                fun syncScrub() {
                    val f = (dx / widthPx).coerceIn(0f, 1f)
                    scope.launch {
                        curSlot.p.snapTo(1f - f)
                        backSlot.p.snapTo(f)
                    }
                }

                try {
                    syncScrub()
                    horizontalDrag(drag.id) { change ->
                        dx = (dx + change.positionChange().x).coerceAtLeast(0f)
                        tracker.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                        syncScrub()
                    }
                } catch (e: CancellationException) {
                    scrubbing = false
                    scope.launch {
                        curSlot.leaving = false
                        curSlot.p.animateTo(1f, MochiMotionTokens.Control)
                    }
                    scope.launch {
                        backSlot.leaving = true
                        backSlot.p.animateTo(0f, MochiMotionTokens.Control)
                        slots.remove(backSlot)
                    }
                    throw e
                }

                val vx = tracker.calculateVelocity().x / widthPx
                val finalF = (dx / widthPx).coerceIn(0f, 1f)
                val commit = finalF > 0.42f || vx > 1.1f
                scrubbing = false
                if (commit) {
                    if (reduceMotion) {
                        scope.launch {
                            backSlot.p.snapTo(1f)
                            slots.remove(curSlot)
                        }
                    } else {
                        curSlot.job = scope.launch {
                            curSlot.p.animateTo(0f, currentSpec, initialVelocity = -vx) {
                                if (value < 0.008f) slots.remove(curSlot)
                            }
                            slots.remove(curSlot)
                        }
                        backSlot.job = scope.launch {
                            backSlot.p.animateTo(1f, currentSpec, initialVelocity = vx)
                        }
                    }
                    currentOnSwipeBack?.invoke()
                } else {
                    curSlot.leaving = false
                    backSlot.leaving = true
                    if (reduceMotion) {
                        scope.launch {
                            curSlot.p.snapTo(1f)
                            slots.remove(backSlot)
                        }
                    } else {
                        curSlot.job = scope.launch {
                            curSlot.p.animateTo(1f, MochiMotionTokens.Control, initialVelocity = -vx)
                        }
                        backSlot.job = scope.launch {
                            backSlot.p.animateTo(0f, MochiMotionTokens.Control, initialVelocity = vx) {
                                if (value < 0.008f) slots.remove(backSlot)
                            }
                            slots.remove(backSlot)
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    Layout(
        modifier = modifier
            .then(swipeModifier)
            .drawBehind {
                if (slots.size > 1 && containerColor.alpha > 0f) {
                    drawRect(containerColor)
                }
            },
        content = {
            for (s in slots) {
                key(s) {
                    PortalSlotBox(slot = s, maxBlur = maxBlur) {
                        content(s.key)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val maxW = placeables.maxOfOrNull { it.width } ?: 0
        val maxH = placeables.maxOfOrNull { it.height } ?: 0
        val lw = maxW.coerceIn(constraints.minWidth, constraints.maxWidth)
        val lh = maxH.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(lw, lh) {
            placeables.forEach { pl ->
                val offset = contentAlignment.align(IntSize(pl.width, pl.height), IntSize(lw, lh), layoutDirection)
                pl.place(offset)
            }
        }
    }
}

@Stable
private class PortalSlot<T>(val key: T, initial: Float) {
    val p = Animatable(initial)
    var leaving by mutableStateOf(false)
    var hiddenScale: Float = MochiBlurPortalDefaults.NearScale
    var job: Job? = null
    val active: Boolean by derivedStateOf { p.isRunning || p.value < 0.999f }
}

@Composable
private fun <T> PortalSlotBox(slot: PortalSlot<T>, maxBlur: Dp, content: @Composable () -> Unit) {
    fun slotBlur(): Dp {
        val v = slot.p.value.coerceIn(0f, 1f)
        return if (v >= 0.995f) 0.dp else maxBlur * (1f - v)
    }

    Layout(
        content = content,
        modifier = Modifier.mochiBlur(continuous = true, radius = ::slotBlur),
    ) { measurables, constraints ->
        val pls = measurables.map { it.measure(constraints) }
        val w = pls.maxOfOrNull { it.width } ?: 0
        val h = pls.maxOfOrNull { it.height } ?: 0
        layout(w, h) {
            if (!slot.active) {
                pls.forEach { it.place(0, 0) }
            } else {
                pls.forEach { pl ->
                    pl.placeWithLayer(0, 0) {
                        val v = slot.p.value.coerceIn(0f, 1f)
                        val a = smoothstep(0.28f, 0.94f, v)
                        mochiBlurAlpha(a, slotBlur(), continuous = true)
                        val sc = lerp(slot.hiddenScale, 1f, v)
                        scaleX = sc
                        scaleY = sc
                    }
                }
            }
        }
    }
}
