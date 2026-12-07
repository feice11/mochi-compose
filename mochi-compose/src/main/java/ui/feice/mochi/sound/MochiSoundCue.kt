// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.sound

import androidx.compose.runtime.Immutable

public enum class MochiSoundCue(public val assetPrefix: String, public val baseGain: Float, public val durationMillis: Int) {
    Tap("tap", baseGain = 0.11f, durationMillis = 18),
    Light("light", baseGain = 0.18f, durationMillis = 22),
    Selection("selection", baseGain = 0.20f, durationMillis = 26),
    Tick("tick", baseGain = 0.13f, durationMillis = 13),
    SoftTick("soft_tick", baseGain = 0.11f, durationMillis = 16),
    ToggleOn("toggle_on", baseGain = 0.24f, durationMillis = 34),
    ToggleOff("toggle_off", baseGain = 0.19f, durationMillis = 32),
    Snap("snap", baseGain = 0.22f, durationMillis = 28),
    PullOut("pull_out", baseGain = 0.15f, durationMillis = 22),
    ThresholdActivate("threshold_on", baseGain = 0.26f, durationMillis = 44),
    ThresholdDeactivate("threshold_off", baseGain = 0.16f, durationMillis = 24),
    Rise("rise", baseGain = 0.24f, durationMillis = 50),
    Pickup("pickup", baseGain = 0.21f, durationMillis = 30),
    Settle("settle", baseGain = 0.22f, durationMillis = 38),
    Boundary("boundary", baseGain = 0.21f, durationMillis = 28),
    LiquidCoalesce("coalesce", baseGain = 0.19f, durationMillis = 32),
    LiquidPinchOff("pinch_off", baseGain = 0.21f, durationMillis = 32),
    Success("success", baseGain = 0.32f, durationMillis = 210),
    Warning("warning", baseGain = 0.30f, durationMillis = 185),
    Error("error", baseGain = 0.34f, durationMillis = 180),
    Destructive("destructive", baseGain = 0.32f, durationMillis = 82),
}

@Immutable
public class MochiSoundSpec(
    public val enabled: Boolean = true,
    public val volumeScale: Float = 1.0f,
    public val respectSystemSettings: Boolean = true,
) {
    public val clampedVolume: Float = if (volumeScale.isFinite()) volumeScale.coerceIn(0f, 1f) else 1f

    public fun copy(
        enabled: Boolean = this.enabled,
        volumeScale: Float = this.volumeScale,
        respectSystemSettings: Boolean = this.respectSystemSettings,
    ): MochiSoundSpec = MochiSoundSpec(
        enabled = enabled,
        volumeScale = volumeScale,
        respectSystemSettings = respectSystemSettings,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiSoundSpec) return false
        return enabled == other.enabled &&
            clampedVolume == other.clampedVolume &&
            respectSystemSettings == other.respectSystemSettings
    }

    override fun hashCode(): Int {
        var r = enabled.hashCode()
        r = 31 * r + clampedVolume.hashCode()
        r = 31 * r + respectSystemSettings.hashCode()
        return r
    }

    public companion object {
        public val Default: MochiSoundSpec = MochiSoundSpec()
        public val Gentle: MochiSoundSpec = MochiSoundSpec(volumeScale = 0.6f)
        public val Preview: MochiSoundSpec = MochiSoundSpec(volumeScale = 1.0f, respectSystemSettings = false)
        public val Off: MochiSoundSpec = MochiSoundSpec(enabled = false)
    }
}
