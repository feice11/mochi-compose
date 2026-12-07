// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import androidx.compose.runtime.Immutable
import ui.feice.mochi.utils.MochiHapticProfile

public enum class MochiHapticBackend {
    Auto,
    XiaomiCrisp,
    RichTap,
    Android16Envelope,
    AndroidComposition,
    SystemView,
}

public enum class MochiFeedbackKind {
    Subtle,
    Success,
    Warning,
    Error,
    None,
}

@Immutable
public class MochiHapticSpec(
    public val profile: MochiHapticProfile = MochiHapticProfile.IosLike,
    public val intensityScale: Float = 1.0f,
    public val sharpnessBias: Float = 0.0f,
    public val liquidTension: Boolean = true,
    public val continuousTexture: Boolean = false,
    public val backendPolicy: MochiHapticBackend = MochiHapticBackend.Auto,
    public val respectSystemSettings: Boolean = true,
) {
    public val clampedIntensity: Float = if (intensityScale.isFinite()) intensityScale.coerceIn(0.2f, 1.5f) else 1.0f
    public val clampedSharpnessBias: Float = if (sharpnessBias.isFinite()) sharpnessBias.coerceIn(-0.5f, 0.5f) else 0.0f

    public val effectiveProfile: MochiHapticProfile =
        if (profile == MochiHapticProfile.Inherit) MochiHapticProfile.IosLike else profile

    public fun copy(
        profile: MochiHapticProfile = this.profile,
        intensityScale: Float = this.intensityScale,
        sharpnessBias: Float = this.sharpnessBias,
        liquidTension: Boolean = this.liquidTension,
        continuousTexture: Boolean = this.continuousTexture,
        backendPolicy: MochiHapticBackend = this.backendPolicy,
        respectSystemSettings: Boolean = this.respectSystemSettings,
    ): MochiHapticSpec = MochiHapticSpec(
        profile = profile,
        intensityScale = intensityScale,
        sharpnessBias = sharpnessBias,
        liquidTension = liquidTension,
        continuousTexture = continuousTexture,
        backendPolicy = backendPolicy,
        respectSystemSettings = respectSystemSettings,
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiHapticSpec) return false
        return profile == other.profile &&
            clampedIntensity == other.clampedIntensity &&
            clampedSharpnessBias == other.clampedSharpnessBias &&
            liquidTension == other.liquidTension &&
            continuousTexture == other.continuousTexture &&
            backendPolicy == other.backendPolicy &&
            respectSystemSettings == other.respectSystemSettings
    }

    override fun hashCode(): Int {
        var result = profile.hashCode()
        result = 31 * result + clampedIntensity.hashCode()
        result = 31 * result + clampedSharpnessBias.hashCode()
        result = 31 * result + liquidTension.hashCode()
        result = 31 * result + continuousTexture.hashCode()
        result = 31 * result + backendPolicy.hashCode()
        result = 31 * result + respectSystemSettings.hashCode()
        return result
    }

    public companion object {
        public val Default: MochiHapticSpec = MochiHapticSpec()

        public val Rich: MochiHapticSpec = MochiHapticSpec(
            profile = MochiHapticProfile.Rich,
            continuousTexture = true,
        )

        public val Mechanical: MochiHapticSpec = MochiHapticSpec(
            profile = MochiHapticProfile.IosLike,
            intensityScale = 1.08f,
            sharpnessBias = 0.20f,
        )

        public val Gentle: MochiHapticSpec = MochiHapticSpec(
            profile = MochiHapticProfile.IosLike,
            intensityScale = 0.72f,
            sharpnessBias = -0.18f,
        )

        public val Off: MochiHapticSpec = MochiHapticSpec(
            profile = MochiHapticProfile.Off,
            liquidTension = false,
            continuousTexture = false,
        )
    }
}
