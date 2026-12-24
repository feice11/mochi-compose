// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification

/** 系统设置「辅助功能 > 动态效果 > 减弱动态效果」，切换后立即更新。 */
private object SystemReduceMotion {
    private val enabled = mutableStateOf(UIAccessibilityIsReduceMotionEnabled())
    val value: Boolean get() = enabled.value

    init {
        NSNotificationCenter.defaultCenter.addObserverForName(
            name = UIAccessibilityReduceMotionStatusDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
        ) { enabled.value = UIAccessibilityIsReduceMotionEnabled() }
    }
}

@Composable
internal actual fun systemMotionDisabled(): Boolean = SystemReduceMotion.value

internal actual fun CompositionLocalConsumerModifierNode.isNodeMotionDisabled(): Boolean = SystemReduceMotion.value
