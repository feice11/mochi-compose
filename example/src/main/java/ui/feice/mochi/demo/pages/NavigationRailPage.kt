// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.theme.MochiTheme

@Composable
fun NavigationRailPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    DemoPage(entry, modifier) {
        demoItem {
            val items = persistentListOf(
                MochiTabItem(tr("照片")) { Glyph(DemoIcons.IMAGE, it) },
                MochiTabItem(tr("视频")) { Glyph(DemoIcons.FILM, it) },
                MochiTabItem(tr("文档")) { Glyph(DemoIcons.NOTE, it) },
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MochiNavigationRail(
                    items,
                    selected,
                    { selected = it },
                    Modifier.height(280.dp).clip(MochiTheme.shapes.large),
                )
                StorageSummary(selected, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun TabRowPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    DemoPage(entry, modifier) {
        demoItem {
            val titles = persistentListOf(tr("照片"), tr("视频"), tr("文档"))
            MochiTabRow(titles, selected, { selected = it })
            StorageSummary(selected, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StorageSummary(index: Int, modifier: Modifier = Modifier) {
    MochiBlurCrossfade(index, modifier) { page ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(listOf("8.2 GB", "21 GB", "540 MB")[page], style = MochiTheme.textStyles.headlineLarge)
            Text(tr("已用空间"), color = MochiTheme.colorScheme.onSurfaceVariant)
        }
    }
}
