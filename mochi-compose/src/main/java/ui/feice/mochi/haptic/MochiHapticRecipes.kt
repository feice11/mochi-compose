// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

internal enum class SemanticThrottleClass {
    TICK,
    BOUNDARY,
    DISCRETE,
}

internal data class AmplitudeWaveformSpec(val timings: LongArray, val amplitudes: IntArray)

internal object MochiHapticRecipes {
    internal const val RANK_TICK = 1
    internal const val RANK_STANDARD = 2
    internal const val RANK_CRITICAL = 3

    internal data class HeDispatchPayload(val heJson: String, val amplitude: Int, val freqOffset: Int)

    internal fun throttleClassOf(effect: MochiHapticEffect): SemanticThrottleClass = when (effect) {
        is MochiHapticEffect.SoundPaired -> MochiSoundHaptics.entryOf(effect.cue).throttleClass

        MochiHapticEffect.MicroTick,
        is MochiHapticEffect.Tick,
        MochiHapticEffect.LowTick,
        is MochiHapticEffect.ContinuousTexture,
        -> SemanticThrottleClass.TICK

        is MochiHapticEffect.Boundary,
        is MochiHapticEffect.OverscrollBounce,
        -> SemanticThrottleClass.BOUNDARY

        else -> SemanticThrottleClass.DISCRETE
    }

    internal fun semanticKeyOf(effect: MochiHapticEffect): Int = when (effect) {
        MochiHapticEffect.Tap -> 1
        MochiHapticEffect.MicroTick -> 2
        MochiHapticEffect.LightClick -> 3
        MochiHapticEffect.Selection -> 4
        is MochiHapticEffect.Tick -> 5
        MochiHapticEffect.LowTick -> 6
        MochiHapticEffect.Click -> 7
        MochiHapticEffect.HeavyClick -> 8
        is MochiHapticEffect.Boundary -> 9
        MochiHapticEffect.ToggleOn -> 10
        MochiHapticEffect.ToggleOff -> 11
        MochiHapticEffect.ThresholdActivate -> 12
        MochiHapticEffect.ThresholdDeactivate -> 13
        MochiHapticEffect.DetentSnap -> 14
        MochiHapticEffect.DetentPullOut -> 15
        is MochiHapticEffect.LiquidCoalesce -> 16
        is MochiHapticEffect.LiquidPinchOff -> 17
        is MochiHapticEffect.LongPressCharge -> 18
        MochiHapticEffect.LongPressPop -> 19
        MochiHapticEffect.DragPickup -> 20
        MochiHapticEffect.DragDrop -> 21
        is MochiHapticEffect.OverscrollBounce -> 22
        MochiHapticEffect.Success -> 23
        MochiHapticEffect.Warning -> 24
        MochiHapticEffect.Error -> 25
        MochiHapticEffect.Destructive -> 26
        MochiHapticEffect.Heartbeat -> 27
        is MochiHapticEffect.ContinuousTexture -> 28
        is MochiHapticEffect.CustomHe -> 29
        is MochiHapticEffect.CustomEnvelope -> 30
        is MochiHapticEffect.SoundPaired -> 100 + effect.cue.ordinal
    }

    internal fun rankOf(effect: MochiHapticEffect): Int = when (effect) {
        is MochiHapticEffect.SoundPaired -> MochiSoundHaptics.entryOf(effect.cue).rank

        MochiHapticEffect.MicroTick,
        is MochiHapticEffect.Tick,
        MochiHapticEffect.LowTick,
        is MochiHapticEffect.ContinuousTexture,
        -> RANK_TICK

        is MochiHapticEffect.Boundary,
        MochiHapticEffect.LongPressPop,
        MochiHapticEffect.ThresholdActivate,
        MochiHapticEffect.Success,
        MochiHapticEffect.Warning,
        MochiHapticEffect.Error,
        MochiHapticEffect.Destructive,
        -> RANK_CRITICAL

        else -> RANK_STANDARD
    }

