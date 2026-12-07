// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.content.Context
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ui.feice.mochi.effect.metaball.LiquidTopologyTracker
import ui.feice.mochi.effect.metaball.computeSaddleDistancePx
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.utils.MochiHapticProfile

@RunWith(RobolectricTestRunner::class)
class LiquidTopologyTrackerTest {

    private val eps = 1e-4f

    @Test
    fun computeSaddleDistancePxMatchesAnalyticalSdfValues() {
        val left = Rect(0f, 0f, 40f, 40f)

        val separated = Rect(60f, 0f, 100f, 40f)
        assertEquals(6f, computeSaddleDistancePx(left, 20f, separated, 20f, fusePx = 16f), eps)
        assertEquals(10f, computeSaddleDistancePx(left, 20f, separated, 20f, fusePx = 0f), eps)
        assertEquals(10f, computeSaddleDistancePx(left, 20f, separated, 20f, fusePx = -8f), eps)

        val geometricTouch = Rect(40f, 0f, 80f, 40f)
        assertEquals(0f, computeSaddleDistancePx(left, 20f, geometricTouch, 20f, fusePx = 0f), eps)
        assertEquals(-5f, computeSaddleDistancePx(left, 20f, geometricTouch, 20f, fusePx = 20f), eps)

        val saddleZeroTouch = Rect(50f, 0f, 90f, 40f)
        assertEquals(0f, computeSaddleDistancePx(left, 20f, saddleZeroTouch, 20f, fusePx = 20f), eps)

        val deepOverlap = Rect(10f, 0f, 50f, 40f)
        assertEquals(-19f, computeSaddleDistancePx(left, 20f, deepOverlap, 20f, fusePx = 16f), eps)
    }

    @Test
    fun initialFrameAndLargeLayoutTeleportsLatchSilentlyWithoutVibrating() {
        val harness = createHapticHarness()
        val tracker = LiquidTopologyTracker(maxItems = 6)
        val density = 2f

        tracker.stepPair(pairIdx = 0, saddlePx = -12f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_000L)
        tracker.stepPair(pairIdx = 1, saddlePx = 24f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_000L)
        assertTrue(harness.recordedConstants.isEmpty())

        tracker.stepPair(pairIdx = 1, saddlePx = -80f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_040L)
        assertTrue(harness.recordedConstants.isEmpty())

        tracker.stepPair(pairIdx = 1, saddlePx = 30f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_080L)
        assertTrue(harness.recordedConstants.isEmpty())
    }

    @Test
    fun coalescePinchOffAndDualThresholdHysteresisPreventChatter() {
        val harness = createHapticHarness()
        val tracker = LiquidTopologyTracker(maxItems = 4)
        val density = 2f

        tracker.stepPair(pairIdx = 0, saddlePx = 8f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_000L)
        assertTrue(harness.recordedConstants.isEmpty())

        tracker.stepPair(pairIdx = 0, saddlePx = -1.0f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_032L)
        assertTrue(harness.recordedConstants.isEmpty())

        tracker.stepPair(pairIdx = 0, saddlePx = -2.4f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_064L)
        assertEquals(listOf(HapticFeedbackConstants.CLOCK_TICK), harness.recordedConstants)

        val jitterWhileBridged = floatArrayOf(-1.8f, 1.0f, 2.8f, -2.5f, 2.9f)
        var t = 1_100L
        for (s in jitterWhileBridged) {
            tracker.stepPair(pairIdx = 0, saddlePx = s, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = t)
            t += 40L
        }
        assertEquals(1, harness.recordedConstants.size)

        tracker.stepPair(pairIdx = 0, saddlePx = 3.4f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = t)
        assertEquals(
            listOf(HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.SEGMENT_TICK),
            harness.recordedConstants,
        )

        val jitterWhileSeparated = floatArrayOf(2.0f, -0.5f, -1.9f, 1.5f)
        for (s in jitterWhileSeparated) {
            t += 40L
            tracker.stepPair(pairIdx = 0, saddlePx = s, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = t)
        }
        assertEquals(2, harness.recordedConstants.size)
    }

