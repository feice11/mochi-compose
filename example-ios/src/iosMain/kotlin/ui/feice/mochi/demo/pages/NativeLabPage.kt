// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.nativelab.FrameMeter
import ui.feice.mochi.demo.nativelab.NativeLab
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

@Composable
internal fun NativeLabPage(entry: CatalogEntry) {
    val appearance = LocalDemoAppearance.current ?: return
    DemoPage(entry) {
        demoItem("open") {
            MochiListSection(footer = "系统导航、液态玻璃、菜单和渐变模糊，用来和 Mochi 自绘的效果比较。") {
                MochiListRow("打开样板", chevron = true, onClick = { NativeLab(appearance).open() })
            }
        }
        demoItem("meter") {
            MochiListSection(footer = "读数会一直显示，可以回到其他页面查看卡顿。") {
                MochiListRow("显示帧率", checked = FrameMeter.shown, onClick = { FrameMeter.show(!FrameMeter.shown) })
                MochiListRow("锁定最高刷新率", checked = FrameMeter.locked, onClick = { FrameMeter.lock(!FrameMeter.locked) })
            }
        }
    }
}
