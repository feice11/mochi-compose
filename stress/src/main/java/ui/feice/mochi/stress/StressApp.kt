// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.stress

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private val Icons = listOf("heart", "bell", "camera", "pin", "link", "image", "star", "folder", "music", "map")

@Composable
internal fun StressApp(view: View, recorder: FrameRecorder, request: StressRequest?, onStart: (List<Scenario>, Int) -> Unit) {
    MochiTheme {
        val nav = rememberMochiNavigator("home")
        val sheet = rememberMochiSheetState()
        var dropdown by remember { mutableIntStateOf(-1) }
        var running by remember { mutableStateOf(false) }
        val results = remember { mutableStateListOf<Outcome>() }
        val driver = remember { StressDriver(view, recorder, StressTargets(nav, sheet) { dropdown = it }) }

        LaunchedEffect(request) {
            if (request == null) return@LaunchedEffect
            running = true
            results.clear()
            driver.run(request.scenarios, request.rounds)
            results.addAll(driver.outcomes)
            running = false
            nav.push("result")
        }

        ProvideMochiOverscroll {
            MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                when {
                    route == "home" -> Home(running, dropdown, { dropdown = it }, sheet::show, onStart)
                    route == "result" -> Results(results)
                    route == "list" -> LongList()
                    route.startsWith("card") -> CardPage(route)
                    else -> DetailPage(route)
                }
            }
            StressSheet(sheet)
        }
    }
}

/** 首页：选择列表按钮、大卡片和长分组交替，共十几屏。 */
@Composable
private fun Home(running: Boolean, dropdown: Int, onDropdown: (Int) -> Unit, onSheet: () -> Unit, onStart: (List<Scenario>, Int) -> Unit) {
    val nav = ui.feice.mochi.navigation.MochiNavigator.current
    MochiLazyLargeTitleScaffold(
        title = "压测",
        subtitle = if (running) "正在跑，先别碰屏幕" else "跑完会列出超过 16 毫秒的帧",
        listState = rememberLazyListState(),
    ) {
        item(key = "start") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MochiButton(onClick = { onStart(Scenario.entries, 3) }, enabled = !running) { Text("开始压测") }
                MochiButton(onClick = onSheet, enabled = !running) { Text("面板") }
                MochiButton(onClick = { nav?.push("list") }, enabled = !running) { Text("长列表") }
            }
        }
        item(key = "menus") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Picker("短", ShortItems, dropdown == 0) { onDropdown(if (it) 0 else -1) }
                Picker("带图标", IconItems, dropdown == 1) { onDropdown(if (it) 1 else -1) }
                Picker("一百项", LongItems, dropdown == 2) { onDropdown(if (it) 2 else -1) }
            }
        }
        for (block in 0 until 8) {
            for (line in 0 until 2) {
                item(key = "cards-$block-$line", contentType = "cards") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SourceCard("card-$block-${line * 2}", line * 2 + block) { key -> nav?.push(key, from = key) }
                        SourceCard("card-$block-${line * 2 + 1}", line * 2 + 1 + block) { key -> nav?.push(key, from = key) }
                    }
                }
            }
            rows("home-$block", "第 ${block + 1} 组", 14) { nav?.push("page-1") }
        }
    }
}

private val ShortItems = List(5) { MochiItem("选项 ${it + 1}") }.toImmutableList()
private val IconItems = List(8) { i ->
    MochiItem("带图标的选项 ${i + 1}", icon = { MochiLucideIcon(Icons[i], tint = it) }, divider = i == 4)
}.toImmutableList()
private val LongItems = List(100) { MochiItem("第 ${it + 1} 项") }.toImmutableList()

@Composable
private fun Picker(label: String, items: ImmutableList<MochiItem>, expanded: Boolean, onExpandedChange: (Boolean) -> Unit) {
    var selected by remember { mutableIntStateOf(1) }
    MochiDropdown(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = {
            selected = it
            onExpandedChange(false)
        },
        selectedIndex = selected,
    ) { Text(label) }
}

@Composable
private fun RowScope.SourceCard(key: String, icon: Int, onOpen: (String) -> Unit) {
    val bg = MochiDefaults.groupedContainer()
    Column(
        Modifier
            .weight(1f)
            .mochiNavSource(key, 28.dp, bg)
            .background(bg, MochiTheme.shapes.extraLarge)
            .clickable { onOpen(key) }
            .height(184.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier.size(56.dp).background(MochiTheme.colorScheme.secondaryContainer, MochiTheme.shapes.large),
            Alignment.Center,
        ) { MochiLucideIcon(Icons[icon % Icons.size]) }
        Text("卡片 ${icon + 1}", style = MochiTheme.textStyles.titleMedium)
    }
}

private fun LazyListScope.rows(key: String, header: String, count: Int, onClick: () -> Unit = {}) {
    mochiListSection(key, header = header) {
        rows(count, key = { "$key-$it" }) { i ->
            MochiListRow(
                title = "第 ${i + 1} 行标题",
                subtitle = if (i % 2 == 0) "这一行带说明，长度和真实设置差不多" else null,
                value = if (i % 3 == 0) "已开启" else null,
                leading = { MochiLucideIcon(Icons[i % Icons.size]) },
                chevron = true,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun LongList() {
    MochiLazyCompactTitleScaffold(title = "长列表", navigationIcon = { MochiBackButton() }) {
        for (s in 0 until 20) rows("list-$s", "分组 ${s + 1}", 20)
    }
}

@Composable
private fun DetailPage(route: String) {
    val nav = ui.feice.mochi.navigation.MochiNavigator.current
    val depth = route.substringAfterLast('-').toIntOrNull() ?: 0
    // 点任意一行继续往里推，方便用手指连续切页
    val next: () -> Unit = { nav?.push("page-${depth + 1}") }
    MochiLazyCompactTitleScaffold(title = route.removePrefix("page-"), navigationIcon = { MochiBackButton() }) {
        for (s in 0 until 4) rows("$route-$s", "分组 ${s + 1}", 8, next)
    }
}

@Composable
private fun CardPage(route: String) {
    MochiLazyCompactTitleScaffold(title = "卡片详情", navigationIcon = { MochiBackButton() }) {
        item(key = "cover") {
            Box(
                Modifier.fillMaxWidth().height(240.dp).background(MochiTheme.colorScheme.secondaryContainer, MochiTheme.shapes.extraLarge),
                Alignment.Center,
            ) { MochiLucideIcon("image", size = 72.dp) }
        }
        for (s in 0 until 3) rows("$route-$s", "分组 ${s + 1}", 8)
    }
}

@Composable
private fun StressSheet(state: MochiSheetState) {
    MochiSheet(state) {
        MochiLazySheetScaffold(header = { MochiSheetHeader("面板里的长列表") }) {
            for (s in 0 until 8) rows("sheet-$s", "分组 ${s + 1}", 12)
        }
    }
}

@Composable
private fun Results(results: List<Outcome>) {
    MochiLazyCompactTitleScaffold(title = "压测结果", navigationIcon = { MochiBackButton() }) {
        mochiListSection("summary", header = if (results.all { it.over.isEmpty() }) "全部没有超线" else "有帧超过 16 毫秒") {
            rows(results.size) { i ->
                val o = results[i]
                MochiListRow(
                    title = o.name,
                    subtitle = "共 ${o.frames.size} 帧，中位 %.1f，最慢 %.1f 毫秒".format(o.median, o.max),
                    value = if (o.over.isEmpty()) "通过" else "超线 ${o.over.size}",
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
