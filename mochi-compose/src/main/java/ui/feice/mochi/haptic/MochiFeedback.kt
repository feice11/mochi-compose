// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.os.SystemClock
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import java.lang.ref.WeakReference
import ui.feice.mochi.sound.LocalMochiSoundSpec
import ui.feice.mochi.sound.MochiSound
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.utils.MochiHapticProfile

/** 同帧协调 [MochiSound] 与 [MochiSoundHaptics] 定制震动，声震开关彼此独立。 */
@Stable
public class MochiFeedback internal constructor(public val haptic: MochiHaptic, public val sound: MochiSound) {
    private val fallbackGate: SemanticGate? = if (haptic.runtime == null && sound !== MochiSound.NoOp) SemanticGate() else null

    public fun perform(cue: MochiSoundCue, scale: Float = 1f, rate: Float = 1f) {
        val hapticOn = haptic.spec.effectiveProfile != MochiHapticProfile.Off
        val soundOn = sound.spec.enabled
        if (!hapticOn && !soundOn) return

        val pairedEffect = MochiSoundHaptics.effectFor(cue, scale)
        val gateAllowed = haptic.runtime?.tryAcquireSemanticGate(pairedEffect)
            ?: fallbackGate?.tryAcquire(pairedEffect)
            ?: true
        if (!gateAllowed) return

        val liquidMuted = (cue == MochiSoundCue.LiquidCoalesce || cue == MochiSoundCue.LiquidPinchOff) && !haptic.spec.liquidTension
        val t0 = System.nanoTime()
        if (hapticOn && !liquidMuted) {
            haptic.performInternal(pairedEffect, gateAlreadyAcquired = true)
        }
        val soundPlayed = if (soundOn && !liquidMuted) {
            sound.play(cue, dynamicScale = scale, rate = rate)
        } else {
            false
        }
        val t1 = System.nanoTime()
        testAlignmentObserver?.invoke(cue, t0, t1, soundPlayed)
    }

    public fun tap() {
        if (haptic.spec.effectiveProfile != MochiHapticProfile.Rich) return
        perform(MochiSoundCue.Tap)
    }

    public fun toggle(checked: Boolean) {
        perform(if (checked) MochiSoundCue.ToggleOn else MochiSoundCue.ToggleOff)
    }

    public fun threshold(activated: Boolean) {
        perform(if (activated) MochiSoundCue.ThresholdActivate else MochiSoundCue.ThresholdDeactivate)
    }

    public fun tick(velocity: Float = 0.45f, sharpness: Float = 0.52f) {
        val v = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.45f
        val s = if (sharpness.isFinite()) sharpness.coerceIn(0f, 1f) else 0.52f
        perform(
            cue = MochiSoundCue.Tick,
            scale = (0.58f + 0.52f * v).coerceIn(0.55f, 1.15f),
            rate = (0.95f + 0.10f * s).coerceIn(0.94f, 1.06f),
        )
    }

    public fun softTick(scale: Float = 1f) {
        perform(MochiSoundCue.SoftTick, scale = scale)
    }

    public fun wheelTick(itemsPerSec: Float) {
        val eff = MochiHaptic.wheelTickEffect(itemsPerSec)
        tick(eff.v, eff.s)
    }

    public fun stepperTick(accelFraction: Float) {
        when (val eff = MochiHaptic.stepperTickEffect(accelFraction)) {
            is MochiHapticEffect.Tick -> tick(eff.v, eff.s)
            else -> softTick()
        }
    }

    public fun chargeTick(progress: Float) {
        val eff = MochiHaptic.chargeTickEffect(progress)
        tick(eff.v, eff.s)
    }

    public fun boundary(impact: Float = 0.5f) {
        val v = if (impact.isFinite()) impact.coerceIn(0f, 1f) else 0.5f
        perform(MochiSoundCue.Boundary, scale = (0.55f + 0.65f * v).coerceIn(0.55f, 1.25f))
    }

    public fun coalesce(velocity: Float = 0.5f) {
        val v = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.5f
        perform(MochiSoundCue.LiquidCoalesce, scale = (0.70f + 0.45f * v).coerceIn(0.70f, 1.15f))
    }

    public fun pinchOff(velocity: Float = 0.5f) {
        val v = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.5f
        perform(MochiSoundCue.LiquidPinchOff, scale = (0.72f + 0.45f * v).coerceIn(0.72f, 1.17f))
    }

    public fun arrival(kind: MochiFeedbackKind = MochiFeedbackKind.Subtle, isBanner: Boolean = false) {
        if (kind == MochiFeedbackKind.None) return
        val hapticOn = haptic.spec.effectiveProfile != MochiHapticProfile.Off
        val soundOn = sound.spec.enabled
        if (!hapticOn && !soundOn) return

        when (kind) {
            MochiFeedbackKind.Subtle -> {
                if (haptic.runtime?.isWithinActiveTouchWindow(120L) == true) return
                if (hapticOn) haptic.feedbackArrival(kind, isBanner)
                if (soundOn && isBanner) sound.play(MochiSoundCue.Selection, dynamicScale = 0.72f)
            }

            MochiFeedbackKind.Success -> {
                if (hapticOn) haptic.performPassive(MochiSoundHaptics.effectFor(MochiSoundCue.Success))
                if (soundOn) sound.play(MochiSoundCue.Success)
            }

            MochiFeedbackKind.Warning -> {
                if (hapticOn) haptic.performPassive(MochiSoundHaptics.effectFor(MochiSoundCue.Warning))
                if (soundOn) sound.play(MochiSoundCue.Warning)
            }

            MochiFeedbackKind.Error -> {
                if (hapticOn) haptic.performPassive(MochiSoundHaptics.effectFor(MochiSoundCue.Error))
                if (soundOn) sound.play(MochiSoundCue.Error)
            }

            MochiFeedbackKind.None -> Unit
        }
    }

