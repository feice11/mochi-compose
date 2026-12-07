// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import ui.feice.mochi.haptic.MochiFeedbackKind
import ui.feice.mochi.haptic.MochiHaptic
import ui.feice.mochi.haptic.MochiHapticEffect
import ui.feice.mochi.haptic.MochiHapticSpec
import ui.feice.mochi.haptic.rememberMochiHaptic

public enum class MochiHapticProfile {
    IosLike,
    Rich,
    Off,
    Inherit,
}

/** 仅驱动震动的轻量兼容句柄，不触发音效。 */
@Stable
public class MochiHaptics internal constructor(public val delegate: MochiHaptic) {
    internal constructor(view: View, profile: MochiHapticProfile) : this(
        MochiHaptic.resolve(view, MochiHapticSpec(profile = profile)),
    )

    public fun tapOpen(): Unit = delegate.tapOpen()
    public fun lightClick(): Unit = delegate.lightClick()
    public fun selection(): Unit = delegate.selection()
    public fun longPress(): Unit = delegate.longPressPop()
    public fun startLongPressCharge(durationMillis: Int = 360): Unit = delegate.startLongPressCharge(durationMillis)
    public fun tick(velocity: Float = 0.45f, sharpness: Float = 0.52f): Unit = delegate.tick(velocity, sharpness)
    public fun microTick(): Unit = delegate.microTick()
    public fun lowTick(): Unit = delegate.lowTick()
    public fun wheelTick(itemsPerSec: Float): Unit = delegate.wheelTick(itemsPerSec)
    public fun stepperRepeatTick(accelFraction: Float): Unit = delegate.stepperRepeatTick(accelFraction)
    public fun chargeTick(progress: Float): Unit = delegate.chargeTick(progress)
    public fun confirm(): Unit = delegate.confirm()
    public fun heavyConfirm(): Unit = delegate.heavyConfirm()
    public fun toggle(checked: Boolean): Unit = delegate.toggle(checked)
    public fun threshold(): Unit = delegate.thresholdActivate()
    public fun thresholdActivate(): Unit = delegate.thresholdActivate()
    public fun thresholdDeactivate(): Unit = delegate.thresholdDeactivate()
    public fun detentSnapIn(): Unit = delegate.detentSnapIn()
    public fun detentPullOut(): Unit = delegate.detentPullOut()
    public fun originCross(): Unit = delegate.originCross()
    public fun boundaryHit(impactVelocity: Float = 0.5f): Unit = delegate.boundaryHit(impactVelocity)
    public fun liquidCoalesce(velocityFraction: Float = 0.5f): Unit = delegate.liquidCoalesce(velocityFraction)
    public fun liquidPinchOff(velocityFraction: Float = 0.5f): Unit = delegate.liquidPinchOff(velocityFraction)
    public fun dragPickup(): Unit = delegate.dragPickup()
    public fun dragDrop(): Unit = delegate.dragDrop()
    public fun overscrollBounce(velocityFraction: Float): Unit = delegate.overscrollBounce(velocityFraction)
    public fun success(): Unit = delegate.success()
    public fun warning(): Unit = delegate.warning()
    public fun reject(): Unit = delegate.reject()
    public fun destructive(): Unit = delegate.destructive()
    public fun heartbeat(): Unit = delegate.heartbeat()
    public fun feedbackArrival(kind: MochiFeedbackKind = MochiFeedbackKind.Subtle, isBanner: Boolean = false): Unit =
        delegate.feedbackArrival(kind = kind, isBanner = isBanner)

    public fun updateContinuousTexture(intensity: Float, sharpness: Float = 0.5f, force: Boolean = false): Unit =
        delegate.updateContinuousTexture(intensity = intensity, sharpness = sharpness, force = force)

    public fun stopContinuousTexture(): Unit = delegate.stopContinuousTexture()
    public fun perform(effect: MochiHapticEffect): Unit = delegate.perform(effect)
    public fun cancel(): Unit = delegate.cancel()

    public companion object {
        public val NoOp: MochiHaptics = MochiHaptics(MochiHaptic.NoOp)
    }
}

@Composable
public fun rememberMochiHaptics(profile: MochiHapticProfile = MochiHapticProfile.Inherit): MochiHaptics {
    val base = ui.feice.mochi.haptic.LocalMochiHapticSpec.current
    val spec = remember(base, profile) {
        if (profile == MochiHapticProfile.Inherit || profile == base.profile) base else base.copy(profile = profile)
    }
    val haptic = rememberMochiHaptic(spec)
    return remember(haptic) {
        if (haptic === MochiHaptic.NoOp) MochiHaptics.NoOp else MochiHaptics(haptic)
    }
}