    internal fun toAmplitudeWaveform(effect: MochiHapticEffect, intensityScale: Float = 1f): AmplitudeWaveformSpec? {
        if (effect is MochiHapticEffect.SoundPaired) {
            return MochiSoundHaptics.toAmplitudeWaveform(effect, intensityScale)
        }
        val gain = intensityScale.coerceIn(0.2f, 1.5f)
        fun a(base: Int): Int = (base * gain).roundToInt().coerceIn(1, 255)

        return when (effect) {
            MochiHapticEffect.Tap -> AmplitudeWaveformSpec(longArrayOf(0, 5), intArrayOf(0, a(24)))

            MochiHapticEffect.MicroTick -> AmplitudeWaveformSpec(longArrayOf(0, 5), intArrayOf(0, a(26)))

            MochiHapticEffect.LightClick -> AmplitudeWaveformSpec(longArrayOf(0, 6), intArrayOf(0, a(40)))

            MochiHapticEffect.Selection -> AmplitudeWaveformSpec(longArrayOf(0, 6), intArrayOf(0, a(48)))

            is MochiHapticEffect.Tick -> {
                val amp = (24f + 42f * effect.v).roundToInt()
                AmplitudeWaveformSpec(longArrayOf(0, 5), intArrayOf(0, a(amp)))
            }

            MochiHapticEffect.LowTick -> AmplitudeWaveformSpec(longArrayOf(0, 7), intArrayOf(0, a(36)))

            MochiHapticEffect.Click -> AmplitudeWaveformSpec(longArrayOf(0, 7), intArrayOf(0, a(68)))

            MochiHapticEffect.HeavyClick -> AmplitudeWaveformSpec(
                longArrayOf(0, 8, 14, 10),
                intArrayOf(0, a(132), 0, a(96)),
            )

            is MochiHapticEffect.Boundary -> {
                val dur = (8f + 4f * effect.v).roundToInt().toLong()
                val amp = (38f + 92f * effect.v).roundToInt()
                AmplitudeWaveformSpec(longArrayOf(0, dur), intArrayOf(0, a(amp)))
            }

            MochiHapticEffect.ToggleOn -> AmplitudeWaveformSpec(
                longArrayOf(0, 5, 11, 7),
                intArrayOf(0, a(32), 0, a(74)),
            )

            MochiHapticEffect.ToggleOff -> AmplitudeWaveformSpec(
                longArrayOf(0, 6, 10, 6),
                intArrayOf(0, a(46), 0, a(30)),
            )

            MochiHapticEffect.ThresholdActivate -> AmplitudeWaveformSpec(
                longArrayOf(0, 8, 12, 8),
                intArrayOf(0, a(44), 0, a(86)),
            )

            MochiHapticEffect.ThresholdDeactivate -> AmplitudeWaveformSpec(longArrayOf(0, 7), intArrayOf(0, a(36)))

            MochiHapticEffect.DetentSnap -> AmplitudeWaveformSpec(longArrayOf(0, 7), intArrayOf(0, a(64)))

            MochiHapticEffect.DetentPullOut -> AmplitudeWaveformSpec(longArrayOf(0, 5), intArrayOf(0, a(36)))

            is MochiHapticEffect.LiquidCoalesce -> {
                val amp = (44f + 42f * effect.v).roundToInt()
                AmplitudeWaveformSpec(longArrayOf(0, 10), intArrayOf(0, a(amp)))
            }

            is MochiHapticEffect.LiquidPinchOff -> {
                val amp = (52f + 46f * effect.v).roundToInt()
                AmplitudeWaveformSpec(longArrayOf(0, 5, 10, 6), intArrayOf(0, a(30), 0, a(amp)))
            }

            is MochiHapticEffect.LongPressCharge -> {
                val seg = (effect.clampedDurationMillis / 6L).coerceAtLeast(14L)
                AmplitudeWaveformSpec(
                    longArrayOf(0, seg, seg, seg, seg, seg, seg),
                    intArrayOf(0, a(16), a(28), a(44), a(64), a(88), a(112)),
                )
            }

            MochiHapticEffect.LongPressPop -> AmplitudeWaveformSpec(
                longArrayOf(0, 8, 12, 7),
                intArrayOf(0, a(52), 0, a(78)),
            )

            MochiHapticEffect.DragPickup -> AmplitudeWaveformSpec(
                longArrayOf(0, 8, 12, 7),
                intArrayOf(0, a(48), 0, a(72)),
            )

            MochiHapticEffect.DragDrop -> AmplitudeWaveformSpec(
                longArrayOf(0, 5, 12, 9),
                intArrayOf(0, a(36), 0, a(68)),
            )

            is MochiHapticEffect.OverscrollBounce -> {
                val amp = (32f + 72f * effect.v).roundToInt()
                AmplitudeWaveformSpec(longArrayOf(0, 11), intArrayOf(0, a(amp)))
            }

            MochiHapticEffect.Success -> AmplitudeWaveformSpec(
                longArrayOf(0, 7, 65, 8),
                intArrayOf(0, a(52), 0, a(108)),
            )

            MochiHapticEffect.Warning -> AmplitudeWaveformSpec(
                longArrayOf(0, 10, 86, 10),
                intArrayOf(0, a(88), 0, a(102)),
            )

            MochiHapticEffect.Error -> AmplitudeWaveformSpec(
                longArrayOf(0, 8, 54, 8, 54, 9),
                intArrayOf(0, a(142), 0, a(110), 0, a(80)),
            )

            MochiHapticEffect.Destructive -> AmplitudeWaveformSpec(
                longArrayOf(0, 8, 14, 12),
                intArrayOf(0, a(136), 0, a(116)),
            )

            MochiHapticEffect.Heartbeat -> AmplitudeWaveformSpec(
                longArrayOf(0, 16, 130, 12),
                intArrayOf(0, a(96), 0, a(112)),
            )

            is MochiHapticEffect.ContinuousTexture -> {
                if (effect.i < 0.03f) {
                    null
                } else {
                    AmplitudeWaveformSpec(longArrayOf(0, 7), intArrayOf(0, a((28f + 82f * effect.i).roundToInt())))
                }
            }

            is MochiHapticEffect.CustomHe -> {
                val env =
                    MochiHeCompiler.compileToEnvelope(effect.heJson, (effect.clampedAmplitude / 255f) * gain, effect.clampedFreqOffset)
                        ?: return null
                toAmplitudeWaveform(env, 1f)
            }

            is MochiHapticEffect.CustomEnvelope -> {
                val pts = effect.controlPoints
                val timings = LongArray(pts.size + 1)
                val amps = IntArray(pts.size + 1)
                for (i in pts.indices) {
                    timings[i + 1] = pts[i].durationMillis.coerceAtLeast(1L)
                    amps[i + 1] = (pts[i].intensity * 180f * gain).roundToInt().coerceIn(0, 255)
                }
                AmplitudeWaveformSpec(timings, amps)
            }

            is MochiHapticEffect.SoundPaired -> null
        }
    }

