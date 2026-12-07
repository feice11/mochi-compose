// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.app.Activity
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics

@RunWith(RobolectricTestRunner::class)
class MochiHapticSpecAndRoutingTest {

    @After
    fun tearDown() {
        MochiHapticRuntime.testEffectObserver = null
        BackendAndroidComposition.testVibrationEffectObserver = null
        FakeSystemHapticPlayer.createdPlayers.clear()
    }

    @Test
    fun specClampsBoundsGuardsNaNNormalizesInheritAndMatchesPresets() {
        val extremeHigh = MochiHapticSpec(
            profile = MochiHapticProfile.Inherit,
            intensityScale = 9.5f,
            sharpnessBias = 2.0f,
        )
        assertEquals(1.5f, extremeHigh.clampedIntensity, 0f)
        assertEquals(0.5f, extremeHigh.clampedSharpnessBias, 0f)
        assertEquals(MochiHapticProfile.IosLike, extremeHigh.effectiveProfile)

        val extremeLow = MochiHapticSpec(
            intensityScale = -1.0f,
            sharpnessBias = -3.0f,
        )
        assertEquals(0.2f, extremeLow.clampedIntensity, 0f)
        assertEquals(-0.5f, extremeLow.clampedSharpnessBias, 0f)

        val nanSpec = MochiHapticSpec(
            intensityScale = Float.NaN,
            sharpnessBias = Float.POSITIVE_INFINITY,
        )
        assertEquals(1.0f, nanSpec.clampedIntensity, 0f)
        assertEquals(0.0f, nanSpec.clampedSharpnessBias, 0f)

        val clampedTwin = MochiHapticSpec(
            profile = MochiHapticProfile.Inherit,
            intensityScale = 1.5f,
            sharpnessBias = 0.5f,
        )
        assertEquals(extremeHigh, clampedTwin)
        assertEquals(extremeHigh.hashCode(), clampedTwin.hashCode())

        val copied = MochiHapticSpec.Default.copy(
            profile = MochiHapticProfile.Rich,
            continuousTexture = true,
        )
        assertEquals(MochiHapticSpec.Rich, copied)
        assertNotEquals(MochiHapticSpec.Default, copied)

        assertEquals(MochiHapticProfile.IosLike, MochiHapticSpec.Default.effectiveProfile)
        assertTrue(MochiHapticSpec.Default.liquidTension)
        assertFalse(MochiHapticSpec.Default.continuousTexture)

        assertEquals(MochiHapticProfile.Rich, MochiHapticSpec.Rich.effectiveProfile)
        assertTrue(MochiHapticSpec.Rich.continuousTexture)

        assertEquals(1.08f, MochiHapticSpec.Mechanical.clampedIntensity, 1e-4f)
        assertEquals(0.20f, MochiHapticSpec.Mechanical.clampedSharpnessBias, 1e-4f)

        assertEquals(0.72f, MochiHapticSpec.Gentle.clampedIntensity, 1e-4f)
        assertEquals(-0.18f, MochiHapticSpec.Gentle.clampedSharpnessBias, 1e-4f)

        assertEquals(MochiHapticProfile.Off, MochiHapticSpec.Off.effectiveProfile)
        assertFalse(MochiHapticSpec.Off.liquidTension)
        assertFalse(MochiHapticSpec.Off.continuousTexture)
    }

