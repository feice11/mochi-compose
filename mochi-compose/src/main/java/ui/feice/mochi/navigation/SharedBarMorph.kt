// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.lerpRect
import ui.feice.mochi.utils.smoothstep

internal inline fun sortIndicesBy(indices: IntArray, count: Int, keyOf: (Int) -> Float) {
    for (i in 1 until count) {
        val idx = indices[i]
        val k = keyOf(idx)
        var j = i - 1
        while (j >= 0 && keyOf(indices[j]) > k) {
            indices[j + 1] = indices[j]
            j--
        }
        indices[j + 1] = idx
    }
}

/**
 * 从当前形状变向目标页的形状（支持快速连续多步推入与中途折返）：
 * - 2 → 1 汇合：外侧主形状先行圆化膨胀并向外收拢，内侧卫星按钮经轻微反向蓄力后缩小为水滴匀速切入母体，
 *   经历约 5 帧哑铃 → 葫芦 → 蝌蚪 → 唇边液桥吸纳，并在尾段滑入母体圆心后无感移除
 * - 1 → 2 分裂：内侧水滴自母体内缘萌芽长大，毛细内聚张力将外侧主形状向内牵引以维持拉伸液桥；
 *   约 283ms 处干脆断颈后双按钮沿指数尾段平滑回弹归位
 * - 连续多页链式变形时，[MorphShape.swell]、[MorphShape.cohesionShiftX] 与 [MorphShape.neckRadiusDp] 均跨步连续传递，
 *   任意时刻打断或快速连击推入均保持 C0 连续无跳变
 */
internal fun morphStep(cur: List<MorphShape>, target: List<MorphTarget>, m: Float, mid: Float, reverse: Boolean = false): MorphStep =
    morphStepCore(
        cur = cur,
        target = target,
        rawM = m,
        mid = mid,
        reverse = reverse,
        out = ArrayList(maxOf(cur.size, target.size)),
        fromOld = IntArray(cur.size),
        fromNew = IntArray(target.size),
        aBuf = IntArray(cur.size),
        bBuf = IntArray(target.size),
        dyingBuf = IntArray(cur.size),
    )

