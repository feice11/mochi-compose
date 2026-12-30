// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.tablet

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import ui.feice.mochi.demo.common.DemoReflowSpring

internal const val SidebarMorphOpenSeconds = 0.50f
internal const val SidebarMorphCloseSeconds = 0.50f
private const val SidebarMorphResponse = 0.29f
private const val SidebarMorphBlendDp = 54f
private const val MaxDropletGapDp = 8f
private const val PlatterInControl = 0.41f
private const val DropletShare = 0.25f
private const val DropletSink = 2.2f
private const val CornersDelay = 0.075f
private const val CornersReachPerWidth = 0.48f
private const val BlendRampSeconds = 0.065f
private const val RimDepthDp = 8f

private val SidebarEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val SidebarEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

internal class SidebarMorphFrame(
    val platter: Rect,
    val radius: Float,
    val droplet: Rect?,
    val blend: Float,
    val settled: Float,
    /** 内容走到哪了：0 = 还是标签栏，1 = 已是侧栏。开到一半收起时接着当前值走。 */
    val travel: Float,
    val contentScale: Float,
)

private class SidebarOpening(val platter: Rect, val radius: Float, val droplet: Rect, val progress: Float)

/**
 * 外框、水滴和圆角共用的进度，与正文横移的 [DemoReflowSpring] 一样是临界阻尼，只略快一点，免得到位前一直压着正文标题。
 * 不冲过终点：侧栏紧挨窗口边缘，冲过去会被边缘挡住，左边停了右边还在动。
 */
private fun sidebarSettle(t: Float): Float {
    if (t <= 0f) return 0f
    val x = 2f * PI.toFloat() / SidebarMorphResponse * t
    return 1f - (1f + x) * exp(-x)
}

private fun sidebarBeyondRound(anchor: Rect): Size = Size(max(0f, anchor.width - anchor.height), max(0f, anchor.height - anchor.width))

private fun sidebarRectAt(center: Offset, w: Float, h: Float): Rect =
    Rect(center.x - w * 0.5f, center.y - h * 0.5f, center.x + w * 0.5f, center.y + h * 0.5f)

private fun clampPlatterToViewport(raw: Rect, minEdgePx: Float, viewportW: Float, viewportH: Float): Rect {
    val l = raw.left.coerceAtLeast(minEdgePx)
    val t = raw.top.coerceAtLeast(minEdgePx)
    val r = raw.right.coerceAtMost((viewportW - minEdgePx).coerceAtLeast(l + 1f)).coerceAtLeast(l + 1f)
    val b = raw.bottom.coerceAtMost((viewportH - minEdgePx).coerceAtLeast(t + 1f)).coerceAtLeast(t + 1f)
    return if (l == raw.left && t == raw.top && r == raw.right && b == raw.bottom) raw else Rect(l, t, r, b)
}

private fun sunkDropletCenter(anchor: Rect, card: Rect, density: Float): Offset {
    val blendPx = SidebarMorphBlendDp * density
    val rimPx = RimDepthDp * density
    val insetX = min(card.width * 0.44f, anchor.width * DropletShare * 0.5f + blendPx + rimPx)
    val insetY = min(card.height * 0.38f, anchor.height * DropletShare * 0.5f + blendPx + rimPx * 2f)
    val sunk = Offset(
        lerp(anchor.center.x, card.center.x, 0.55f),
        lerp(anchor.center.y, card.center.y, 0.36f),
    )
    val minX = card.left + insetX
    val maxX = max(minX, card.right - insetX)
    val minY = card.top + insetY
    val maxY = max(minY, card.bottom - insetY)
    return Offset(sunk.x.coerceIn(minX, maxX), sunk.y.coerceIn(minY, maxY))
}

/**
 * 保留 418 版两块独立玻璃球在斜向飞行途中的双球姿态与凹腰融球拉丝（允许两球外边缘拉开最多 [maxGapPx] 的间距，不强行吞并），
 * 仅在跨屏距离过大、间距即将超过 `maxGapPx`（远小于 `smin` 断裂阈值 `blend / 2 = 27dp`）时轻柔拉近水滴，使两块玻璃离得更近、融球颈不断裂。
 */
