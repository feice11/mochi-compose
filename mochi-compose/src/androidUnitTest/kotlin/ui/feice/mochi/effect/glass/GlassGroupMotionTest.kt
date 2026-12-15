// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.effect.glass.engine.GlassMergeBuffer
import ui.feice.mochi.effect.glass.engine.GlassMergeMax

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GlassGroupMotionTest {
    @Test
    fun groupSleepsAfterMovingAcrossLargePixelCoordinates() {
        for (hz in listOf(60, 90, 120, 144)) {
            for (target in listOf(320f, 540f, 1080f, 2160f)) {
                val group = MochiGlassGroupState()
                val item = group.item()
                group.place(item, Offset(100f, 100f))
                group.place(item, Offset(target, 100f))
                assertTrue(group.step(0f))
                var frames = 0
                while (frames < 3 * hz && group.step(1f / hz)) frames++
                assertTrue("Still running at $target px, $hz Hz", frames < 3 * hz)
                assertEquals(Offset(target, 100f), item.center)
                assertEquals(0f, item.px.v, 0f)
                assertFalse(group.step(1f / hz))
            }
        }
    }

    @Test
    fun retargetPreservesMomentumWithoutInvalidatingFallbackMembership() {
        val group = MochiGlassGroupState()
        val item = group.item()
        val membership = group.membership
        group.place(item, Offset.Zero)
        group.place(item, Offset(1080f, 100f), Size(1080f, 100f))
        repeat(6) { group.step(1f / 60f) }
        val x = item.center.x
        group.place(item, Offset.Zero, Size(640f, 60f))
        group.step(1f / 60f)
        assertTrue(item.center.x > x)
        repeat(180) { group.step(1f / 60f) }
        assertEquals(Offset.Zero, item.center)
        assertEquals(Size(640f, 60f), item.size)
        group.press(item, Offset.Zero)
        group.release(item)
        assertEquals(membership, group.membership)
        group.remove(item)
        assertEquals(membership + 1, group.membership)
    }

    @Test
    fun mergeSkipsHiddenAndSubpixelItemsAndResetsReusedBuffer() {
        val group = MochiGlassGroupState()
        val buffer = GlassMergeBuffer()
        group.place(group.item(visible = false), Offset.Zero)
        group.place(group.item(), Offset.Zero, Size(0.5f, 20f))
        assertFalse(group.fillMerge(2f, 8f, buffer))
        val first = group.item(cornerRadius = 4.dp)
        group.place(first, Offset(20f, 30f), Size(40f, 20f))
        val partners = List(GlassMergeMax + 2) { i ->
            group.item().also { group.place(it, Offset(i * 100f, 40f), Size(40f, 40f)) }
        }
        assertTrue(group.fillMerge(2f, 8f, buffer))
        assertEquals(0f, buffer.mainLeft, 0f)
        assertEquals(8f, buffer.mainRadius, 0f)
        assertEquals(GlassMergeMax, buffer.partnerCount)
        for (i in 0 until GlassMergeMax) {
            assertEquals(i * 100f - 20f, buffer.pLeft[i], 0f)
            assertEquals(8f, buffer.pSmooth[i], 0f)
        }
        partners.forEach(group::hide)
        assertTrue(group.fillMerge(2f, 8f, buffer))
        assertEquals(0, buffer.partnerCount)
    }

    @Test
    fun bloomReversesFromCurrentGeometryAndFollowsRelocatedSource() {
        val group = MochiGlassGroupState()
        val source = group.item()
        val child = group.item(visible = false)
        group.place(source, Offset(50f, 120f))
        group.place(child, Offset(280f, 120f))
        group.startBloom(source, listOf(child), leaving = false)
        repeat(8) { group.step(1f / 60f) }
        val x = child.center.x
        val velocity = child.px.v
        val width = child.size.width
        group.startBloom(source, listOf(child), leaving = true)
        assertEquals(velocity, child.px.v, 0f)
        assertEquals(width, child.size.width, 0f)
        group.step(0.004f)
        assertTrue(child.center.x > x)
        group.place(source, Offset(75f, 100f))
        repeat(12) { group.step(1f / 60f) }
        assertEquals(75f, child.px.target, 0f)
        val current = child.center
        assertTrue(child.px.v < 0f)
        group.startBloom(source, listOf(child), leaving = false)
        assertEquals(current, child.center)
        assertTrue(child.px.v < 0f)
        repeat(180) { group.step(1f / 60f) }
        assertTrue(child.visible)
        assertEquals(Offset(280f, 120f), child.center)
        assertFalse(group.step(0f))
        group.startBloom(source, listOf(child), leaving = true)
        assertFalse(group.step(0f, instant = true))
        assertFalse(child.visible)
    }

    @Test
    fun detachedGroupDoesNotWaitForAnAbsentRenderer() = runBlocking {
        val group = MochiGlassGroupState()
        val source = group.item()
        val child = group.item(visible = false)
        group.place(source, Offset.Zero)
        group.place(child, Offset(90f, 0f))
        group.bloom(source, listOf(child), leaving = false)
        assertEquals(Offset(90f, 0f), child.center)
        group.bloom(source, listOf(child), leaving = true)
        assertFalse(child.visible)
    }
}