internal fun morphStepCore(
    cur: List<MorphShape>,
    target: List<MorphTarget>,
    rawM: Float,
    mid: Float,
    reverse: Boolean,
    out: ArrayList<MorphShape>,
    fromOld: IntArray,
    fromNew: IntArray,
    aBuf: IntArray,
    bBuf: IntArray,
    dyingBuf: IntArray,
): MorphStep {
    fromOld.fill(-1)
    fromNew.fill(-1)
    val m = rawM.coerceIn(0f, 1f)
    val overshoot = (rawM - m).coerceIn(-0.12f, 0.12f)
    if (m <= MorphEpsilon && overshoot == 0f) {
        for (i in cur.indices) fromOld[i] = i
        for (side in 0..1) {
            val leading = side == 0
            fun order(r: Rect) = if (leading) r.left else -r.right
            var aCount = 0
            for (i in 0 until cur.size) {
                val s = cur[i]
                if (s.leading == leading && !s.absorbing) aBuf[aCount++] = i
            }
            sortIndicesBy(aBuf, aCount) { order(cur[it].baseRect) }
            if (aCount > 0) {
                var bCount = 0
                for (i in 0 until target.size) {
                    if ((target[i].rect.center.x < mid) == leading) bBuf[bCount++] = i
                }
                sortIndicesBy(bBuf, bCount) { order(target[it].rect) }
                for (i in 0 until bCount) {
                    fromNew[bBuf[i]] = aBuf[minOf(i, aCount - 1)]
                }
            }
        }
        return MorphStep(cur, fromOld, fromNew)
    }

    val carryFade = 1f - smoothstep(0f, 0.35f, m)

    for (side in 0..1) {
        val leading = side == 0
        val dirToInner = if (leading) 1f else -1f
        fun order(r: Rect) = if (leading) r.left else -r.right
        var aCount = 0
        var dyingCount = 0
        for (i in 0 until cur.size) {
            val s = cur[i]
            if (s.leading != leading) continue
            if (!s.absorbing) aBuf[aCount++] = i else dyingBuf[dyingCount++] = i
        }
        sortIndicesBy(aBuf, aCount) { order(cur[it].baseRect) }
        var bCount = 0
        for (i in 0 until target.size) {
            if ((target[i].rect.center.x < mid) == leading) bBuf[bCount++] = i
        }
        sortIndicesBy(bBuf, bCount) { order(target[it].rect) }
        val n = minOf(aCount, bCount)
        val splittingForward = !reverse && bCount > aCount && n > 0
        val splittingReverse = reverse && aCount > bCount && n > 0
        val coalescingForward = !reverse && aCount > bCount && n > 0
        val coalescingReverse = reverse && bCount > aCount && n > 0
        val isSplittingSide = splittingForward || splittingReverse

        val restPairGap: Float = when {
            aCount > bCount && n > 0 -> pairEdgeGap(cur[aBuf[n - 1]].baseRect, cur[aBuf[n]].baseRect)
            bCount > aCount && n > 0 -> pairEdgeGap(target[bBuf[n - 1]].rect, target[bBuf[n]].rect)
            else -> 0f
        }

        for (i in 0 until n) {
            val ai = aBuf[i]
            val bi = bBuf[i]
            val from = cur[ai]
            val to = target[bi]
            val dpUnit = (to.rect.height.coerceAtLeast(1f)) / 44f
            val isInnerMostPaired = i == n - 1
            val posT: Float
            val swellT: Float
            var swellBias = 0f
            var tugX = 0f
            var stepNeckRad = 0f
            var stepNeckReach = PairedFuseReach.value
            var splitProg = 1f
            var coalesceProg = 0f

            when {
                coalescingForward && isInnerMostPaired -> {
                    val p = m
                    posT = springRamp(0.82f, p)
                    swellT = springRamp(0.84f, p)
                    coalesceProg = p
                    val landPulse = smoothstep(0.70f, 0.78f, p) * (1f - smoothstep(0.78f, 0.86f, p))
                    tugX = -dirToInner * (0.65f * dpUnit) * landPulse
                    swellBias = -0.07f * landPulse
                    val uFly = ((p - CoalesceLaunchAt) / (CoalesceNeckEndAt - CoalesceLaunchAt)).coerceIn(0f, 1f)
                    stepNeckRad = coalesceNeckRadiusDp(uFly, p)
                    stepNeckReach = CoalesceFuseReach.value
                }

                coalescingReverse && isInnerMostPaired -> {
                    val p = 1f - m
                    posT = 1f - springRamp(0.82f, p)
                    swellT = springRamp(0.84f, p)
                    coalesceProg = p
                    val landPulse = smoothstep(0.70f, 0.78f, p) * (1f - smoothstep(0.78f, 0.86f, p))
                    tugX = -dirToInner * (0.65f * dpUnit) * landPulse
                    swellBias = -0.07f * landPulse
                    val uFly = ((p - CoalesceLaunchAt) / (CoalesceNeckEndAt - CoalesceLaunchAt)).coerceIn(0f, 1f)
                    stepNeckRad = coalesceNeckRadiusDp(uFly, p)
                    stepNeckReach = CoalesceFuseReach.value
                }

                splittingReverse && isInnerMostPaired -> {
                    val q = 1f - m
                    posT = 1f - springRamp(0.74f, q)
                    swellT = smoothstep(0f, 0.85f, q)
                    splitProg = q
                    val maxTug = (restPairGap - 4.8f * dpUnit).coerceIn(3.6f * dpUnit, 6.8f * dpUnit)
                    tugX = dirToInner * maxTug * capillaryPull(q)
                    stepNeckRad = splitNeckRadiusDp(q)
                    stepNeckReach = SplitFuseReach.value
                }

                splittingForward && isInnerMostPaired -> {
                    val q = m
                    posT = springRamp(0.74f, q)
                    swellT = smoothstep(0f, 0.85f, q)
                    splitProg = q
                    val maxTug = (restPairGap - 4.8f * dpUnit).coerceIn(3.6f * dpUnit, 6.8f * dpUnit)
                    tugX = dirToInner * maxTug * capillaryPull(q)
                    stepNeckRad = splitNeckRadiusDp(q)
                    stepNeckReach = SplitFuseReach.value
                }

                else -> {
                    posT = m
                    swellT = m
                }
            }

            val overShiftX = (to.rect.center.x - from.baseRect.center.x) * overshoot
            val base = lerpRect(from.baseRect, to.rect, posT).let {
                if (abs(overShiftX) > 0.001f) it.translate(overShiftX, 0f) else it
            }
            val corner = if (from.corner < 0f && to.cornerRadius < 0f) -1f else lerp(from.baseRadius, to.radiusFor(to.rect), posT)
            val glass = if (m >= 0.5f) (to.glass ?: from.glass) else (from.glass ?: to.glass)
            val swell = (maxOf(from.swell * (1f - m), morphSwell(from.baseRect, to.rect, swellT)) + swellBias).coerceIn(-0.12f, 1f)
            val combinedShiftX = from.cohesionShiftX * (1f - m) + tugX
            val combinedNeckRad = maxOf(from.neckRadiusDp * carryFade, stepNeckRad)
            val combinedNeckReach = if (from.neckRadiusDp > 0.05f) lerp(from.neckReachDp, stepNeckReach, 1f - carryFade) else stepNeckReach
            fromOld[ai] = out.size
            fromNew[bi] = out.size
            out += MorphShape(
                baseRect = base,
                rect = base,
                corner = corner,
                color = lerp(from.color, to.color, m),
                alpha = lerp(from.alpha, 1f, m),
                leading = leading,
                glass = glass,
                shadow = lerp(from.shadow, to.shadow, m),
                swell = swell,
                cohesionShiftX = combinedShiftX,
                neckRadiusDp = combinedNeckRad,
                neckReachDp = combinedNeckReach,
                coalesceProgress = coalesceProg,
                splitProgress = splitProg,
                splitting = isSplittingSide && isInnerMostPaired && m < 0.999f && m > 0.001f,
                darkAmount = lerpDarkAmount(from.darkAmount, to.darkAmount, m),
            )
        }

        // target 多出来的内侧形状（1 → 2 推入萌芽，或 2 → 1 返回吸纳）
        for (j in n until bCount) {
            val bi = bBuf[j]
            val to = target[bi]
            if (n > 0) {
                val parentIdx = fromOld[aBuf[n - 1]]
                val parentFrom = cur[aBuf[n - 1]]
                val parentOut = out[parentIdx]
                val dpUnit = (to.rect.height.coerceAtLeast(1f)) / 44f
                if (coalescingReverse) {
                    val p = 1f - m
                    if (p >= AbsorbCut) {
                        fromNew[bi] = parentIdx
                    } else {
                        val uFly = ((p - CoalesceLaunchAt) / (CoalesceNeckEndAt - CoalesceLaunchAt)).coerceIn(0f, 1f)
                        val pFly = uFly * uFly * (1.55f - 0.55f * uFly)
                        val tailTuck = smoothstep(0.88f, AbsorbCut, p)
                        val sSat = lerp(lerp(1f, AbsorbMinScale, smoothstep(0.02f, 0.85f, uFly)), 0.25f, tailTuck)
                        val absorbCx = parentOut.baseRect.center.x + dirToInner * (8.5f * dpUnit) * (1f - tailTuck)
                        val overX = (to.rect.center.x - parentFrom.baseRect.center.x) * overshoot
                        val cx = lerp(to.rect.center.x, absorbCx, maxOf(pFly, tailTuck)) + overX
                        val cy = lerp(to.rect.center.y, parentOut.baseRect.center.y, maxOf(pFly, tailTuck))
                        val w = to.rect.width * sSat
                        val h = to.rect.height * sSat
                        val base = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                        val windUp = dirToInner * (2.4f * dpUnit) * pop(smoothstep(0.04f, 0.42f, p)) * (1f - uFly)
                        val corner = if (parentFrom.corner < 0f && to.cornerRadius < 0f) {
                            -1f
                        } else {
                            lerp(to.radiusFor(to.rect) * sSat, parentFrom.baseRadius, pFly)
                        }
                        fromNew[bi] = out.size
                        out += MorphShape(
                            baseRect = base,
                            rect = base,
                            corner = corner,
                            color = lerp(parentFrom.color, to.color, m),
                            alpha = lerp(parentFrom.alpha, 1f, m),
                            leading = leading,
                            glass = to.glass ?: parentFrom.glass,
                            shadow = lerp(parentFrom.shadow, to.shadow, m),
                            cohesionShiftX = parentFrom.cohesionShiftX * (1f - m) + windUp,
                            contentScale = sSat,
                            neckRadiusDp = coalesceNeckRadiusDp(uFly, p),
                            neckReachDp = CoalesceFuseReach.value,
                            absorbProgress = uFly,
                            coalesceProgress = p,
                            absorbing = true,
                            absorbInto = parentIdx,
                            darkAmount = lerpDarkAmount(parentFrom.darkAmount, to.darkAmount, m),
                        )
                    }
                } else {
                    val q = m
                    val qMove = springRamp(0.82f, q)
                    val sBud = lerp(BudMinScale, 1f, springRamp(0.60f, q))
                    val startCx = parentFrom.baseRect.center.x + dirToInner * (6.2f * dpUnit)
                    val overX = (to.rect.center.x - parentFrom.baseRect.center.x) * overshoot
                    val cx = lerp(startCx, to.rect.center.x, qMove) + overX
                    val cy = lerp(parentFrom.baseRect.center.y, to.rect.center.y, qMove)
                    val w = to.rect.width * sBud
                    val h = to.rect.height * sBud
                    val base = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                    val overOut = dirToInner * (1.45f * dpUnit) * capillaryPull(q) * smoothstep(0.45f, 0.72f, q)
                    val corner = if (parentFrom.corner < 0f && to.cornerRadius < 0f) {
                        -1f
                    } else {
                        lerp(parentFrom.baseRadius * sBud, to.radiusFor(to.rect), qMove)
                    }
                    val swell = maxOf(
                        parentFrom.swell * (1f - q),
                        morphSwell(parentFrom.baseRect, to.rect, smoothstep(0.24f, 0.85f, q)) * 0.42f,
                    )
                    fromNew[bi] = out.size
                    out += MorphShape(
                        baseRect = base,
                        rect = base,
                        corner = corner,
                        color = to.color,
                        alpha = lerp(parentFrom.alpha, 1f, m),
                        leading = leading,
                        glass = if (m >= 0.5f) (to.glass ?: parentFrom.glass) else (parentFrom.glass ?: to.glass),
                        shadow = lerp(parentFrom.shadow, to.shadow, m),
                        swell = swell,
                        cohesionShiftX = parentFrom.cohesionShiftX * (1f - q) + overOut,
                        contentScale = sBud,
                        neckRadiusDp = splitNeckRadiusDp(q),
                        neckReachDp = SplitFuseReach.value,
                        splitProgress = q,
                        splitting = q < 0.999f,
                        darkAmount = lerpDarkAmount(parentFrom.darkAmount, to.darkAmount, m),
                    )
                }
            } else {
                val appeared = appearShape(to, m, leading)
                if (appeared != null) {
                    fromNew[bi] = out.size
                    out += appeared
                }
            }
        }

        // cur 多出来的内侧形状（2 → 1 推入吸纳，或 1 → 2 返回萌芽）
        for (j in n until aCount) {
            val ai = aBuf[j]
            val from = cur[ai]
            if (n > 0) {
                val parentIdx = fromNew[bBuf[n - 1]]
                val to = target[bBuf[n - 1]]
                val parentOut = out[parentIdx]
                val dpUnit = (to.rect.height.coerceAtLeast(1f)) / 44f
                if (splittingReverse) {
                    val q = 1f - m
                    if (q <= MorphEpsilon && overshoot == 0f) {
                        fromOld[ai] = parentIdx
                    } else {
                        val qMove = springRamp(0.82f, q)
                        val sBud = lerp(BudMinScale, 1f, springRamp(0.60f, q))
                        val startCx = to.rect.center.x + dirToInner * (6.2f * dpUnit)
                        val overX = (to.rect.center.x - from.baseRect.center.x) * overshoot
                        val cx = lerp(startCx, from.baseRect.center.x, qMove) + overX
                        val cy = lerp(to.rect.center.y, from.baseRect.center.y, qMove)
                        val w = from.baseRect.width * sBud
                        val h = from.baseRect.height * sBud
                        val base = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                        val overOut = dirToInner * (1.45f * dpUnit) * capillaryPull(q) * smoothstep(0.45f, 0.72f, q)
                        val corner = if (from.corner < 0f && to.cornerRadius < 0f) {
                            -1f
                        } else {
                            lerp(to.radiusFor(to.rect) * sBud, from.baseRadius, qMove)
                        }
                        val swell = maxOf(from.swell * (1f - m), morphSwell(to.rect, from.baseRect, smoothstep(0.24f, 0.85f, q)) * 0.42f)
                        val stepNeckRad = splitNeckRadiusDp(q)
                        fromOld[ai] = out.size
                        out += MorphShape(
                            baseRect = base,
                            rect = base,
                            corner = corner,
                            color = lerp(from.color, to.color, m),
                            alpha = from.alpha,
                            leading = leading,
                            glass = from.glass ?: to.glass,
                            shadow = lerp(from.shadow, to.shadow, m),
                            swell = swell,
                            cohesionShiftX = from.cohesionShiftX * (1f - m) + overOut,
                            contentScale = sBud,
                            neckRadiusDp = maxOf(from.neckRadiusDp * carryFade, stepNeckRad),
                            neckReachDp = SplitFuseReach.value,
                            splitProgress = q,
                            splitting = q < 0.999f,
                            absorbing = q < 0.04f,
                            absorbInto = parentIdx,
                            darkAmount = lerpDarkAmount(from.darkAmount, to.darkAmount, m),
                        )
                    }
                } else {
                    val p = m
                    if (p >= AbsorbCut) {
                        fromOld[ai] = parentIdx
                    } else {
                        val uFly = ((p - CoalesceLaunchAt) / (CoalesceNeckEndAt - CoalesceLaunchAt)).coerceIn(0f, 1f)
                        val pFly = uFly * uFly * (1.55f - 0.55f * uFly)
                        val tailTuck = smoothstep(0.88f, AbsorbCut, p)
                        val sSat = lerp(lerp(1f, AbsorbMinScale, smoothstep(0.02f, 0.85f, uFly)), 0.25f, tailTuck)
                        val absorbCx = parentOut.baseRect.center.x + dirToInner * (8.5f * dpUnit) * (1f - tailTuck)
                        val overX = (to.rect.center.x - from.baseRect.center.x) * overshoot
                        val cx = lerp(from.baseRect.center.x, absorbCx, maxOf(pFly, tailTuck)) + overX
                        val cy = lerp(from.baseRect.center.y, parentOut.baseRect.center.y, maxOf(pFly, tailTuck))
                        val w = from.baseRect.width * sSat
                        val h = from.baseRect.height * sSat
                        val base = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                        val windUp = dirToInner * (2.4f * dpUnit) * pop(smoothstep(0.04f, 0.42f, p)) * (1f - uFly)
                        val stepNeckRad = coalesceNeckRadiusDp(uFly, p)
                        val corner = if (from.corner < 0f && to.cornerRadius < 0f) {
                            -1f
                        } else {
                            lerp(from.baseRadius * sSat, to.radiusFor(to.rect), pFly)
                        }
                        fromOld[ai] = out.size
                        out += MorphShape(
                            baseRect = base,
                            rect = base,
                            corner = corner,
                            color = lerp(from.color, to.color, m),
                            alpha = from.alpha,
                            leading = leading,
                            glass = from.glass ?: to.glass,
                            shadow = lerp(from.shadow, to.shadow, m),
                            swell = from.swell * (1f - m),
                            cohesionShiftX = from.cohesionShiftX * (1f - m) + windUp,
                            contentScale = sSat,
                            neckRadiusDp = maxOf(from.neckRadiusDp * carryFade, stepNeckRad),
                            neckReachDp = if (from.neckRadiusDp > 0.05f) {
                                lerp(from.neckReachDp, CoalesceFuseReach.value, 1f - carryFade)
                            } else {
                                CoalesceFuseReach.value
                            },
                            absorbProgress = uFly,
                            coalesceProgress = p,
                            absorbing = true,
                            absorbInto = parentIdx,
                            darkAmount = lerpDarkAmount(from.darkAmount, to.darkAmount, m),
                        )
                    }
                }
            } else {
                val vanished = vanishShape(from, m)
                if (vanished != null) {
                    fromOld[ai] = out.size
                    out += vanished
                }
            }
        }

        // 前序步骤遗留的吸纳中水滴：在后续快速连推步中迅速向宿主圆心收拢，绝不与新萌芽水滴反向对穿粘连
        for (di in 0 until dyingCount) {
            val oldIdx = dyingBuf[di]
            val from = cur[oldIdx]
            val mappedParent = from.absorbInto.takeIf { it in fromOld.indices }?.let { fromOld[it] } ?: -1
            if (mappedParent in out.indices) {
                if (m >= AbsorbCut) {
                    fromOld[oldIdx] = mappedParent
                } else {
                    val parent = out[mappedParent]
                    val pSat = smoothstep(0f, 0.48f, m)
                    val shrink = lerp(1f, 0.22f, pSat)
                    val sSat = from.contentScale * shrink
                    val cx = lerp(from.baseRect.center.x, parent.baseRect.center.x, pSat)
                    val cy = lerp(from.baseRect.center.y, parent.baseRect.center.y, pSat)
                    val w = from.baseRect.width * shrink
                    val h = from.baseRect.height * shrink
                    val base = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                    fromOld[oldIdx] = out.size
                    out += MorphShape(
                        baseRect = base,
                        rect = base,
                        corner = if (from.corner < 0f && parent.corner < 0f) -1f else lerp(from.baseRadius, parent.baseRadius, pSat),
                        color = lerp(from.color, parent.color, m),
                        alpha = from.alpha,
                        leading = leading,
                        glass = from.glass ?: parent.glass,
                        shadow = lerp(from.shadow, parent.shadow, m),
                        swell = from.swell * (1f - m),
                        cohesionShiftX = lerp(from.cohesionShiftX, parent.cohesionShiftX, pSat),
                        contentScale = sSat,
                        neckRadiusDp = from.neckRadiusDp * (1f - smoothstep(0f, 0.25f, m)),
                        neckReachDp = from.neckReachDp,
                        absorbProgress = maxOf(from.absorbProgress, pSat),
                        coalesceProgress = maxOf(from.coalesceProgress, m),
                        absorbing = true,
                        absorbInto = mappedParent,
                        darkAmount = lerpDarkAmount(from.darkAmount, parent.darkAmount, m),
                    )
                }
            } else {
                val vanished = vanishShape(from, m)
                if (vanished != null) {
                    fromOld[oldIdx] = out.size
                    out += vanished
                }
            }
        }
    }
    return MorphStep(out, fromOld, fromNew)
}

