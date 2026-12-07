// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.sound.MochiSound
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.sound.MochiSoundRuntime
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.sound.SoundDispatchRecord
import ui.feice.mochi.sound.durationMillis
import ui.feice.mochi.sound.waveformTrace
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHaptics

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiFeedbackAndSoundTest {
    @get:Rule
    val rule = createComposeRule()

    @After
    fun tearDown() {
        MochiFeedback.testAlignmentObserver = null
        MochiHapticRuntime.testEffectObserver = null
        MochiSoundRuntime.testSoundObserver = null
        BackendAndroidComposition.testVibrationEffectObserver = null
        BackendXiaomi.testXiaomiObserver = null
    }

    @Test
    fun all21SoundCuesLoadThreeOriginalVariantsWithValidWaveformsAndNeverRepeatConsecutiveVariant() {
        val context = RuntimeEnvironment.getApplication()
        val runtime = MochiSoundRuntime(context, preloadAsync = false)
        assertEquals(21, MochiSoundCue.entries.size)

        for (cue in MochiSoundCue.entries) {
            assertEquals("Expected 3 preloaded WAV variants for $cue", 3, runtime.loadedVariantCount(cue))
            val bins = cue.waveformTrace(context, bins = 72)
            assertEquals("Expected 72 waveform bins for $cue", 72, bins.size)
            assertTrue("Expected non-silent waveform peak for $cue", bins.maxOf { abs(it) } > 0.08f)
            assertTrue("Expected positive duration for $cue", cue.durationMillis(context) in 12L..250L)
        }

        val records = ArrayList<SoundDispatchRecord>()
        MochiSoundRuntime.testSoundObserver = { records.add(it) }
        repeat(36) {
            assertTrue(runtime.play(MochiSoundCue.Selection, MochiSoundSpec.Preview))
        }
        assertEquals(36, records.size)
        for (i in 1 until records.size) {
            assertTrue(
                "Consecutive variant must not repeat at index $i: ${records[i - 1].variant} vs ${records[i].variant}",
                records[i].variant != records[i - 1].variant,
            )
        }
        assertEquals(setOf(0, 1, 2), records.map { it.variant }.toSet())
    }

    @Test
    fun mochiSoundAndMochiHapticOperateIndependentlyAndFeedbackRespectsIndependentSwitches() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = View(activity)
        activity.setContentView(view)

        assertEquals(1.0f, MochiSoundSpec(volumeScale = 2.5f).clampedVolume, 0f)
        assertEquals(0.0f, MochiSoundSpec(volumeScale = -1.0f).clampedVolume, 0f)
        assertEquals(1.0f, MochiSoundSpec(volumeScale = Float.NaN).clampedVolume, 0f)

        val observedHaptics = ArrayList<MochiHapticEffect>()
        val observedSounds = ArrayList<SoundDispatchRecord>()
        MochiHapticRuntime.testEffectObserver = { eff, ok -> if (ok) observedHaptics.add(eff) }
        MochiSoundRuntime.testSoundObserver = { rec -> observedSounds.add(rec) }

        // 1) Standalone MochiSound ONLY plays sound (zero haptics)
        val standaloneSound = MochiSound.resolve(view, MochiSoundSpec.Preview.copy(volumeScale = 0.6f))
        assertTrue(standaloneSound.play(MochiSoundCue.Success))
        assertEquals(listOf(MochiSoundCue.Success), observedSounds.map { it.cue })
        assertTrue("Standalone MochiSound must never trigger haptics", observedHaptics.isEmpty())

        // 2) Standalone MochiHaptic & MochiHaptics ONLY vibrate (zero sound)
        observedSounds.clear()
        observedHaptics.clear()
        val standaloneHaptic = MochiHaptic.resolve(view, MochiHapticSpec.Default.copy(respectSystemSettings = false))
        standaloneHaptic.selection()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(10))
        val compatHaptics = MochiHaptics(standaloneHaptic)
        compatHaptics.toggle(true)
        assertEquals(listOf(MochiHapticEffect.Selection, MochiHapticEffect.ToggleOn), observedHaptics)
        assertTrue("Standalone MochiHaptic / MochiHaptics must never play sound", observedSounds.isEmpty())

        // 3) Independent switch: Haptic = Off + Sound = On -> MochiFeedback plays sound, zero haptic
        observedSounds.clear()
        observedHaptics.clear()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
        MochiFeedback.perform(
            view = view,
            cue = MochiSoundCue.Warning,
            hapticSpec = MochiHapticSpec.Off,
            soundSpec = MochiSoundSpec.Preview,
        )
        assertEquals(listOf(MochiSoundCue.Warning), observedSounds.map { it.cue })
        assertTrue("Haptic Off must keep haptics silent while allowing sound", observedHaptics.isEmpty())

        // 4) Independent switch: Sound = Off + Haptic = On -> MochiFeedback vibrates, zero sound
        observedSounds.clear()
        observedHaptics.clear()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
        MochiFeedback.perform(
            view = view,
            cue = MochiSoundCue.Error,
            hapticSpec = MochiHapticSpec.Default.copy(respectSystemSettings = false),
            soundSpec = MochiSoundSpec.Off,
        )
        assertTrue("Sound Off must keep sound silent while allowing haptics", observedSounds.isEmpty())
        assertEquals(listOf(MochiSoundHaptics.effectFor(MochiSoundCue.Error)), observedHaptics)
    }

    @Test
    fun everySoundCueMapsOneToOneToDistinctBespokeHapticRecipeAlignedWithNoteOnsets() {
        val allPrimitivesMask = (1..8).fold(0) { acc, id -> acc or (1 shl id) }
        val primDurations = IntArray(9) { 10 }
        val comp = BackendAndroidComposition(
            vibrator = null,
            vibratorManager = null,
            hasVibrator = true,
            hasVibratePermission = true,
            hasAmplitudeControl = true,
            isMeizuOrFlyme = false,
            supportedMask = allPrimitivesMask,
            primitiveDurationsMs = primDurations,
            supportsPredefinedClickAndTick = true,
        )

        val signatures = HashSet<String>()
        for (cue in MochiSoundCue.entries) {
            val entry = MochiSoundHaptics.entryOf(cue)
            assertEquals(cue, entry.cue)
            val onsets = MochiSoundHaptics.onsetMillis(cue).toList()
            val paired = MochiHapticEffect.SoundPaired(cue)
            val steps = MochiSoundHaptics.resolveCompositionSteps(paired, MochiHapticSpec.Default, comp, primDurations)
            assertTrue("Expected non-empty composition steps for $cue", steps.isNotEmpty())
            assertEquals("Step count must match acoustic onset count for $cue", onsets.size, steps.size)

            // Verify hardware primitive duration compensation aligns multi-note pulses with acoustic onsetMillis
            var prevEndMs = 10
            for (idx in 1 until steps.size) {
                val actualStart = prevEndMs + steps[idx].pauseMillis
                val expectedStart = maxOf(prevEndMs + 4, onsets[idx])
                assertEquals("Onset alignment mismatch at pulse $idx for $cue", expectedStart, actualStart)
                prevEndMs = actualStart + 10
            }

            val compVib = comp.buildHardwareEffectForInspection(paired, MochiHapticSpec.Default)
            assertNotNull("Expected hardware VibrationEffect for $cue", compVib.second)

            val trace = paired.envelopeTrace()
            val sig = steps.joinToString("|") { "${it.primitiveId}@${"%.3f".format(Locale.US, it.scale)}+${it.pauseMillis}" } +
                "::" +
                trace.second.joinToString("|") {
                    "${"%.2f".format(Locale.US, it.intensity)},${"%.2f".format(Locale.US, it.sharpness)},${it.durationMillis}"
                }
            assertTrue("Duplicate haptic recipe signature detected for $cue: $sig", signatures.add(sig))
        }
        assertEquals(21, signatures.size)

        // Spot-check signature multi-note onset tables
        assertEquals(listOf(0, 11), MochiSoundHaptics.onsetMillis(MochiSoundCue.ToggleOn).toList())
        assertEquals(listOf(0, 10), MochiSoundHaptics.onsetMillis(MochiSoundCue.ToggleOff).toList())
        assertEquals(listOf(0, 72), MochiSoundHaptics.onsetMillis(MochiSoundCue.Success).toList())
        assertEquals(listOf(0, 96), MochiSoundHaptics.onsetMillis(MochiSoundCue.Warning).toList())
        assertEquals(listOf(0, 62, 124), MochiSoundHaptics.onsetMillis(MochiSoundCue.Error).toList())
        assertEquals(listOf(0, 18), MochiSoundHaptics.onsetMillis(MochiSoundCue.Destructive).toList())
    }

    @Test
    fun soundRuntimeFollowsTouchSoundSettingRingerModeAndDoNotDisturbWhilePreviewOverrides() {
        val context = RuntimeEnvironment.getApplication()
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val runtime = MochiSoundRuntime(context, preloadAsync = false)

        Settings.System.putInt(context.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        assertTrue(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Default))

        Settings.System.putInt(context.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 0)
        assertFalse(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Default))
        assertTrue(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Preview))
        Settings.System.putInt(context.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1)

        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        assertFalse(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Default))
        assertTrue(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Preview))

        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Default))
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL

        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        assertFalse(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Default))
        assertTrue(runtime.play(MochiSoundCue.ToggleOn, MochiSoundSpec.Preview))
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    @Test
    fun feedbackDispatchesHapticAndSoundWithinSameFrameUnder10msAndMatchesWeight() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val view = View(activity)
        activity.setContentView(view)

        val deltasNs = ArrayList<Long>()
        val soundVolumes = ArrayList<Float>()
        MochiFeedback.testAlignmentObserver = { _, t0, t1, played ->
            assertTrue("Expected sound to play in alignment test", played)
            deltasNs.add(t1 - t0)
        }
        MochiSoundRuntime.testSoundObserver = { rec -> soundVolumes.add(rec.volume) }

        for (cue in MochiSoundCue.entries) {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(30))
            MochiFeedback.perform(
                view = view,
                cue = cue,
                hapticSpec = MochiHapticSpec.Default.copy(respectSystemSettings = false),
                soundSpec = MochiSoundSpec.Preview,
            )
        }
        assertEquals(MochiSoundCue.entries.size, deltasNs.size)
        for (delta in deltasNs) {
            assertTrue("Expected haptic+sound dispatch delta < 10ms, got ${delta / 1_000_000.0}ms", delta < 10_000_000L)
        }

        soundVolumes.clear()
        val fb = MochiFeedback.resolve(view, MochiHapticSpec.Default, MochiSoundSpec.Preview)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(40))
        fb.boundary(0.15f)
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(40))
        fb.boundary(0.95f)
        assertEquals(2, soundVolumes.size)
        assertTrue(
            "Strong boundary sound (${soundVolumes[1]}) must exceed soft boundary (${soundVolumes[0]})",
            soundVolumes[1] > soundVolumes[0],
        )
    }

    @Test
    fun endToEndTraceFromMochiThemeEntryReachesMotorVibrationEffectAndSoundPool() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context).grantPermissions(android.Manifest.permission.VIBRATE)

        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        shadowOf(vibrator).setHasVibrator(true)
        shadowOf(vibrator).setHasAmplitudeControl(true)
        val vibMgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
        vibMgr?.defaultVibrator?.let { defVib ->
            shadowOf(defVib).setHasVibrator(true)
            shadowOf(defVib).setHasAmplitudeControl(true)
        }
        MochiHapticRuntime.resetCacheForTesting()

        val emittedHardwareEffects = ArrayList<Pair<MochiHapticEffect, VibrationEffect>>()
        val emittedSounds = ArrayList<MochiSoundCue>()
        BackendAndroidComposition.testVibrationEffectObserver = { eff, _, vib ->
            emittedHardwareEffects.add(eff to vib)
        }
        MochiSoundRuntime.testSoundObserver = { rec ->
            emittedSounds.add(rec.cue)
        }

        var segIndex = 0
        var switchOn = false
        rule.setContent {
            MochiTheme(
                systemBarAppearance = false,
                hapticSpec = MochiHapticSpec(
                    backendPolicy = MochiHapticBackend.AndroidComposition,
                    respectSystemSettings = false,
                ),
                soundSpec = MochiSoundSpec.Preview,
            ) {
                Column {
                    MochiSegmentedControl(
                        selectedIndex = segIndex,
                        onSelect = { segIndex = it },
                        items = persistentListOf("标准", "增强"),
                    )
                    MochiSwitch(
                        checked = switchOn,
                        onCheckedChange = { switchOn = it },
                        modifier = Modifier.testTag("e2e-switch"),
                    )
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("e2e-switch").performClick()
        rule.waitForIdle()
        val deadline = System.currentTimeMillis() + 1_000L
        while (emittedHardwareEffects.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10L)
        }

        assertTrue("Switch state must toggle", switchOn)
        assertTrue("End-to-end click must reach hardware Vibrator.vibrate(VibrationEffect)", emittedHardwareEffects.isNotEmpty())
        assertEquals(MochiSoundHaptics.effectFor(MochiSoundCue.ToggleOn), emittedHardwareEffects.first().first)
        assertEquals(listOf(MochiSoundCue.ToggleOn), emittedSounds)
    }

    @Test
    fun recordAllSemanticTierVibrationEffectsAcrossHardwareTiers() {
        val allPrimitivesMask = (1..8).fold(0) { acc, id -> acc or (1 shl id) }
        val tier1Comp = BackendAndroidComposition(
            vibrator = null,
            vibratorManager = null,
            hasVibrator = true,
            hasVibratePermission = true,
            hasAmplitudeControl = true,
            isMeizuOrFlyme = false,
            supportedMask = allPrimitivesMask,
            primitiveDurationsMs = IntArray(9) { 10 },
            supportsPredefinedClickAndTick = true,
        )
        val tier2WaveformComp = BackendAndroidComposition(
            vibrator = null,
            vibratorManager = null,
            hasVibrator = true,
            hasVibratePermission = true,
            hasAmplitudeControl = true,
            isMeizuOrFlyme = false,
            supportedMask = 0,
            primitiveDurationsMs = IntArray(9) { 0 },
            supportsPredefinedClickAndTick = true,
        )
        val tier3PredefinedComp = BackendAndroidComposition(
            vibrator = null,
            vibratorManager = null,
            hasVibrator = true,
            hasVibratePermission = true,
            hasAmplitudeControl = false,
            isMeizuOrFlyme = false,
            supportedMask = 0,
            primitiveDurationsMs = IntArray(9) { 0 },
            supportsPredefinedClickAndTick = true,
        )
        val xiaomi = BackendXiaomi(
            isXiaomiDevice = true,
            hasLinearMotor = true,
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
            isExplicitRotor = false,
            v2Verified = true,
            extVerified = true,
        )

        val spec = MochiHapticSpec.Default
        val sb = StringBuilder()
        sb.appendLine("# 1:1 SoundPaired Bespoke Haptics & Hardware VibrationEffect Records")
        sb.appendLine()

        for (cue in MochiSoundCue.entries) {
            val eff = MochiSoundHaptics.effectFor(cue)
            val onsets = MochiSoundHaptics.onsetMillis(cue).toList()
            val steps = tier1Comp.resolveCompositionSteps(eff, spec)
            val compVib = tier1Comp.buildHardwareEffectForInspection(eff, spec)
            val waveVib = tier2WaveformComp.buildHardwareEffectForInspection(eff, spec)
            val predVib = tier3PredefinedComp.buildHardwareEffectForInspection(eff, spec)
            val xmConst = xiaomi.resolveFallbackConstant(eff)

            assertNotNull("Expected non-null Tier 1 Composition VibrationEffect for $cue", compVib.second)
            assertNotNull("Expected non-null Tier 2 AmplitudeWaveform VibrationEffect for $cue", waveVib.second)
            assertNotNull("Expected non-null Tier 3 Predefined VibrationEffect for $cue", predVib.second)

            val stepsText = steps.joinToString(" -> ") { s ->
                "${primitiveName(s.primitiveId)}(scale=${"%.2f".format(Locale.US, s.scale)}, pause=${s.pauseMillis}ms)"
            }
            val xmText = if (xmConst !=
                -1
            ) {
                "0x%08X (%s)".format(Locale.US, xmConst, xiaomiConstName(xmConst))
            } else {
                "Composition (Multi-Note)"
            }

            sb.appendLine("## ${cue.name}  [WAV: ${cue.assetPrefix}_0..2.wav, baseGain=${cue.baseGain}, onsets=${onsets}ms]")
            sb.appendLine("- Xiaomi / HyperOS Route: $xmText")
            sb.appendLine("- Tier 1 Composition Steps: $stepsText")
            sb.appendLine("- Tier 1 VibrationEffect: $compVib")
            sb.appendLine("- Tier 2 AmplitudeWaveform: $waveVib")
            sb.appendLine("- Tier 3 Predefined: $predVib")
            sb.appendLine()
        }

        val outDir = File("..", "artifacts/feedback")
        if (outDir.exists() || outDir.mkdirs()) {
            File(outDir, "vibration_effects.txt").writeText(sb.toString(), Charsets.UTF_8)
        }
    }

    private fun primitiveName(id: Int): String = when (id) {
        BackendAndroidComposition.ID_CLICK -> "PRIMITIVE_CLICK"
        BackendAndroidComposition.ID_THUD -> "PRIMITIVE_THUD"
        BackendAndroidComposition.ID_SPIN -> "PRIMITIVE_SPIN"
        BackendAndroidComposition.ID_QUICK_RISE -> "PRIMITIVE_QUICK_RISE"
        BackendAndroidComposition.ID_SLOW_RISE -> "PRIMITIVE_SLOW_RISE"
        BackendAndroidComposition.ID_QUICK_FALL -> "PRIMITIVE_QUICK_FALL"
        BackendAndroidComposition.ID_TICK -> "PRIMITIVE_TICK"
        BackendAndroidComposition.ID_LOW_TICK -> "PRIMITIVE_LOW_TICK"
        else -> "PRIMITIVE_$id"
    }

    private fun xiaomiConstName(c: Int): String = when (c) {
        0x10000001 -> "MIUI_TAP_NORMAL"
        0x10000002 -> "MIUI_TAP_LIGHT"
        0x10000003 -> "MIUI_FLICK"
        0x10000004 -> "MIUI_FLICK_LIGHT"
        0x10000005 -> "MIUI_SWITCH"
        0x10000006 -> "MIUI_MESH_HEAVY"
        0x10000007 -> "MIUI_MESH_NORMAL"
        0x10000008 -> "MIUI_MESH_LIGHT"
        0x1000000A -> "MIUI_POPUP_NORMAL"
        0x1000000B -> "MIUI_POPUP_LIGHT"
        0x1000000C -> "MIUI_PICK_UP"
        0x1000000D -> "MIUI_SCROLL_EDGE"
        0x1000000E -> "MIUI_TRIGGER_DRAWER"
        0x1000000F -> "MIUI_VIRTUAL_RELEASE"
        0x10000010 -> "MIUI_HOLD"
        0x10000011 -> "MIUI_BOUNDARY_SPATIAL"
        else -> "MIUI_UNKNOWN"
    }
}
