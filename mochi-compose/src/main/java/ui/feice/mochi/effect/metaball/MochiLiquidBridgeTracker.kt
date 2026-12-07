// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.metaball

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.haptic.MochiFeedback
import ui.feice.mochi.haptic.MochiHaptic
import ui.feice.mochi.haptic.rememberMochiHaptic
import ui.feice.mochi.sound.MochiSound
import ui.feice.mochi.sound.rememberMochiSound

/** 追踪圆角矩形对的液桥连接与崩断状态。 */
@Stable
public class MochiLiquidBridgeTracker internal constructor(
    private val density: Float,
    private val feedback: MochiFeedback,
    maxItems: Int = 12,
) {
    internal constructor(density: Float, haptic: MochiHaptic, maxItems: Int = 12) : this(
        density = density,
        feedback = MochiFeedback(haptic, MochiSound.NoOp),
        maxItems = maxItems,
    )

    internal val core: LiquidTopologyTracker = LiquidTopologyTracker(maxItems)

    public fun reset() {
        core.resetAll()
    }

    public fun invalidateItem(index: Int, count: Int) {
        core.invalidateItem(index, count)
    }

    public fun onPairFrame(a: Rect, radiusA: Float, b: Rect, radiusB: Float, fusePx: Float, dtSec: Float) {
        if (a.isEmpty || b.isEmpty) return
        val saddle = computeSaddleDistancePx(a, radiusA, b, radiusB, fusePx)
        core.stepPair(pairIdx = 0, saddlePx = saddle, dtSec = dtSec, density = density, feedback = feedback)
    }
}

@Composable
public fun rememberMochiLiquidBridgeTracker(maxItems: Int = 12, haptic: MochiHaptic = rememberMochiHaptic()): MochiLiquidBridgeTracker {
    val density = LocalDensity.current.density
    val sound = rememberMochiSound()
    return remember(density, haptic, sound, maxItems) {
        val fb = if (haptic === MochiHaptic.NoOp && sound === MochiSound.NoOp) MochiFeedback.NoOp else MochiFeedback(haptic, sound)
        MochiLiquidBridgeTracker(density = density, feedback = fb, maxItems = maxItems)
    }
}

internal fun computeSaddleDistancePx(a: Rect, radiusA: Float, b: Rect, radiusB: Float, fusePx: Float): Float {
    val rA = radiusA.coerceIn(0f, min(a.width, a.height) * 0.5f)
    val rB = radiusB.coerceIn(0f, min(b.width, b.height) * 0.5f)
    val hAx = a.width * 0.5f - rA
    val hAy = a.height * 0.5f - rA
    val hBx = b.width * 0.5f - rB
    val hBy = b.height * 0.5f - rB
    val dx = max(abs(a.center.x - b.center.x) - hAx - hBx, 0f)
    val dy = max(abs(a.center.y - b.center.y) - hAy - hBy, 0f)
    val surfaceGap = hypot(dx, dy) - (rA + rB)
    val kEff = fusePx.coerceAtLeast(0f)
    return surfaceGap * 0.5f - kEff * 0.25f
}

internal class LiquidTopologyTracker(maxItems: Int = 12) {
    private val capacityItems = maxItems.coerceIn(2, 16)
    private val maxPairs = capacityItems * (capacityItems - 1) / 2
    private var initLo = 0L
    private var initHi = 0L
    private var bridgeLo = 0L
    private var bridgeHi = 0L
    private val prevSaddlePx = FloatArray(maxPairs)
    private val minSaddlePx = FloatArray(maxPairs)
    private val stretchAnchorPx = FloatArray(maxPairs)
    private var lastEventMs = 0L
    private var lastStretchTickMs = 0L

    fun pairIndex(i: Int, j: Int): Int {
        val lo = min(i, j)
        val hi = max(i, j)
        return (hi * (hi - 1) shr 1) + lo
    }

    fun invalidateItem(index: Int, count: Int) {
        val n = count.coerceAtMost(capacityItems)
        if (index !in 0 until n) return
        for (j in 0 until n) {
            if (j == index) continue
            clearInitBit(pairIndex(index, j))
        }
    }

    fun resetAll() {
        initLo = 0L
        initHi = 0L
        bridgeLo = 0L
        bridgeHi = 0L
    }

    fun stepPair(
        pairIdx: Int,
        saddlePx: Float,
        dtSec: Float,
        density: Float,
        haptic: MochiHaptic,
        clockMs: Long = SystemClock.uptimeMillis(),
    ) {
        stepPair(pairIdx, saddlePx, dtSec, density, MochiFeedback(haptic, MochiSound.NoOp), clockMs)
    }

