// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DropdownMorphTest {
    private val button = Rect(100f, 600f, 196f, 648f)
    private val card = Rect(50f, 660f, 250f, 1190f)

    @Test
    fun platterExpandsBeforeCornersTightenAndOvershoots() {
        fun frame(t: Float) = morphOpen(t, button, card, 26f, 1f)
        val early = frame(0.07f)
        val later = frame(0.14f)

        // 除掉托盘的缩放，单独检查圆角弹簧的起点。
        fun radius(f: MorphFrame) = f.radius / (0.41f * button.height / card.width * (1f - f.settled) + f.settled)
        assertEquals(122f, radius(early), 0.01f)
        assertTrue(radius(later) < 100f)
        assertTrue(frame(0.24f).platter.width > card.width)
        assertEquals(1f, frame(0.24f).reveal, 0f)
        assertEquals(0f, frame(0.24f).glyphAlpha, 0f)
    }

    @Test
    fun labelsDisappearBeforeDropletReturnsAndGlassIsAbsorbed() {
        fun frame(t: Float) = morphClose(t, null, button, card, 26f, 1f)
        val fading = frame(0.05f)
        assertTrue(fading.reveal in 0.2f..0.45f)
        assertTrue(fading.blur > 4f)
        val hidden = frame(0.1f)
        assertEquals(0f, hidden.reveal, 0f)
        assertTrue(hidden.platter.width > card.width / 2f)
        assertTrue(frame(0.22f).droplet.center.y < button.center.y)
        assertEquals(0f, frame(0.3f).absorbed, 0f)
        val end = frame(MorphCloseSeconds)
        assertEquals(1f, end.absorbed, 0f)
        assertEquals(button, end.droplet)
        assertEquals(1f, end.glyphAlpha, 0f)
    }

    @Test
    fun interruptedOpeningClosesFromItsCurrentShapeAndReopensAtEquivalentProgress() {
        val t = 0.09f
        val start = morphOpen(t, button, card, 26f, 1f)
        val close = morphClose(0f, t, button, card, 26f, 1f)
        assertEquals(start.platter, close.platter)
        assertEquals(start.droplet, close.droplet)
        assertEquals(start.radius, close.radius, 0.001f)
        val from = t / MorphOpenSeconds
        for (elapsed in listOf(0.025f, 0.1f, 0.2f)) {
            val value = from * (1f - elapsed / MorphCloseSeconds)
            val reopened = morphReopenProgress(from, value)
            val closing = morphClose(elapsed, t, button, card, 26f, 1f)
            assertEquals(start.settled * closing.settled, menuOpenSpring(reopened * MorphOpenSeconds), 0.0001f)
        }
    }

    @Test
    fun keepAnchorSharesCoverSpringRhythmWithControlledBounceAndNoSeparateDroplet() {
        fun coverOpen(t: Float) = morphOpen(t, button, card, 26f, 1f, keepAnchor = false)
        fun keepOpen(t: Float) = morphOpen(t, button, card, 26f, 1f, keepAnchor = true)

        // 0..150ms 未过冲阶段：留原位与包裹模式的 settled、reveal、圆角延迟与模糊节奏一致，且不画独立收缩水滴
        for (t in listOf(0.03f, 0.07f, 0.12f)) {
            val c = coverOpen(t)
            val k = keepOpen(t)
            assertEquals(c.settled, k.settled, 0.0001f)
            assertEquals(c.reveal, k.reveal, 0.0001f)
            assertEquals(c.blur, k.blur, 0.0001f)
            assertEquals(0f, k.blend, 0f)
            assertEquals(k.platter, k.droplet)
            assertEquals(1f, k.glyphAlpha, 0f)
        }

        // 过冲回弹阶段：仍具备回弹，但过冲幅度略收敛不夸张
        val coverPeak = coverOpen(0.22f)
        val keepPeak = keepOpen(0.22f)
        assertTrue(keepPeak.platter.width > card.width)
        assertTrue(keepPeak.platter.width <= coverPeak.platter.width)

        // 收起阶段：共用同一条收起弹簧、100ms 内容消隐与末尾回落到入口中心
        val closeMid = morphClose(0.1f, null, button, card, 26f, 1f, keepAnchor = true)
        assertEquals(0f, closeMid.reveal, 0f)
        assertEquals(0f, closeMid.blend, 0f)
        assertEquals(closeMid.platter, closeMid.droplet)

        val closeEnd = morphClose(MorphCloseSeconds, null, button, card, 26f, 1f, keepAnchor = true)
        assertEquals(1f, closeEnd.absorbed, 0f)
        assertEquals(button.center.x, closeEnd.platter.center.x, 0.01f)
        assertEquals(button.bottom, closeEnd.platter.top, 0.01f)

        // 半途打断收起与重开连续无跳变
        val interruptedAt = 0.09f
        val openSnap = keepOpen(interruptedAt)
        val closeSnap = morphClose(0f, interruptedAt, button, card, 26f, 1f, keepAnchor = true)
        assertEquals(openSnap.platter, closeSnap.platter)
        assertEquals(openSnap.radius, closeSnap.radius, 0.001f)
    }

    @Test
    fun keptEntryBodyGrowsFusedPanelThatSnapsFreeAndMergesBack() {
        val radius = button.height / 2f
        val below = card.translate(0f, (button.bottom + 8f - card.top).coerceAtLeast(0f))
        fun open(t: Float) = morphOpen(t, button, below, 26f, 1f, keepAnchor = true, body = button, bodyRadius = radius)
        fun close(t: Float, from: Float? = null) =
            morphClose(t, from, button, below, 26f, 1f, keepAnchor = true, body = button, bodyRadius = radius)

        // 起点缩在入口里，途中有颈，落位后断开
        assertTrue(open(0f).platter.width <= button.width && open(0f).platter.height <= button.height)
        assertEquals(0f, open(0f).blend, 0f)
        assertTrue(open(0.1f).blend > 0f)
        assertEquals(0f, open(MorphOpenSeconds).blend, 0f)

        // 颈根一直在入口里面，不会从入口旁边冒出来
        for (i in 0..45) {
            val root = open(i / 100f).droplet
            assertTrue(root.left >= button.left - 0.01f && root.right <= button.right + 0.01f)
            assertTrue(root.top >= button.top - 0.01f && root.bottom <= button.bottom + 0.01f)
        }

        // 收起先接上颈，最后整块缩回入口
        assertEquals(0f, close(0f).blend, 0f)
        assertTrue(close(0.1f).blend > 0f)
        val end = close(MorphCloseSeconds)
        assertEquals(0f, end.blend, 0f)
        assertTrue(end.platter.top >= button.top && end.platter.bottom <= button.bottom)

        // 半途打断：形状和颈都接着走
        val before = open(0.09f)
        val after = close(0f, 0.09f)
        assertEquals(before.platter, after.platter)
        assertEquals(before.droplet, after.droplet)
        assertEquals(before.blend, after.blend, 0.5f)
    }
}
