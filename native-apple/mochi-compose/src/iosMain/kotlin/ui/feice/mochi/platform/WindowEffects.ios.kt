// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import ui.feice.mochi.platform.SystemBarStyle

internal actual val graphicsSupportsShaders: Boolean get() = ui.feice.mochi.utils.supportsShaders
internal actual val supportsSoftShadows: Boolean = true

@Composable
internal actual fun MochiRendererEffect() = Unit

@Composable
internal actual fun MochiGraphicsWindowEffect() = Unit

@Composable
internal actual fun MochiSystemBarsEffect(dark: Boolean) {
    SideEffect { SystemBarStyle.darkTheme = dark }
}

@Composable
internal actual fun MochiForceDarkStatusBarsEffect(enabled: Boolean) {
    DisposableEffect(enabled) {
        if (enabled) SystemBarStyle.forcedDark++
        onDispose { if (enabled) SystemBarStyle.forcedDark-- }
    }
}

@Composable
internal actual fun MochiWideGamutWindowEffect() = Unit
