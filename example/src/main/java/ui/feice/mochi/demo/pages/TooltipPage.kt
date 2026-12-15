// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiTooltip
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

@Composable
fun TooltipPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var copies by rememberSaveable { mutableIntStateOf(2) }
    DemoPage(entry, modifier) {
        demoItem {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = MochiDefaults.StageSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(tr("打印份数"), style = MochiTheme.textStyles.subhead, color = MochiTheme.colorScheme.onSurfaceVariant)
                MochiCounterText(copies.toLong(), style = MochiTheme.textStyles.largeTitle, color = MochiTheme.colorScheme.onSurface)
                MochiButtonGroup {
                    val less = tr("减少一份", "Remove a copy", "Quitar una copia")
                    val more = tr("增加一份", "Add a copy", "Añadir una copia")
                    MochiTooltip(less) {
                        MochiIconButton(onClick = { copies-- }, enabled = copies > 1) {
                            MochiLucideIcon("minus", contentDescription = less)
                        }
                    }
                    MochiTooltip(more) {
                        MochiIconButton(onClick = { copies++ }, enabled = copies < 99) {
                            MochiLucideIcon("plus", contentDescription = more)
                        }
                    }
                }
            }
        }
    }
}
