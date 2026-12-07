// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.haptic

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import java.lang.ref.WeakReference
import kotlin.math.pow
import ui.feice.mochi.utils.MochiHapticProfile

@Immutable
public class MochiHapticCapabilities(
    public val hasVibrator: Boolean,
    public val hasVibratePermission: Boolean,
    public val hasLinearActuator: Boolean,
    public val hasAmplitudeControl: Boolean,
    public val activeBackend: MochiHapticBackend,
    public val supportsXiaomiCrisp: Boolean,
    public val supportsRichTap: Boolean,
    public val richTapRealtimeLoop: Boolean,
    public val supportsAndroid16Envelope: Boolean,
    public val supportsResonantSweep: Boolean,
    public val supportsComposition: Boolean,
    public val supportedPrimitivesMask: Int,
    public val resonantFrequencyHz: Float,
    public val qFactor: Float,
    public val minFrequencyHz: Float,
    public val maxFrequencyHz: Float,
    public val maxAccelerationGs: Float,
) {
    public fun supportsPrimitive(primitiveId: Int): Boolean = primitiveId in 1..8 && (supportedPrimitivesMask and (1 shl primitiveId)) != 0

    public companion object {
        internal val Empty = MochiHapticCapabilities(
            hasVibrator = false,
            hasVibratePermission = false,
            hasLinearActuator = false,
            hasAmplitudeControl = false,
            activeBackend = MochiHapticBackend.SystemView,
            supportsXiaomiCrisp = false,
            supportsRichTap = false,
            richTapRealtimeLoop = false,
            supportsAndroid16Envelope = false,
            supportsResonantSweep = false,
            supportsComposition = false,
            supportedPrimitivesMask = 0,
            resonantFrequencyHz = Float.NaN,
            qFactor = Float.NaN,
            minFrequencyHz = Float.NaN,
            maxFrequencyHz = Float.NaN,
            maxAccelerationGs = Float.NaN,
        )
    }
}

/** 独立触觉控制器，仅驱动马达震动。 */
@Stable
public class MochiHaptic internal constructor(internal val view: View?, public val spec: MochiHapticSpec) {
    internal val runtime: MochiHapticRuntime? = view?.let {
        if (it.isInEditMode) null else MochiHapticRuntime.of(it.context)
    }

    public val capabilities: MochiHapticCapabilities
        get() = runtime?.capabilities ?: MochiHapticCapabilities.Empty

    public fun perform(effect: MochiHapticEffect) {
        performInternal(effect, gateAlreadyAcquired = false)
    }

    internal fun performInternal(effect: MochiHapticEffect, gateAlreadyAcquired: Boolean) {
        val v = view ?: return
        val rt = runtime ?: return
        val profile = spec.effectiveProfile
        if (profile == MochiHapticProfile.Off) return
        if (effect === MochiHapticEffect.Tap && profile != MochiHapticProfile.Rich) return
        if ((effect is MochiHapticEffect.LiquidCoalesce || effect is MochiHapticEffect.LiquidPinchOff) && !spec.liquidTension) return
        if ((effect is MochiHapticEffect.LiquidCoalesce || effect is MochiHapticEffect.LiquidPinchOff) && rt.xiaomi.isExplicitRotor) {
            return
        }
        rt.dispatch(v, effect, spec, gateAlreadyAcquired = gateAlreadyAcquired)
    }

    internal fun performPassive(effect: MochiHapticEffect) {
        val v = view ?: return
        val rt = runtime ?: return
        if (spec.effectiveProfile == MochiHapticProfile.Off) return
        rt.dispatch(v, effect, spec, isPassiveArrival = true)
    }

    public fun tapOpen() {
        if (spec.effectiveProfile != MochiHapticProfile.Rich) return
        perform(MochiHapticEffect.Tap)
    }

    public fun lightClick() {
        perform(MochiHapticEffect.LightClick)
    }

    public fun selection() {
        perform(MochiHapticEffect.Selection)
    }

    public fun microTick() {
        perform(MochiHapticEffect.MicroTick)
    }

    public fun tick(velocity: Float = 0.45f, sharpness: Float = 0.52f) {
        perform(MochiHapticEffect.Tick(velocity = velocity, sharpness = sharpness))
    }