internal fun splitNeckRadiusDp(q: Float): Float {
    val qc = q.coerceIn(0f, 1f)
    val neckThin = 1f - 0.50f * smoothstep(0.50f, 0.72f, qc)
    val env = smoothstep(0f, 0.02f, qc) * (1f - smoothstep(0.685f, 0.715f, qc))
    return SplitFuseRadius.value * neckThin * env
}

internal fun coalesceNeckRadiusDp(uFly: Float, p: Float): Float {
    val gate = smoothstep(0.44f, 0.58f, uFly.coerceIn(0f, 1f)) * (1f - smoothstep(0.905f, 0.928f, p.coerceIn(0f, 1f)))
    return CoalesceFuseRadius.value * gate
}

/** 保持弹簧起点二阶导连续的缓出映射 */
internal fun springRamp(endQ: Float, q: Float): Float {
    val u = (q / endQ).coerceIn(0f, 1f)
    return u * (2f - u)
}

/** 1 → 2 分裂期毛细内聚张力包络：中段断颈（q ≈ 0.71）后平滑归零（q = 0.85），在页面转场收尾前完全到位 */
internal fun capillaryPull(q: Float): Float {
    val qc = q.coerceIn(0f, 1f)
    val rise = springRamp(0.56f, max(0f, qc - 0.03f))
    val release = 1f - smoothstep(0.69f, 0.85f, qc)
    return rise * release
}