    public fun cancel() {
        haptic.cancel()
    }

    public companion object {
        public val NoOp: MochiFeedback = MochiFeedback(MochiHaptic.NoOp, MochiSound.NoOp)

        public fun perform(
            view: View,
            cue: MochiSoundCue,
            hapticSpec: MochiHapticSpec = MochiHapticSpec.Default,
            soundSpec: MochiSoundSpec = MochiSoundSpec.Default,
            scale: Float = 1f,
            rate: Float = 1f,
        ) {
            resolve(view, hapticSpec, soundSpec).perform(cue, scale = scale, rate = rate)
        }

        @Volatile
        internal var testAlignmentObserver: ((MochiSoundCue, Long, Long, Boolean) -> Unit)? = null

        private const val CACHE_SLOTS = 4
        private val cachedViews = arrayOfNulls<WeakReference<View>>(CACHE_SLOTS)
        private val cachedHapticSpecs = arrayOfNulls<MochiHapticSpec>(CACHE_SLOTS)
        private val cachedSoundSpecs = arrayOfNulls<MochiSoundSpec>(CACHE_SLOTS)
        private val cachedInstances = arrayOfNulls<MochiFeedback>(CACHE_SLOTS)
        private var nextSlot = 0

        internal fun resolve(view: View, hapticSpec: MochiHapticSpec, soundSpec: MochiSoundSpec): MochiFeedback {
            val hapticOff = hapticSpec.effectiveProfile == MochiHapticProfile.Off
            if ((hapticOff && !soundSpec.enabled) || view.isInEditMode) return NoOp
            synchronized(this) {
                for (i in 0 until CACHE_SLOTS) {
                    if (cachedViews[i]?.get() === view && cachedHapticSpecs[i] == hapticSpec && cachedSoundSpecs[i] == soundSpec) {
                        cachedInstances[i]?.let { return it }
                    }
                }
                val created = MochiFeedback(
                    haptic = MochiHaptic.resolve(view, hapticSpec),
                    sound = MochiSound.resolve(view, soundSpec),
                )
                val slot = nextSlot
                nextSlot = (slot + 1) and (CACHE_SLOTS - 1)
                cachedViews[slot] = WeakReference(view)
                cachedHapticSpecs[slot] = hapticSpec
                cachedSoundSpecs[slot] = soundSpec
                cachedInstances[slot] = created
                return created
            }
        }
    }
}

internal class SemanticGate {
    private var lastTickMs: Long = Long.MIN_VALUE
    private var lastBoundaryMs: Long = Long.MIN_VALUE
    private var lastDiscreteMs: Long = Long.MIN_VALUE
    private var lastDiscreteKey: Int = 0

    @Synchronized
    fun tryAcquire(effect: MochiHapticEffect, nowMs: Long = SystemClock.uptimeMillis()): Boolean {
        val key = MochiHapticRecipes.semanticKeyOf(effect)
        return when (MochiHapticRecipes.throttleClassOf(effect)) {
            SemanticThrottleClass.TICK -> {
                if (lastTickMs != Long.MIN_VALUE && nowMs - lastTickMs in 0L until MochiHapticRuntime.TICK_MIN_GAP_MS) return false
                lastTickMs = nowMs
                true
            }

            SemanticThrottleClass.BOUNDARY -> {
                if (lastBoundaryMs != Long.MIN_VALUE && nowMs - lastBoundaryMs in 0L until MochiHapticRuntime.BOUNDARY_REFRACTORY_MS) {
                    return false
                }
                lastBoundaryMs = nowMs
                true
            }

            SemanticThrottleClass.DISCRETE -> {
                if (lastDiscreteKey == key &&
                    lastDiscreteMs != Long.MIN_VALUE &&
                    nowMs - lastDiscreteMs in 0L..MochiHapticRuntime.SAME_INSTANT_DEDUP_MS
                ) {
                    return false
                }
                lastDiscreteKey = key
                lastDiscreteMs = nowMs
                true
            }
        }
    }

    @Synchronized
    fun reset() {
        lastTickMs = Long.MIN_VALUE
        lastBoundaryMs = Long.MIN_VALUE
        lastDiscreteMs = Long.MIN_VALUE
        lastDiscreteKey = 0
    }
}

@Composable
public fun rememberMochiFeedback(profile: MochiHapticProfile = MochiHapticProfile.Inherit): MochiFeedback {
    val view = LocalView.current
    val baseHapticSpec = LocalMochiHapticSpec.current
    val soundSpec = LocalMochiSoundSpec.current
    val hapticSpec = remember(baseHapticSpec, profile) {
        if (profile == MochiHapticProfile.Inherit || profile == baseHapticSpec.profile) {
            baseHapticSpec
        } else {
            baseHapticSpec.copy(profile = profile)
        }
    }
    return remember(view, hapticSpec, soundSpec) {
        MochiFeedback.resolve(view, hapticSpec, soundSpec)
    }
}

@Composable
@ReadOnlyComposable
internal fun currentMochiFeedback(): MochiFeedback =
    MochiFeedback.resolve(LocalView.current, LocalMochiHapticSpec.current, LocalMochiSoundSpec.current)
