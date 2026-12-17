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
    fun detachedTallMenuClosesToTheFacingEdgeInEitherDirection() {
        for (panel in listOf(card, Rect(50f, 58f, 250f, 588f))) {
            val seed = anchorEdgeSeed(button, panel, 1f)
            assertEquals(if (panel.top > button.bottom) button.bottom else button.top + 36f, seed.bottom, 0f)
            fun close(t: Float) = morphClose(t, null, seed, panel, 26f, 1f, detach = true)
            for (ms in 0..500 step 10) {
                val f = close(ms / 1000f)
                assertEquals(1f, f.glyphAlpha, 0f)
                assertEquals(0f, f.glyphBlur, 0f)
                assertTrue(f.contentScale * panel.height <= f.platter.height + 0.001f)
                assertTrue(f.contentScale * panel.width <= f.platter.width + 0.001f)
            }
            val end = close(MorphCloseSeconds)
            assertEquals(seed.center, end.platter.center)
            assertEquals(0.41f * seed.width * panel.width / panel.height, end.platter.width, 0.001f)
            assertEquals(seed, end.droplet)
        }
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
    fun coverCloseNeverOvershootsPastAnchorBounds() {
        val coverDownCard = Rect(100f, 600f, 300f, 840f)
        val coverUpCard = Rect(100f, 408f, 300f, 648f)
        var prevDownSettled = 1f
        for (ms in 0..500 step 5) {
            val t = ms / 1000f
            val baseDown = morphClose(t, null, button, coverDownCard, 26f, 1f, cover = false)
            val down = morphClose(t, null, button, coverDownCard, 26f, 1f, cover = true)
            assertTrue("向下包裹收起 settled 须单调递减不回弹 (ms=$ms)", down.settled <= prevDownSettled + 1e-4f)
            prevDownSettled = down.settled
            assertEquals("原位包裹收起 settled 节拍须与 0.3.0 一致 (ms=$ms)", baseDown.settled, down.settled, 1e-4f)
            if (ms <= 320) {
                assertEquals(baseDown.platter.width, down.platter.width, 1e-3f)
                assertEquals(baseDown.platter.height, down.platter.height, 1e-3f)
                assertEquals(baseDown.droplet.width, down.droplet.width, 1e-3f)
                assertEquals(baseDown.droplet.height, down.droplet.height, 1e-3f)
                assertEquals(baseDown.radius, down.radius, 1e-3f)
            }
            assertTrue("向下包裹收起水滴顶边不得越过按钮顶边向上过冲 (ms=$ms, top=${down.droplet.top})", down.droplet.top >= button.top - 0.01f)
            assertTrue("向下包裹收起托盘顶边不得越过按钮顶边向上过冲 (ms=$ms, top=${down.platter.top})", down.platter.top >= button.top - 0.01f)

            val up = morphClose(t, null, button, coverUpCard, 26f, 1f, cover = true)
            assertTrue("向上包裹收起水滴底边不得越过按钮底边向下过冲 (ms=$ms, bottom=${up.droplet.bottom})", up.droplet.bottom <= button.bottom + 0.01f)
            assertTrue("向上包裹收起托盘底边不得越过按钮底边向下过冲 (ms=$ms, bottom=${up.platter.bottom})", up.platter.bottom <= button.bottom + 0.01f)
        }
        val end = morphClose(MorphCloseSeconds, null, button, coverDownCard, 26f, 1f, cover = true)
        assertEquals(button, end.droplet)
        assertEquals(1f, end.absorbed, 0f)
    }
}
