// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import kotlin.math.max
import kotlin.math.min

internal class BackendAndroid16Envelope(
    val supported: Boolean,
    val minFrequencyHz: Float,
    val maxFrequencyHz: Float,
    val maxAccelerationGs: Float,
    val resonantFrequencyHz: Float,
    val qFactor: Float,
    val minControlPointDurationMillis: Long,
    val maxControlPointDurationMillis: Long,
    val maxControlPoints: Int,
) {
    val canSweepResonantFrequency: Boolean =
        supported &&
            minFrequencyHz.isFinite() &&
            maxFrequencyHz.isFinite() &&
            maxFrequencyHz > minFrequencyHz &&
            resonantFrequencyHz.isFinite() &&
            resonantFrequencyHz in minFrequencyHz..maxFrequencyHz

    fun buildEffect(effect: MochiHapticEffect, spec: MochiHapticSpec): VibrationEffect? {
        if (!supported || Build.VERSION.SDK_INT < 36) return null
        val gain = spec.clampedIntensity
        val bias = spec.clampedSharpnessBias
        if (canSweepResonantFrequency) {
            Api36EnvelopeImpl.tryBuildResonantWaveform(
                effect = effect,
                f0 = resonantFrequencyHz,
                minHz = minFrequencyHz,
                maxHz = maxFrequencyHz,
                gain = gain,
                bias = bias,
                minDur = minControlPointDurationMillis,
                maxDur = maxControlPointDurationMillis,
            )?.let { return it }
        }
        val (initSharpness, points) = MochiHapticRecipes.toBasicEnvelope(effect, gain, bias)
        return Api36EnvelopeImpl.buildBasic(
            initialSharpness = initSharpness,
            points = points,
            minDur = minControlPointDurationMillis,
            maxDur = maxControlPointDurationMillis,
            maxPoints = maxControlPoints,
        )
    }

    companion object {
        val Unsupported = BackendAndroid16Envelope(
            supported = false,
            minFrequencyHz = Float.NaN,
            maxFrequencyHz = Float.NaN,
            maxAccelerationGs = Float.NaN,
            resonantFrequencyHz = Float.NaN,
            qFactor = Float.NaN,
            minControlPointDurationMillis = 1L,
            maxControlPointDurationMillis = 1000L,
            maxControlPoints = 16,
        )

        fun probe(vibrator: Vibrator?): BackendAndroid16Envelope {
            if (vibrator == null) return Unsupported
            val resonant = if (Build.VERSION.SDK_INT >= 34) Api34ResonanceImpl.resonantFrequency(vibrator) else Float.NaN
            val q = if (Build.VERSION.SDK_INT >= 34) Api34ResonanceImpl.qFactor(vibrator) else Float.NaN
            if (Build.VERSION.SDK_INT < 36) {
                return Unsupported.copyWithResonance(resonant, q)
            }
            return Api36EnvelopeImpl.probe(vibrator, resonant, q)
        }

        internal fun clampResonantFrequencyHz(f0: Float, minHz: Float, maxHz: Float, mult: Float, sharpnessBias: Float = 0f): Float {
            val lowBoundHz = max(minHz, f0 * 0.78f).coerceAtMost(maxHz)
            val highBoundHz = min(maxHz, f0 * 1.22f).coerceAtLeast(lowBoundHz)
            val freqScale = 1f + sharpnessBias * 0.25f
            return (f0 * mult * freqScale).coerceIn(lowBoundHz, highBoundHz)
        }

        private fun BackendAndroid16Envelope.copyWithResonance(resonant: Float, q: Float): BackendAndroid16Envelope =
            BackendAndroid16Envelope(
                supported = supported,
                minFrequencyHz = minFrequencyHz,
                maxFrequencyHz = maxFrequencyHz,
                maxAccelerationGs = maxAccelerationGs,
                resonantFrequencyHz = resonant,
                qFactor = q,
                minControlPointDurationMillis = minControlPointDurationMillis,
                maxControlPointDurationMillis = maxControlPointDurationMillis,
                maxControlPoints = maxControlPoints,
            )
    }
}

@RequiresApi(34)
private object Api34ResonanceImpl {
    @DoNotInline
    fun resonantFrequency(vibrator: Vibrator): Float = runCatching { vibrator.resonantFrequency }.getOrDefault(Float.NaN)

    @DoNotInline
    fun qFactor(vibrator: Vibrator): Float = runCatching { vibrator.qFactor }.getOrDefault(Float.NaN)
}

