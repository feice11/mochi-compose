// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.CombinedVibration
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import kotlin.math.max
import ui.feice.mochi.sound.MochiSoundCue

internal class BackendAndroidComposition(
    val vibrator: Vibrator?,
    private val vibratorManager: Any?,
    val hasVibrator: Boolean,
    val hasVibratePermission: Boolean,
    val hasAmplitudeControl: Boolean,
    val isMeizuOrFlyme: Boolean,
    val supportedMask: Int,
    private val primitiveDurationsMs: IntArray,
    val supportsPredefinedClickAndTick: Boolean = false,
) {
    internal data class PrimitivePauseStep(val primitiveId: Int, val scale: Float, val pauseMillis: Int)

    val canCompose: Boolean = !isMeizuOrFlyme &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        hasVibrator &&
        supportedMask != 0

    fun supportsPrimitive(primitiveId: Int): Boolean = primitiveId in 1..8 && (supportedMask and (1 shl primitiveId)) != 0

    fun vibrateCompositionOnly(context: Context, effect: MochiHapticEffect, spec: MochiHapticSpec): Boolean {
        val v = vibrator ?: return false
        if (!hasVibrator || !hasVibratePermission || !canCompose) return false
        if (spec.backendPolicy == MochiHapticBackend.SystemView) return false
        val composed = buildCompositionEffect(effect, spec) ?: return false
        val ok = dispatchVibrationEffect(context, v, composed, spec.respectSystemSettings)
        if (ok) {
            testVibrationEffectObserver?.invoke(effect, "Composition", composed)
        }
        return ok
    }

    fun vibrateOnBackground(context: Context, effect: MochiHapticEffect, spec: MochiHapticSpec): Boolean {
        val v = vibrator ?: return false
        if (!hasVibrator || !hasVibratePermission) return false
        if (spec.backendPolicy == MochiHapticBackend.SystemView) return false

        if (canCompose) {
            val composed = buildCompositionEffect(effect, spec)
            if (composed != null && dispatchVibrationEffect(context, v, composed, spec.respectSystemSettings)) {
                testVibrationEffectObserver?.invoke(effect, "Composition", composed)
                return true
            }
        }

        return vibrateWaveformOrPredefined(context, v, effect, spec)
    }

    internal fun buildHardwareEffectForInspection(
        effect: MochiHapticEffect,
        spec: MochiHapticSpec = MochiHapticSpec.Default,
        sdkInt: Int = Build.VERSION.SDK_INT,
    ): Pair<String, VibrationEffect?> {
        if (canCompose && sdkInt >= Build.VERSION_CODES.R) {
            buildCompositionEffect(effect, spec)?.let { return "Composition" to it }
        }
        if (sdkInt >= Build.VERSION_CODES.O && hasAmplitudeControl) {
            val wfSpec = MochiHapticRecipes.toAmplitudeWaveform(effect, spec.clampedIntensity)
            val wf = wfSpec?.let { Api26WaveformImpl.waveform(it.timings, it.amplitudes) }
            if (wf != null) return "AmplitudeWaveform" to wf
        }
        if (sdkInt >= Build.VERSION_CODES.Q && !isMeizuOrFlyme) {
            val preId = predefinedFor(effect)
            if (preId != null && (vibrator == null || Api29PredefinedImpl.supports(vibrator, preId))) {
                Api29PredefinedImpl.create(preId)?.let { return "Predefined" to it }
            }
        }
        return "None" to null
    }

    internal fun buildCompositionEffect(effect: MochiHapticEffect, spec: MochiHapticSpec): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val steps = resolveCompositionSteps(effect, spec)
        if (steps.isEmpty()) return null
        return Api30CompositionImpl.buildPauseComposition(steps)
    }

    fun cancel() {
        runCatching { vibrator?.cancel() }
    }

    @RequiresApi(26)
    internal fun dispatchVibrationEffect(context: Context, v: Vibrator, effect: VibrationEffect, respectSystemSettings: Boolean): Boolean {
        val useTouchUsage = !isMeizuOrFlyme && (respectSystemSettings || isSystemTouchHapticEnabled(context))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return Api33DispatchImpl.vibrate(v, context, effect, useTouchUsage)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = vibratorManager
            if (mgr != null && Api31DispatchImpl.vibrate(mgr, effect, useTouchUsage)) return true
        }
        return Api26WaveformImpl.vibrate(v, effect)
    }

    // pauseMillis 为上一原语结束后的静默间隔，避免多脉冲粘连
    internal fun resolveCompositionSteps(effect: MochiHapticEffect, spec: MochiHapticSpec): List<PrimitivePauseStep> {
        if (effect is MochiHapticEffect.SoundPaired) {
            return MochiSoundHaptics.resolveCompositionSteps(effect, spec, this, primitiveDurationsMs)
        }

        val gain = spec.clampedIntensity
        val sharpBias = spec.clampedSharpnessBias
        val strictCompositionOnly = spec.backendPolicy == MochiHapticBackend.AndroidComposition
        val canFallbackToWaveform = hasAmplitudeControl && !strictCompositionOnly

        fun sc(base: Float): Float = (base * gain).coerceIn(0.04f, 1.0f)

        fun tickStep(pauseMs: Int, preferLow: Boolean, scale: Float): PrimitivePauseStep? = when {
            preferLow && supportsPrimitive(ID_LOW_TICK) -> PrimitivePauseStep(ID_LOW_TICK, sc(scale), pauseMs)
            preferLow && supportsPrimitive(ID_TICK) -> PrimitivePauseStep(ID_TICK, sc(scale * 0.78f), pauseMs)
            supportsPrimitive(ID_TICK) -> PrimitivePauseStep(ID_TICK, sc(scale), pauseMs)
            supportsPrimitive(ID_LOW_TICK) -> PrimitivePauseStep(ID_LOW_TICK, sc(scale * 1.12f), pauseMs)
            supportsPrimitive(ID_CLICK) -> PrimitivePauseStep(ID_CLICK, sc(scale * 0.65f), pauseMs)
            else -> null
        }

        fun clickStep(pauseMs: Int, scale: Float): PrimitivePauseStep? = when {
            supportsPrimitive(ID_CLICK) -> PrimitivePauseStep(ID_CLICK, sc(scale), pauseMs)
            supportsPrimitive(ID_TICK) -> PrimitivePauseStep(ID_TICK, sc(scale * 1.10f), pauseMs)
            supportsPrimitive(ID_LOW_TICK) -> PrimitivePauseStep(ID_LOW_TICK, sc(scale * 1.25f), pauseMs)
            else -> null
        }

        fun thudStep(pauseMs: Int, scale: Float, allowLowTickSubstitute: Boolean = true): PrimitivePauseStep? = when {
            supportsPrimitive(ID_THUD) -> PrimitivePauseStep(ID_THUD, sc(scale), pauseMs)
            supportsPrimitive(ID_QUICK_FALL) -> PrimitivePauseStep(ID_QUICK_FALL, sc(scale * 0.92f), pauseMs)
            canFallbackToWaveform && !allowLowTickSubstitute -> null
            supportsPrimitive(ID_LOW_TICK) -> PrimitivePauseStep(ID_LOW_TICK, sc(scale * 0.85f), pauseMs)
            !canFallbackToWaveform && supportsPrimitive(ID_TICK) -> PrimitivePauseStep(ID_TICK, sc(scale * 0.70f), pauseMs)
            else -> null
        }

        fun riseStep(pauseMs: Int, slow: Boolean, scale: Float): PrimitivePauseStep? = when {
            slow && supportsPrimitive(ID_SLOW_RISE) -> PrimitivePauseStep(ID_SLOW_RISE, sc(scale), pauseMs)
            supportsPrimitive(ID_QUICK_RISE) -> PrimitivePauseStep(ID_QUICK_RISE, sc(scale * if (slow) 0.92f else 1f), pauseMs)
            supportsPrimitive(ID_SPIN) -> PrimitivePauseStep(ID_SPIN, sc(scale * 0.88f), pauseMs)
            canFallbackToWaveform -> null
            else -> tickStep(pauseMs, preferLow = true, scale = scale * 0.75f)
        }

        fun fallStep(pauseMs: Int, scale: Float): PrimitivePauseStep? = when {
            supportsPrimitive(ID_QUICK_FALL) -> PrimitivePauseStep(ID_QUICK_FALL, sc(scale), pauseMs)
            supportsPrimitive(ID_LOW_TICK) -> PrimitivePauseStep(ID_LOW_TICK, sc(scale * 0.88f), pauseMs)
            canFallbackToWaveform -> null
            else -> tickStep(pauseMs, preferLow = true, scale = scale * 0.72f)
        }

        return when (effect) {
            MochiHapticEffect.Tap -> listOfNotNull(tickStep(0, preferLow = true, scale = 0.14f))

            MochiHapticEffect.MicroTick -> listOfNotNull(tickStep(0, preferLow = true, scale = 0.14f))

            MochiHapticEffect.LightClick -> listOfNotNull(tickStep(0, preferLow = true, scale = 0.20f))

            MochiHapticEffect.Selection -> listOfNotNull(tickStep(0, preferLow = false, scale = 0.22f))

            is MochiHapticEffect.Tick -> {
                val effSharp = effect.s + sharpBias
                val preferLow = effSharp < 0.42f
                val baseScale = if (preferLow) {
                    (0.14f + 0.12f * effect.v).coerceIn(0.14f, 0.26f)
                } else {
                    (0.15f + 0.15f * effect.v).coerceIn(0.15f, 0.30f)
                }
                listOfNotNull(tickStep(0, preferLow = preferLow, scale = baseScale))
            }

            MochiHapticEffect.LowTick -> listOfNotNull(tickStep(0, preferLow = true, scale = 0.18f))

            MochiHapticEffect.Click -> listOfNotNull(clickStep(0, scale = 0.34f))

            MochiHapticEffect.HeavyClick -> {
                val p1 = clickStep(0, scale = 0.56f)
                val p2 = thudStep(12, scale = 0.48f)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            is MochiHapticEffect.Boundary -> {
                val s = (0.18f + 0.36f * effect.v).coerceIn(0.18f, 0.54f)
                listOfNotNull(thudStep(0, scale = s, allowLowTickSubstitute = false))
            }

            MochiHapticEffect.ToggleOn -> {
                val p1 = tickStep(0, preferLow = true, scale = 0.14f)
                val p2 = clickStep(10, scale = 0.32f)
                if (p1 != null && p2 != null) listOf(p1, p2) else listOfNotNull(p2)
            }

            MochiHapticEffect.ToggleOff -> {
                val p1 = tickStep(0, preferLow = false, scale = 0.20f)
                val p2 = tickStep(10, preferLow = true, scale = 0.14f)
                if (p1 != null && p2 != null) listOf(p1, p2) else listOfNotNull(p1)
            }

            MochiHapticEffect.ThresholdActivate -> {
                val p1 = riseStep(0, slow = false, scale = 0.24f) ?: tickStep(0, preferLow = true, scale = 0.18f)
                val p2 = clickStep(12, scale = 0.36f)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            MochiHapticEffect.ThresholdDeactivate -> listOfNotNull(fallStep(0, scale = 0.18f))

            MochiHapticEffect.DetentSnap -> listOfNotNull(clickStep(0, scale = 0.30f))

            MochiHapticEffect.DetentPullOut -> listOfNotNull(tickStep(0, preferLow = true, scale = 0.18f))

            is MochiHapticEffect.LiquidCoalesce -> {
                val s = (0.22f + 0.16f * effect.v).coerceIn(0.22f, 0.38f)
                listOfNotNull(thudStep(0, scale = s, allowLowTickSubstitute = true))
            }

            is MochiHapticEffect.LiquidPinchOff -> {
                val p1 = tickStep(0, preferLow = true, scale = 0.16f)
                val p2 = tickStep(10, preferLow = false, scale = (0.26f + 0.16f * effect.v).coerceIn(0.26f, 0.42f))
                if (p1 != null && p2 != null) listOf(p1, p2) else listOfNotNull(p2)
            }

            is MochiHapticEffect.LongPressCharge -> listOfNotNull(riseStep(0, slow = true, scale = 0.38f))

            MochiHapticEffect.LongPressPop -> {
                val p1 = riseStep(0, slow = false, scale = 0.26f) ?: tickStep(0, preferLow = true, scale = 0.18f)
                val p2 = tickStep(12, preferLow = false, scale = 0.32f)
                if (p1 != null && p2 != null) listOf(p1, p2) else listOfNotNull(p2)
            }

            MochiHapticEffect.DragPickup -> {
                val p1 = riseStep(0, slow = false, scale = 0.26f) ?: tickStep(0, preferLow = true, scale = 0.18f)
                val p2 = tickStep(12, preferLow = false, scale = 0.30f)
                if (p1 != null && p2 != null) listOf(p1, p2) else listOfNotNull(p2)
            }

            MochiHapticEffect.DragDrop -> {
                val p1 = tickStep(0, preferLow = false, scale = 0.18f)
                val p2 = thudStep(12, scale = 0.30f, allowLowTickSubstitute = true)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            is MochiHapticEffect.OverscrollBounce -> {
                val s = (0.16f + 0.26f * effect.v).coerceIn(0.16f, 0.42f)
                listOfNotNull(thudStep(0, scale = s, allowLowTickSubstitute = false))
            }

            MochiHapticEffect.Success -> {
                val p1 = tickStep(0, preferLow = true, scale = 0.22f)
                val p2 = clickStep(60, scale = 0.46f)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            MochiHapticEffect.Warning -> {
                val p1 = thudStep(0, scale = 0.40f, allowLowTickSubstitute = true)
                val p2 = thudStep(82, scale = 0.46f, allowLowTickSubstitute = true)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            MochiHapticEffect.Error -> {
                val p1 = clickStep(0, scale = 0.60f)
                val p2 = clickStep(50, scale = 0.46f)
                val p3 = thudStep(50, scale = 0.34f, allowLowTickSubstitute = true)
                if (p1 != null && p2 != null && p3 != null) listOf(p1, p2, p3) else emptyList()
            }

            MochiHapticEffect.Destructive -> {
                val p1 = clickStep(0, scale = 0.56f)
                val p2 = thudStep(14, scale = 0.50f, allowLowTickSubstitute = true)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            MochiHapticEffect.Heartbeat -> {
                val p1 = thudStep(0, scale = 0.46f, allowLowTickSubstitute = false)
                val p2 = clickStep(132, scale = 0.38f)
                if (p1 != null && p2 != null) listOf(p1, p2) else emptyList()
            }

            is MochiHapticEffect.ContinuousTexture -> {
                if (effect.i < 0.03f) {
                    emptyList()
                } else {
                    val effSharp = (effect.s + sharpBias).coerceIn(0f, 1f)
                    val preferLow = effSharp < 0.45f
                    val scale = if (preferLow) 0.20f + 0.34f * effect.i else 0.18f + 0.36f * effect.i
                    listOfNotNull(tickStep(0, preferLow = preferLow, scale = scale))
                }
            }

            is MochiHapticEffect.CustomHe -> {
                val rawSteps = MochiHeCompiler.compileToPrimitives(
                    effect.heJson,
                    amplitudeScale = (effect.clampedAmplitude / 255f) * gain,
                )
                if (rawSteps.isEmpty()) {
                    emptyList()
                } else {
                    val out = ArrayList<PrimitivePauseStep>(rawSteps.size)
                    var prevEnd = 0
                    for (idx in rawSteps.indices) {
                        val r = rawSteps[idx]
                        val mappedId = when {
                            supportsPrimitive(r.primitiveId) -> r.primitiveId
                            r.primitiveId == ID_LOW_TICK && supportsPrimitive(ID_TICK) -> ID_TICK
                            r.primitiveId == ID_THUD && supportsPrimitive(ID_LOW_TICK) -> ID_LOW_TICK
                            supportsPrimitive(ID_TICK) -> ID_TICK
                            supportsPrimitive(ID_CLICK) -> ID_CLICK
                            else -> -1
                        }
                        if (mappedId < 0) continue
                        val pause = if (out.isEmpty()) {
                            r.startOffsetMillis.coerceAtLeast(0)
                        } else {
                            max(6, r.startOffsetMillis - prevEnd)
                        }
                        out.add(PrimitivePauseStep(mappedId, r.scale.coerceIn(0.05f, 1f), pause))
                        val dur = primitiveDurationsMs.getOrElse(mappedId) { 12 }.coerceAtLeast(8)
                        prevEnd = max(r.startOffsetMillis, prevEnd) + dur
                    }
                    out
                }
            }

            is MochiHapticEffect.CustomEnvelope -> {
                if (canFallbackToWaveform) {
                    emptyList()
                } else {
                    val peak = effect.controlPoints.maxOfOrNull { it.intensity } ?: 0.3f
                    val avgSharp = effect.controlPoints.map { it.sharpness }.average().toFloat()
                    when {
                        avgSharp < 0.32f -> listOfNotNull(thudStep(0, peak.coerceIn(0.15f, 0.8f)))
                        peak >= 0.55f -> listOfNotNull(clickStep(0, peak.coerceIn(0.20f, 0.8f)))
                        else -> listOfNotNull(tickStep(0, preferLow = avgSharp < 0.45f, scale = peak.coerceIn(0.15f, 0.6f)))
                    }
                }
            }

            is MochiHapticEffect.SoundPaired -> emptyList()
        }
    }

    private fun vibrateWaveformOrPredefined(context: Context, v: Vibrator, effect: MochiHapticEffect, spec: MochiHapticSpec): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val isSubtleOnly =
            effect is MochiHapticEffect.Tap ||
                effect is MochiHapticEffect.MicroTick ||
                effect is MochiHapticEffect.ContinuousTexture ||
                effect is MochiHapticEffect.OverscrollBounce ||
                (effect is MochiHapticEffect.SoundPaired && effect.cue == MochiSoundCue.Tap)
        if (!hasAmplitudeControl && isSubtleOnly) {
            return true
        }

        if (hasAmplitudeControl) {
            val wfSpec = MochiHapticRecipes.toAmplitudeWaveform(effect, spec.clampedIntensity)
            val waveform = wfSpec?.let { Api26WaveformImpl.waveform(it.timings, it.amplitudes) }
            if (waveform != null && dispatchVibrationEffect(context, v, waveform, spec.respectSystemSettings)) {
                testVibrationEffectObserver?.invoke(effect, "AmplitudeWaveform", waveform)
                return true
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isMeizuOrFlyme) {
            val preId = predefinedFor(effect)
            if (preId != null && Api29PredefinedImpl.supports(v, preId)) {
                val pre = Api29PredefinedImpl.create(preId)
                if (pre != null && dispatchVibrationEffect(context, v, pre, spec.respectSystemSettings)) {
                    testVibrationEffectObserver?.invoke(effect, "Predefined", pre)
                    return true
                }
            }
        }
        return false
    }

    internal fun predefinedFor(effect: MochiHapticEffect): Int? = when (effect) {
        is MochiHapticEffect.SoundPaired -> MochiSoundHaptics.entryOf(effect.cue).predefinedEffect

        MochiHapticEffect.Tap,
        MochiHapticEffect.MicroTick,
        MochiHapticEffect.LightClick,
        MochiHapticEffect.Selection,
        is MochiHapticEffect.Tick,
        MochiHapticEffect.LowTick,
        MochiHapticEffect.ToggleOff,
        MochiHapticEffect.ThresholdDeactivate,
        MochiHapticEffect.DetentPullOut,
        is MochiHapticEffect.LiquidCoalesce,
        -> EFFECT_TICK

        MochiHapticEffect.Click,
        MochiHapticEffect.ToggleOn,
        MochiHapticEffect.DetentSnap,
        MochiHapticEffect.ThresholdActivate,
        is MochiHapticEffect.LiquidPinchOff,
        MochiHapticEffect.LongPressPop,
        MochiHapticEffect.DragPickup,
        MochiHapticEffect.DragDrop,
        is MochiHapticEffect.Boundary,
        -> EFFECT_CLICK

        MochiHapticEffect.Success,
        MochiHapticEffect.Warning,
        MochiHapticEffect.Error,
        -> EFFECT_DOUBLE_CLICK

        MochiHapticEffect.HeavyClick,
        MochiHapticEffect.Destructive,
        -> EFFECT_HEAVY_CLICK

        else -> null
    }

    fun performViewFallbackOnMainThread(
        view: View?,
        effect: MochiHapticEffect,
        @Suppress("UNUSED_PARAMETER") intensityScale: Float = 1f,
        fallbackView: View? = null,
    ): Boolean {
        val isGentleEffect =
            effect is MochiHapticEffect.Tap ||
                effect is MochiHapticEffect.MicroTick ||
                effect is MochiHapticEffect.ContinuousTexture ||
                effect is MochiHapticEffect.OverscrollBounce ||
                (effect is MochiHapticEffect.SoundPaired && effect.cue == MochiSoundCue.Tap)
        if (!hasAmplitudeControl && isGentleEffect) {
            return true
        }
        if (view != null && performViewChainOnSingleView(view, effect)) return true
        if (fallbackView != null && fallbackView !== view && performViewChainOnSingleView(fallbackView, effect)) return true
        return false
    }

    private fun performViewChainOnSingleView(view: View, effect: MochiHapticEffect): Boolean {
        if (isMeizuOrFlyme && Build.VERSION.SDK_INT in 26..29) {
            val flymeConst = when (effect) {
                MochiHapticEffect.Tap, MochiHapticEffect.MicroTick, is MochiHapticEffect.Tick, MochiHapticEffect.DetentPullOut -> 20007
                MochiHapticEffect.LowTick, MochiHapticEffect.LightClick, MochiHapticEffect.Selection, MochiHapticEffect.ToggleOff -> 21000
                MochiHapticEffect.Click, MochiHapticEffect.DetentSnap -> 21001
                MochiHapticEffect.ToggleOn -> 21002
                MochiHapticEffect.HeavyClick, MochiHapticEffect.Destructive -> 21005
                else -> -1
            }
            if (flymeConst != -1 && performRaw(view, flymeConst)) return true
        }
        for (constant in resolveViewFallbackChain(effect)) {
            if (performRaw(view, constant)) return true
        }
        return false
    }

    private fun performRaw(view: View, constant: Int): Boolean = runCatching {
        @Suppress("DEPRECATION")
        view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }.getOrDefault(false)

    companion object {
        internal const val ID_CLICK = 1
        internal const val ID_THUD = 2
        internal const val ID_SPIN = 3
        internal const val ID_QUICK_RISE = 4
        internal const val ID_SLOW_RISE = 5
        internal const val ID_QUICK_FALL = 6
        internal const val ID_TICK = 7
        internal const val ID_LOW_TICK = 8

        internal const val EFFECT_CLICK = 0
        internal const val EFFECT_DOUBLE_CLICK = 1
        internal const val EFFECT_TICK = 2
        internal const val EFFECT_HEAVY_CLICK = 5

        @Volatile
        internal var testVibrationEffectObserver: ((MochiHapticEffect, String, VibrationEffect) -> Unit)? = null

        fun probe(context: Context, hasVibratePermission: Boolean): BackendAndroidComposition {
            val mgr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Api31DispatchImpl.manager(context) else null
            val vib = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Api31DispatchImpl.defaultVibrator(mgr)
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()
            val hasVib = runCatching { vib?.hasVibrator() == true }.getOrDefault(false)
            val ampOk = hasVib && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Api26WaveformImpl.hasAmplitudeControl(vib)
            val meizu = detectMeizuOrFlyme()
            val durations = IntArray(9) { 10 }
            var mask = 0
            if (hasVib && vib != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                mask = Api30CompositionImpl.probeSupportedMask(vib)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && mask != 0) {
                    Api31DispatchImpl.fillDurations(vib, durations)
                }
            }
            val supportsPredefinedPair = hasVib && vib != null && !meizu && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                Api29PredefinedImpl.supports(vib, EFFECT_CLICK) &&
                Api29PredefinedImpl.supports(vib, EFFECT_TICK)
            return BackendAndroidComposition(
                vibrator = vib,
                vibratorManager = mgr,
                hasVibrator = hasVib,
                hasVibratePermission = hasVibratePermission,
                hasAmplitudeControl = ampOk,
                isMeizuOrFlyme = meizu,
                supportedMask = mask,
                primitiveDurationsMs = durations,
                supportsPredefinedClickAndTick = supportsPredefinedPair,
            )
        }

        @RequiresApi(30)
        internal fun isPredefinedEffectSupported(vibrator: Vibrator, effectId: Int): Boolean =
            Api30CompositionImpl.supportsPredefined(vibrator, effectId)

        @RequiresApi(30)
        internal fun isEffectSupportResultAccepted(supportResult: Int): Boolean = supportResult == Vibrator.VIBRATION_EFFECT_SUPPORT_YES

        internal fun detectMeizuOrFlyme(
            manufacturer: String = Build.MANUFACTURER.orEmpty(),
            brand: String = Build.BRAND.orEmpty(),
            display: String = Build.DISPLAY.orEmpty(),
        ): Boolean = manufacturer.equals("Meizu", ignoreCase = true) ||
            brand.equals("meizu", ignoreCase = true) ||
            display.contains("Flyme", ignoreCase = true)

        internal fun isSystemTouchHapticEnabled(context: Context): Boolean = runCatching {
            val cr = context.contentResolver ?: return@runCatching true
            @Suppress("DEPRECATION")
            Settings.System.getInt(cr, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
        }.getOrDefault(true)

        internal fun resolveStandardViewConstant(effect: MochiHapticEffect, sdkInt: Int = Build.VERSION.SDK_INT): Int? =
            resolveViewFallbackChain(effect, sdkInt).firstOrNull()

        private fun chainOf(vararg candidates: Int): IntArray {
            val unique = LinkedHashSet<Int>(candidates.size)
            for (c in candidates) {
                if (c >= 0) unique.add(c)
            }
            return unique.toIntArray()
        }

        private fun mapSoundCueToBaseEffect(cue: MochiSoundCue, scale: Float): MochiHapticEffect = when (cue) {
            MochiSoundCue.Tap -> MochiHapticEffect.Tap
            MochiSoundCue.Light -> MochiHapticEffect.LightClick
            MochiSoundCue.Selection -> MochiHapticEffect.Selection
            MochiSoundCue.Tick -> MochiHapticEffect.Tick(scale.coerceIn(0f, 1f), 0.55f)
            MochiSoundCue.SoftTick -> MochiHapticEffect.LowTick
            MochiSoundCue.ToggleOn -> MochiHapticEffect.ToggleOn
            MochiSoundCue.ToggleOff -> MochiHapticEffect.ToggleOff
            MochiSoundCue.Snap -> MochiHapticEffect.DetentSnap
            MochiSoundCue.PullOut -> MochiHapticEffect.DetentPullOut
            MochiSoundCue.ThresholdActivate -> MochiHapticEffect.ThresholdActivate
            MochiSoundCue.ThresholdDeactivate -> MochiHapticEffect.ThresholdDeactivate
            MochiSoundCue.Rise -> MochiHapticEffect.LongPressPop
            MochiSoundCue.Pickup -> MochiHapticEffect.DragPickup
            MochiSoundCue.Settle -> MochiHapticEffect.DragDrop
            MochiSoundCue.Boundary -> MochiHapticEffect.Boundary(scale.coerceIn(0f, 1f))
            MochiSoundCue.LiquidCoalesce -> MochiHapticEffect.LiquidCoalesce(scale.coerceIn(0f, 1f))
            MochiSoundCue.LiquidPinchOff -> MochiHapticEffect.LiquidPinchOff(scale.coerceIn(0f, 1f))
            MochiSoundCue.Success -> MochiHapticEffect.Success
            MochiSoundCue.Warning -> MochiHapticEffect.Warning
            MochiSoundCue.Error -> MochiHapticEffect.Error
            MochiSoundCue.Destructive -> MochiHapticEffect.Destructive
        }

        internal fun resolveViewFallbackChain(effect: MochiHapticEffect, sdkInt: Int = Build.VERSION.SDK_INT): IntArray = when (effect) {
            is MochiHapticEffect.SoundPaired -> resolveViewFallbackChain(mapSoundCueToBaseEffect(effect.cue, effect.s), sdkInt)

            MochiHapticEffect.Tap, MochiHapticEffect.MicroTick, MochiHapticEffect.LowTick -> chainOf(
                HapticFeedbackConstants.CLOCK_TICK,
                if (sdkInt >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else -1,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.LightClick -> chainOf(
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.Selection -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else -1,
                if (sdkInt >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else -1,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            is MochiHapticEffect.Tick -> when {
                sdkInt >= 34 && effect.v < 0.45f -> chainOf(
                    HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
                    HapticFeedbackConstants.SEGMENT_TICK,
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                    HapticFeedbackConstants.CLOCK_TICK,
                    HapticFeedbackConstants.KEYBOARD_TAP,
                )

                sdkInt >= 34 -> chainOf(
                    HapticFeedbackConstants.SEGMENT_TICK,
                    HapticFeedbackConstants.SEGMENT_FREQUENT_TICK,
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                    HapticFeedbackConstants.CLOCK_TICK,
                    HapticFeedbackConstants.KEYBOARD_TAP,
                )

                sdkInt >= 27 -> chainOf(
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE,
                    HapticFeedbackConstants.CLOCK_TICK,
                    HapticFeedbackConstants.KEYBOARD_TAP,
                )

                else -> chainOf(HapticFeedbackConstants.CLOCK_TICK, HapticFeedbackConstants.KEYBOARD_TAP)
            }

            MochiHapticEffect.Click -> chainOf(
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            MochiHapticEffect.HeavyClick -> chainOf(
                if (sdkInt >= 30) HapticFeedbackConstants.CONFIRM else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            is MochiHapticEffect.Boundary -> chainOf(
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.ToggleOn -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.TOGGLE_ON else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.ToggleOff -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.TOGGLE_OFF else -1,
                if (sdkInt >= 27) HapticFeedbackConstants.VIRTUAL_KEY_RELEASE else -1,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.ThresholdActivate -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else -1,
                if (sdkInt >= 30) HapticFeedbackConstants.GESTURE_START else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            MochiHapticEffect.ThresholdDeactivate -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE else -1,
                if (sdkInt >= 27) HapticFeedbackConstants.VIRTUAL_KEY_RELEASE else -1,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.DetentSnap -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_TICK else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.DetentPullOut -> chainOf(
                if (sdkInt >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else -1,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            is MochiHapticEffect.LiquidCoalesce -> chainOf(
                HapticFeedbackConstants.CLOCK_TICK,
                if (sdkInt >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else -1,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            is MochiHapticEffect.LiquidPinchOff -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_TICK else -1,
                if (sdkInt >= 27) HapticFeedbackConstants.TEXT_HANDLE_MOVE else -1,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            is MochiHapticEffect.LongPressCharge -> IntArray(0)

            MochiHapticEffect.LongPressPop -> chainOf(
                if (sdkInt >= 30) HapticFeedbackConstants.GESTURE_START else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            MochiHapticEffect.DragPickup -> chainOf(
                if (sdkInt >= 34) HapticFeedbackConstants.DRAG_START else -1,
                if (sdkInt >= 30) HapticFeedbackConstants.GESTURE_START else -1,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            MochiHapticEffect.DragDrop -> chainOf(
                if (sdkInt >= 30) HapticFeedbackConstants.GESTURE_END else -1,
                if (sdkInt >= 27) HapticFeedbackConstants.VIRTUAL_KEY_RELEASE else -1,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            is MochiHapticEffect.OverscrollBounce -> IntArray(0)

            MochiHapticEffect.Success -> chainOf(
                if (sdkInt >= 30) HapticFeedbackConstants.CONFIRM else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            MochiHapticEffect.Warning -> chainOf(
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
                HapticFeedbackConstants.KEYBOARD_TAP,
            )

            MochiHapticEffect.Error -> chainOf(
                if (sdkInt >= 30) HapticFeedbackConstants.REJECT else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
            )

            MochiHapticEffect.Destructive -> chainOf(
                if (sdkInt >= 30) HapticFeedbackConstants.REJECT else -1,
                if (sdkInt >= 30) HapticFeedbackConstants.CONFIRM else -1,
                HapticFeedbackConstants.CONTEXT_CLICK,
            )

            MochiHapticEffect.Heartbeat -> IntArray(0)

            is MochiHapticEffect.ContinuousTexture -> IntArray(0)

            is MochiHapticEffect.CustomHe, is MochiHapticEffect.CustomEnvelope -> chainOf(
                HapticFeedbackConstants.CONTEXT_CLICK,
                HapticFeedbackConstants.CLOCK_TICK,
            )
        }
    }
}

@RequiresApi(26)
private object Api26WaveformImpl {
    private val SonificationAudioAttrs: AudioAttributes by lazy(LazyThreadSafetyMode.PUBLICATION) {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    @DoNotInline
    fun hasAmplitudeControl(vibrator: Vibrator?): Boolean =
        vibrator != null && runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)

    @DoNotInline
    fun waveform(timings: LongArray, amplitudes: IntArray): VibrationEffect? =
        runCatching { VibrationEffect.createWaveform(timings, amplitudes, -1) }.getOrNull()

    @DoNotInline
    fun vibrate(vibrator: Vibrator, effect: VibrationEffect): Boolean = runCatching {
        @Suppress("DEPRECATION")
        vibrator.vibrate(effect, SonificationAudioAttrs)
        true
    }.getOrDefault(false)
}

@RequiresApi(29)
private object Api29PredefinedImpl {
    @DoNotInline
    fun supports(vibrator: Vibrator, effectId: Int): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Api30CompositionImpl.supportsPredefined(vibrator, effectId)
    } else {
        true
    }

    @DoNotInline
    fun create(effectId: Int): VibrationEffect? = runCatching { VibrationEffect.createPredefined(effectId) }.getOrNull()
}

@RequiresApi(30)
private object Api30CompositionImpl {
    @DoNotInline
    fun supportsPredefined(vibrator: Vibrator, effectId: Int): Boolean = runCatching {
        BackendAndroidComposition.isEffectSupportResultAccepted(vibrator.areAllEffectsSupported(effectId))
    }.getOrDefault(false)

    @DoNotInline
    fun probeSupportedMask(vibrator: Vibrator): Int = runCatching {
        val ids = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            intArrayOf(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_THUD,
                VibrationEffect.Composition.PRIMITIVE_SPIN,
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
                VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            )
        } else {
            intArrayOf(
                VibrationEffect.Composition.PRIMITIVE_CLICK,
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
                VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                VibrationEffect.Composition.PRIMITIVE_TICK,
            )
        }
        val flags = vibrator.arePrimitivesSupported(*ids)
        var mask = 0
        for (i in ids.indices) {
            if (flags.getOrNull(i) == true) mask = mask or (1 shl ids[i])
        }
        if (mask == 0) {
            for (id in ids) {
                if (vibrator.areAllPrimitivesSupported(id)) mask = mask or (1 shl id)
            }
        }
        mask
    }.getOrDefault(0)

    @DoNotInline
    fun buildPauseComposition(steps: List<BackendAndroidComposition.PrimitivePauseStep>): VibrationEffect? = runCatching {
        if (steps.isEmpty()) return null
        val comp = VibrationEffect.startComposition()
        for (s in steps) {
            comp.addPrimitive(s.primitiveId, s.scale.coerceIn(0f, 1f), s.pauseMillis.coerceAtLeast(0))
        }
        comp.compose()
    }.getOrNull()
}

@RequiresApi(31)
private object Api31DispatchImpl {
    private val TouchAttrs: VibrationAttributes by lazy(LazyThreadSafetyMode.PUBLICATION) {
        VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build()
    }
    private val MediaAttrs: VibrationAttributes by lazy(LazyThreadSafetyMode.PUBLICATION) {
        VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_MEDIA).build()
    }

    @DoNotInline
    fun manager(context: Context): VibratorManager? = context.getSystemService(VibratorManager::class.java)

    @DoNotInline
    fun defaultVibrator(mgr: Any?): Vibrator? = (mgr as? VibratorManager)?.defaultVibrator

    @DoNotInline
    fun fillDurations(vibrator: Vibrator, out: IntArray) {
        runCatching {
            val ids = intArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
            val durs = vibrator.getPrimitiveDurations(*ids)
            for (i in ids.indices) {
                val d = durs.getOrNull(i) ?: 0
                if (d > 0) out[ids[i]] = d
            }
        }
    }

    @DoNotInline
    fun vibrate(mgr: Any, effect: VibrationEffect, useTouchUsage: Boolean): Boolean = runCatching {
        val vm = mgr as? VibratorManager ?: return false
        vm.vibrate(CombinedVibration.createParallel(effect), if (useTouchUsage) TouchAttrs else MediaAttrs)
        true
    }.getOrDefault(false)
}

@RequiresApi(33)
private object Api33DispatchImpl {
    private val TouchAttrs: VibrationAttributes by lazy(LazyThreadSafetyMode.PUBLICATION) {
        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
    }
    private val MediaAttrs: VibrationAttributes by lazy(LazyThreadSafetyMode.PUBLICATION) {
        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA)
    }

    @DoNotInline
    fun vibrate(
        vibrator: Vibrator,
        @Suppress("UNUSED_PARAMETER") context: Context,
        effect: VibrationEffect,
        useTouchUsage: Boolean,
    ): Boolean = runCatching {
        vibrator.vibrate(effect, if (useTouchUsage) TouchAttrs else MediaAttrs)
        true
    }.getOrDefault(false)
}
