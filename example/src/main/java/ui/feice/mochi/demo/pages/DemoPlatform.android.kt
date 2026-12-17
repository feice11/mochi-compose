// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.ProvideMochiTextToolbar
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.tr

internal val platformCatalogEntries: List<CatalogEntry> = emptyList()

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun demoNavigationBars() = WindowInsets.navigationBarsIgnoringVisibility

@Composable
internal fun DemoTextToolbar(arrow: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ProvideMochiTextToolbar(modifier, arrow = arrow, content = content)
}

internal fun keyboardToolbarFooter() = tr("轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。")
