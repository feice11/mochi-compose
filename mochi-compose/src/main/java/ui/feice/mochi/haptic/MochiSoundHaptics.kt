// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.sound.MochiSoundCue

/** 每个 [MochiSoundCue] 一对一对应的定制触觉配方表（脉冲时刻严格对齐声学起音点）。 */
public object MochiSoundHaptics {
    internal enum class PulseKind {
        LOW_TICK,
        TICK,
        CLICK,
        THUD,
        QUICK_RISE,
        QUICK_FALL,
    }

    internal class Pulse(val onsetMs: Int, val kind: PulseKind, val primitiveScale: Float, val waveformDurMs: Long, val waveformAmp: Int)

    internal class Entry(
        val cue: MochiSoundCue,
        val throttleClass: SemanticThrottleClass,
        val rank: Int,
        val predefinedEffect: Int,
        val baseHeAmp: Int,
        val initialSharpness: Float,
        val pulses: Array<Pulse>,
        val envelope: ImmutableList<MochiEnvelopePoint>,
        val heJson: String,
    )

    private fun p(onsetMs: Int, kind: PulseKind, scale: Float, durMs: Long, amp: Int): Pulse = Pulse(onsetMs, kind, scale, durMs, amp)

    private fun ep(i: Float, s: Float, ms: Long): MochiEnvelopePoint = MochiEnvelopePoint(i, s, ms)

    private val entries: Array<Entry> = Array(MochiSoundCue.entries.size) { ordinal ->
        when (val cue = MochiSoundCue.entries[ordinal]) {
            MochiSoundCue.Tap -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 82,
                initialSharpness = 0.48f,
                pulses = arrayOf(p(0, PulseKind.LOW_TICK, 0.13f, 5L, 22)),
                envelope = persistentListOf(ep(0.13f, 0.50f, 5), ep(0f, 0.44f, 6)),
                heJson = mochiHeEffect("SoundTap") { transient(0, intensity = 15, frequency = 46) },
            )

            MochiSoundCue.Light -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 116,
                initialSharpness = 0.66f,
                pulses = arrayOf(p(0, PulseKind.TICK, 0.21f, 6L, 42)),
                envelope = persistentListOf(ep(0.22f, 0.68f, 4), ep(0.10f, 0.42f, 4), ep(0f, 0.38f, 6)),
                heJson = mochiHeEffect("SoundLight") {
                    transient(0, intensity = 26, frequency = 66)
                    transient(10, intensity = 12, frequency = 38)
                },
            )

