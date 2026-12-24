// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import platform.UIKit.UIScreen
import ui.feice.mochi.utils.HostView

internal actual fun HostView.refreshRateHz(): Float? = UIScreen.mainScreen.maximumFramesPerSecond.toFloat()
