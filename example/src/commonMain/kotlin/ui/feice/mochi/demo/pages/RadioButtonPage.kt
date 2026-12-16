// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

@Composable
fun RadioButtonPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(1) }
    DemoPage(entry, modifier) {
        demoItem {
            MochiListSection(Modifier.selectableGroup(), header = tr("音频码率")) {
                listOf("128 kbps", "256 kbps", "320 kbps").forEachIndexed { index, bitrate ->
                    MochiListRow(
                        title = bitrate,
                        modifier = Modifier.selectable(
                            selected = selected == index,
                            interactionSource = null,
                            indication = mochiPressIndication(),
                            role = Role.RadioButton,
                            onClick = { selected = index },
                        ),
                        trailing = { MochiRadioButton(selected == index, onClick = null) },
                    )
                }
            }
        }
    }
}
