// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll.cresto

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import platform.UIKit.UIScreen

internal actual fun CompositionLocalConsumerModifierNode.overscrollRefreshRate(): Float? =
    UIScreen.mainScreen.maximumFramesPerSecond.toFloat()
