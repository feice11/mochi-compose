// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativelab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import platform.UIKit.UIViewController
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoTheme
import ui.feice.mochi.demo.rememberDemoAppearance
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.platform.MochiViewController
import ui.feice.mochi.theme.MochiDefaults

/** 启动后自动打开一次选择列表，只供模拟器截图检查系统菜单。 */
internal fun menuCheck(): UIViewController = MochiViewController {
    val appearance = rememberDemoAppearance()
    appearance.glass = true
    DemoTheme(appearance) {
        var open by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            MochiLucide.preload()
            delay(3000)
            open = true
        }
        val items = remember {
            persistentListOf(
                MochiItem("最近编辑", icon = { MochiLucideIcon("clock", tint = it) }),
                MochiItem("创建时间", icon = { MochiLucideIcon("calendar", tint = it) }),
                MochiItem(
                    "更多",
                    icon = { MochiLucideIcon("ellipsis", tint = it) },
                    submenu = persistentListOf(MochiItem("文件大小"), MochiItem("名称")),
                ),
                MochiItem("删除", destructive = true, divider = true, icon = { MochiLucideIcon("trash-2", tint = it) }),
            )
        }
        MochiCompactTitleScaffold(title = "系统菜单") {
            Box(Modifier.fillMaxWidth().height(560.dp).background(MochiDefaults.groupedBackground())) {
                MochiDropdown(
                    expanded = open,
                    onExpandedChange = { open = it },
                    items = items,
                    onItemClick = {},
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 220.dp),
                    selectedIndex = 1,
                ) { Text("排序方式") }
            }
        }
    }
}