    public fun wheelTick(itemsPerSec: Float) {
        perform(wheelTickEffect(itemsPerSec))
    }

    public fun stepperRepeatTick(accelFraction: Float) {
        perform(stepperTickEffect(accelFraction))
    }

    public fun chargeTick(progress: Float) {
        perform(chargeTickEffect(progress))
    }

    public fun lowTick() {
        perform(MochiHapticEffect.LowTick)
    }

    public fun confirm() {
        perform(MochiHapticEffect.Click)
    }

    public fun heavyConfirm() {
        perform(MochiHapticEffect.HeavyClick)
    }

    public fun boundaryHit(impactVelocity: Float = 0.5f) {
        perform(MochiHapticEffect.Boundary(impactVelocity))
    }

    public fun toggle(checked: Boolean) {
        perform(if (checked) MochiHapticEffect.ToggleOn else MochiHapticEffect.ToggleOff)
    }

    public fun thresholdActivate() {
        perform(MochiHapticEffect.ThresholdActivate)
    }

    public fun thresholdDeactivate() {
        perform(MochiHapticEffect.ThresholdDeactivate)
    }

    public fun detentSnapIn() {
        perform(MochiHapticEffect.DetentSnap)
    }

    public fun detentPullOut() {
        perform(MochiHapticEffect.DetentPullOut)
    }

    public fun originCross() {
        perform(MochiHapticEffect.Tick(velocity = 0.34f, sharpness = 0.62f))
    }

    public fun liquidCoalesce(velocityFraction: Float = 0.5f) {
        if (!spec.liquidTension) return
        if (runtime?.xiaomi?.isExplicitRotor == true) return
        perform(MochiHapticEffect.LiquidCoalesce(velocityFraction))
    }

    public fun liquidPinchOff(velocityFraction: Float = 0.5f) {
        if (!spec.liquidTension) return
        if (runtime?.xiaomi?.isExplicitRotor == true) return
        perform(MochiHapticEffect.LiquidPinchOff(velocityFraction))
    }

    public fun startLongPressCharge(durationMillis: Int = 360) {
        perform(MochiHapticEffect.LongPressCharge(durationMillis))
    }

    public fun longPressPop() {
        perform(MochiHapticEffect.LongPressPop)
    }

    public fun dragPickup() {
        perform(MochiHapticEffect.DragPickup)
    }

    public fun dragDrop() {
        perform(MochiHapticEffect.DragDrop)
    }

    public fun overscrollBounce(velocityFraction: Float) {
        if (spec.effectiveProfile == MochiHapticProfile.Off) return
        if (!capabilities.hasLinearActuator) return
        val v = if (velocityFraction.isFinite()) velocityFraction.coerceIn(0f, 1f) else 0f
        val minFraction = if (spec.effectiveProfile == MochiHapticProfile.Rich) 0.10f else 0.14f
        if (v < minFraction) return
        perform(MochiHapticEffect.OverscrollBounce(v))
    }

    public fun success() {
        perform(MochiHapticEffect.Success)
    }

    public fun warning() {
        perform(MochiHapticEffect.Warning)
    }

    public fun reject() {
        perform(MochiHapticEffect.Error)
    }

    public fun destructive() {
        perform(MochiHapticEffect.Destructive)
    }

    public fun heartbeat() {
        perform(MochiHapticEffect.Heartbeat)
    }

    public fun feedbackArrival(kind: MochiFeedbackKind = MochiFeedbackKind.Subtle, isBanner: Boolean = false) {
        val v = view ?: return
        val rt = runtime ?: return
        if (spec.effectiveProfile == MochiHapticProfile.Off || kind == MochiFeedbackKind.None) return
        when (kind) {
            MochiFeedbackKind.Subtle -> {
                if (rt.isWithinActiveTouchWindow(120L)) return
                val eff = if (isBanner) MochiHapticEffect.Selection else MochiHapticEffect.LowTick
                rt.dispatch(v, eff, spec, isPassiveArrival = true)
            }

            MochiFeedbackKind.Success -> rt.dispatch(v, MochiHapticEffect.Success, spec, isPassiveArrival = true)

            MochiFeedbackKind.Warning -> rt.dispatch(v, MochiHapticEffect.Warning, spec, isPassiveArrival = true)

            MochiFeedbackKind.Error -> rt.dispatch(v, MochiHapticEffect.Error, spec, isPassiveArrival = true)

            MochiFeedbackKind.None -> Unit
        }
    }