    @Test
    fun parameterizedEffectsClampInputsAndCustomEnvelopeValidatesTerminalZero() {
        val tick = MochiHapticEffect.Tick(velocity = 3.0f, sharpness = -2.0f)
        assertEquals(1.0f, tick.v, 0f)
        assertEquals(0.0f, tick.s, 0f)
        assertEquals(MochiHapticEffect.Tick(1.0f, 0.0f), tick)

        val nanTick = MochiHapticEffect.Tick(velocity = Float.NaN, sharpness = Float.NaN)
        assertEquals(0.45f, nanTick.v, 1e-4f)
        assertEquals(0.52f, nanTick.s, 1e-4f)

        assertEquals(1.0f, MochiHapticEffect.Boundary(5f).v, 0f)
        assertEquals(0.5f, MochiHapticEffect.Boundary(Float.NaN).v, 0f)

        assertEquals(0.0f, MochiHapticEffect.LiquidCoalesce(-1f).v, 0f)
        assertEquals(1.0f, MochiHapticEffect.LiquidPinchOff(4f).v, 0f)
        assertEquals(0.5f, MochiHapticEffect.OverscrollBounce(Float.NaN).v, 0f)

        assertEquals(80, MochiHapticEffect.LongPressCharge(10).clampedDurationMillis)
        assertEquals(2000, MochiHapticEffect.LongPressCharge(9000).clampedDurationMillis)
        assertEquals(MochiHapticEffect.LongPressCharge(80), MochiHapticEffect.LongPressCharge(20))

        val tex = MochiHapticEffect.ContinuousTexture(intensity = Float.NaN, sharpness = 2f)
        assertEquals(0f, tex.i, 0f)
        assertEquals(1f, tex.s, 0f)

        val customHe = MochiHapticEffect.CustomHe(heJson = "{}", amplitude = 999, freqOffset = -120)
        assertEquals(255, customHe.clampedAmplitude)
        assertEquals(-50, customHe.clampedFreqOffset)

        val validEnv = MochiHapticEffect.CustomEnvelope(
            initialSharpness = 0.5f,
            controlPoints = persistentListOf(
                MochiEnvelopePoint(intensity = 0.8f, sharpness = 0.6f, durationMillis = 16L),
                MochiEnvelopePoint(intensity = 0.0f, sharpness = 0.4f, durationMillis = 14L),
            ),
        )
        assertEquals(2, validEnv.controlPoints.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun customEnvelopeRejectsNonZeroFinalPoint() {
        MochiHapticEffect.CustomEnvelope(
            initialSharpness = 0.5f,
            controlPoints = persistentListOf(
                MochiEnvelopePoint(intensity = 0.4f, sharpness = 0.5f, durationMillis = 20L),
            ),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun customEnvelopeRejectsEmptyControlPoints() {
        MochiHapticEffect.CustomEnvelope(
            initialSharpness = 0.5f,
            controlPoints = persistentListOf(),
        )
    }

    @Test
    fun tapOpenStaysSilentInIosLikeAndDispatchesTapOnlyInRichWhileSelectionAndLightAlwaysFire() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val hostView = RecordingView(activity)
        activity.setContentView(hostView)

        val observed = mutableListOf<Pair<MochiHapticEffect, Boolean>>()
        MochiHapticRuntime.testEffectObserver = { effect, handled ->
            observed.add(effect to handled)
        }

        // Default (IosLike), Gentle, and Mechanical keep ordinary tapOpen() silent
        for (spec in listOf(MochiHapticSpec.Default, MochiHapticSpec.Gentle, MochiHapticSpec.Mechanical)) {
            observed.clear()
            MochiHaptic.resolve(hostView, spec).tapOpen()
            assertTrue("Expected tapOpen() silent for profile=${spec.effectiveProfile}", observed.isEmpty())
        }

        // Rich profile enables subtle Tap on ordinary buttons/rows
        observed.clear()
        MochiHaptic.resolve(hostView, MochiHapticSpec.Rich).tapOpen()
        assertEquals(listOf(MochiHapticEffect.Tap to true), observed)

        // Selection and LightClick fire cleanly in Default (IosLike)
        observed.clear()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(10))
        val compatHaptics = MochiHaptics(MochiHaptic.resolve(hostView, MochiHapticSpec.Default))
        compatHaptics.tapOpen()
        compatHaptics.selection()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(5))
        compatHaptics.lightClick()
        assertEquals(
            listOf(MochiHapticEffect.Selection to true, MochiHapticEffect.LightClick to true),
            observed,
        )

        // Off profile stays completely silent across all cues
        observed.clear()
        MochiHaptic.resolve(hostView, MochiHapticSpec.Off).selection()
        MochiHaptic.resolve(hostView, MochiHapticSpec.Off).lightClick()
        assertTrue(observed.isEmpty())
    }

    @Test
    fun richTapSystemHapticPlayerIsExcludedFromAutoRouteWhileAppSdkIsEligible() {
        val context: Context = RuntimeEnvironment.getApplication()
        val systemRichTap = createSystemHapticPlayerRichTap()
        val sdkHolder = FakeAppRichTapSdk()
        val appSdkRichTap = createAppSdkRichTap(sdkHolder)

        assertFalse(systemRichTap.isAutoRouteEligible)
        assertTrue(appSdkRichTap.isAutoRouteEligible)

        val comp = createTestComposition(hasVibratePermission = true, supportedMask = 0, hasAmplitudeControl = false)
        val xiaomi = createTestBackendXiaomi(isXiaomi = false, hasLinearMotor = false)

        val systemRuntime = MochiHapticRuntime(
            appContext = context,
            xiaomi = xiaomi,
            richTap = systemRichTap,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = comp,
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )
        assertFalse(systemRuntime.hasRichDynamicBackend)

        // Under Auto and XiaomiCrisp, non-whitelisted SystemHapticPlayer must NOT be invoked
        FakeSystemHapticPlayer.createdPlayers.clear()
        assertNull(systemRuntime.executeBackendChain(MochiHapticEffect.Click, MochiHapticSpec.Default))
        assertNull(
            systemRuntime.executeBackendChain(
                MochiHapticEffect.Click,
                MochiHapticSpec(backendPolicy = MochiHapticBackend.XiaomiCrisp),
            ),
        )
        assertTrue(FakeSystemHapticPlayer.createdPlayers.isEmpty())

        // Explicit MochiHapticBackend.RichTap invokes SystemHapticPlayer, clamps negative freq >= 0,
        // and does NOT cancel a previous one-shot when loopRunning == false
        val explicitRichTapSpec = MochiHapticSpec(backendPolicy = MochiHapticBackend.RichTap)
        assertEquals("RichTap", systemRuntime.executeBackendChain(MochiHapticEffect.LowTick, explicitRichTapSpec))
        assertEquals(1, FakeSystemHapticPlayer.createdPlayers.size)
        val firstPlayer = FakeSystemHapticPlayer.createdPlayers[0]
        assertEquals(1, firstPlayer.startCalls)
        assertEquals(0, firstPlayer.lastFreq) // LowTick has -10 freqOffset -> clamped to 0
        assertEquals(0, firstPlayer.stopCalls)

        assertEquals("RichTap", systemRuntime.executeBackendChain(MochiHapticEffect.LightClick, explicitRichTapSpec))
        assertEquals(2, FakeSystemHapticPlayer.createdPlayers.size)
        assertEquals("Previous one-shot must not be stopped asynchronously", 0, firstPlayer.stopCalls)

        // Host-integrated AppRichTapSdk IS eligible under Auto
        val sdkRuntime = MochiHapticRuntime(
            appContext = context,
            xiaomi = xiaomi,
            richTap = appSdkRichTap,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = comp,
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )
        assertTrue(sdkRuntime.hasRichDynamicBackend)
        assertEquals("RichTap", sdkRuntime.executeBackendChain(MochiHapticEffect.LightClick, MochiHapticSpec.Default))
        assertEquals(1, sdkHolder.playCalls)
    }

    @Test
    fun throttledXiaomiFailureDoesNotPoisonMainViewFallbackWithin14ms() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        // Reject MIUI 0x1000000x constants, accept standard HapticFeedbackConstants
        val hostView = RecordingView(activity) { constant -> constant < 0x10000000 }
        activity.setContentView(hostView)

        val runtime = MochiHapticRuntime(
            appContext = activity.applicationContext,
            xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true),
            richTap = null,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = createTestComposition(hasVibratePermission = false, supportedMask = 0),
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )

        val observed = mutableListOf<Pair<MochiHapticEffect, Boolean>>()
        MochiHapticRuntime.testEffectObserver = { eff, ok -> observed.add(eff to ok) }

        // LowTick has RANK_TICK: Xiaomi perform returns false, fallback to dispatchOnMainView must NOT be throttled!
        runtime.dispatch(hostView, MochiHapticEffect.LowTick, MochiHapticSpec.Default)
        assertEquals(listOf(MochiHapticEffect.LowTick to true), observed)
        assertEquals(
            listOf(0x10000004, HapticFeedbackConstants.CLOCK_TICK),
            hostView.performedConstants,
        )

