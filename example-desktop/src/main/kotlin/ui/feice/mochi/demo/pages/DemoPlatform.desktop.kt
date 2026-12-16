// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun demoNavigationBars() = WindowInsets.navigationBars

@Composable
internal fun DemoTextToolbar(arrow: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) { content() }
}