@RequiresApi(36)
private object Api36EnvelopeImpl {
    @DoNotInline
    fun probe(vibrator: Vibrator, resonantHz: Float, qFactor: Float): BackendAndroid16Envelope = runCatching {
        val envSupported = vibrator.areEnvelopeEffectsSupported()
        val profile = vibrator.frequencyProfile
        if (!envSupported || profile == null) {
            return BackendAndroid16Envelope(
                supported = false,
                minFrequencyHz = profile?.minFrequencyHz ?: Float.NaN,
                maxFrequencyHz = profile?.maxFrequencyHz ?: Float.NaN,
                maxAccelerationGs = profile?.maxOutputAccelerationGs ?: Float.NaN,
                resonantFrequencyHz = resonantHz,
                qFactor = qFactor,
                minControlPointDurationMillis = 1L,
                maxControlPointDurationMillis = 1000L,
                maxControlPoints = 16,
            )
        }
        val info = vibrator.envelopeEffectInfo
        val minDur = info.minControlPointDurationMillis.coerceAtLeast(1L)
        val maxDur = info.maxControlPointDurationMillis.coerceAtLeast(minDur)
        val maxPts = info.maxSize.coerceIn(2, 64)
        BackendAndroid16Envelope(
            supported = true,
            minFrequencyHz = profile.minFrequencyHz,
            maxFrequencyHz = profile.maxFrequencyHz,
            maxAccelerationGs = profile.maxOutputAccelerationGs,
            resonantFrequencyHz = resonantHz,
            qFactor = qFactor,
            minControlPointDurationMillis = minDur,
            maxControlPointDurationMillis = maxDur,
            maxControlPoints = maxPts,
        )
    }.getOrElse {
        BackendAndroid16Envelope(
            supported = false,
            minFrequencyHz = Float.NaN,
            maxFrequencyHz = Float.NaN,
            maxAccelerationGs = Float.NaN,
            resonantFrequencyHz = resonantHz,
            qFactor = qFactor,
            minControlPointDurationMillis = 1L,
            maxControlPointDurationMillis = 1000L,
            maxControlPoints = 16,
        )
    }

    @DoNotInline
    fun buildBasic(
        initialSharpness: Float,
        points: List<MochiEnvelopePoint>,
        minDur: Long,
        maxDur: Long,
        maxPoints: Int,
    ): VibrationEffect? = runCatching {
        if (points.isEmpty()) return null
        val builder = VibrationEffect.BasicEnvelopeBuilder()
            .setInitialSharpness(initialSharpness.coerceIn(0f, 1f))
        val limit = points.size.coerceAtMost(maxPoints)
        for (idx in 0 until limit) {
            val pt = points[idx]
            val isLast = idx == limit - 1
            val intensity = if (isLast) 0f else pt.intensity.coerceIn(0f, 1f)
            val sharpness = pt.sharpness.coerceIn(0f, 1f)
            val dur = pt.durationMillis.coerceIn(minDur, maxDur)
            builder.addControlPoint(intensity, sharpness, dur)
        }
        builder.build()
    }.getOrNull()

    @DoNotInline
    fun tryBuildResonantWaveform(
        effect: MochiHapticEffect,
        f0: Float,
        minHz: Float,
        maxHz: Float,
        gain: Float,
        bias: Float,
        minDur: Long,
        maxDur: Long,
    ): VibrationEffect? = runCatching {
        fun hz(mult: Float): Float = BackendAndroid16Envelope.clampResonantFrequencyHz(f0, minHz, maxHz, mult, bias)
        fun amp(a: Float): Float = (a * gain).coerceIn(0f, 1f)
        fun d(ms: Long): Long = ms.coerceIn(minDur, maxDur)

        when (effect) {
            is MochiHapticEffect.Boundary -> {
                val peak = amp(0.18f + 0.36f * effect.v)
                VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(hz(0.86f))
                    .addControlPoint(peak, hz(0.82f), d(8))
                    .addControlPoint(peak * 0.25f, hz(0.78f), d(10))
                    .addControlPoint(0f, hz(0.78f), d(10))
                    .build()
            }

            is MochiHapticEffect.LiquidCoalesce -> {
                val peak = amp(0.22f + 0.16f * effect.v)
                VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(hz(0.84f))
                    .addControlPoint(peak, hz(0.88f), d(10))
                    .addControlPoint(peak * 0.35f, hz(0.94f), d(10))
                    .addControlPoint(0f, hz(0.88f), d(10))
                    .build()
            }

            is MochiHapticEffect.LiquidPinchOff -> {
                val snap = amp(0.26f + 0.16f * effect.v)
                VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(hz(0.94f))
                    .addControlPoint(amp(0.14f), hz(0.86f), d(8))
                    .addControlPoint(snap, hz(1.16f), d(7))
                    .addControlPoint(0f, hz(1.10f), d(9))
                    .build()
            }

            MochiHapticEffect.Destructive -> {
                VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(hz(0.96f))
                    .addControlPoint(amp(0.56f), hz(0.84f), d(8))
                    .addControlPoint(amp(0.46f), hz(0.78f), d(14))
                    .addControlPoint(0f, hz(0.78f), d(16))
                    .build()
            }

            is MochiHapticEffect.OverscrollBounce -> {
                val peak = amp(0.16f + 0.26f * effect.v)
                VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(hz(0.80f))
                    .addControlPoint(peak, hz(0.88f), d(11))
                    .addControlPoint(peak * 0.32f, hz(0.80f), d(12))
                    .addControlPoint(0f, hz(0.78f), d(12))
                    .build()
            }

            MochiHapticEffect.Heartbeat -> {
                VibrationEffect.WaveformEnvelopeBuilder()
                    .setInitialFrequencyHz(hz(0.82f))
                    .addControlPoint(amp(0.46f), hz(0.86f), d(16))
                    .addControlPoint(0f, hz(0.80f), d(132))
                    .addControlPoint(amp(0.56f), hz(1.04f), d(12))
                    .addControlPoint(0f, hz(0.94f), d(18))
                    .build()
            }

            else -> null
        }
    }.getOrNull()
}
