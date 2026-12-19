// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import ui.feice.mochi.effect.glass.GlassSource

// 浮层会读取这两项；一体式标题栏尚未移植，保持默认空值。
internal val LocalDesktopWindowGlassSource = staticCompositionLocalOf<GlassSource?> { null }
internal val LocalDesktopModalWindowControls = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }
