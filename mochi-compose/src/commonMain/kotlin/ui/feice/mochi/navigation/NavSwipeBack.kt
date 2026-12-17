// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.animateToSteady
import ui.feice.mochi.anim.stopSteady
import ui.feice.mochi.utils.BackEventCompat

/**
 * 全屏右滑返回（iOS 26）：手指在页面任意未消费区域向右拖动，经双曲渐进阻尼曲线与 32ms 临界阻尼微弹簧驱动返回进度：
 * - 侧推页：初段近似 1:1 实时跟手驱动 `e.progress` 向右滑出，中后段温和阻尼韧性；
 * - 来源变形页：与左边缘预测性返回一致，沿渐进阻尼曲线驱动 `e.progress` / `e.move` / `e.clip` 缩回卡片轨迹（若原卡片已滚出视口则驱动 `callerSideExit`）；
 * - 松手时根据位移与末速度决定提交 `pop()`（无缝继承释放速度）或通过临界阻尼弹簧弹回 `1f`。
 */
internal suspend fun PointerInputScope.fullSwipeBack(
    e: MochiNavEntry,
    geo: NavGeometry,
    scope: CoroutineScope,
    framePeriodNanos: Long,
    reduceMotion: () -> Boolean = { false },
) {
    val nav = geo.nav
    val tracker = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val top = nav.entries.lastOrNull { !it.closing }
        if (top !== e || nav.under(e) == null || e.closing || e.backActive || !nav.canPop) return@awaitEachGesture
        val slop = viewConfiguration.touchSlop
        val w = size.width.toFloat().coerceAtLeast(1f)
        val h = size.height.toFloat().coerceAtLeast(1f)
        val tr = nav.effectiveTransition(e)
        val allowDownward = e.source == null && tr.supportsDownwardSwipeDismiss
        val useSharedBar = e.source == null && tr.usesSharedTopBar
        tracker.resetTracking()
        tracker.addPointerInputChange(down)
        var dx = 0f
        var dy = 0f
        var claimed = false
        var verticalDismiss = false
        var abortedByClose = false
        var baseP = 1f
        var baseM = 1f
        var baseC = 1f
        var baseSide = 0f
        var useSideExit = false
        var targetDrag = 0f
        val springState = FloatArray(2) // [0] = curDrag, [1] = velDrag
        val dragSignal = Channel<Unit>(Channel.CONFLATED)
        var driverJob: Job? = null

        fun startFollowDriver() {
            val isSource = e.source != null
            val sideMode = useSideExit
            val startP = baseP
            val startM = baseM
            val startC = baseC
            val startSide = baseSide
            driverJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                if (!isSource) {
                    e.progress.stopSteady()
                    if (useSharedBar) e.barMotion.takeOver(startP) else e.barMotion.snapTo(1f)
                } else {
                    e.progress.stopSteady()
                    e.move.stopSteady()
                    e.clip.stopSteady()
                    if (sideMode) e.callerSideExit?.progress?.stopSteady()
                }
                val defaultDt = framePeriodNanos.coerceIn(4_000_000L, 16_666_667L) / 1e9f
                var lastNanos = 0L
                while (true) {
                    if (abs(targetDrag - springState[0]) <= 1e-4f && abs(springState[1]) <= 1e-3f) {
                        springState[0] = targetDrag
                        springState[1] = 0f
                        lastNanos = 0L
                        dragSignal.receive()
                    }
                    val instant = reduceMotion() || (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f
                    val now = withFrameNanos { it }
                    if (instant) {
                        springState[0] = targetDrag
                        springState[1] = 0f
                        lastNanos = now
                    } else {
                        val dt = if (lastNanos == 0L) defaultDt else ((now - lastNanos) / 1e9f).coerceIn(1e-4f, 0.05f)
                        lastNanos = now
                        stepBackFollowSpring(springState, targetDrag, dt)
                    }
                    val cur = springState[0]
                    if (!isSource) {
                        val nextP = (startP - cur).coerceIn(0f, 1f)
                        e.progress.snapTo(nextP)
                        if (useSharedBar) e.barMotion.dragTo(nextP)
                    } else if (sideMode) {
                        e.callerSideExit?.progress?.snapTo((startSide + cur).coerceIn(0f, 1f))
                    } else {
                        e.progress.snapTo((startP - cur).coerceIn(0f, 1f))
                        e.move.snapTo((startM - cur).coerceIn(0f, 1f))
                        e.clip.snapTo((startC - cur).coerceIn(0f, 1f))
                    }
                }
            }
        }

        try {
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                tracker.addPointerInputChange(ch)
                if (!ch.pressed && !claimed) break
                if (e.closing || e !in nav.entries) {
                    abortedByClose = true
                    break
                }
                if (!claimed) {
                    if (ch.isConsumed) return@awaitEachGesture
                    dx += ch.position.x - ch.previousPosition.x
                    dy += ch.position.y - ch.previousPosition.y
                    val claimHorizontal = dx > slop && dx > abs(dy) * 1.2f
                    val claimVertical = allowDownward && dy > slop && dy > abs(dx) * 1.2f
                    if (!claimVertical && abs(dy) > slop && abs(dy) >= abs(dx)) return@awaitEachGesture
                    if (!claimHorizontal && dx < -slop) return@awaitEachGesture
                    if (allowDownward && dy < -slop) return@awaitEachGesture
                    if (claimHorizontal || claimVertical) {
                        ch.consume()
                        claimed = true
                        verticalDismiss = claimVertical
                        e.started = true
                        baseP = e.progress.value.coerceIn(0f, 1f)
                        baseM = e.move.value.coerceIn(0f, 1f)
                        baseC = effectiveClip(e).coerceIn(0f, 1f)
                        if (useSharedBar) {
                            e.beginBarMotion(returning = true)
                        } else if (e.source == null) {
                            e.beginSlideMotion(returning = true)
                        }
                        e.steadyVel.fill(0f)
                        e.backActive = true
                        e.backEdge = BackEventCompat.EDGE_LEFT
                        if (e.source != null) {
                            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
                            if (snap != null && snap.hasVisibleCaller(geo.size)) {
                                snap.beginReturn(baseM, geo.currentVisualTopLeft(e))
                                e.callerReturnStarted = true
                                e.clipIndependent = true
                            } else {
                                useSideExit = true
                                snap?.resumeOpen(baseM)
                                e.clipIndependent = true
                                val sideExit = e.callerSideExit ?: CallerSideExit(baseM, baseP, baseC).also {
                                    e.callerSideExit = it
                                }
                                baseSide = sideExit.progress.value.coerceIn(0f, 1f)
                            }
                        }
                        dx = 0f
                        dy = 0f
                        targetDrag = 0f
                        startFollowDriver()
                    }
                } else {
                    ch.consume()
                    dx += ch.position.x - ch.previousPosition.x
                    dy += ch.position.y - ch.previousPosition.y
                    if (e.back.value != 0f) e.backDy = dy
                    if (!ch.pressed) break
                    val u = if (verticalDismiss) {
                        dy.coerceAtLeast(0f) / h
                    } else {
                        dx.coerceAtLeast(0f) / w
                    }
                    targetDrag = dampedBackDrag(u, sourceMorph = e.source != null && !useSideExit)
                    dragSignal.trySend(Unit)
                }
            }
            driverJob?.cancel()
            driverJob = null
            dragSignal.close()
            if (!claimed || abortedByClose || e.closing || e !in nav.entries) return@awaitEachGesture

            val vel = tracker.calculateVelocity()
            val primaryDisp = if (verticalDismiss) dy else dx
            val primaryVel = if (verticalDismiss) vel.y else vel.x
            val span = if (verticalDismiss) h else w
            val mult = nav.durationScale.coerceAtLeast(0f)
            val isSlide = e.source == null
            val isTop = nav.entries.lastOrNull { !it.closing } === e
            val commit = isTop && primaryDisp > 0f && primaryVel > -FullSwipeCancelVelocity.toPx()
            val springVelP = -springState[1]
            val rawVelU = (primaryVel / span).coerceAtLeast(0f)
            e.backActive = false

            if (commit) {
                val relVel = min(springVelP, -rawVelU * 0.75f).coerceIn(-8f, 0f)
                if (isSlide) {
                    e.releaseVelocity = relVel
                    nav.pop()
                } else if (useSideExit) {
                    nav.pop()
                    e.sideExitVelocity = max(springState[1], rawVelU * 0.75f).coerceIn(0f, 8f)
                } else {
                    nav.pop()
                    e.turnVelocity = relVel
                    e.turnMoveVelocity = relVel
                    e.turnClipVelocity = relVel
                }
            } else {
                val cancelVel = if (isTop) {
                    max(
                        springVelP.coerceAtLeast(0f),
                        (-primaryVel / span).coerceAtLeast(0f),
                    ).coerceAtMost(8f)
                } else {
                    0f
                }
                if (isSlide) {
                    scope.launch {
                        e.beginAnimating()
                        try {
                            coroutineScope {
                                if (useSharedBar) {
                                    launch {
                                        e.barMotion.animateTo(1f, framePeriodNanos, cancelVel, durationMultiplier = mult)
                                    }
                                }
                                e.progress.animateToSteady(
                                    target = 1f,
                                    spec = tr.enterSpring(geo.spec),
                                    initialVelocity = cancelVel,
                                    framePeriodNanos = framePeriodNanos,
                                    durationMultiplier = mult,
                                ) { }
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                } else if (useSideExit) {
                    scope.launch {
                        e.beginAnimating()
                        try {
                            val sideExit = e.callerSideExit
                            if (sideExit != null) {
                                val sideCancelVel = -max(
                                    (-springState[1]).coerceAtLeast(0f),
                                    (-primaryVel / span).coerceAtLeast(0f),
                                ).coerceAtMost(8f)
                                sideExit.progress.animateToSteady(
                                    target = 0f,
                                    spec = geo.spec.cancel,
                                    initialVelocity = sideCancelVel,
                                    framePeriodNanos = framePeriodNanos,
                                    durationMultiplier = mult,
                                ) { }
                                if (!e.closing && !e.backActive && e.callerSideExit === sideExit) {
                                    e.callerSideExit = null
                                    if (e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f) {
                                        e.clipIndependent = false
                                    }
                                }
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                } else {
                    e.callerSnapshot?.resumeOpen(e.move.value)
                    e.callerReturnStarted = false
                    scope.launch {
                        e.beginAnimating()
                        try {
                            coroutineScope {
                                launch {
                                    e.move.animateToSteady(1f, geo.spec.cancel, cancelVel, framePeriodNanos, durationMultiplier = mult) { }
                                }
                                launch {
                                    e.clip.animateToSteady(1f, geo.spec.cancel, cancelVel, framePeriodNanos, durationMultiplier = mult) { }
                                }
                                launch {
                                    e.progress.animateToSteady(
                                        1f,
                                        geo.spec.cancel,
                                        cancelVel,
                                        framePeriodNanos,
                                        durationMultiplier = mult,
                                    ) {
                                    }
                                }
                            }
                            if (!e.closing && !e.backActive && e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f) {
                                e.clipIndependent = false
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                }
            }
        } catch (c: CancellationException) {
            driverJob?.cancel()
            driverJob = null
            dragSignal.close()
            if (claimed && !e.closing && e in nav.entries) {
                val mult = nav.durationScale.coerceAtLeast(0f)
                e.backActive = false
                if (e.source == null) {
                    scope.launch {
                        e.beginAnimating()
                        try {
                            coroutineScope {
                                if (useSharedBar) {
                                    launch { e.barMotion.animateTo(1f, framePeriodNanos, durationMultiplier = mult) }
                                }
                                e.progress.animateToSteady(
                                    target = 1f,
                                    spec = tr.enterSpring(geo.spec),
                                    initialVelocity = 0f,
                                    framePeriodNanos = framePeriodNanos,
                                    durationMultiplier = mult,
                                ) { }
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                } else if (useSideExit) {
                    scope.launch {
                        e.beginAnimating()
                        try {
                            val sideExit = e.callerSideExit
                            if (sideExit != null) {
                                sideExit.progress.animateToSteady(0f, geo.spec.cancel, 0f, framePeriodNanos, durationMultiplier = mult) { }
                                if (!e.closing && !e.backActive && e.callerSideExit === sideExit) {
                                    e.callerSideExit = null
                                }
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                } else {
                    e.callerSnapshot?.resumeOpen(e.move.value)
                    e.callerReturnStarted = false
                    scope.launch {
                        e.beginAnimating()
                        try {
                            coroutineScope {
                                launch { e.move.animateToSteady(1f, geo.spec.cancel, 0f, framePeriodNanos, durationMultiplier = mult) { } }
                                launch { e.clip.animateToSteady(1f, geo.spec.cancel, 0f, framePeriodNanos, durationMultiplier = mult) { } }
                                launch {
                                    e.progress.animateToSteady(1f, geo.spec.cancel, 0f, framePeriodNanos, durationMultiplier = mult) { }
                                }
                            }
                            if (!e.closing && !e.backActive && e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f) {
                                e.clipIndependent = false
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                }
            }
            throw c
        } finally {
            driverJob?.cancel()
            dragSignal.close()
            if (claimed) e.backActive = false
        }
    }
}

/** 松手时往左快过这个就取消返回 */
private val FullSwipeCancelVelocity = 150.dp