    fun stepPair(
        pairIdx: Int,
        saddlePx: Float,
        dtSec: Float,
        density: Float,
        feedback: MochiFeedback,
        clockMs: Long = SystemClock.uptimeMillis(),
    ) {
        if (pairIdx !in 0 until maxPairs || !saddlePx.isFinite()) return
        val coalesceThresholdPx = -1.0f * density
        val snapThresholdPx = 1.5f * density
        val teleportGuardPx = 48f * density

        if (!hasInitBit(pairIdx) || dtSec <= 0f || !dtSec.isFinite()) {
            setInitBit(pairIdx)
            setBridgeBit(pairIdx, saddlePx <= 0f)
            prevSaddlePx[pairIdx] = saddlePx
            minSaddlePx[pairIdx] = saddlePx
            stretchAnchorPx[pairIdx] = saddlePx
            return
        }

        val prev = prevSaddlePx[pairIdx]
        prevSaddlePx[pairIdx] = saddlePx
        val delta = saddlePx - prev

        if (abs(delta) > teleportGuardPx) {
            setBridgeBit(pairIdx, saddlePx <= 0f)
            minSaddlePx[pairIdx] = saddlePx
            stretchAnchorPx[pairIdx] = saddlePx
            return
        }

        val wasBridged = hasBridgeBit(pairIdx)
        val dens = density.coerceAtLeast(0.5f)
        val relSpeedDpPerSec = (2f * abs(delta)) / (dtSec * dens)
        val u = smoothstep(40f, 900f, relSpeedDpPerSec)

        if (!wasBridged && saddlePx <= coalesceThresholdPx && delta < 0f) {
            setBridgeBit(pairIdx, true)
            minSaddlePx[pairIdx] = saddlePx
            stretchAnchorPx[pairIdx] = saddlePx
            if (clockMs - lastEventMs >= MIN_EVENT_GAP_MS) {
                lastEventMs = clockMs
                feedback.coalesce(u)
            }
        } else if (wasBridged && saddlePx >= snapThresholdPx && delta > 0f) {
            setBridgeBit(pairIdx, false)
            minSaddlePx[pairIdx] = saddlePx
            stretchAnchorPx[pairIdx] = saddlePx
            if (clockMs - lastEventMs >= MIN_EVENT_GAP_MS) {
                lastEventMs = clockMs
                feedback.pinchOff(u)
            }
        } else if (wasBridged) {
            if (saddlePx < minSaddlePx[pairIdx]) {
                minSaddlePx[pairIdx] = saddlePx
            }
            val zoneStartPx = STRETCH_ZONE_START_DP * dens
            val zoneEndPx = STRETCH_ZONE_END_DP * dens
            if (delta < 0f && stretchAnchorPx[pairIdx] - saddlePx > STRETCH_RELAX_HYSTERESIS_DP * dens) {
                stretchAnchorPx[pairIdx] = max(saddlePx, zoneStartPx)
            } else if (delta > 0f &&
                feedback.haptic.spec.liquidTension &&
                minSaddlePx[pairIdx] <= STRETCH_ARM_DEPTH_DP * dens &&
                saddlePx > zoneStartPx &&
                saddlePx <= zoneEndPx
            ) {
                val baseAnchor = max(stretchAnchorPx[pairIdx], zoneStartPx)
                val saddleDp = saddlePx / dens
                val tension = ((saddleDp - STRETCH_ZONE_START_DP) / (STRETCH_ZONE_END_DP - STRETCH_ZONE_START_DP)).coerceIn(0f, 1f)
                val stepDp = STRETCH_STEP_MAX_DP - (STRETCH_STEP_MAX_DP - STRETCH_STEP_MIN_DP) * tension
                if (saddlePx - baseAnchor >= stepDp * dens) {
                    stretchAnchorPx[pairIdx] = saddlePx
                    if (clockMs - lastStretchTickMs >= STRETCH_MIN_GAP_MS && clockMs - lastEventMs >= STRETCH_MIN_GAP_MS) {
                        lastStretchTickMs = clockMs
                        if (tension < 0.22f) {
                            feedback.softTick(0.72f)
                        } else {
                            feedback.tick(velocity = 0.20f + 0.44f * tension, sharpness = 0.30f + 0.54f * tension)
                        }
                    }
                }
            }
        }
    }

    private fun hasInitBit(idx: Int): Boolean = if (idx < 64) (initLo and (1L shl idx)) != 0L else (initHi and (1L shl (idx - 64))) != 0L

    private fun setInitBit(idx: Int) {
        if (idx < 64) initLo = initLo or (1L shl idx) else initHi = initHi or (1L shl (idx - 64))
    }

    private fun clearInitBit(idx: Int) {
        if (idx < 64) initLo = initLo and (1L shl idx).inv() else initHi = initHi and (1L shl (idx - 64)).inv()
    }

    private fun hasBridgeBit(idx: Int): Boolean =
        if (idx < 64) (bridgeLo and (1L shl idx)) != 0L else (bridgeHi and (1L shl (idx - 64))) != 0L

    private fun setBridgeBit(idx: Int, bridged: Boolean) {
        if (idx < 64) {
            val mask = 1L shl idx
            bridgeLo = if (bridged) bridgeLo or mask else bridgeLo and mask.inv()
        } else {
            val mask = 1L shl (idx - 64)
            bridgeHi = if (bridged) bridgeHi or mask else bridgeHi and mask.inv()
        }
    }

    companion object {
        private const val MIN_EVENT_GAP_MS = 28L
        private const val STRETCH_MIN_GAP_MS = 28L
        private const val STRETCH_ARM_DEPTH_DP = -2.4f
        private const val STRETCH_ZONE_START_DP = -11.0f
        private const val STRETCH_ZONE_END_DP = 1.35f
        private const val STRETCH_STEP_MAX_DP = 2.0f
        private const val STRETCH_STEP_MIN_DP = 0.80f
        private const val STRETCH_RELAX_HYSTERESIS_DP = 1.6f

        private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}
