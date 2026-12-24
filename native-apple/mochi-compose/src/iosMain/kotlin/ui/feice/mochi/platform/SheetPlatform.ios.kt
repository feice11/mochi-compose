// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal actual val defaultSheetBackdropShrink: Boolean = true

@Composable
internal actual fun TransparentSheetNavigationBar() = Unit

@Composable
internal actual fun HideNavBarWhileFloating(state: MochiSheetState) = Unit

@Composable
internal actual fun ComposerTextToolbar(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier) { content() }
}
