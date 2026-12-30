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
import ui.feice.mochi.demo.tr

internal val platformCatalogEntries: List<CatalogEntry> = listOf(
    CatalogEntry(
        id = "native-lab",
        title = "iOS 原生样板",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.DESKTOP,
        page = { NativeLabPage(it) },
    ),
    CatalogEntry(
        id = "markdown",
        title = "富文本",
        group = CatalogGroup.Components,
        glyph = DemoIcons.MARKDOWN,
        page = { MarkdownPage(it) },
    ),
    CatalogEntry(
        id = "typed-nav",
        title = "类型化导航",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.TYPED_NAV,
        page = { TypedNavPage(it) },
    ),
)

@Composable
internal fun demoNavigationBars() = WindowInsets.navigationBars

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun DemoTextToolbar(arrow: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) { content() }
}

internal fun keyboardToolbarFooter() = tr("轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。")