private fun pairEdgeGap(a: Rect, b: Rect): Float = maxOf(0f, a.left - b.right, b.left - a.right)

private fun lerpDarkAmount(a: Float, b: Float, t: Float): Float = when {
    !a.isNaN() && !b.isNaN() -> lerp(a, b, t)
    !a.isNaN() -> a
    !b.isNaN() -> b
    else -> Float.NaN
}

private fun appearShape(to: MorphTarget, m: Float, leading: Boolean): MorphShape? {
    val e = smoothstep(0f, 0.85f, m)
    if (e <= ShapeAlphaCut) return null
    val s = AppearFrom + (1f - AppearFrom) * e
    val half = Offset(to.rect.width * s / 2f, to.rect.height * s / 2f)
    val rr = Rect(to.rect.center - half, to.rect.center + half)
    return MorphShape(
        baseRect = rr,
        rect = rr,
        corner = if (to.cornerRadius < 0f) -1f else to.cornerRadius * s,
        color = to.color,
        alpha = e,
        leading = leading,
        glass = to.glass,
        shadow = to.shadow,
        darkAmount = to.darkAmount,
    )
}

private fun vanishShape(from: MorphShape, m: Float): MorphShape? {
    val e = 1f - smoothstep(0.15f, 1f, m)
    val alpha = from.alpha * e
    if (alpha <= ShapeAlphaCut) return null
    val s = AppearFrom + (1f - AppearFrom) * e
    val half = Offset(from.baseRect.width * s / 2f, from.baseRect.height * s / 2f)
    val rr = Rect(from.baseRect.center - half, from.baseRect.center + half)
    return MorphShape(
        baseRect = rr,
        rect = rr,
        corner = if (from.corner < 0f) -1f else from.corner * s,
        color = from.color,
        alpha = alpha,
        leading = from.leading,
        glass = from.glass,
        shadow = from.shadow,
        absorbing = true,
        darkAmount = from.darkAmount,
    )
}