            MochiSoundCue.Selection -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 126,
                initialSharpness = 0.56f,
                pulses = arrayOf(p(0, PulseKind.TICK, 0.24f, 6L, 50)),
                envelope = persistentListOf(ep(0.25f, 0.56f, 6), ep(0f, 0.48f, 9)),
                heJson = mochiHeEffect("SoundSelection") { transient(0, intensity = 29, frequency = 56) },
            )

            MochiSoundCue.Tick -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.TICK,
                rank = MochiHapticRecipes.RANK_TICK,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 104,
                initialSharpness = 0.62f,
                pulses = arrayOf(p(0, PulseKind.TICK, 0.17f, 5L, 34)),
                envelope = persistentListOf(ep(0.18f, 0.64f, 4), ep(0f, 0.58f, 5)),
                heJson = mochiHeEffect("SoundTick") { transient(0, intensity = 22, frequency = 62) },
            )

            MochiSoundCue.SoftTick -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.TICK,
                rank = MochiHapticRecipes.RANK_TICK,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 96,
                initialSharpness = 0.26f,
                pulses = arrayOf(p(0, PulseKind.LOW_TICK, 0.16f, 6L, 30)),
                envelope = persistentListOf(ep(0.16f, 0.28f, 6), ep(0f, 0.22f, 7)),
                heJson = mochiHeEffect("SoundSoftTick") { transient(0, intensity = 19, frequency = 28) },
            )

            MochiSoundCue.ToggleOn -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 160,
                initialSharpness = 0.36f,
                // 对齐 toggle_on 0ms 越死点 + 11ms 落锁双音
                pulses = arrayOf(
                    p(0, PulseKind.LOW_TICK, 0.14f, 5L, 30),
                    p(11, PulseKind.CLICK, 0.33f, 7L, 76),
                ),
                envelope = persistentListOf(
                    ep(0.15f, 0.38f, 5),
                    ep(0.03f, 0.52f, 6),
                    ep(0.34f, 0.72f, 7),
                    ep(0f, 0.66f, 8),
                ),
                heJson = mochiHeEffect("SoundToggleOn") {
                    transient(0, intensity = 20, frequency = 36)
                    transient(11, intensity = 45, frequency = 66)
                },
            )

            MochiSoundCue.ToggleOff -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 136,
                initialSharpness = 0.56f,
                // 对齐 toggle_off 0ms 脱扣 + 10ms 回落双音
                pulses = arrayOf(
                    p(0, PulseKind.TICK, 0.22f, 5L, 48),
                    p(10, PulseKind.LOW_TICK, 0.14f, 7L, 30),
                ),
                envelope = persistentListOf(
                    ep(0.23f, 0.56f, 5),
                    ep(0.03f, 0.36f, 5),
                    ep(0.15f, 0.26f, 7),
                    ep(0f, 0.20f, 8),
                ),
                heJson = mochiHeEffect("SoundToggleOff") {
                    transient(0, intensity = 28, frequency = 54)
                    transient(10, intensity = 19, frequency = 26)
                },
            )

            MochiSoundCue.Snap -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 154,
                initialSharpness = 0.64f,
                pulses = arrayOf(p(0, PulseKind.CLICK, 0.30f, 7L, 66)),
                envelope = persistentListOf(ep(0.31f, 0.66f, 5), ep(0.14f, 0.34f, 5), ep(0f, 0.30f, 7)),
                heJson = mochiHeEffect("SoundSnap") { transient(0, intensity = 42, frequency = 60) },
            )

            MochiSoundCue.PullOut -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 114,
                initialSharpness = 0.42f,
                pulses = arrayOf(p(0, PulseKind.LOW_TICK, 0.19f, 6L, 38)),
                envelope = persistentListOf(ep(0.19f, 0.42f, 5), ep(0.08f, 0.58f, 6), ep(0f, 0.52f, 6)),
                heJson = mochiHeEffect("SoundPullOut") { transient(0, intensity = 24, frequency = 48) },
            )

            MochiSoundCue.ThresholdActivate -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 172,
                initialSharpness = 0.38f,
                // 对齐 threshold_on 0ms 蓄势 + 20ms 落扣
                pulses = arrayOf(
                    p(0, PulseKind.QUICK_RISE, 0.23f, 9L, 44),
                    p(20, PulseKind.CLICK, 0.37f, 8L, 86),
                ),
                envelope = persistentListOf(
                    ep(0.22f, 0.44f, 12),
                    ep(0.04f, 0.58f, 8),
                    ep(0.38f, 0.70f, 7),
                    ep(0f, 0.64f, 9),
                ),
                heJson = mochiHeEffect("SoundThresholdOn") {
                    continuous(0, durationMillis = 18, intensity = 30, frequency = 42) { point(12, 0.82f, 10) }
                    transient(20, intensity = 52, frequency = 62)
                },
            )

            MochiSoundCue.ThresholdDeactivate -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 116,
                initialSharpness = 0.40f,
                pulses = arrayOf(p(0, PulseKind.QUICK_FALL, 0.19f, 8L, 36)),
                envelope = persistentListOf(ep(0.19f, 0.40f, 7), ep(0f, 0.20f, 11)),
                heJson = mochiHeEffect("SoundThresholdOff") { transient(0, intensity = 25, frequency = 30) },
            )

            MochiSoundCue.Rise -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 174,
                initialSharpness = 0.36f,
                // 对齐 rise 0ms 底座托起 + 20ms 玻璃浮空
                pulses = arrayOf(
                    p(0, PulseKind.QUICK_RISE, 0.25f, 9L, 50),
                    p(20, PulseKind.TICK, 0.33f, 8L, 76),
                ),
                envelope = persistentListOf(
                    ep(0.24f, 0.38f, 12),
                    ep(0.04f, 0.54f, 8),
                    ep(0.35f, 0.64f, 8),
                    ep(0f, 0.58f, 12),
                ),
                heJson = mochiHeEffect("SoundRise") {
                    continuous(0, durationMillis = 18, intensity = 32, frequency = 40) { point(12, 0.84f, 10) }
                    transient(20, intensity = 48, frequency = 60)
                },
            )

            MochiSoundCue.Pickup -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 152,
                initialSharpness = 0.34f,
                // 对齐 pickup 0ms 指腹剥离 + 9ms 轻提
                pulses = arrayOf(
                    p(0, PulseKind.LOW_TICK, 0.15f, 4L, 30),
                    p(9, PulseKind.TICK, 0.27f, 6L, 62),
                ),
                envelope = persistentListOf(
                    ep(0.15f, 0.34f, 4),
                    ep(0.03f, 0.48f, 5),
                    ep(0.28f, 0.60f, 6),
                    ep(0f, 0.54f, 8),
                ),
                heJson = mochiHeEffect("SoundPickup") {
                    transient(0, intensity = 20, frequency = 34)
                    transient(9, intensity = 38, frequency = 58)
                },
            )

            MochiSoundCue.Settle -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 160,
                initialSharpness = 0.52f,
                // 对齐 settle 0ms 擦边 + 14ms 木座落定
                pulses = arrayOf(
                    p(0, PulseKind.TICK, 0.17f, 5L, 34),
                    p(14, PulseKind.THUD, 0.30f, 9L, 68),
                ),
                envelope = persistentListOf(
                    ep(0.17f, 0.54f, 5),
                    ep(0.03f, 0.36f, 9),
                    ep(0.32f, 0.26f, 9),
                    ep(0f, 0.18f, 10),
                ),
                heJson = mochiHeEffect("SoundSettle") {
                    transient(0, intensity = 24, frequency = 50)
                    transient(14, intensity = 44, frequency = 24)
                },
            )

            MochiSoundCue.Boundary -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.BOUNDARY,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 148,
                initialSharpness = 0.22f,
                pulses = arrayOf(p(0, PulseKind.THUD, 0.34f, 10L, 78)),
                envelope = persistentListOf(ep(0.36f, 0.22f, 8), ep(0.12f, 0.16f, 10), ep(0f, 0.12f, 9)),
                heJson = mochiHeEffect("SoundBoundary") { transient(0, intensity = 48, frequency = 22) },
            )

            MochiSoundCue.LiquidCoalesce -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_TICK,
                baseHeAmp = 138,
                initialSharpness = 0.24f,
                pulses = arrayOf(p(0, PulseKind.THUD, 0.26f, 10L, 56)),
                envelope = persistentListOf(ep(0.27f, 0.26f, 10), ep(0.15f, 0.40f, 10), ep(0f, 0.32f, 10)),
                heJson = mochiHeEffect("SoundCoalesce") {
                    continuous(0, durationMillis = 24, intensity = 38, frequency = 28) { point(10, 0.86f, 8) }
                },
            )

            MochiSoundCue.LiquidPinchOff -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_STANDARD,
                predefinedEffect = BackendAndroidComposition.EFFECT_CLICK,
                baseHeAmp = 148,
                initialSharpness = 0.34f,
                // 对齐 pinch_off 0ms 液颈拉细 + 14ms 毛细崩断
                pulses = arrayOf(
                    p(0, PulseKind.LOW_TICK, 0.15f, 6L, 30),
                    p(14, PulseKind.TICK, 0.33f, 6L, 74),
                ),
                envelope = persistentListOf(
                    ep(0.15f, 0.34f, 8),
                    ep(0.03f, 0.56f, 6),
                    ep(0.34f, 0.78f, 6),
                    ep(0f, 0.72f, 8),
                ),
                heJson = mochiHeEffect("SoundPinchOff") {
                    transient(0, intensity = 21, frequency = 36)
                    transient(14, intensity = 46, frequency = 70)
                },
            )

            MochiSoundCue.Success -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_DOUBLE_CLICK,
                baseHeAmp = 192,
                initialSharpness = 0.38f,
                // 对齐 success 0ms D5 + 72ms A5 双音
                pulses = arrayOf(
                    p(0, PulseKind.LOW_TICK, 0.24f, 8L, 52),
                    p(72, PulseKind.CLICK, 0.46f, 9L, 108),
                ),
                envelope = persistentListOf(
                    ep(0.25f, 0.42f, 8),
                    ep(0.02f, 0.50f, 64),
                    ep(0.48f, 0.74f, 9),
                    ep(0f, 0.70f, 15),
                ),
                heJson = mochiHeEffect("SoundSuccess") {
                    transient(0, intensity = 34, frequency = 44)
                    transient(72, intensity = 60, frequency = 68)
                },
            )

            MochiSoundCue.Warning -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_DOUBLE_CLICK,
                baseHeAmp = 196,
                initialSharpness = 0.32f,
                // 对齐 warning 0ms F#4 + 96ms D#4 制音双叩
                pulses = arrayOf(
                    p(0, PulseKind.THUD, 0.40f, 10L, 88),
                    p(96, PulseKind.THUD, 0.46f, 10L, 102),
                ),
                envelope = persistentListOf(
                    ep(0.42f, 0.34f, 10),
                    ep(0.02f, 0.30f, 86),
                    ep(0.48f, 0.28f, 10),
                    ep(0f, 0.22f, 14),
                ),
                heJson = mochiHeEffect("SoundWarning") {
                    transient(0, intensity = 54, frequency = 34)
                    transient(96, intensity = 60, frequency = 30)
                },
            )

            MochiSoundCue.Error -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_DOUBLE_CLICK,
                baseHeAmp = 216,
                initialSharpness = 0.56f,
                // 对齐 error 0 / 62 / 124ms 三连顿挫
                pulses = arrayOf(
                    p(0, PulseKind.CLICK, 0.58f, 9L, 140),
                    p(62, PulseKind.CLICK, 0.45f, 9L, 108),
                    p(124, PulseKind.THUD, 0.34f, 10L, 80),
                ),
                envelope = persistentListOf(
                    ep(0.60f, 0.58f, 9),
                    ep(0.02f, 0.48f, 53),
                    ep(0.47f, 0.44f, 9),
                    ep(0.02f, 0.34f, 53),
                    ep(0.35f, 0.28f, 10),
                    ep(0f, 0.22f, 12),
                ),
                heJson = mochiHeEffect("SoundError") {
                    transient(0, intensity = 72, frequency = 54)
                    transient(62, intensity = 56, frequency = 44)
                    transient(124, intensity = 42, frequency = 28)
                },
            )

            MochiSoundCue.Destructive -> Entry(
                cue = cue,
                throttleClass = SemanticThrottleClass.DISCRETE,
                rank = MochiHapticRecipes.RANK_CRITICAL,
                predefinedEffect = BackendAndroidComposition.EFFECT_HEAVY_CLICK,
                baseHeAmp = 214,
                initialSharpness = 0.60f,
                // 对齐 destructive 0ms 薄壳切入 + 18ms 低频腔体闷沉
                pulses = arrayOf(
                    p(0, PulseKind.CLICK, 0.54f, 8L, 134),
                    p(18, PulseKind.THUD, 0.50f, 12L, 114),
                ),
                envelope = persistentListOf(
                    ep(0.56f, 0.62f, 8),
                    ep(0.04f, 0.34f, 10),
                    ep(0.50f, 0.22f, 14),
                    ep(0f, 0.16f, 16),
                ),
                heJson = mochiHeEffect("SoundDestructive") {
                    transient(0, intensity = 66, frequency = 58)
                    continuous(18, durationMillis = 30, intensity = 52, frequency = 22) { point(10, 0.86f, -6) }
                },
            )
        }
    }

    internal fun entryOf(cue: MochiSoundCue): Entry = entries[cue.ordinal]

    public fun effectFor(cue: MochiSoundCue, scale: Float = 1f): MochiHapticEffect = MochiHapticEffect.SoundPaired(cue, scale)

    public fun onsetMillis(cue: MochiSoundCue): IntArray {
        val pulses = entryOf(cue).pulses
        return IntArray(pulses.size) { pulses[it].onsetMs }
    }

    internal fun resolveCompositionSteps(
        effect: MochiHapticEffect.SoundPaired,
        spec: MochiHapticSpec,
        comp: BackendAndroidComposition,
        primitiveDurationsMs: IntArray,
    ): List<BackendAndroidComposition.PrimitivePauseStep> {
        val entry = entryOf(effect.cue)
        val totalGain = (spec.clampedIntensity * effect.s).coerceIn(0.15f, 1.5f)
        val canFallbackWaveform = comp.hasAmplitudeControl && spec.backendPolicy != MochiHapticBackend.AndroidComposition
        val out = ArrayList<BackendAndroidComposition.PrimitivePauseStep>(entry.pulses.size)
        var prevEndMs = 0

        for (pulse in entry.pulses) {
            val (id, ratio) = mapPulsePrimitive(pulse.kind, comp, canFallbackWaveform) ?: return emptyList()
            val sc = (pulse.primitiveScale * ratio * totalGain).coerceIn(0.04f, 1.0f)
            val pause = if (out.isEmpty()) {
                pulse.onsetMs.coerceAtLeast(0)
            } else {
                max(4, pulse.onsetMs - prevEndMs)
            }
            out.add(BackendAndroidComposition.PrimitivePauseStep(id, sc, pause))
            val dur = primitiveDurationsMs.getOrElse(id) { 10 }.coerceAtLeast(6)
            val actualStart = if (out.size == 1) pause else prevEndMs + pause
            prevEndMs = actualStart + dur
        }
        return out
    }

    private fun mapPulsePrimitive(kind: PulseKind, comp: BackendAndroidComposition, canFallbackWaveform: Boolean): Pair<Int, Float>? =
        when (kind) {
            PulseKind.LOW_TICK -> when {
                comp.supportsPrimitive(BackendAndroidComposition.ID_LOW_TICK) -> BackendAndroidComposition.ID_LOW_TICK to 1f
                comp.supportsPrimitive(BackendAndroidComposition.ID_TICK) -> BackendAndroidComposition.ID_TICK to 0.78f
                comp.supportsPrimitive(BackendAndroidComposition.ID_CLICK) -> BackendAndroidComposition.ID_CLICK to 0.62f
                else -> null
            }

            PulseKind.TICK -> when {
                comp.supportsPrimitive(BackendAndroidComposition.ID_TICK) -> BackendAndroidComposition.ID_TICK to 1f
                comp.supportsPrimitive(BackendAndroidComposition.ID_LOW_TICK) -> BackendAndroidComposition.ID_LOW_TICK to 1.12f
                comp.supportsPrimitive(BackendAndroidComposition.ID_CLICK) -> BackendAndroidComposition.ID_CLICK to 0.70f
                else -> null
            }

            PulseKind.CLICK -> when {
                comp.supportsPrimitive(BackendAndroidComposition.ID_CLICK) -> BackendAndroidComposition.ID_CLICK to 1f
                comp.supportsPrimitive(BackendAndroidComposition.ID_TICK) -> BackendAndroidComposition.ID_TICK to 1.12f
                comp.supportsPrimitive(BackendAndroidComposition.ID_LOW_TICK) -> BackendAndroidComposition.ID_LOW_TICK to 1.25f
                else -> null
            }

            PulseKind.THUD -> when {
                comp.supportsPrimitive(BackendAndroidComposition.ID_THUD) -> BackendAndroidComposition.ID_THUD to 1f

                comp.supportsPrimitive(BackendAndroidComposition.ID_QUICK_FALL) -> BackendAndroidComposition.ID_QUICK_FALL to 0.92f

                comp.supportsPrimitive(BackendAndroidComposition.ID_LOW_TICK) -> BackendAndroidComposition.ID_LOW_TICK to 0.88f

                !canFallbackWaveform && comp.supportsPrimitive(BackendAndroidComposition.ID_TICK) ->
                    BackendAndroidComposition.ID_TICK to 0.72f

                else -> null
            }

            PulseKind.QUICK_RISE -> when {
                comp.supportsPrimitive(BackendAndroidComposition.ID_QUICK_RISE) -> BackendAndroidComposition.ID_QUICK_RISE to 1f
                comp.supportsPrimitive(BackendAndroidComposition.ID_SPIN) -> BackendAndroidComposition.ID_SPIN to 0.88f
                comp.supportsPrimitive(BackendAndroidComposition.ID_LOW_TICK) -> BackendAndroidComposition.ID_LOW_TICK to 0.85f
                comp.supportsPrimitive(BackendAndroidComposition.ID_TICK) -> BackendAndroidComposition.ID_TICK to 0.74f
                else -> null
            }

            PulseKind.QUICK_FALL -> when {
                comp.supportsPrimitive(BackendAndroidComposition.ID_QUICK_FALL) -> BackendAndroidComposition.ID_QUICK_FALL to 1f

                comp.supportsPrimitive(BackendAndroidComposition.ID_LOW_TICK) -> BackendAndroidComposition.ID_LOW_TICK to 0.88f

                !canFallbackWaveform && comp.supportsPrimitive(BackendAndroidComposition.ID_TICK) ->
                    BackendAndroidComposition.ID_TICK to 0.72f

                else -> null
            }
        }

    internal fun toAmplitudeWaveform(effect: MochiHapticEffect.SoundPaired, intensityScale: Float): AmplitudeWaveformSpec {
        val entry = entryOf(effect.cue)
        val gain = (intensityScale * effect.s).coerceIn(0.15f, 1.5f)
        val pulses = entry.pulses
        val timings = LongArray(pulses.size * 2)
        val amps = IntArray(pulses.size * 2)
        var prevEndMs = 0L
        for (idx in pulses.indices) {
            val p = pulses[idx]
            val gap = if (idx == 0) p.onsetMs.toLong().coerceAtLeast(0L) else max(4L, p.onsetMs.toLong() - prevEndMs)
            val dur = p.waveformDurMs.coerceAtLeast(4L)
            timings[idx * 2] = gap
            amps[idx * 2] = 0
            timings[idx * 2 + 1] = dur
            amps[idx * 2 + 1] = (p.waveformAmp * gain).roundToInt().coerceIn(1, 255)
            prevEndMs = (if (idx == 0) gap else prevEndMs + gap) + dur
        }
        return AmplitudeWaveformSpec(timings, amps)
    }

    internal fun toHePayload(effect: MochiHapticEffect.SoundPaired, spec: MochiHapticSpec): MochiHapticRecipes.HeDispatchPayload {
        val entry = entryOf(effect.cue)
        val amp = (entry.baseHeAmp * spec.clampedIntensity * effect.s).roundToInt().coerceIn(1, 255)
        val freq = (spec.clampedSharpnessBias * 32f).roundToInt().coerceIn(-50, 50)
        return MochiHapticRecipes.HeDispatchPayload(entry.heJson, amp, freq)
    }

    internal fun toBasicEnvelope(
        effect: MochiHapticEffect.SoundPaired,
        intensityScale: Float,
        sharpnessBias: Float,
    ): Pair<Float, ImmutableList<MochiEnvelopePoint>> {
        val entry = entryOf(effect.cue)
        val gain = intensityScale * effect.s
        val initSharp = (entry.initialSharpness + sharpnessBias).coerceIn(0f, 1f)
        val pts = entry.envelope.mapIndexed { idx, pt ->
            val amp = if (idx == entry.envelope.lastIndex) 0f else (pt.intensity * gain).coerceIn(0f, 1f)
            MochiEnvelopePoint(amp, (pt.sharpness + sharpnessBias).coerceIn(0f, 1f), pt.durationMillis)
        }.toImmutableList()
        return initSharp to pts
    }
}
