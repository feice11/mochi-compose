// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

public enum class MochiHapticProfile {
    IosLike,
    Rich,
    Off,
}

// Android 端直接使用 View，保留原构造器的 JVM 签名。
internal expect open class HapticTarget

@Composable
internal expect fun currentHapticTarget(): HapticTarget?

internal expect fun HapticTarget.performMochiHaptic(type: HapticFeedbackType)

/** 按触感档位向宿主发送反馈。 */
@Stable
public class MochiHaptics internal constructor(private val view: HapticTarget?, private val profile: MochiHapticProfile) {
    private var lastTickAt = 0L

    public fun tapOpen() {
        if (profile != MochiHapticProfile.Rich) return
        view?.performMochiHaptic(HapticFeedbackType.ContextClick)
    }

    public fun longPress() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.LongPress)
    }

    public fun tick() {
        if (profile == MochiHapticProfile.Off) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickAt < TickGapMillis) return
        lastTickAt = now
        view?.performMochiHaptic(HapticFeedbackType.SegmentTick)
    }

    public fun confirm() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.Confirm)
    }

    public fun threshold() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.GestureThresholdActivate)
    }

    public fun reject() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.Reject)
    }

    public companion object {
        public val NoOp: MochiHaptics = MochiHaptics(view = null, profile = MochiHapticProfile.Off)
    }
}

private const val TickGapMillis = 24L

@Composable
public fun rememberMochiHaptics(profile: MochiHapticProfile = MochiHapticProfile.IosLike): MochiHaptics {
    val view = currentHapticTarget()
    return remember(view, profile) {
        if (profile == MochiHapticProfile.Off || view == null) MochiHaptics.NoOp else MochiHaptics(view, profile)
    }
}