    public fun updateContinuousTexture(intensity: Float, sharpness: Float = 0.5f, force: Boolean = false) {
        if (!force && !spec.continuousTexture && spec.effectiveProfile != MochiHapticProfile.Rich) return
        if (!capabilities.hasLinearActuator) return
        runtime?.submitContinuousModulation(intensity, sharpness, spec)
    }

    public fun stopContinuousTexture() {
        runtime?.stopContinuousModulation()
    }

    public fun cancel() {
        runtime?.cancelAll()
    }

    public companion object {
        public val NoOp: MochiHaptic = MochiHaptic(view = null, spec = MochiHapticSpec.Off)

        private const val CACHE_SLOTS = 4
        private val cachedViews = arrayOfNulls<WeakReference<View>>(CACHE_SLOTS)
        private val cachedSpecs = arrayOfNulls<MochiHapticSpec>(CACHE_SLOTS)
        private val cachedInstances = arrayOfNulls<MochiHaptic>(CACHE_SLOTS)
        private var nextSlot = 0

        internal fun wheelTickEffect(itemsPerSec: Float): MochiHapticEffect.Tick {
            val omega = if (itemsPerSec.isFinite()) itemsPerSec.coerceAtLeast(0f) else 0f
            val normAmp = (0.14f + 0.36f / (1f + (omega / 14f).pow(1.15f))).coerceIn(0.14f, 0.50f)
            val sharpness = if (omega >= 22f) 0.34f else (0.46f + 0.16f * (omega / 22f))
            return MochiHapticEffect.Tick(velocity = normAmp, sharpness = sharpness)
        }

        internal fun stepperTickEffect(accelFraction: Float): MochiHapticEffect {
            val f = if (accelFraction.isFinite()) accelFraction.coerceIn(0f, 1f) else 0f
            return if (f > 0.84f) {
                MochiHapticEffect.LowTick
            } else {
                MochiHapticEffect.Tick(velocity = (0.38f - 0.20f * f).coerceIn(0.16f, 0.40f), sharpness = 0.48f - 0.16f * f)
            }
        }

        internal fun chargeTickEffect(progress: Float): MochiHapticEffect.Tick {
            val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
            return if (p < 0.58f) {
                MochiHapticEffect.Tick(velocity = 0.14f + 0.18f * p, sharpness = 0.28f)
            } else {
                MochiHapticEffect.Tick(velocity = 0.26f + 0.30f * p, sharpness = 0.44f + 0.34f * p)
            }
        }

        internal fun resolve(view: View, spec: MochiHapticSpec): MochiHaptic {
            if (spec.effectiveProfile == MochiHapticProfile.Off || view.isInEditMode) return NoOp
            synchronized(this) {
                for (i in 0 until CACHE_SLOTS) {
                    if (cachedViews[i]?.get() === view && cachedSpecs[i] == spec) {
                        cachedInstances[i]?.let { return it }
                    }
                }
                val created = MochiHaptic(view, spec)
                val slot = nextSlot
                nextSlot = (slot + 1) and (CACHE_SLOTS - 1)
                cachedViews[slot] = WeakReference(view)
                cachedSpecs[slot] = spec
                cachedInstances[slot] = created
                return created
            }
        }
    }
}

public val LocalMochiHapticSpec: ProvidableCompositionLocal<MochiHapticSpec> =
    staticCompositionLocalOf { MochiHapticSpec.Default }

@Composable
public fun MochiHapticScope(spec: MochiHapticSpec, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMochiHapticSpec provides spec, content = content)
}

@Composable
public fun rememberMochiHaptic(spec: MochiHapticSpec = LocalMochiHapticSpec.current): MochiHaptic {
    val view = LocalView.current
    return remember(view, spec) { MochiHaptic.resolve(view, spec) }
}

@Composable
@ReadOnlyComposable
internal fun currentMochiHaptic(): MochiHaptic = MochiHaptic.resolve(LocalView.current, LocalMochiHapticSpec.current)
