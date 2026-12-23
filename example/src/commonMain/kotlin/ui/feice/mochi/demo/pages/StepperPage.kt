// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiStepper
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

/** 步进器 */
@Composable
fun StepperPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var copies by rememberSaveable { mutableIntStateOf(1) }
    var guests by rememberSaveable { mutableIntStateOf(2) }
    var minutes by rememberSaveable { mutableIntStateOf(25) }

    DemoPage(entry, modifier) {
        demoItem {
            MochiListSection(header = tr("打印与出行", "Print and travel", "Impresión y viaje"), footer = tr("点一下加减一格，按住连续加减。")) {
                MochiListRow(tr("打印份数"), trailing = { MochiStepper(copies, { copies = it }, range = 1..99) })
                MochiListRow(tr("同行人数"), subtitle = tr("最多 8 人"), trailing = { MochiStepper(guests, { guests = it }, range = 0..8) })
                MochiListRow(
                    tr("专注时长"),
                    subtitle = tr("每次 5 分钟"),
                    trailing = {
                        MochiStepper(minutes, { minutes = it }, range = 5..180, step = 5, format = { tr("$it 分钟", "$it min", "$it min") })
                    },
                )
            }
        }
    }
}
