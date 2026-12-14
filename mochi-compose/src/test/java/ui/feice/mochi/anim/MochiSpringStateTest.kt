// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ui.feice.mochi.basic.menu.MenuMorphResponse
import ui.feice.mochi.basic.menu.menuMorphFrame

@RunWith(RobolectricTestRunner::class)
class MochiSpringStateTest {
    private val clock = BroadcastFrameClock()
    private var nanos = 0L

    private fun step(millis: Int = 16) {
        nanos += millis * 1_000_000L
        clock.sendFrame(nanos)
    }

    private fun CoroutineScope.start(block: suspend () -> Unit) =
        launch(Dispatchers.Unconfined + clock, start = CoroutineStart.UNDISPATCHED) { block() }

    @Test
    fun cancellingTheOwnerKeepsPositionAndVelocityForTheNextTarget() = runBlocking {
        val state = MochiSpringState(0f)
        val first = start { state.animateTo(1f) }
        repeat(5) { step() }
        val x = state.value
        val v = state.velocity
        assertTrue(x in 0.1f..0.8f && v > 0f)
        first.cancelAndJoin()
        assertEquals(v, state.velocity, 0f)
        val second = start { state.animateTo(0f) }
        step()
        assertEquals(x, state.value, 0.0001f)
        assertEquals(v, state.velocity, 0.001f)
        step(4)
        assertTrue(state.value > x)
        repeat(80) { step() }
        assertTrue(second.isCompleted)
        assertEquals(0f, state.value, 0f)
        assertEquals(0f, state.velocity, 0f)
        assertFalse(state.isRunning)
    }

    @Test
    fun dragTakesOverAndReleaseUsesUnitsPerSecond() = runBlocking {
        val state = MochiSpringState(0f)
        val opening = start { state.animateTo(1f) }
        repeat(4) { step() }
        state.snapTo(0.4f)
        assertTrue(opening.isCancelled)
        assertEquals(0f, state.velocity, 0f)
        val release = start { state.animateTo(0f, initialVelocity = 2f) }
        step()
        step(4)
        assertTrue(state.value > 0.4f)
        release.cancelAndJoin()
        state.snapTo(0f)
        assertEquals(0f, state.value, 0f)
    }

    @Test
    fun pulseHasOneContinuousCompressionAndReboundAtDifferentRefreshRates() = runBlocking {
        for (dt in listOf(8, 11, 16)) {
            val state = MochiSpringState(1f)
            val job = start { state.pulse(1f, -0.2f) }
            var min = 1f
            var max = 1f
            repeat(1000 / dt) {
                step(dt)
                min = minOf(min, state.value)
                max = maxOf(max, state.value)
            }
            assertTrue(job.isCompleted)
            assertEquals(0.8f, min, 0.004f)
            assertTrue(max in 1.01f..1.04f)
            assertEquals(1f, state.value, 0f)
        }
    }

    @Test
    fun zeroScaleAndReducedMenuMotionNeedNoFrameClock() = runBlocking {
        val state = MochiSpringState(0f)
        val alpha = MochiSpringState(0f)
        withContext(object : MotionDurationScale {
            override val scaleFactor = 0f
        }) {
            state.animateTo(1f, initialVelocity = 20f)
            state.pulse(1f, -0.5f)
        }
        assertEquals(1f, state.value, 0f)
        assertEquals(0f, state.velocity, 0f)
        MenuMorphResponse().animate(state, alpha, expanded = false, reduceMotion = true)
        assertEquals(0f, state.value, 0f)
        assertEquals(0f, alpha.value, 0f)
    }

    @Test
    fun pickerKeepsItsTrayOvershootDelayedCornersAndLaterDropletLift() = runBlocking {
        val tray = MochiSpringState(0f)
        val effects = MochiSpringState(0f)
        val response = MenuMorphResponse()
        val open = start { response.animate(tray, effects, expanded = true, reduceMotion = false) }
        step(8)
        repeat(8) { step(8) }
        assertEquals(0.42f, tray.value, 0.012f)
        assertEquals(0f, response.cornerProgress, 0.01f)
        repeat(4) { step(8) }
        assertTrue(response.openingDip > 0.98f)
        assertTrue(response.cornerProgress in 0.02f..0.20f)
        repeat(18) { step(8) }
        assertEquals(1.027f, tray.value, 0.005f)
        repeat(70) { step(8) }
        assertTrue(open.isCompleted)
        val close = start { response.animate(tray, effects, expanded = false, reduceMotion = false) }
        step(8)
        repeat(9) { step(8) }
        assertTrue(response.closingDip > 0.98f)
        assertTrue(response.dropletLift < 0.3f)
        repeat(13) { step(8) }
        assertEquals(0.248f, tray.value, 0.01f)
        assertTrue(response.closingDip < 0.3f)
        assertTrue(response.dropletLift > 0.98f)
        repeat(90) { step(8) }
        assertTrue(close.isCompleted)
        assertEquals(0f, tray.value, 0f)
        assertEquals(0f, response.dropletLift, 0f)
    }

    @Test
    fun menuReversalsKeepGeometryAndVelocityWhileEffectsStayBounded() = runBlocking {
        val p = MochiSpringState(0f)
        val a = MochiSpringState(0f)
        val anchor = Rect(10f, 10f, 54f, 54f)
        val card = Rect(10f, 10f, 260f, 360f)
        val response = MenuMorphResponse()
        fun frame() = menuMorphFrame(p.value, response, a.value, anchor, card, 30f, 1f)
        fun move(open: Boolean) = start { response.animate(p, a, open, reduceMotion = false) }
        var job = move(true)
        for (open in listOf(false, true, false, true)) {
            repeat(7) { step() }
            val before = frame()
            val speed = p.velocity
            assertTrue(if (open) speed < 0f else speed > 0f)
            job.cancelAndJoin()
            job = move(open)
            step()
            val after = frame()
            assertEquals(before.platter, after.platter)
            assertEquals(before.droplet, after.droplet)
            assertEquals(before.reveal, after.reveal, 0.0001f)
            assertEquals(speed, p.velocity, 0.001f)
        }
        var peak = 0f
        repeat(80) {
            step()
            val f = frame()
            assertTrue(f.reveal in 0f..1f && f.settled in 0f..1f)
            assertTrue(f.radius >= 0f && f.radius <= f.platter.minDimension / 2f)
            peak = maxOf(peak, p.value)
        }
        assertTrue(peak > 1f)
        assertTrue(job.isCompleted)
        assertEquals(card, frame().platter)
    }
}
