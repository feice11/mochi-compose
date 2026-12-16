// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.ProvideMochiTextToolbar

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun demoNavigationBars() = WindowInsets.navigationBarsIgnoringVisibility

@Composable
internal fun DemoTextToolbar(arrow: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ProvideMochiTextToolbar(modifier, arrow = arrow, content = content)
}
