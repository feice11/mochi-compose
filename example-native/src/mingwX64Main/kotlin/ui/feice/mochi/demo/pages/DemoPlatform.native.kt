// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.CatalogGroup
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.tr

// 替代被排除的 DemoPlatform.desktop.kt：不带 typed-nav 注册（该页依赖 kotlinx-serialization 与 mochi-nav-typed，不进原生构建）
internal val platformCatalogEntries: List<CatalogEntry> = listOf(
    CatalogEntry(
        id = "desktop-window",
        title = "桌面窗口",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.DESKTOP,
        tone = Tone.Primary,
        page = { DesktopWindowPage(it) },
    ),
)

@Composable
internal fun demoNavigationBars() = WindowInsets.navigationBars

@Composable
internal fun DemoTextToolbar(arrow: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) { content() }
}

internal fun keyboardToolbarFooter() = tr("按 Tab 切换输入框。", "Press Tab to move between fields.", "Pulsa Tab para cambiar de campo.")