    @Test
    fun invalidateItemClearsOnlyPairsInvolvingTargetIndex() {
        val harness = createHapticHarness()
        val tracker = LiquidTopologyTracker(maxItems = 6)
        val density = 2f
        val pair01 = tracker.pairIndex(0, 1)
        val pair02 = tracker.pairIndex(0, 2)
        val pair12 = tracker.pairIndex(1, 2)

        tracker.stepPair(pairIdx = pair01, saddlePx = 12f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_000L)
        tracker.stepPair(pairIdx = pair02, saddlePx = 12f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_000L)
        tracker.stepPair(pairIdx = pair12, saddlePx = 12f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_000L)

        tracker.invalidateItem(index = 1, count = 3)

        tracker.stepPair(pairIdx = pair01, saddlePx = -4f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_040L)
        tracker.stepPair(pairIdx = pair12, saddlePx = -4f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_080L)
        assertTrue(harness.recordedConstants.isEmpty())

        tracker.stepPair(pairIdx = pair02, saddlePx = -4f, dtSec = 0.016f, density = density, haptic = harness.haptic, clockMs = 1_120L)
        assertEquals(listOf(HapticFeedbackConstants.CLOCK_TICK), harness.recordedConstants)
    }

    @Test
    fun neckStretchingEmitsProgressiveFineTicksBeforePinchOffSnap() {
        val observed = ArrayList<MochiHapticEffect>()
        val view = RecordingView(RuntimeEnvironment.getApplication(), ArrayList())
        val spec = MochiHapticSpec(
            profile = MochiHapticProfile.IosLike,
            liquidTension = true,
            backendPolicy = MochiHapticBackend.SystemView,
        )
        val haptic = MochiHaptic(view = view, spec = spec)
        val tracker = LiquidTopologyTracker(maxItems = 4)
        val density = 2f
        MochiHapticRuntime.testEffectObserver = { eff, ok -> if (ok) observed.add(eff) }
        try {
            var clock = 1_000L
            fun step(saddleDp: Float) {
                org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(35))
                clock += 35L
                tracker.stepPair(
                    pairIdx = 0,
                    saddlePx = saddleDp * density,
                    dtSec = 0.035f,
                    density = density,
                    haptic = haptic,
                    clockMs = clock,
                )
            }

            tracker.stepPair(pairIdx = 0, saddlePx = 8f * density, dtSec = 0f, density = density, haptic = haptic, clockMs = clock)
            step(-1.5f)
            assertEquals(
                1,
                observed.count { it is MochiHapticEffect.SoundPaired && it.cue == MochiSoundCue.LiquidCoalesce },
            )
            step(-12.0f)

            val stretchSamplesDp = floatArrayOf(-10.0f, -8.5f, -6.5f, -4.5f, -2.5f, -1.0f, 0.2f, 1.2f)
            for (s in stretchSamplesDp) step(s)

            val stretchEffects = observed.filterIsInstance<MochiHapticEffect.SoundPaired>().filter {
                it.cue == MochiSoundCue.SoftTick || it.cue == MochiSoundCue.Tick
            }
            assertTrue("Expected >= 4 progressive stretch ticks before snap, got $stretchEffects", stretchEffects.size >= 4)
            assertEquals("Early low-tension stretch starts with SoftTick", MochiSoundCue.SoftTick, stretchEffects.first().cue)
            val ticks = stretchEffects.filter { it.cue == MochiSoundCue.Tick }
            assertTrue("Mid/high tension emits escalating Tick effects", ticks.size >= 3)
            for (i in 1 until ticks.size) {
                assertTrue("Stretch tick scale must escalate: ${ticks[i - 1].s} -> ${ticks[i].s}", ticks[i].s > ticks[i - 1].s)
            }

            step(1.8f)
            val last = observed.last()
            assertTrue(
                "Final event at +1.8dp must be LiquidPinchOff, got $last",
                last is MochiHapticEffect.SoundPaired && last.cue == MochiSoundCue.LiquidPinchOff,
            )
        } finally {
            MochiHapticRuntime.testEffectObserver = null
        }
    }

    private class HapticHarness(val recordedConstants: MutableList<Int>, val haptic: MochiHaptic)

    private class RecordingView(context: Context, private val sink: MutableList<Int>) : View(context) {
        override fun isInEditMode(): Boolean = false

        override fun performHapticFeedback(feedbackConstant: Int, flags: Int): Boolean {
            sink.add(feedbackConstant)
            return true
        }
    }

    private fun createHapticHarness(): HapticHarness {
        val sink = ArrayList<Int>()
        val view = RecordingView(RuntimeEnvironment.getApplication(), sink)
        val spec = MochiHapticSpec(
            profile = MochiHapticProfile.Rich,
            liquidTension = true,
            backendPolicy = MochiHapticBackend.SystemView,
        )
        return HapticHarness(sink, MochiHaptic(view = view, spec = spec))
    }
}
