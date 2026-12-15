// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import ui.feice.mochi.shape.addG2RoundRect

/** Page contour with independent corners for sheets. */
internal data class NavPageOutline(val rect: Rect, val tl: Float, val tr: Float, val br: Float, val bl: Float) {
    val isRectangular: Boolean get() = tl <= 0.5f && tr <= 0.5f && br <= 0.5f && bl <= 0.5f
}

/** Clips the retained page commands without an intermediate full-screen target. */
internal class NavPageClip {
    private val path = Path()
    private var previous: NavPageOutline? = null

    fun draw(scope: ContentDrawScope, outline: NavPageOutline?) {
        if (outline == null) {
            scope.drawContent()
            return
        }
        if (outline.isRectangular) {
            val r = outline.rect
            if (r.left <= 0f && r.top <= 0f && r.right >= scope.size.width && r.bottom >= scope.size.height) {
                scope.drawContent()
                return
            }
            scope.clipRect(r.left, r.top, r.right, r.bottom) { scope.drawContent() }
            return
        }
        scope.clipPath(pathFor(outline)) { scope.drawContent() }
    }

    fun pathFor(outline: NavPageOutline): Path {
        if (outline != previous) {
            previous = outline
            path.rewind()
            if (outline.isRectangular) {
                path.addRect(outline.rect)
            } else {
                path.addG2RoundRect(outline.rect, outline.tl, outline.tr, outline.br, outline.bl)
            }
        }
        return path
    }
}

/** Masks the exterior of occluder copies and offscreen containers with true G2 corner masks. */
internal class NavPageMask {
    // The caller owns an isolated capture/saveLayer. Clear never touches the lower page.
    fun clearOutside(scope: DrawScope, outline: NavPageOutline) {
        val r = outline.rect
        val w = scope.size.width
        val h = scope.size.height
        if (w <= 0f || h <= 0f) return
        if (outline.isRectangular && r.left <= 0f && r.top <= 0f && r.right >= w && r.bottom >= h) {
            return
        }
        if (r.width <= 0f || r.height <= 0f || !r.overlaps(Rect(0f, 0f, w, h))) {
            scope.drawRect(Color.Black, blendMode = BlendMode.DstOut)
            return
        }
        if (r.top > 0f) {
            scope.drawRect(Color.Black, topLeft = Offset.Zero, size = Size(w, r.top.coerceAtMost(h)), blendMode = BlendMode.DstOut)
        }
        if (r.bottom < h) {
            val top = r.bottom.coerceAtLeast(0f)
            scope.drawRect(Color.Black, topLeft = Offset(0f, top), size = Size(w, h - top), blendMode = BlendMode.DstOut)
        }
        val midTop = r.top.coerceIn(0f, h)
        val midBottom = r.bottom.coerceIn(0f, h)
        val midH = midBottom - midTop
        if (midH > 0f) {
            if (r.left > 0f) {
                scope.drawRect(
                    Color.Black,
                    topLeft = Offset(0f, midTop),
                    size = Size(r.left.coerceAtMost(w), midH),
                    blendMode = BlendMode.DstOut,
                )
            }
            if (r.right < w) {
                val left = r.right.coerceAtLeast(0f)
                scope.drawRect(
                    Color.Black,
                    topLeft = Offset(left, midTop),
                    size = Size(w - left, midH),
                    blendMode = BlendMode.DstOut,
                )
            }
        }
        if (!outline.isRectangular) {
            scope.drawG2CornerMasks(r, outline.tl, outline.tr, outline.br, outline.bl)
        }
    }
}

/** Dimming follows progress independently of scale, including the default stationary background. */
internal fun navUnderDim(progress: Float, back: Float): Float =
    (progress.coerceIn(0f, 1f) * (1f - back.coerceIn(0f, 1f)) + 0.5f * back.coerceIn(0f, 1f)).coerceIn(0f, 1f)
