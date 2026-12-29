// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassContactTest {
    private val spec = glassFlexSpec(44f, 44f)

    @Test
    fun stationaryButtonOnlyFollowsTheFingerAndBoundsLongDrags() {
        val motion = GlassFlexMotion()
        val center = Offset(22f, 22f)
        repeat(30) { motion.sample(center, 1f / 60) }
        val lift = motion.target(spec, 44f, 44f, center, center, 1f)
        assertEquals(60f / 44f, lift.scaleX, 0.0001f)
        assertEquals(lift.scaleX, lift.scaleY, 0f)
        assertEquals(Offset.Zero, lift.drift)
        val horizontal = motion.target(spec, 44f, 44f, center, Offset(42f, 22f), 1f)
        val vertical = motion.target(spec, 44f, 44f, center, Offset(22f, 42f), 1f)
        assertTrue(horizontal.scaleX > lift.scaleX && horizontal.scaleY < lift.scaleY)
        assertEquals(horizontal.scaleX, vertical.scaleY, 0f)
        assertEquals(horizontal.drift.x, vertical.drift.y, 0f)
        val far = motion.target(spec, 44f, 44f, center, Offset(-8000f, 22f), 1f)
        assertTrue(far.drift.x in -5.3f..0f)
        assertTrue(far.scaleY > 1f)
    }

    @Test
    fun changingSpeedDeformsThePlateAndAFrameGapClearsMomentum() {
        val motion = GlassFlexMotion()
        fun target() = motion.target(spec, 44f, 44f, Offset.Zero, Offset.Zero, 1f)
        motion.sample(Offset.Zero, 0.01f)
        motion.sample(Offset(20f, 0f), 0.01f)
        val moving = target()
        assertTrue(moving.scaleX > moving.scaleY)
        assertTrue(moving.drift.x < 0f)
        motion.sample(Offset(20f, 0f), 0.05f)
        assertEquals(Offset.Zero, target().drift)
        repeat(16) { motion.sample(Offset(20f, 0f), 0.01f) }
        assertEquals(target().scaleX, target().scaleY, 0f)
    }

    @Test
    fun sameDragInDpHasTheSameScaleAndOffsetAcrossDensities() {
        val motion = GlassFlexMotion()
        fun at(unit: Float) = motion.target(spec, 44f * unit, 44f * unit, Offset(4f, 8f) * unit, Offset(90f, -2f) * unit, unit)
        val base = at(1f)
        for (unit in listOf(1.5f, 2.625f, 3f, 4f)) {
            val result = at(unit)
            assertEquals(base.scaleX, result.scaleX, 0.0001f)
            assertEquals(base.scaleY, result.scaleY, 0.0001f)
            assertEquals(base.drift.x, result.drift.x / unit, 0.0001f)
            assertEquals(base.drift.y, result.drift.y / unit, 0.0001f)
        }
    }

    @Test
    fun longDragDispersesOnceAndReleaseSettlesAtDifferentRefreshRates() {
        for (hz in listOf(60, 90, 120)) {
            val glow = GlassButtonGlow()
            val dt = 1f / hz
            glow.press(Offset.Zero)
            glow.drag(Offset(50f, 0f))
            repeat(hz) { glow.step(dt, true, false) }
            assertEquals(1f, glow.intensity, 0.001f)
            glow.drag(Offset(51f, 0f))
            glow.drag(Offset(5f, 0f))
            repeat(hz) { glow.step(dt, true, false) }
            assertEquals(1f, glow.matrix, 0.001f)
            assertEquals(0.5f, glow.intensity, 0.001f)
            assertEquals(2f, glow.growth, 0.001f)
            assertEquals(5f, glow.position.x, 0.001f)
            repeat(hz * 2) { glow.step(dt, false, false) }
            assertFalse(glow.step(dt, false, false))
            assertEquals(0f, glow.intensity, 0f)
            assertEquals(0f, glow.matrix, 0f)
            assertEquals(4f, glow.growth, 0f)
        }
    }

    @Test
    fun shortTapRepressAndReducedMotion() {
        val glow = GlassButtonGlow()
        glow.press(Offset.Zero)
        assertTrue(glow.step(0.01f, false, false))
        assertTrue(glow.intensity > 0f)
        glow.step(0.01f, false, false)
        val start = Offset(70f, 12f)
        glow.press(start)
        assertEquals(start, glow.position)
        assertEquals(1f, glow.growth, 0f)
        assertFalse(glow.step(0.01f, true, true))
        assertEquals(1f, glow.intensity, 0f)
        assertFalse(glow.step(0.01f, false, true))
        assertEquals(0f, glow.intensity, 0f)
        assertEquals(1f, glow.growth, 0f)
    }

    @Test
    fun stationaryFingerStopsTheClockEvenAtLargeWindowCoordinates() {
        val glow = GlassButtonGlow()
        glow.press(Offset.Zero)
        val target = Offset(1523.125f, 723.375f)
        glow.drag(target)
        repeat(240) { glow.step(1f / 120, true, false) }
        assertFalse(glow.step(1f / 120, true, false))
        assertEquals(target, glow.position)
        glow.drag(target + Offset(1f, 0f))
        assertTrue(glow.step(1f / 120, true, false))
    }

    @Test
    fun largeButtonsKeepTheLightLocal() {
        assertEquals(1f, GlassButtonGlow.plateWeight(44f, 44f), 0f)
        assertEquals(0f, GlassButtonGlow.plateWeight(330f, 170f), 0f)
        assertEquals(GlassButtonGlow.sigma(160f, 1f), GlassButtonGlow.sigma(500f, 1f), 0f)
        assertTrue(GlassButtonGlow.spotWeight(330f, 170f) < GlassButtonGlow.spotWeight(44f, 44f))
    }
}
