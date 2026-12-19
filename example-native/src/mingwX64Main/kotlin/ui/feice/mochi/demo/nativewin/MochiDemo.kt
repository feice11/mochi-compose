// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.demo.nativewin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.system.exitProcess
import kotlinx.collections.immutable.persistentListOf
import platform.windows.HWND
import platform.windows.MK_LBUTTON
import platform.windows.PostMessageW
import platform.windows.WM_LBUTTONDOWN
import platform.windows.WM_LBUTTONUP
import platform.windows.WM_MOUSEMOVE
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.nativewin.Win32MonotonicClock
import ui.feice.mochi.nativewin.win32ComposeApplication
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController

/** 演示界面的状态与控件位置，自检按位置发送真实鼠标消息。 */
internal class MochiDemoState {
    var wifi by mutableStateOf(false)
    var volume by mutableFloatStateOf(0.4f)
    var quality by mutableIntStateOf(0)
    var note by mutableStateOf("")
    var menuOpen by mutableStateOf(false)
    var dark by mutableStateOf(false)
    var navigator: MochiNavigator? = null
    val bounds = HashMap<String, Rect>()

    fun track(name: String): Modifier = Modifier.onGloballyPositioned { bounds[name] = it.boundsInWindow() }
}

private val Qualities = listOf("标准", "高", "无损")

internal fun runMochiDemo() {
    val state = MochiDemoState()
    win32ComposeApplication(title = "Mochi", size = DpSize(440.dp, 680.dp)) { MochiDemo(state) }
}

@Composable
internal fun MochiDemo(state: MochiDemoState) {
    val light = remember { ThemeController(ColorSchemeMode.Light) }
    val dark = remember { ThemeController(ColorSchemeMode.Dark) }
    MochiTheme(controller = if (state.dark) dark else light) {
        val nav = rememberMochiNavigator("home")
        state.navigator = nav
        MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
            if (route == "home") HomePage(state, nav) else AboutPage()
        }
    }
}