private fun clampDropletMaxGap(droplet: Rect, platter: Rect, platterRadius: Float, maxGapPx: Float): Rect {
    val pr = min(platterRadius, min(platter.width, platter.height) * 0.5f)
    val dr = min(droplet.width, droplet.height) * 0.5f
    val pMinX = platter.left + pr
    val pMaxX = max(pMinX, platter.right - pr)
    val pMinY = platter.top + pr
    val pMaxY = max(pMinY, platter.bottom - pr)

    val dHalfInnerW = max(0f, droplet.width * 0.5f - dr)
    val dHalfInnerH = max(0f, droplet.height * 0.5f - dr)
    val dcx = droplet.center.x
    val dcy = droplet.center.y

    val cxClamped = dcx.coerceIn(pMinX, pMaxX)
    val cyClamped = dcy.coerceIn(pMinY, pMaxY)
    val dx = cxClamped.coerceIn(dcx - dHalfInnerW, dcx + dHalfInnerW)
    val dy = cyClamped.coerceIn(dcy - dHalfInnerH, dcy + dHalfInnerH)
    val px = dx.coerceIn(pMinX, pMaxX)
    val py = dy.coerceIn(pMinY, pMaxY)

    val vx = px - dx
    val vy = py - dy
    val coreDist = sqrt(vx * vx + vy * vy)
    val maxAllowedCoreDist = pr + dr + maxGapPx
    if (coreDist <= maxAllowedCoreDist || coreDist <= 1e-3f) return droplet

    val pull = coreDist - maxAllowedCoreDist
    val inv = 1f / coreDist
    return droplet.translate(vx * inv * pull, vy * inv * pull)
}

private fun sidebarOpening(
    t: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minEdgePx: Float,
    viewportW: Float,
    viewportH: Float,
): SidebarOpening {
    val progress = sidebarSettle(t)
    val cw = card.width.coerceAtLeast(1f)
    val scale = lerp(PlatterInControl * min(anchor.width, anchor.height) / cw, 1f, progress)
    val height = lerp(card.width, card.height, progress)
    val beyond = sidebarBeyondRound(anchor)
    val left = (1f - progress).coerceIn(0f, 1f)
    val center = Offset(lerp(anchor.center.x, card.center.x, progress), lerp(anchor.center.y, card.center.y, progress))
    val rawPlatter =
        sidebarRectAt(center, max(1f, card.width * scale + beyond.width * left), max(1f, height * scale + beyond.height * left))
    val platter = clampPlatterToViewport(rawPlatter, minEdgePx, viewportW, viewportH)
    val corners = cardRadius + card.width * CornersReachPerWidth * (1f - sidebarSettle(t - CornersDelay))
    val platterRadius = max(0f, min(height * 0.5f, corners) * scale)
    val settled = progress.coerceIn(0f, 1f)
    // 水滴横向对准外框、比它更早收小，融在一起的轮廓才左右匀称。两者错开时会顶在一角鼓出个尖
    val dropletMove = 1f - (1f - settled).pow(DropletSink)
    val extent = lerp(1f, DropletShare, dropletMove)
    val target = sunkDropletCenter(anchor, card, density)
    val rawDroplet = sidebarRectAt(
        Offset(platter.center.x, lerp(anchor.center.y, target.y, dropletMove)),
        max(1f, anchor.width * extent),
        max(1f, anchor.height * extent),
    )
    val droplet = clampDropletMaxGap(rawDroplet, platter, platterRadius, MaxDropletGapDp * density)
    return SidebarOpening(platter, platterRadius, droplet, progress)
}

private fun sidebarRoundedDist(outer: Rect, outerR: Float, p: Offset): Float {
    val r = min(outerR, min(outer.width, outer.height) * 0.5f)
    val qx = abs(p.x - outer.center.x) - (outer.width * 0.5f - r)
    val qy = abs(p.y - outer.center.y) - (outer.height * 0.5f - r)
    val ox = max(qx, 0f)
    val oy = max(qy, 0f)
    return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
}

private fun sidebarMerged(platter: Rect, radius: Float, droplet: Rect, blend: Float): Boolean {
    val outermost = maxOf(
        sidebarRoundedDist(platter, radius, droplet.topLeft),
        sidebarRoundedDist(platter, radius, droplet.topRight),
        sidebarRoundedDist(platter, radius, droplet.bottomLeft),
        sidebarRoundedDist(platter, radius, droplet.bottomRight),
    )
    return -outermost - blend >= 0f
}

private fun sidebarInsideGap(outer: Rect, outerR: Float, inner: Rect): Float = -maxOf(
    sidebarRoundedDist(outer, outerR, inner.topLeft),
    sidebarRoundedDist(outer, outerR, inner.topRight),
    sidebarRoundedDist(outer, outerR, inner.bottomLeft),
    sidebarRoundedDist(outer, outerR, inner.bottomRight),
)

private fun sidebarContainedBlend(blend: Float, platter: Rect, radius: Float, droplet: Rect): Float {
    if (blend <= 0f) return 0f
    val pill = min(droplet.width, droplet.height) * 0.5f
    val c = max(sidebarInsideGap(droplet, pill, platter), sidebarInsideGap(platter, radius, droplet))
    return min(blend, abs(c))
}