internal fun morphSwell(from: Rect, to: Rect, m: Float): Float {
    val delta = maxOf(
        abs(from.left - to.left),
        abs(from.right - to.right),
        abs(from.top - to.top),
        abs(from.bottom - to.bottom),
    )
    if (delta <= 0.01f) return 0f
    val ref = minOf(from.minDimension, to.minDimension).coerceAtLeast(1f) * 0.5f
    val change = smoothstep(0f, ref, delta)
    return change * pop(m.coerceIn(0f, 1f))
}

internal fun applySwell(base: Rect, swell: Float): Rect {
    if (abs(swell) <= 0.0005f) return base
    val s = swell.coerceIn(-0.12f, 1f)
    val sign = if (s < 0f) -1f else 1f
    val absS = abs(s)
    val dh = base.height * SwellY * absS * 0.5f
    val dw = min(base.width * SwellY * absS * 0.5f, dh * SwellMaxWidthRatio)
    return Rect(base.left - dw * sign, base.top - dh * sign, base.right + dw * sign, base.bottom + dh * sign)
}

internal fun pop(t: Float): Float = 4f * t * (1f - t)

internal fun fuseEnvelope(m: Float): Float = smoothstep(0f, 0.02f, m) * (1f - smoothstep(0.97f, 1f, m))

/** 与侧推页面（[MochiMotionTokens.Page]）同频的临界阻尼弹簧，仅在高速右滑返回时限制顶栏松手初速 */
internal val SharedBarSpring = MochiMotionTokens.Page

internal const val MaxBarReleaseVelocity: Float = 2.6f
internal val ContentBlur = 15.dp

internal const val SwellY: Float = 0.175f
private const val SwellMaxWidthRatio: Float = 1.35f

private const val BudMinScale = 0.42f
private const val AbsorbMinScale = 0.43f

private const val CoalesceLaunchAt = 0.30f
private const val CoalesceNeckEndAt = 0.91f
private const val AbsorbCut = 0.97f

private const val AppearFrom = 0.62f

internal const val MorphEpsilon = 0.001f
internal const val ShapeAlphaCut = 0.003f
internal const val GroupAlphaTolerance = 0.02f
