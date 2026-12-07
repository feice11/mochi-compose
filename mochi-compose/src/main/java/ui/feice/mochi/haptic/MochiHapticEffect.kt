// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.sound.MochiSoundCue

@Immutable
public class MochiEnvelopePoint(public val intensity: Float, public val sharpness: Float, public val durationMillis: Long) {
    init {
        require(intensity.isFinite() && intensity in 0f..1f) { "intensity must be in 0f..1f, got $intensity" }
        require(sharpness.isFinite() && sharpness in 0f..1f) { "sharpness must be in 0f..1f, got $sharpness" }
        require(durationMillis > 0L) { "durationMillis must be > 0, got $durationMillis" }
    }

    override fun equals(other: Any?): Boolean = other is MochiEnvelopePoint &&
        intensity == other.intensity &&
        sharpness == other.sharpness &&
        durationMillis == other.durationMillis

    override fun hashCode(): Int {
        var r = intensity.hashCode()
        r = 31 * r + sharpness.hashCode()
        r = 31 * r + durationMillis.hashCode()
        return r
    }
}

@Immutable
public sealed interface MochiHapticEffect {
    public data object Tap : MochiHapticEffect
    public data object MicroTick : MochiHapticEffect
    public data object LightClick : MochiHapticEffect
    public data object Selection : MochiHapticEffect

    @Immutable
    public class Tick(public val velocity: Float = 0.45f, public val sharpness: Float = 0.52f) : MochiHapticEffect {
        public val v: Float = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.45f
        public val s: Float = if (sharpness.isFinite()) sharpness.coerceIn(0f, 1f) else 0.52f

        override fun equals(other: Any?): Boolean = other is Tick && v == other.v && s == other.s
        override fun hashCode(): Int = 31 * v.hashCode() + s.hashCode()
    }

    public data object LowTick : MochiHapticEffect
    public data object Click : MochiHapticEffect
    public data object HeavyClick : MochiHapticEffect

    @Immutable
    public class Boundary(public val impactVelocity: Float = 0.5f) : MochiHapticEffect {
        public val v: Float = if (impactVelocity.isFinite()) impactVelocity.coerceIn(0f, 1f) else 0.5f

        override fun equals(other: Any?): Boolean = other is Boundary && v == other.v
        override fun hashCode(): Int = v.hashCode()
    }

    public data object ToggleOn : MochiHapticEffect
    public data object ToggleOff : MochiHapticEffect
    public data object ThresholdActivate : MochiHapticEffect
    public data object ThresholdDeactivate : MochiHapticEffect
    public data object DetentSnap : MochiHapticEffect
    public data object DetentPullOut : MochiHapticEffect

    @Immutable
    public class LiquidCoalesce(public val velocity: Float = 0.5f) : MochiHapticEffect {
        public val v: Float = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.5f

        override fun equals(other: Any?): Boolean = other is LiquidCoalesce && v == other.v
        override fun hashCode(): Int = v.hashCode()
    }

    @Immutable
    public class LiquidPinchOff(public val velocity: Float = 0.5f) : MochiHapticEffect {
        public val v: Float = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.5f

        override fun equals(other: Any?): Boolean = other is LiquidPinchOff && v == other.v
        override fun hashCode(): Int = v.hashCode()
    }

    @Immutable
    public class LongPressCharge(public val durationMillis: Int = 360) : MochiHapticEffect {
        public val clampedDurationMillis: Int = durationMillis.coerceIn(80, 2000)

        override fun equals(other: Any?): Boolean = other is LongPressCharge && clampedDurationMillis == other.clampedDurationMillis
        override fun hashCode(): Int = clampedDurationMillis
    }

    public data object LongPressPop : MochiHapticEffect
    public data object DragPickup : MochiHapticEffect
    public data object DragDrop : MochiHapticEffect

    @Immutable
    public class OverscrollBounce(public val velocity: Float = 0.5f) : MochiHapticEffect {
        public val v: Float = if (velocity.isFinite()) velocity.coerceIn(0f, 1f) else 0.5f

        override fun equals(other: Any?): Boolean = other is OverscrollBounce && v == other.v
        override fun hashCode(): Int = v.hashCode()
    }

    public data object Success : MochiHapticEffect
    public data object Warning : MochiHapticEffect
    public data object Error : MochiHapticEffect
    public data object Destructive : MochiHapticEffect
    public data object Heartbeat : MochiHapticEffect

    @Immutable
    public class ContinuousTexture(public val intensity: Float, public val sharpness: Float = 0.5f) : MochiHapticEffect {
        public val i: Float = if (intensity.isFinite()) intensity.coerceIn(0f, 1f) else 0f
        public val s: Float = if (sharpness.isFinite()) sharpness.coerceIn(0f, 1f) else 0.5f

        override fun equals(other: Any?): Boolean = other is ContinuousTexture && i == other.i && s == other.s
        override fun hashCode(): Int = 31 * i.hashCode() + s.hashCode()
    }

    @Immutable
    public class SoundPaired internal constructor(public val cue: MochiSoundCue, public val scale: Float = 1f) : MochiHapticEffect {
        public val s: Float = if (scale.isFinite()) scale.coerceIn(0.25f, 1.5f) else 1f

        override fun equals(other: Any?): Boolean = other is SoundPaired && cue == other.cue && s == other.s
        override fun hashCode(): Int = 31 * cue.hashCode() + s.hashCode()
    }

    @Immutable
    public class CustomHe(public val heJson: String, public val amplitude: Int = 255, public val freqOffset: Int = 0) : MochiHapticEffect {
        public val clampedAmplitude: Int = amplitude.coerceIn(1, 255)
        public val clampedFreqOffset: Int = freqOffset.coerceIn(-50, 50)

        override fun equals(other: Any?): Boolean = other is CustomHe &&
            heJson == other.heJson &&
            clampedAmplitude == other.clampedAmplitude &&
            clampedFreqOffset == other.clampedFreqOffset

        override fun hashCode(): Int {
            var r = heJson.hashCode()
            r = 31 * r + clampedAmplitude
            r = 31 * r + clampedFreqOffset
            return r
        }
    }

    @Immutable
    public class CustomEnvelope(public val initialSharpness: Float, public val controlPoints: ImmutableList<MochiEnvelopePoint>) :
        MochiHapticEffect {
        init {
            require(initialSharpness.isFinite() && initialSharpness in 0f..1f) {
                "initialSharpness must be in 0f..1f, got $initialSharpness"
            }
            require(controlPoints.isNotEmpty()) { "CustomEnvelope requires at least one control point" }
            require(controlPoints.last().intensity == 0f) { "CustomEnvelope must end with zero intensity" }
        }

        override fun equals(other: Any?): Boolean =
            other is CustomEnvelope && initialSharpness == other.initialSharpness && controlPoints == other.controlPoints

        override fun hashCode(): Int = 31 * initialSharpness.hashCode() + controlPoints.hashCode()
    }
}
