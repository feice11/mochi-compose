// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

public enum class MochiHapticProfile {
    IosLike,
    Rich,
    Off,
}

/** 统一走系统原生 [View.performHapticFeedback] 的轻量震动封装。 */
@Stable
public class MochiHaptics internal constructor(private val view: View?, private val profile: MochiHapticProfile) {
    private var lastTickAt = 0L

    public fun tapOpen() {
        if (profile != MochiHapticProfile.Rich) return
        perform(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    public fun longPress() {
        if (profile == MochiHapticProfile.Off) return
        perform(HapticFeedbackConstants.LONG_PRESS)
    }

    public fun tick() {
        if (profile == MochiHapticProfile.Off) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickAt < TickGapMillis) return
        lastTickAt = now
        perform(HapticFeedbackConstants.CLOCK_TICK)
    }

    public fun confirm() {
        if (profile == MochiHapticProfile.Off) return
        perform(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            },
        )
    }

    public fun threshold() {
        if (profile == MochiHapticProfile.Off) return
        perform(
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> HapticFeedbackConstants.CONFIRM
                else -> HapticFeedbackConstants.CONTEXT_CLICK
            },
        )
    }

    public fun reject() {
        if (profile == MochiHapticProfile.Off) return
        perform(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.REJECT
            } else {
                HapticFeedbackConstants.LONG_PRESS
            },
        )
    }

    private fun perform(constant: Int) {
        val v = view ?: return
        if (v.isInEditMode) return
        v.performHapticFeedback(constant)
    }

    public companion object {
        public val NoOp: MochiHaptics = MochiHaptics(view = null, profile = MochiHapticProfile.Off)
    }
}

private const val TickGapMillis = 24L

@Composable
public fun rememberMochiHaptics(profile: MochiHapticProfile = MochiHapticProfile.IosLike): MochiHaptics {
    val view = LocalView.current
    return remember(view, profile) {
        if (profile == MochiHapticProfile.Off || view.isInEditMode) MochiHaptics.NoOp else MochiHaptics(view, profile)
    }
}