@Composable
private fun HomePage(state: MochiDemoState, nav: MochiNavigator) {
    MochiLargeTitleScaffold(title = "声音") {
        MochiListSection {
            MochiListRow(
                "自动均衡",
                onClick = { state.wifi = !state.wifi },
                trailing = { MochiSwitch(state.wifi, { state.wifi = it }, state.track("switch")) },
            )
            MochiListRow(
                "深色外观",
                onClick = { state.dark = !state.dark },
                trailing = { MochiSwitch(state.dark, { state.dark = it }, state.track("dark")) },
            )
            MochiListRow("关于", modifier = state.track("about"), chevron = true, onClick = { nav.push("about") })
        }
        MochiListSection(header = "音量") {
            MochiSlider(
                state.volume,
                { state.volume = it },
                state.track("slider").fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MochiDropdown(
                expanded = state.menuOpen,
                onExpandedChange = { state.menuOpen = it },
                items = remember { persistentListOf(MochiItem("标准"), MochiItem("高"), MochiItem("无损")) },
                onItemClick = { state.quality = it },
                modifier = state.track("menu"),
                selectedIndex = state.quality,
            ) { Text("音质：${Qualities[state.quality]}") }
            MochiButton({ state.volume = 0.4f }, style = MochiButtonStyle.Tonal) { Text("还原音量") }
        }
        MochiTextField(
            state.note,
            { state.note = it },
            Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            placeholder = "备注",
        )
    }
}

@Composable
private fun AboutPage() {
    MochiLargeTitleScaffold(title = "关于", navigationIcon = { MochiBackButton() }) {
        MochiListSection {
            MochiListRow("运行方式", value = "Windows 原生")
            MochiListRow("渲染", value = "Skia OpenGL")
        }
    }
}

/** 阶段 3 自检：点开关、拖滑块、开合菜单、翻页、切深色，逐项断言并截图，最后报告帧间隔。 */
internal fun runStage3Check(outDir: String) {
    val state = MochiDemoState()
    val failures = mutableListOf<String>()
    var step = 0
    var entered = 0L
    val gaps = ArrayList<Long>()
    var lastFrame = 0L

    win32ComposeApplication(
        title = "Mochi",
        size = DpSize(440.dp, 680.dp),
        onAfterFrame = { frame, scope ->
            val hwnd = scope.hwnd
            val now = Win32MonotonicClock.nanoTime() / 1_000_000L
            if (lastFrame != 0L) gaps += now - lastFrame
            lastFrame = now
            if (entered == 0L) entered = now
            val elapsed = now - entered

            /** 给动画留 [settle] 毫秒，再检查结果、截图、做下一个动作。 */
            fun stage(settle: Long, name: String, ok: () -> Boolean, next: (HWND) -> Unit) {
                if (elapsed < settle || hwnd == null) return
                val passed = ok()
                println("[stage3] ${if (passed) "PASS" else "FAIL"} $name")
                if (!passed) failures += name
                scope.captureClientPng("$outDir/stage3-$step-$name.png")
                step++
                entered = Win32MonotonicClock.nanoTime() / 1_000_000L
                lastFrame = 0L
                next(hwnd)
            }

            fun center(name: String): Offset = state.bounds.getValue(name).center

            if (frame > 3) {
                when (step) {
                    0 -> stage(600, "home", { state.bounds.size >= 5 }) { click(it, center("switch")) }

                    1 -> stage(700, "switch", { state.wifi }) {
                        val r = state.bounds.getValue("slider")
                        drag(it, Offset(r.left + r.width * 0.42f, r.center.y), Offset(r.left + r.width * 0.8f, r.center.y))
                    }

                    2 -> stage(700, "slider", { state.volume > 0.6f }) { click(it, center("menu")) }

                    3 -> stage(90, "menu-opening", { state.menuOpen }) { }

                    4 -> stage(800, "menu", { state.menuOpen }) { click(it, Offset(40f, 60f)) }

                    5 -> stage(700, "menu-closed", { !state.menuOpen }) { click(it, center("about")) }

                    6 -> stage(130, "push-half", { state.navigator?.current == "about" }) { }

                    7 -> stage(800, "about", { state.navigator?.current == "about" }) { state.navigator?.pop() }

                    8 -> stage(800, "back", { state.navigator?.current == "home" }) { click(it, center("dark")) }

                    9 -> stage(900, "dark", { state.dark }) { scope.requestClose() }
                }
            }
        },
    ) {
        LaunchedEffect(Unit) { while (true) withFrameNanos { } }
        MochiDemo(state)
    }
    val sorted = gaps.sorted()
    if (sorted.isNotEmpty()) {
        println(
            "[stage3] frames ${sorted.size}, median ${sorted[sorted.size / 2]}ms, p95 ${sorted[sorted.size * 95 / 100]}ms, max ${sorted.last()}ms",
        )
    }
    println("[stage3] ${if (failures.isEmpty() && step == 10) "ALL PASS" else "FAILED $failures step=$step"}")
    if (failures.isNotEmpty() || step != 10) exitProcess(2)
}

private fun lParam(p: Offset): Long = ((p.x.roundToInt() and 0xFFFF) or ((p.y.roundToInt() and 0xFFFF) shl 16)).toLong()

internal fun click(hwnd: HWND, at: Offset) = drag(hwnd, at, at)

private fun drag(hwnd: HWND, from: Offset, to: Offset) {
    PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), 0u, lParam(from))
    PostMessageW(hwnd, WM_LBUTTONDOWN.toUInt(), MK_LBUTTON.toULong(), lParam(from))
    if (from != to) {
        for (i in 1..8) {
            PostMessageW(hwnd, WM_MOUSEMOVE.toUInt(), MK_LBUTTON.toULong(), lParam(from + (to - from) * (i / 8f)))
        }
    }
    PostMessageW(hwnd, WM_LBUTTONUP.toUInt(), 0u, lParam(to))
}