        // Now dispatch a second LowTick immediately (< 10ms): since CLOCK_TICK succeeded, this burst tick IS coalesced
        hostView.performedConstants.clear()
        runtime.dispatch(hostView, MochiHapticEffect.LowTick, MochiHapticSpec.Default)
        assertTrue("Immediate duplicate tick within 10ms should be coalesced", hostView.performedConstants.isEmpty())
    }

    @Test
    fun detachedPopupViewFallsBackToLastAttachedRootViewAndClearsPendingStop() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val attachedRootView = RecordingView(activity)
        activity.setContentView(attachedRootView)
        assertTrue(attachedRootView.isAttachedToWindow)

        val detachedPopupView = RecordingView(activity)
        assertFalse(detachedPopupView.isAttachedToWindow)

        val runtime = MochiHapticRuntime(
            appContext = activity.applicationContext,
            xiaomi = createTestBackendXiaomi(isXiaomi = false, hasLinearMotor = false),
            richTap = null,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = createTestComposition(hasVibratePermission = false, supportedMask = 0),
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )

        // Record attached root view via initial interaction, then simulate gesture-end cancelAll()
        runtime.dispatch(attachedRootView, MochiHapticEffect.Click, MochiHapticSpec.Default)
        runtime.cancelAll()
        assertTrue(runtime.hasPendingStopForTesting())
        attachedRootView.performedConstants.clear()

        // Dismissing popup click passes detachedPopupView: must clear stopRequested and vibrate via attachedRootView
        assertSame(attachedRootView, runtime.resolveAttachedView(detachedPopupView))
        runtime.dispatch(detachedPopupView, MochiHapticEffect.LightClick, MochiHapticSpec.Default)

        assertFalse(runtime.hasPendingStopForTesting())
        assertTrue(detachedPopupView.performedConstants.isEmpty())
        assertEquals(listOf(HapticFeedbackConstants.CONTEXT_CLICK), attachedRootView.performedConstants)
    }

    @Test
    fun detectMeizuOrFlymeResolveStandardConstantsAndPredefinedSupportCheck() {
        assertTrue(BackendAndroidComposition.detectMeizuOrFlyme(manufacturer = "Meizu", brand = "generic", display = "test"))
        assertTrue(BackendAndroidComposition.detectMeizuOrFlyme(manufacturer = "unknown", brand = "meizu", display = "test"))
        assertTrue(BackendAndroidComposition.detectMeizuOrFlyme(manufacturer = "unknown", brand = "unknown", display = "Flyme 10.5.0.0A"))
        assertFalse(BackendAndroidComposition.detectMeizuOrFlyme(manufacturer = "Google", brand = "google", display = "AP4A.250105.002"))

        // LightClick and Click map to crisp single-pulse constants; Tick maps strong->SEGMENT_TICK, light->SEGMENT_FREQUENT_TICK
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.LightClick),
        )
        assertEquals(
            HapticFeedbackConstants.CLOCK_TICK,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.MicroTick),
        )
        assertEquals(
            HapticFeedbackConstants.SEGMENT_TICK,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.Tick(velocity = 0.7f)),
        )
        assertEquals(
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.Tick(velocity = 0.2f)),
        )
        assertEquals(
            HapticFeedbackConstants.CONTEXT_CLICK,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.Click),
        )
        assertEquals(
            HapticFeedbackConstants.CONFIRM,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.Success),
        )
        assertEquals(
            HapticFeedbackConstants.TOGGLE_ON,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.ToggleOn),
        )
        assertEquals(
            HapticFeedbackConstants.TOGGLE_OFF,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.ToggleOff),
        )
        assertEquals(
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.ThresholdActivate),
        )
        assertEquals(
            HapticFeedbackConstants.REJECT,
            BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.Error),
        )
        assertNull(BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.LongPressCharge(360)))
        assertNull(BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.OverscrollBounce(0.6f)))
        assertNull(BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.Heartbeat))
        assertNull(BackendAndroidComposition.resolveStandardViewConstant(MochiHapticEffect.ContinuousTexture(0.5f)))

        // VIBRATION_EFFECT_SUPPORT_UNKNOWN (0) and SUPPORT_NO (2) MUST return false; ONLY SUPPORT_YES (1) returns true
        assertFalse(BackendAndroidComposition.isEffectSupportResultAccepted(Vibrator.VIBRATION_EFFECT_SUPPORT_UNKNOWN))
        assertFalse(BackendAndroidComposition.isEffectSupportResultAccepted(Vibrator.VIBRATION_EFFECT_SUPPORT_NO))
        assertTrue(BackendAndroidComposition.isEffectSupportResultAccepted(Vibrator.VIBRATION_EFFECT_SUPPORT_YES))

        val context: Context = RuntimeEnvironment.getApplication()

        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        assertEquals(Vibrator.VIBRATION_EFFECT_SUPPORT_UNKNOWN, vibrator.areAllEffectsSupported(VibrationEffect.EFFECT_CLICK))
        assertFalse(BackendAndroidComposition.isPredefinedEffectSupported(vibrator, VibrationEffect.EFFECT_CLICK))

        // Verify delicate, multi-dimensional Composition sequences, non-zero inter-primitive pauses, and AmplitudeWaveform fallback
        val allPrimitivesMask = (1..8).fold(0) { acc, id -> acc or (1 shl id) }
        val comp = createTestComposition(hasVibratePermission = true, supportedMask = allPrimitivesMask)
        val microStep = comp.resolveCompositionSteps(MochiHapticEffect.MicroTick, MochiHapticSpec.Default).single()
        assertEquals(BackendAndroidComposition.ID_LOW_TICK, microStep.primitiveId)
        assertEquals(0.14f, microStep.scale, 1e-4f)

        val selectionStep = comp.resolveCompositionSteps(MochiHapticEffect.Selection, MochiHapticSpec.Default).single()
        assertEquals(BackendAndroidComposition.ID_TICK, selectionStep.primitiveId)
        assertEquals(0.22f, selectionStep.scale, 1e-4f)

        val lightClickStep = comp.resolveCompositionSteps(MochiHapticEffect.LightClick, MochiHapticSpec.Default).single()
        assertEquals(BackendAndroidComposition.ID_LOW_TICK, lightClickStep.primitiveId)
        assertEquals(0.20f, lightClickStep.scale, 1e-4f)

        val toggleOnSteps = comp.resolveCompositionSteps(MochiHapticEffect.ToggleOn, MochiHapticSpec.Default)
        assertEquals(
            listOf(BackendAndroidComposition.ID_LOW_TICK, BackendAndroidComposition.ID_CLICK),
            toggleOnSteps.map { it.primitiveId },
        )
        assertTrue("Multi-primitive ToggleOn must keep real pause >= 10ms", toggleOnSteps[1].pauseMillis >= 10)

        val toggleOffSteps = comp.resolveCompositionSteps(MochiHapticEffect.ToggleOff, MochiHapticSpec.Default)
        assertEquals(
            listOf(BackendAndroidComposition.ID_TICK, BackendAndroidComposition.ID_LOW_TICK),
            toggleOffSteps.map { it.primitiveId },
        )
        assertTrue("Multi-primitive ToggleOff must keep real pause >= 10ms", toggleOffSteps[1].pauseMillis >= 10)

        val coalesceSteps = comp.resolveCompositionSteps(MochiHapticEffect.LiquidCoalesce(0.6f), MochiHapticSpec.Default)
        assertEquals(listOf(BackendAndroidComposition.ID_THUD), coalesceSteps.map { it.primitiveId })

        val pinchOffSteps = comp.resolveCompositionSteps(MochiHapticEffect.LiquidPinchOff(0.6f), MochiHapticSpec.Default)
        assertEquals(
            listOf(BackendAndroidComposition.ID_LOW_TICK, BackendAndroidComposition.ID_TICK),
            pinchOffSteps.map { it.primitiveId },
        )

        val destructiveSteps = comp.resolveCompositionSteps(MochiHapticEffect.Destructive, MochiHapticSpec.Default)
        assertEquals(
            listOf(BackendAndroidComposition.ID_CLICK, BackendAndroidComposition.ID_THUD),
            destructiveSteps.map { it.primitiveId },
        )

        // When only CLICK + TICK are supported on an amplitude-capable motor, THUD/QUICK_FALL recipes MUST NOT
        // collapse into harsh CLICK compositions; instead they yield to Tier 2 AmplitudeWaveform!
        val clickAndTickOnly = (1 shl BackendAndroidComposition.ID_CLICK) or (1 shl BackendAndroidComposition.ID_TICK)
        val limitedComp = createTestComposition(hasVibratePermission = true, supportedMask = clickAndTickOnly, hasAmplitudeControl = true)
        assertTrue(limitedComp.resolveCompositionSteps(MochiHapticEffect.LiquidCoalesce(0.5f), MochiHapticSpec.Default).isEmpty())
        assertTrue(limitedComp.resolveCompositionSteps(MochiHapticEffect.Destructive, MochiHapticSpec.Default).isEmpty())
        val fallbackWave = limitedComp.buildHardwareEffectForInspection(MochiHapticEffect.Destructive, MochiHapticSpec.Default)
        assertNotEquals(null, fallbackWave)

        // EFFECT_HEAVY_CLICK is strictly reserved for HeavyClick and Destructive — never ThresholdActivate, LongPressPop, or Boundary
        assertNotEquals(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            comp.predefinedFor(MochiHapticEffect.ThresholdActivate),
        )
        assertNotEquals(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            comp.predefinedFor(MochiHapticEffect.LongPressPop),
        )
        assertNotEquals(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            comp.predefinedFor(MochiHapticEffect.Boundary(0.95f)),
        )

        // Verify resonant sweep clamping [0.78 * f0, 1.22 * f0]
        assertEquals(132.6f, BackendAndroid16Envelope.clampResonantFrequencyHz(170f, 50f, 300f, 0.58f), 0.1f)
        assertEquals(207.4f, BackendAndroid16Envelope.clampResonantFrequencyHz(170f, 50f, 300f, 1.40f), 0.1f)
    }

    @Test
    fun backendXiaomiPrefersDirectCrispForSinglePulseEffectsYieldsMultiPulseToCompositionAndHandlesFallback() {
        assertEquals(true to false, BackendXiaomi.classifyMotorProperty("linear"))
        assertEquals(true to false, BackendXiaomi.classifyMotorProperty("zlinear"))
        assertEquals(true to false, BackendXiaomi.classifyMotorProperty("xlinear"))
        assertEquals(true to false, BackendXiaomi.classifyMotorProperty("elinear"))
        assertEquals(false to true, BackendXiaomi.classifyMotorProperty("rotor"))
        assertEquals(false to true, BackendXiaomi.classifyMotorProperty("normal"))
        assertEquals(false to false, BackendXiaomi.classifyMotorProperty(""))

        val xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true, v2Verified = true, extVerified = true)
        assertTrue(xiaomi.isCrispAvailable)

        val defaultSpec = MochiHapticSpec.Default

        // Single-pulse crisp cues use verified Xiaomi native constants directly under Auto
        val singlePulseEffects = listOf(
            MochiHapticEffect.Tap,
            MochiHapticEffect.Selection,
            MochiHapticEffect.MicroTick,
            MochiHapticEffect.LowTick,
            MochiHapticEffect.LightClick,
            MochiHapticEffect.Click,
            MochiHapticEffect.ThresholdDeactivate,
            MochiHapticEffect.DetentSnap,
            MochiHapticEffect.DetentPullOut,
            MochiHapticEffect.LiquidCoalesce(0.5f),
            MochiHapticEffect.Tick(velocity = 0.6f, sharpness = 0.5f),
            MochiHapticEffect.Boundary(impactVelocity = 0.8f),
        )
        for (effect in singlePulseEffects) {
            assertTrue(
                "Expected single-pulse $effect to use verified Xiaomi crisp directly under Auto",
                xiaomi.shouldPreferDirectCrisp(effect, defaultSpec, canComposeHardware = true, systemTouchEnabled = true),
            )
            assertFalse(
                "Expected $effect to yield to scaled hardware when custom intensityScale = 0.4f is requested",
                xiaomi.shouldPreferDirectCrisp(effect, defaultSpec.copy(intensityScale = 0.4f), canComposeHardware = true),
            )
        }
        assertEquals(0x10000008, xiaomi.resolveFallbackConstant(MochiHapticEffect.Selection))
        assertEquals(0x10000002, xiaomi.resolveFallbackConstant(MochiHapticEffect.LightClick))

        // Multi-pulse rhythmic cues MUST return UNSUPPORTED (-1) so they preserve multi-note Composition rhythm
        val multiPulseEffects = listOf(
            MochiHapticEffect.ToggleOn,
            MochiHapticEffect.ToggleOff,
            MochiHapticEffect.ThresholdActivate,
            MochiHapticEffect.LiquidPinchOff(0.6f),
            MochiHapticEffect.DragPickup,
            MochiHapticEffect.DragDrop,
            MochiHapticEffect.LongPressPop,
            MochiHapticEffect.Success,
            MochiHapticEffect.Warning,
            MochiHapticEffect.Error,
            MochiHapticEffect.Destructive,
            MochiSoundHaptics.effectFor(ui.feice.mochi.sound.MochiSoundCue.ToggleOn),
            MochiSoundHaptics.effectFor(ui.feice.mochi.sound.MochiSoundCue.Success),
            MochiSoundHaptics.effectFor(ui.feice.mochi.sound.MochiSoundCue.Error),
        )
        for (effect in multiPulseEffects) {
            assertEquals(
                "Expected multi-pulse $effect to yield to Composition (-1)",
                BackendXiaomi.UNSUPPORTED,
                xiaomi.resolveFallbackConstant(effect),
            )
        }

        // Unverified MIUI extension constants yield immediately to Composition when hardware primitives exist
        val unverifiedExtXiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true, v2Verified = false, extVerified = false)
        assertFalse(
            unverifiedExtXiaomi.shouldPreferDirectCrisp(
                MochiHapticEffect.Selection,
                defaultSpec,
                canComposeHardware = true,
                systemTouchEnabled = true,
            ),
        )
        assertEquals(0x10000007, unverifiedExtXiaomi.resolveFallbackConstant(MochiHapticEffect.DetentSnap))
        assertEquals(0x1000000B, unverifiedExtXiaomi.resolveFallbackConstant(MochiHapticEffect.ThresholdDeactivate))

        val ignoreSys = defaultSpec.copy(respectSystemSettings = false)
        assertFalse(
            xiaomi.shouldPreferDirectCrisp(MochiHapticEffect.Click, ignoreSys, canComposeHardware = true, systemTouchEnabled = false),
        )
        assertTrue(
            xiaomi.shouldPreferDirectCrisp(MochiHapticEffect.Click, ignoreSys, canComposeHardware = true, systemTouchEnabled = true),
        )

        assertNotEquals(0x10000009, unverifiedExtXiaomi.resolveFallbackConstant(MochiHapticEffect.HeavyClick))
        assertNotEquals(0x10000009, unverifiedExtXiaomi.resolveFallbackConstant(MochiHapticEffect.LongPressPop))
        assertNotEquals(0x10000009, unverifiedExtXiaomi.resolveFallbackConstant(MochiHapticEffect.Destructive))

        val rotorXiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = false, isExplicitRotor = true)
        assertFalse(rotorXiaomi.isCrispAvailable)
        assertFalse(rotorXiaomi.shouldPreferDirectCrisp(MochiHapticEffect.Click, defaultSpec))
        val predefinedComp = createTestComposition(
            hasVibratePermission = true,
            supportedMask = 0,
            hasAmplitudeControl = true,
            supportsPredefinedClickAndTick = true,
        )
        assertFalse(
            MochiHapticRuntime.computeHasLinearActuator(
                xm = rotorXiaomi,
                rt = null,
                env16 = BackendAndroid16Envelope.Unsupported,
                comp = predefinedComp,
                sdkInt = 34,
            ),
        )
        assertTrue(
            MochiHapticRuntime.computeHasLinearActuator(
                xm = createTestBackendXiaomi(isXiaomi = false, hasLinearMotor = false, isExplicitRotor = false),
                rt = null,
                env16 = BackendAndroid16Envelope.Unsupported,
                comp = predefinedComp,
                sdkInt = 34,
            ),
        )
    }

    @Test
    fun xiaomiUnverifiedUnsupportedPopupOrRejectedConstantImmediatelyFallsBackToHardwareComposition() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        org.robolectric.Shadows.shadowOf(activity.application).grantPermissions(android.Manifest.permission.VIBRATE)

        @Suppress("DEPRECATION")
        val vibrator = activity.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        org.robolectric.Shadows.shadowOf(vibrator).setHasVibrator(true)
        org.robolectric.Shadows.shadowOf(vibrator).setHasAmplitudeControl(true)

        val allPrimitivesMask = (1..8).fold(0) { acc, id -> acc or (1 shl id) }
        val hwComp = BackendAndroidComposition(
            vibrator = vibrator,
            vibratorManager = null,
            hasVibrator = true,
            hasVibratePermission = true,
            hasAmplitudeControl = true,
            isMeizuOrFlyme = false,
            supportedMask = allPrimitivesMask,
            primitiveDurationsMs = IntArray(9) { 10 },
            supportsPredefinedClickAndTick = true,
        )

        val emittedComposition = java.util.concurrent.CopyOnWriteArrayList<Pair<MochiHapticEffect, String>>()
        BackendAndroidComposition.testVibrationEffectObserver = { eff, channel, _ ->
            emittedComposition.add(eff to channel)
        }

        // Case 1: extVerified = false -> bypasses MIUI View constants and emits Composition directly
        val hostView = RecordingView(activity) { true }
        activity.setContentView(hostView)
        val unverifiedRuntime = MochiHapticRuntime(
            appContext = activity.applicationContext,
            xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true, extVerified = false),
            richTap = null,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = hwComp,
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = true,
        )
        val spec = MochiHapticSpec.Default.copy(respectSystemSettings = false)
        try {
            unverifiedRuntime.dispatch(hostView, MochiHapticEffect.Selection, spec)
            awaitCondition { emittedComposition.size >= 1 }
            assertEquals(MochiHapticEffect.Selection to "Composition", emittedComposition.last())
            assertTrue("Unverified MIUI constants must not call View.performHapticFeedback", hostView.performedConstants.isEmpty())
        } finally {
            unverifiedRuntime.shutdownForTesting()
        }

        // Case 2: PopupLayout view, multi-pulse cue (Success), and rejected MIUI constant -> ALL fall back to Composition!
        val rejectingHostView = RecordingView(activity) { c -> c < 0x10000000 }
        activity.setContentView(rejectingHostView)
        val popupView = TestPopupLayout(activity, attached = true) { true }
        val verifiedRuntime = MochiHapticRuntime(
            appContext = activity.applicationContext,
            xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true, extVerified = true),
            richTap = null,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = hwComp,
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = true,
        )
        try {
            emittedComposition.clear()
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
            verifiedRuntime.dispatch(popupView, MochiHapticEffect.Selection, spec)
            awaitCondition { emittedComposition.size >= 1 }
            assertEquals(MochiHapticEffect.Selection to "Composition", emittedComposition.last())

            emittedComposition.clear()
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
            verifiedRuntime.dispatch(rejectingHostView, MochiSoundHaptics.effectFor(ui.feice.mochi.sound.MochiSoundCue.Success), spec)
            awaitCondition { emittedComposition.size >= 1 }
            assertEquals("Composition", emittedComposition.last().second)

            emittedComposition.clear()
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
            verifiedRuntime.dispatch(rejectingHostView, MochiHapticEffect.LightClick, spec)
            awaitCondition { emittedComposition.size >= 1 }
            assertEquals(MochiHapticEffect.LightClick to "Composition", emittedComposition.last())
        } finally {
            verifiedRuntime.shutdownForTesting()
        }
    }

    @Test
    fun continuousTextureModulationDispatchesCompositionMicroGrainsOnLinearMotorsWithoutSelfCancellation() {
        val context = RuntimeEnvironment.getApplication()
        org.robolectric.Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.VIBRATE)

        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        org.robolectric.Shadows.shadowOf(vibrator).setHasVibrator(true)
        org.robolectric.Shadows.shadowOf(vibrator).setHasAmplitudeControl(true)

        val allPrimitivesMask = (1..8).fold(0) { acc, id -> acc or (1 shl id) }
        val hwComp = BackendAndroidComposition(
            vibrator = vibrator,
            vibratorManager = null,
            hasVibrator = true,
            hasVibratePermission = true,
            hasAmplitudeControl = true,
            isMeizuOrFlyme = false,
            supportedMask = allPrimitivesMask,
            primitiveDurationsMs = IntArray(9) { 10 },
            supportsPredefinedClickAndTick = true,
        )
        val runtime = MochiHapticRuntime(
            appContext = context,
            xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true),
            richTap = null,
            envelope16 = BackendAndroid16Envelope(
                supported = true,
                minFrequencyHz = 50f,
                maxFrequencyHz = 300f,
                maxAccelerationGs = 2.0f,
                resonantFrequencyHz = 170f,
                qFactor = 8f,
                minControlPointDurationMillis = 20L,
                maxControlPointDurationMillis = 1000L,
                maxControlPoints = 16,
            ),
            composition = hwComp,
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )

        val emitted = ArrayList<Pair<MochiHapticEffect, String>>()
        BackendAndroidComposition.testVibrationEffectObserver = { eff, channel, _ ->
            emitted.add(eff to channel)
        }

        val spec = MochiHapticSpec.Default.copy(respectSystemSettings = false)
        runtime.processModulationOnWorker(
            MochiHapticRuntime.PendingModulation(intensity = 0.65f, sharpness = 0.75f, spec = spec, updateNanos = 1L),
        )
        assertEquals(1, emitted.size)
        assertEquals("Composition", emitted.first().second)
        assertTrue(emitted.first().first is MochiHapticEffect.ContinuousTexture)
    }

    private fun awaitCondition(timeoutMs: Long = 1_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10L)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    @Test
    fun viewFallbackChainNeverDegradesToVirtualKeyOrLongPressAndStepsThroughCrispConstants() {
        val allEffects = listOf(
            MochiHapticEffect.MicroTick,
            MochiHapticEffect.Tick(0.25f, 0.5f),
            MochiHapticEffect.Tick(0.75f, 0.6f),
            MochiHapticEffect.LowTick,
            MochiHapticEffect.LightClick,
            MochiHapticEffect.Click,
            MochiHapticEffect.HeavyClick,
            MochiHapticEffect.Boundary(0.8f),
            MochiHapticEffect.ToggleOn,
            MochiHapticEffect.ToggleOff,
            MochiHapticEffect.ThresholdActivate,
            MochiHapticEffect.ThresholdDeactivate,
            MochiHapticEffect.DetentSnap,
            MochiHapticEffect.DetentPullOut,
            MochiHapticEffect.LiquidCoalesce(0.5f),
            MochiHapticEffect.LiquidPinchOff(0.5f),
            MochiHapticEffect.LongPressPop,
            MochiHapticEffect.DragPickup,
            MochiHapticEffect.DragDrop,
            MochiHapticEffect.Success,
            MochiHapticEffect.Warning,
            MochiHapticEffect.Error,
            MochiHapticEffect.Destructive,
            MochiHapticEffect.CustomHe("{}"),
        )
        for (sdk in intArrayOf(28, 31, 35)) {
            for (effect in allEffects) {
                val chain = BackendAndroidComposition.resolveViewFallbackChain(effect, sdk).toList()
                assertTrue("Expected non-empty crisp chain for $effect at SDK $sdk", chain.isNotEmpty())
                assertFalse(
                    "VIRTUAL_KEY must never appear in fallback chain for $effect at SDK $sdk: $chain",
                    HapticFeedbackConstants.VIRTUAL_KEY in chain,
                )
                assertFalse(
                    "LONG_PRESS must never appear in fallback chain for $effect at SDK $sdk: $chain",
                    HapticFeedbackConstants.LONG_PRESS in chain,
                )
            }
        }

        // Simulate an OEM ROM that did not map API 34 constants (21..27), only accepting legacy crisp constants <= 17
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val romView = RecordingView(activity) { c -> c !in 21..27 }
        activity.setContentView(romView)
        val comp = createTestComposition(hasVibratePermission = false, supportedMask = 0)

        assertTrue(comp.performViewFallbackOnMainThread(romView, MochiHapticEffect.Tick(0.7f, 0.5f)))
        assertEquals(
            listOf(
                HapticFeedbackConstants.SEGMENT_TICK,
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
                HapticFeedbackConstants.TEXT_HANDLE_MOVE,
            ),
            romView.performedConstants,
        )

        romView.performedConstants.clear()
        assertTrue(comp.performViewFallbackOnMainThread(romView, MochiHapticEffect.ToggleOn))
        assertEquals(
            listOf(HapticFeedbackConstants.TOGGLE_ON, HapticFeedbackConstants.CONTEXT_CLICK),
            romView.performedConstants,
        )
    }

    @Test
    fun popupSubWindowFailureRetriesOnHostActivityViewWithoutLosingXiaomiCrisp() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val hostActivityView = RecordingView(activity) { true }
        activity.setContentView(hostActivityView)

        // Sub-window PopupLayout attached to window but rejecting performHapticFeedback (common on MIUI/OEM non-focusable popups)
        val popupView = TestPopupLayout(activity, attached = true) { false }

        val runtime = MochiHapticRuntime(
            appContext = activity.applicationContext,
            xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true),
            richTap = null,
            envelope16 = BackendAndroid16Envelope(
                supported = true,
                minFrequencyHz = Float.NaN,
                maxFrequencyHz = Float.NaN,
                maxAccelerationGs = Float.NaN,
                resonantFrequencyHz = Float.NaN,
                qFactor = Float.NaN,
                minControlPointDurationMillis = 20L,
                maxControlPointDurationMillis = 1000L,
                maxControlPoints = 16,
            ),
            composition = createTestComposition(hasVibratePermission = false, supportedMask = 0),
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )
        // Xiaomi crisp device without AppRichTapSdk must NOT treat Android 16 Envelope as overriding Xiaomi native ticks/boundaries
        assertFalse(runtime.hasRichDynamicBackend)

        runtime.dispatch(hostActivityView, MochiHapticEffect.LightClick, MochiHapticSpec.Default)
        hostActivityView.performedConstants.clear()

        // Dispatching Tick (v=0.55) inside PopupLayout bypasses non-focusable PopupLayout and routes straight to hostActivityView
        runtime.dispatch(popupView, MochiHapticEffect.Tick(0.55f, 0.5f), MochiHapticSpec.Default)
        assertTrue(popupView.performedConstants.isEmpty())
        assertEquals(listOf(0x10000004), hostActivityView.performedConstants)
    }

    @Test
    fun semanticThrottlePasses12msContinuousTicksWithoutLossAndCoalescesSameInstantDuplicates() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val hostView = RecordingView(activity)
        activity.setContentView(hostView)

        val runtime = MochiHapticRuntime(
            appContext = activity.applicationContext,
            xiaomi = createTestBackendXiaomi(isXiaomi = true, hasLinearMotor = true),
            richTap = null,
            envelope16 = BackendAndroid16Envelope.Unsupported,
            composition = createTestComposition(hasVibratePermission = false, supportedMask = 0),
            capabilities = MochiHapticCapabilities.Empty,
            startWorker = false,
        )

        val observed = mutableListOf<MochiHapticEffect>()
        MochiHapticRuntime.testEffectObserver = { eff, ok -> if (ok) observed.add(eff) }

        // 1) 10 continuous wheel/slider ticks spaced 12ms apart must ALL pass 1:1 without dropping steps
        for (step in 0 until 10) {
            if (step > 0) {
                org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(12))
            }
            runtime.dispatch(hostView, MochiHapticEffect.Tick(0.45f, 0.5f), MochiHapticSpec.Default)
        }
        assertEquals("All 10 ticks spaced 12ms apart must track 1:1 without loss", 10, observed.size)
        assertEquals(10, hostView.performedConstants.size)

        // 2) Sub-10ms burst tick (+4ms) coalesces cleanly without trailing replay
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(4))
        runtime.dispatch(hostView, MochiHapticEffect.Tick(0.5f, 0.5f), MochiHapticSpec.Default)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(20, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertEquals(10, observed.size)

        // 3) Different semantic tier (Boundary / DetentSnap) 1ms after Tick is NEVER swallowed
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(1))
        runtime.dispatch(hostView, MochiHapticEffect.Boundary(0.6f), MochiHapticSpec.Default)
        assertEquals(11, observed.size)

        // 4) Same-instant (0ms) duplicate Selection coalesces into 1, while +2ms distinct Selection passes
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(15))
        observed.clear()
        runtime.dispatch(hostView, MochiHapticEffect.Selection, MochiHapticSpec.Default)
        runtime.dispatch(hostView, MochiHapticEffect.Selection, MochiHapticSpec.Default)
        assertEquals("Same-instant duplicate Selection must coalesce", 1, observed.size)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(3))
        runtime.dispatch(hostView, MochiHapticEffect.Selection, MochiHapticSpec.Default)
        assertEquals(2, observed.size)

        // stopContinuousModulation must NOT set stopRequested
        runtime.stopContinuousModulation()
        assertFalse(runtime.hasPendingStopForTesting())
        runtime.cancelAll()
        assertTrue(runtime.hasPendingStopForTesting())
    }

    private class TestPopupLayout(context: Context, private val attached: Boolean, private val acceptConstant: (Int) -> Boolean) :
        View(context) {
        val performedConstants = mutableListOf<Int>()

        override fun isAttachedToWindow(): Boolean = attached

        override fun performHapticFeedback(feedbackConstant: Int, flags: Int): Boolean {
            performedConstants.add(feedbackConstant)
            return acceptConstant(feedbackConstant)
        }
    }

    private class RecordingView(context: Context, private val acceptConstant: (Int) -> Boolean = { true }) : View(context) {
        val performedConstants = mutableListOf<Int>()

        override fun performHapticFeedback(feedbackConstant: Int, flags: Int): Boolean {
            performedConstants.add(feedbackConstant)
            return acceptConstant(feedbackConstant)
        }
    }

    class FakeDynamicEffect {
        companion object {
            @JvmStatic
            fun create(heJson: String): FakeDynamicEffect {
                require(heJson.isNotEmpty())
                return FakeDynamicEffect()
            }
        }
    }

    class FakeSystemHapticPlayer(@Suppress("UNUSED_PARAMETER") effect: FakeDynamicEffect) {
        var startCalls: Int = 0
        var lastAmp: Int = -1
        var lastFreq: Int = -999
        var stopCalls: Int = 0

        init {
            createdPlayers.add(this)
        }

        fun start(@Suppress("UNUSED_PARAMETER") loop: Int, @Suppress("UNUSED_PARAMETER") interval: Int, amplitude: Int, freq: Int) {
            startCalls++
            lastAmp = amplitude
            lastFreq = freq
        }

        fun updateParameter(@Suppress("UNUSED_PARAMETER") interval: Int, amplitude: Int, freq: Int) {
            lastAmp = amplitude
            lastFreq = freq
        }

        fun stop() {
            stopCalls++
        }

        companion object {
            val createdPlayers = mutableListOf<FakeSystemHapticPlayer>()
        }
    }

    class FakeAppRichTapSdk {
        var playCalls: Int = 0
        var stopCalls: Int = 0

        fun playHaptic(
            @Suppress("UNUSED_PARAMETER") heJson: String,
            @Suppress("UNUSED_PARAMETER") loop: Int,
            @Suppress("UNUSED_PARAMETER") interval: Int,
            @Suppress("UNUSED_PARAMETER") amplitude: Int,
            @Suppress("UNUSED_PARAMETER") freq: Int,
        ) {
            playCalls++
        }

        fun sendLoopParameter(
            @Suppress("UNUSED_PARAMETER") amplitude: Int,
            @Suppress("UNUSED_PARAMETER") interval: Int,
            @Suppress("UNUSED_PARAMETER") freq: Int,
        ) = Unit

        fun stop() {
            stopCalls++
        }
    }

    private fun createSystemHapticPlayerRichTap(): BackendRichTap {
        val intType = Int::class.javaPrimitiveType!!
        return BackendRichTap(
            channel = BackendRichTap.Channel.SystemHapticPlayer,
            createDynamicEffect = FakeDynamicEffect::class.java.getMethod("create", String::class.java),
            playerConstructor = FakeSystemHapticPlayer::class.java.getConstructor(FakeDynamicEffect::class.java),
            playerStart4 = FakeSystemHapticPlayer::class.java.getMethod("start", intType, intType, intType, intType),
            playerStart3 = null,
            playerStart1 = null,
            playerUpdate3 = FakeSystemHapticPlayer::class.java.getMethod("updateParameter", intType, intType, intType),
            playerStop = FakeSystemHapticPlayer::class.java.getMethod("stop"),
            sdkInstance = null,
            sdkPlay5 = null,
            sdkPlay3 = null,
            sdkSendLoop3 = null,
            sdkSendLoop2 = null,
            sdkStop = null,
        )
    }

    private fun createAppSdkRichTap(sdk: FakeAppRichTapSdk): BackendRichTap {
        val intType = Int::class.javaPrimitiveType!!
        return BackendRichTap(
            channel = BackendRichTap.Channel.AppRichTapSdk,
            createDynamicEffect = null,
            playerConstructor = null,
            playerStart4 = null,
            playerStart3 = null,
            playerStart1 = null,
            playerUpdate3 = null,
            playerStop = null,
            sdkInstance = sdk,
            sdkPlay5 = FakeAppRichTapSdk::class.java.getMethod(
                "playHaptic",
                String::class.java,
                intType,
                intType,
                intType,
                intType,
            ),
            sdkPlay3 = null,
            sdkSendLoop3 = FakeAppRichTapSdk::class.java.getMethod("sendLoopParameter", intType, intType, intType),
            sdkSendLoop2 = null,
            sdkStop = FakeAppRichTapSdk::class.java.getMethod("stop"),
        )
    }

    private fun createTestComposition(
        hasVibratePermission: Boolean,
        supportedMask: Int,
        hasAmplitudeControl: Boolean = true,
        supportsPredefinedClickAndTick: Boolean = false,
    ): BackendAndroidComposition = BackendAndroidComposition(
        vibrator = null,
        vibratorManager = null,
        hasVibrator = true,
        hasVibratePermission = hasVibratePermission,
        hasAmplitudeControl = hasAmplitudeControl,
        isMeizuOrFlyme = false,
        supportedMask = supportedMask,
        primitiveDurationsMs = IntArray(9) { 12 },
        supportsPredefinedClickAndTick = supportsPredefinedClickAndTick,
    )

    private fun createTestBackendXiaomi(
        isXiaomi: Boolean,
        hasLinearMotor: Boolean,
        isExplicitRotor: Boolean = false,
        v2Verified: Boolean = true,
        extVerified: Boolean = true,
    ): BackendXiaomi = BackendXiaomi(
        isXiaomiDevice = isXiaomi,
        hasLinearMotor = hasLinearMotor,
        supportsInfiniteLevel = true,
        supportsDynamicEffect = true,
        tapNormal = 0x10000001,
        tapLight = 0x10000002,
        flick = 0x10000003,
        flickLight = 0x10000004,
        switchToggle = 0x10000005,
        meshHeavy = 0x10000006,
        meshNormal = 0x10000007,
        meshLight = 0x10000008,
        longPress = 0x10000009,
        popupNormal = 0x1000000A,
        popupLight = 0x1000000B,
        pickUp = 0x1000000C,
        scrollEdge = 0x1000000D,
        triggerDrawer = 0x1000000E,
        virtualRelease = 0x1000000F,
        hold = 0x10000010,
        boundarySpatial = 0x10000011,
        isExplicitRotor = isExplicitRotor,
        v2Verified = v2Verified,
        extVerified = extVerified,
    )
}
