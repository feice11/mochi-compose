// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.metaball

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import ui.feice.mochi.shape.G2Corner
import ui.feice.mochi.shape.g2Corner

private val localNeck = object : ThreadLocal<MetaballNeck>() {
    override fun initialValue() = MetaballNeck()
}

/**
 * 没有 AGSL 时，只在两块形状相接的区域提取 smooth-min 的零等值线。
 * 本体仍使用原来的 G2 路径。网格按融合半径取样，长列表也不会按面板面积工作。
 * 返回的路径仅供本次绘制或裁剪合并使用。
 */
internal fun metaballNeck(a: Rect, ra: Float, b: Rect, rb: Float, fuse: Float, smoothing: Float = 1f): Path? {
    if (fuse <= 0.01f || !fuse.isFinite() || a.isEmpty || b.isEmpty || a == b) return null
    if (!a.isFinite || !b.isFinite || ra.isNaN() || rb.isNaN() || !smoothing.isFinite()) return null
    return localNeck.get()!!.build(a, ra, b, rb, fuse, smoothing)
}

private class MetaballNeck {
    private val path = Path()
    private val field = FloatArray(Stride * Stride)
    private val visited = BooleanArray(Stride * Stride)

    fun build(a: Rect, ra: Float, b: Rect, rb: Float, fuse: Float, smoothing: Float): Path? {
        val gapX = max(0f, max(a.left - b.right, b.left - a.right))
        val gapY = max(0f, max(a.top - b.bottom, b.top - a.bottom))
        // 相等距离处最多外扩 k/4，间距达到 k/2 时已经断开。
        if (gapX * gapX + gapY * gapY >= fuse * fuse * 0.25f) return null
        val left = max(min(a.left, b.left), max(a.left, b.left) - fuse)
        val top = max(min(a.top, b.top), max(a.top, b.top) - fuse)
        val right = min(max(a.right, b.right), min(a.right, b.right) + fuse)
        val bottom = min(max(a.bottom, b.bottom), min(a.bottom, b.bottom) + fuse)
        if (left >= right || top >= bottom) return null
        val spacing = (fuse / 12f).coerceIn(1f, 5f)
        val nx = ceil((right - left) / spacing).toInt().coerceIn(6, Stride - 2)
        val ny = ceil((bottom - top) / spacing).toInt().coerceIn(6, Stride - 2)
        val sx = (right - left) / nx
        val sy = (bottom - top) / ny
        val ca = g2Corner(ra, a.width / 2f, a.height / 2f, smoothing)
        val cb = g2Corner(rb, b.width / 2f, b.height / 2f, smoothing)
        val ax = a.center.x
        val ay = a.center.y
        val bx = b.center.x
        val by = b.center.y
        path.rewind()
        visited.fill(false, 0, (ny + 2) * Stride)
        // 一圈外部采样点封闭轮廓。颈伸入本体，避免两条抗锯齿边之间透底。
        for (j in 0..ny + 1) {
            val y = top + (j - 0.5f) * sy
            val row = j * Stride
            for (i in 0..nx + 1) {
                val x = left + (i - 0.5f) * sx
                val da = distance(abs(x - ax) - a.width / 2f, abs(y - ay) - a.height / 2f, ca)
                val db = distance(abs(x - bx) - b.width / 2f, abs(y - by) - b.height / 2f, cb)
                val h = max(fuse - abs(da - db), 0f)
                val d = min(da, db) - h * h / (4f * fuse)
                val clip = max(max(left - x, x - right), max(top - y, y - bottom))
                val value = max(clip, max(d, abs(da - db) - fuse))
                field[row + i] = when {
                    !value.isFinite() -> 1f
                    i == 0 || i > nx || j == 0 || j > ny -> max(0f, clip)
                    else -> value
                }
            }
        }
        for (j in 1..ny) {
            for (i in 1..nx) {
                val index = j * Stride + i
                if (!visited[index] && field[index] < 0f && field[index - 1] >= 0f) {
                    trace(index, left, top, sx, sy)
                }
            }
        }
        return path.takeUnless { it.isEmpty }
    }

    // 与着色器的 sdG2 一致。圆弧与直边走快速路径。
    private fun distance(x: Float, y: Float, corner: G2Corner): Float {
        val u = x + corner.extent
        val v = y + corner.extent
        if (min(u, v) <= 0f) return max(x, y)
        val n = corner.exponent
        val r = if (abs(n - 2f) < 0.001f) sqrt(u * u + v * v) else (u.pow(n) + v.pow(n)).pow(1f / n)
        return r - corner.extent
    }

    // 沿网格边追踪等值线。每步保持 inside 在轮廓内、outside 在外，交点按距离线性插值。
    private fun trace(start: Int, left: Float, top: Float, sx: Float, sy: Float) {
        var inside = start
        var outside = start - 1
        var first = true
        do {
            val delta = outside - inside
            if (delta == -1) visited[inside] = true
            val dx = delta % Stride
            val dy = delta / Stride
            val t = field[inside] / (field[inside] - field[outside])
            val x = left + (inside % Stride - 0.5f + t * dx) * sx
            val y = top + (inside / Stride - 0.5f + t * dy) * sy
            if (first) path.moveTo(x, y) else path.lineTo(x, y)
            first = false
            val step = dx * Stride - dy
            if (field[inside + step] >= 0f) {
                outside = inside + step
            } else if (field[outside + step] >= 0f) {
                inside += step
                outside += step
            } else {
                inside = outside + step
            }
        } while (inside != start || outside != start - 1)
        path.close()
    }

    private companion object {
        const val Stride = 50
    }
}