    val heTap: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Tap") { transient(0, intensity = 16, frequency = 48) }
    }
    val heMicroTick: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("MicroTick") { transient(0, intensity = 18, frequency = 42) }
    }
    val heLightClick: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("LightClick") { transient(0, intensity = 26, frequency = 62) }
    }
    val heSelection: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Selection") { transient(0, intensity = 28, frequency = 56) }
    }
    val heTick: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Tick") { transient(0, intensity = 28, frequency = 54) }
    }
    val heLowTick: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("LowTick") { transient(0, intensity = 22, frequency = 28) }
    }
    val heClick: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Click") { transient(0, intensity = 40, frequency = 56) }
    }
    val heHeavyClick: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("HeavyClick") {
            transient(0, intensity = 66, frequency = 52)
            transient(24, intensity = 52, frequency = 26)
        }
    }
    val heBoundary: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Boundary") { transient(0, intensity = 54, frequency = 24) }
    }
    val heToggleOn: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("ToggleOn") {
            transient(0, intensity = 20, frequency = 36)
            transient(22, intensity = 44, frequency = 64)
        }
    }
    val heToggleOff: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("ToggleOff") {
            transient(0, intensity = 28, frequency = 50)
            transient(22, intensity = 20, frequency = 26)
        }
    }
    val heThresholdActivate: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("ThresholdActivate") {
            continuous(0, durationMillis = 22, intensity = 32, frequency = 44) { point(15, 0.80f, 10) }
            transient(24, intensity = 52, frequency = 60)
        }
    }
    val heThresholdDeactivate: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("ThresholdDeactivate") { transient(0, intensity = 26, frequency = 32) }
    }
    val heDetentSnap: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("DetentSnap") { transient(0, intensity = 42, frequency = 58) }
    }
    val heDetentPullOut: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("DetentPullOut") { transient(0, intensity = 24, frequency = 44) }
    }
    val heLiquidCoalesce: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("LiquidCoalesce") {
            continuous(0, durationMillis = 24, intensity = 38, frequency = 28) { point(10, 0.85f, 6) }
        }
    }
    val heLiquidPinchOff: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("LiquidPinchOff") {
            transient(0, intensity = 22, frequency = 38)
            transient(22, intensity = 46, frequency = 68)
        }
    }
    val heLongPressCharge360: String by lazy(LazyThreadSafetyMode.PUBLICATION) { buildLongPressChargeHe(360) }
    val heLongPressPop: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("LongPressPop") {
            continuous(0, durationMillis = 22, intensity = 34, frequency = 44) { point(15, 0.82f, 12) }
            transient(24, intensity = 48, frequency = 58)
        }
    }
    val heDragPickup: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("DragPickup") {
            continuous(0, durationMillis = 22, intensity = 32, frequency = 42) { point(15, 0.80f, 12) }
            transient(24, intensity = 44, frequency = 58)
        }
    }
    val heDragDrop: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("DragDrop") {
            transient(0, intensity = 26, frequency = 46)
            transient(22, intensity = 44, frequency = 26)
        }
    }
    val heOverscrollBounce: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("OverscrollBounce") {
            continuous(0, durationMillis = 36, intensity = 48, frequency = 24) {
                point(12, 0.85f, 4)
                point(26, 0.35f, -4)
            }
        }
    }
    val heSuccess: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Success") {
            transient(0, intensity = 34, frequency = 44)
            transient(72, intensity = 60, frequency = 66)
        }
    }
    val heWarning: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Warning") {
            transient(0, intensity = 54, frequency = 34)
            transient(96, intensity = 60, frequency = 30)
        }
    }
    val heError: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Error") {
            transient(0, intensity = 72, frequency = 52)
            transient(62, intensity = 58, frequency = 44)
            transient(124, intensity = 44, frequency = 28)
        }
    }
    val heDestructive: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Destructive") {
            transient(0, intensity = 68, frequency = 52)
            continuous(22, durationMillis = 32, intensity = 52, frequency = 22) { point(10, 0.85f, -6) }
        }
    }
    val heHeartbeat: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("Heartbeat") {
            continuous(0, durationMillis = 40, intensity = 54, frequency = 24) { point(14, 0.90f, 0) }
            continuous(148, durationMillis = 30, intensity = 64, frequency = 38) { point(10, 0.90f, 6) }
        }
    }
    val heContinuousGrainLoop: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        mochiHeEffect("ContinuousTexture") {
            continuous(0, durationMillis = 80, intensity = 46, frequency = 45) {
                point(15, 0.80f, 4)
                point(65, 0.80f, -4)
            }
        }
    }

    internal fun buildLongPressChargeHe(durationMillis: Int): String {
        val d = durationMillis.coerceIn(80, 2000)
        val t1 = (d * 0.33f).roundToInt().coerceIn(1, d - 3)
        val t2 = (d * 0.67f).roundToInt().coerceIn(t1 + 1, d - 2)
        val t3 = (d * 0.94f).roundToInt().coerceIn(t2 + 1, d - 1)
        return mochiHeEffect("LongPressCharge") {
            continuous(0, durationMillis = d, intensity = 48, frequency = 36) {
                point(t1, 0.20f, -6)
                point(t2, 0.50f, 4)
                point(t3, 0.88f, 14)
            }
        }
    }

    internal fun toHePayload(effect: MochiHapticEffect, spec: MochiHapticSpec): HeDispatchPayload? {
        if (effect is MochiHapticEffect.SoundPaired) {
            return MochiSoundHaptics.toHePayload(effect, spec)
        }
        val gain = spec.clampedIntensity
        val biasFreq = (spec.clampedSharpnessBias * 32f).roundToInt()
        fun amp(base: Int): Int = (base * gain).roundToInt().coerceIn(1, 255)
        fun freq(base: Int): Int = (base + biasFreq).coerceIn(-50, 50)

        return when (effect) {
            MochiHapticEffect.Tap -> HeDispatchPayload(heTap, amp(85), freq(-4))

            MochiHapticEffect.MicroTick -> HeDispatchPayload(heMicroTick, amp(92), freq(-6))

            MochiHapticEffect.LightClick -> HeDispatchPayload(heLightClick, amp(118), freq(0))

            MochiHapticEffect.Selection -> HeDispatchPayload(heSelection, amp(126), freq(0))

            is MochiHapticEffect.Tick -> {
                val baseAmp = (72f + 78f * effect.v).roundToInt()
                val fOff = ((effect.s - 0.5f) * 30f + effect.v * 8f).roundToInt()
                HeDispatchPayload(heTick, amp(baseAmp), freq(fOff))
            }

            MochiHapticEffect.LowTick -> HeDispatchPayload(heLowTick, amp(112), freq(-8))

            MochiHapticEffect.Click -> HeDispatchPayload(heClick, amp(148), freq(0))

            MochiHapticEffect.HeavyClick -> HeDispatchPayload(heHeavyClick, amp(195), freq(-4))

            is MochiHapticEffect.Boundary -> {
                val baseAmp = (78f + 108f * effect.v).roundToInt()
                HeDispatchPayload(heBoundary, amp(baseAmp), freq((-12f + 8f * effect.v).roundToInt()))
            }

            MochiHapticEffect.ToggleOn -> HeDispatchPayload(heToggleOn, amp(162), freq(0))

            MochiHapticEffect.ToggleOff -> HeDispatchPayload(heToggleOff, amp(138), freq(-4))

            MochiHapticEffect.ThresholdActivate -> HeDispatchPayload(heThresholdActivate, amp(172), freq(0))

            MochiHapticEffect.ThresholdDeactivate -> HeDispatchPayload(heThresholdDeactivate, amp(118), freq(-6))

            MochiHapticEffect.DetentSnap -> HeDispatchPayload(heDetentSnap, amp(156), freq(0))

            MochiHapticEffect.DetentPullOut -> HeDispatchPayload(heDetentPullOut, amp(116), freq(0))

            is MochiHapticEffect.LiquidCoalesce -> HeDispatchPayload(heLiquidCoalesce, amp((110f + 55f * effect.v).roundToInt()), freq(-6))

            is MochiHapticEffect.LiquidPinchOff -> HeDispatchPayload(heLiquidPinchOff, amp((120f + 55f * effect.v).roundToInt()), freq(6))

            is MochiHapticEffect.LongPressCharge -> {
                val json = if (effect.clampedDurationMillis == 360) {
                    heLongPressCharge360
                } else {
                    buildLongPressChargeHe(effect.clampedDurationMillis)
                }
                HeDispatchPayload(json, amp(175), freq(0))
            }

            MochiHapticEffect.LongPressPop -> HeDispatchPayload(heLongPressPop, amp(178), freq(0))

            MochiHapticEffect.DragPickup -> HeDispatchPayload(heDragPickup, amp(168), freq(0))

            MochiHapticEffect.DragDrop -> HeDispatchPayload(heDragDrop, amp(162), freq(-4))

            is MochiHapticEffect.OverscrollBounce -> HeDispatchPayload(
                heOverscrollBounce,
                amp((64f + 112f * effect.v).roundToInt()),
                freq(-6),
            )

            MochiHapticEffect.Success -> HeDispatchPayload(heSuccess, amp(192), freq(0))

            MochiHapticEffect.Warning -> HeDispatchPayload(heWarning, amp(195), freq(0))

            MochiHapticEffect.Error -> HeDispatchPayload(heError, amp(218), freq(0))

            MochiHapticEffect.Destructive -> HeDispatchPayload(heDestructive, amp(216), freq(0))

            MochiHapticEffect.Heartbeat -> HeDispatchPayload(heHeartbeat, amp(188), freq(0))

            is MochiHapticEffect.CustomHe -> HeDispatchPayload(effect.heJson, amp(effect.clampedAmplitude), freq(effect.clampedFreqOffset))

            is MochiHapticEffect.ContinuousTexture, is MochiHapticEffect.CustomEnvelope, is MochiHapticEffect.SoundPaired -> null
        }
    }

    internal fun toBasicEnvelope(
        effect: MochiHapticEffect,
        intensityScale: Float = 1f,
        sharpnessBias: Float = 0f,
    ): Pair<Float, ImmutableList<MochiEnvelopePoint>> {
        if (effect is MochiHapticEffect.SoundPaired) {
            return MochiSoundHaptics.toBasicEnvelope(effect, intensityScale, sharpnessBias)
        }
        fun amp(v: Float): Float = (v * intensityScale).coerceIn(0f, 1f)
        fun sh(v: Float): Float = (v + sharpnessBias).coerceIn(0f, 1f)
        fun pt(i: Float, s: Float, ms: Long): MochiEnvelopePoint = MochiEnvelopePoint(amp(i), sh(s), ms.coerceAtLeast(1L))
        fun end(s: Float, ms: Long): MochiEnvelopePoint = MochiEnvelopePoint(0f, sh(s), ms.coerceAtLeast(1L))

        return when (effect) {
            MochiHapticEffect.Tap -> sh(0.50f) to persistentListOf(pt(0.14f, 0.55f, 5), end(0.48f, 6))

            MochiHapticEffect.MicroTick -> sh(0.32f) to persistentListOf(pt(0.14f, 0.36f, 5), end(0.30f, 6))

            MochiHapticEffect.LightClick -> sh(0.62f) to persistentListOf(pt(0.20f, 0.64f, 6), end(0.58f, 6))

            MochiHapticEffect.Selection -> sh(0.56f) to persistentListOf(pt(0.24f, 0.58f, 6), end(0.52f, 7))

            is MochiHapticEffect.Tick -> {
                val sEff = (0.32f + 0.44f * effect.s + 0.08f * effect.v).coerceIn(0f, 1f)
                val iPeak = (0.14f + 0.18f * effect.v).coerceIn(0.14f, 0.32f)
                sh(sEff) to persistentListOf(pt(iPeak, sEff, 5), end(sEff, 6))
            }

            MochiHapticEffect.LowTick -> sh(0.24f) to persistentListOf(pt(0.18f, 0.26f, 7), end(0.20f, 7))

            MochiHapticEffect.Click -> sh(0.60f) to persistentListOf(pt(0.34f, 0.62f, 7), end(0.56f, 8))

            MochiHapticEffect.HeavyClick -> sh(0.54f) to persistentListOf(
                pt(0.58f, 0.58f, 8),
                pt(0.04f, 0.36f, 12),
                pt(0.48f, 0.26f, 10),
                end(0.20f, 10),
            )

            is MochiHapticEffect.Boundary -> {
                val p = (0.18f + 0.38f * effect.v).coerceIn(0.18f, 0.56f)
                sh(0.24f) to persistentListOf(pt(p, 0.26f, 8), pt(p * 0.28f, 0.18f, 10), end(0.14f, 10))
            }

            MochiHapticEffect.ToggleOn -> sh(0.36f) to persistentListOf(
                pt(0.16f, 0.38f, 6),
                pt(0.03f, 0.52f, 6),
                pt(0.34f, 0.72f, 8),
                end(0.68f, 9),
            )

            MochiHapticEffect.ToggleOff -> sh(0.54f) to persistentListOf(
                pt(0.22f, 0.54f, 6),
                pt(0.03f, 0.36f, 6),
                pt(0.16f, 0.26f, 8),
                end(0.20f, 9),
            )

            MochiHapticEffect.ThresholdActivate -> sh(0.34f) to persistentListOf(
                pt(0.24f, 0.48f, 12),
                pt(0.04f, 0.60f, 8),
                pt(0.40f, 0.68f, 8),
                end(0.64f, 10),
            )

            MochiHapticEffect.ThresholdDeactivate -> sh(0.42f) to persistentListOf(pt(0.18f, 0.32f, 8), end(0.20f, 10))

            MochiHapticEffect.DetentSnap -> sh(0.62f) to persistentListOf(pt(0.32f, 0.64f, 7), end(0.54f, 9))

            MochiHapticEffect.DetentPullOut -> sh(0.44f) to persistentListOf(pt(0.18f, 0.46f, 6), end(0.38f, 8))

            is MochiHapticEffect.LiquidCoalesce -> {
                val peak = (0.22f + 0.16f * effect.v).coerceIn(0.22f, 0.38f)
                sh(0.24f) to persistentListOf(pt(peak, 0.28f, 10), pt(peak * 0.45f, 0.36f, 10), end(0.28f, 10))
            }

            is MochiHapticEffect.LiquidPinchOff -> {
                val snap = (0.26f + 0.16f * effect.v).coerceIn(0.26f, 0.42f)
                sh(0.46f) to persistentListOf(pt(0.16f, 0.36f, 8), pt(0.03f, 0.58f, 6), pt(snap, 0.78f, 7), end(0.72f, 9))
            }

            is MochiHapticEffect.LongPressCharge -> {
                val d = effect.clampedDurationMillis.toLong()
                val s1 = (d * 33L / 100L).coerceAtLeast(8L)
                val s2 = (d * 34L / 100L).coerceAtLeast(8L)
                val s3 = (d * 25L / 100L).coerceAtLeast(8L)
                val s4 = (d - s1 - s2 - s3).coerceAtLeast(8L)
                sh(0.22f) to persistentListOf(pt(0.10f, 0.28f, s1), pt(0.24f, 0.44f, s2), pt(0.44f, 0.64f, s3), end(0.64f, s4))
            }

            MochiHapticEffect.LongPressPop -> sh(0.36f) to persistentListOf(
                pt(0.26f, 0.46f, 10),
                pt(0.04f, 0.56f, 10),
                pt(0.38f, 0.64f, 8),
                end(0.58f, 10),
            )

            MochiHapticEffect.DragPickup -> sh(0.36f) to persistentListOf(
                pt(0.26f, 0.46f, 10),
                pt(0.04f, 0.56f, 10),
                pt(0.36f, 0.62f, 8),
                end(0.58f, 10),
            )

            MochiHapticEffect.DragDrop -> sh(0.48f) to persistentListOf(
                pt(0.18f, 0.50f, 6),
                pt(0.03f, 0.34f, 8),
                pt(0.34f, 0.28f, 10),
                end(0.20f, 10),
            )

            is MochiHapticEffect.OverscrollBounce -> {
                val aPeak = (0.16f + 0.28f * effect.v).coerceIn(0.16f, 0.44f)
                sh(0.18f) to persistentListOf(pt(aPeak, 0.24f, 11), pt(aPeak * 0.35f, 0.16f, 12), end(0.12f, 12))
            }

            MochiHapticEffect.Success -> sh(0.36f) to persistentListOf(
                pt(0.24f, 0.40f, 8),
                pt(0.02f, 0.48f, 64),
                pt(0.48f, 0.76f, 9),
                end(0.74f, 14),
            )

            MochiHapticEffect.Warning -> sh(0.30f) to persistentListOf(
                pt(0.42f, 0.34f, 10),
                pt(0.02f, 0.30f, 86),
                pt(0.50f, 0.30f, 10),
                end(0.24f, 14),
            )

            MochiHapticEffect.Error -> sh(0.56f) to persistentListOf(
                pt(0.62f, 0.58f, 9),
                pt(0.02f, 0.48f, 53),
                pt(0.48f, 0.44f, 9),
                pt(0.02f, 0.34f, 53),
                pt(0.36f, 0.28f, 10),
                end(0.22f, 12),
            )

            MochiHapticEffect.Destructive -> sh(0.52f) to persistentListOf(
                pt(0.58f, 0.54f, 8),
                pt(0.04f, 0.32f, 10),
                pt(0.52f, 0.22f, 14),
                end(0.16f, 16),
            )

            MochiHapticEffect.Heartbeat -> sh(0.20f) to persistentListOf(
                pt(0.48f, 0.22f, 16),
                pt(0.02f, 0.20f, 132),
                pt(0.58f, 0.42f, 12),
                end(0.34f, 18),
            )

            is MochiHapticEffect.ContinuousTexture -> sh(effect.s) to persistentListOf(
                pt((0.20f + 0.38f * effect.i).coerceIn(0f, 1f), effect.s, 10),
                end(effect.s, 12),
            )

            is MochiHapticEffect.CustomHe -> {
                val compiled = MochiHeCompiler.compileToEnvelope(
                    effect.heJson,
                    amplitudeScale = (effect.clampedAmplitude / 255f) * intensityScale,
                    freqOffset = effect.clampedFreqOffset + (sharpnessBias * 32f).roundToInt(),
                )
                if (compiled != null) {
                    compiled.initialSharpness to compiled.controlPoints
                } else {
                    sh(0.5f) to persistentListOf(pt(0.35f, 0.5f, 8), end(0.5f, 8))
                }
            }

            is MochiHapticEffect.CustomEnvelope -> {
                val scaled = effect.controlPoints.mapIndexed { idx, cp ->
                    if (idx == effect.controlPoints.lastIndex) {
                        end(cp.sharpness, cp.durationMillis)
                    } else {
                        pt(cp.intensity, cp.sharpness, cp.durationMillis)
                    }
                }.toImmutableList()
                sh(effect.initialSharpness) to scaled
            }

            is MochiHapticEffect.SoundPaired -> MochiSoundHaptics.toBasicEnvelope(effect, intensityScale, sharpnessBias)
        }
    }
}

public fun MochiHapticEffect.envelopeTrace(
    intensityScale: Float = 1f,
    sharpnessBias: Float = 0f,
): Pair<Float, ImmutableList<MochiEnvelopePoint>> = MochiHapticRecipes.toBasicEnvelope(this, intensityScale, sharpnessBias)