internal fun sidebarMorphOpen(
    t: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minEdgePx: Float,
    viewportW: Float,
    viewportH: Float,
): SidebarMorphFrame {
    val o = sidebarOpening(t, anchor, card, cardRadius, density, minEdgePx, viewportW, viewportH)
    val settled = o.progress.coerceIn(0f, 1f)
    val blendPx = SidebarMorphBlendDp * density
    val ramp = SidebarEaseOut.transform((t / BlendRampSeconds).coerceIn(0f, 1f))
    val isMerged = sidebarMerged(o.platter, o.radius, o.droplet, blendPx)
    val blend = if (isMerged) 0f else sidebarContainedBlend(blendPx * ramp, o.platter, o.radius, o.droplet)
    return SidebarMorphFrame(
        platter = o.platter,
        radius = o.radius,
        droplet = o.droplet,
        blend = blend,
        settled = settled,
        travel = settled,
        contentScale = o.platter.width / card.width.coerceAtLeast(1f),
    )
}

internal fun sidebarMorphClose(
    t: Float,
    startT: Float?,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minEdgePx: Float,
    viewportW: Float,
    viewportH: Float,
): SidebarMorphFrame {
    val o = startT?.let { sidebarOpening(it, anchor, card, cardRadius, density, minEdgePx, viewportW, viewportH) }
    val from = o?.platter ?: card
    val fromRadius = o?.radius ?: cardRadius
    val fromDroplet = o?.droplet ?: sidebarRectAt(
        sunkDropletCenter(anchor, from, density),
        max(1f, anchor.width * DropletShare),
        max(1f, anchor.height * DropletShare),
    )
    val progress = sidebarSettle(t)
    val maxFrom = max(from.width, from.height).coerceAtLeast(1f)
    val scale = lerp(1f, PlatterInControl * min(anchor.width, anchor.height) / maxFrom, progress)
    val beyond = sidebarBeyondRound(anchor)
    val pc = progress.coerceIn(0f, 1f)
    val rawPlatter = sidebarRectAt(
        Offset(lerp(from.center.x, anchor.center.x, progress), lerp(from.center.y, anchor.center.y, progress)),
        max(1f, from.width * scale + beyond.width * pc),
        max(1f, lerp(from.height, from.width, progress) * scale + beyond.height * pc),
    )
    val platter = clampPlatterToViewport(rawPlatter, minEdgePx, viewportW, viewportH)
    val radius = max(0f, lerp(fromRadius, from.width * 0.5f, progress) * scale)
    val emerge = pc.pow(DropletSink)
    val rawDroplet = sidebarRectAt(
        Offset(
            platter.center.x,
            lerp(fromDroplet.center.y, anchor.center.y, emerge),
        ),
        max(1f, lerp(fromDroplet.width, anchor.width, emerge)),
        max(1f, lerp(fromDroplet.height, anchor.height, emerge)),
    )
    val droplet = clampDropletMaxGap(rawDroplet, platter, radius, MaxDropletGapDp * density)
    val absorbed = SidebarEaseInOut.transform(((t / SidebarMorphCloseSeconds - 0.6f) / 0.3f).coerceIn(0f, 1f))
    val blend = sidebarContainedBlend(SidebarMorphBlendDp * density * min(1f, t / 0.06f) * (1f - absorbed), platter, radius, droplet)
    return SidebarMorphFrame(
        platter = platter,
        radius = radius,
        droplet = droplet,
        blend = blend,
        settled = (1f - progress).coerceIn(0f, 1f),
        travel = (1f - progress).coerceIn(0f, 1f) * (o?.progress?.coerceIn(0f, 1f) ?: 1f),
        contentScale = platter.width / card.width.coerceAtLeast(1f),
    )
}

internal fun sidebarMorphReopenProgress(closeFrom: Float, value: Float): Float {
    val t = (1f - value / closeFrom.coerceAtLeast(1e-3f)).coerceIn(0f, 1f) * SidebarMorphCloseSeconds
    val opened = if (closeFrom >= 0.9995f) 1f else sidebarSettle(closeFrom * SidebarMorphOpenSeconds).coerceIn(0f, 1f)
    val settled = (1f - sidebarSettle(t)) * opened
    var lo = 0f
    var hi = SidebarMorphOpenSeconds
    if (sidebarSettle(hi) < settled) return hi / SidebarMorphOpenSeconds
    repeat(20) {
        val mid = (lo + hi) * 0.5f
        if (sidebarSettle(mid) < settled) lo = mid else hi = mid
    }
    return (hi / SidebarMorphOpenSeconds).coerceIn(0f, 1f)
}

internal fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    if (e1 <= e0) return if (x >= e1) 1f else 0f
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
