// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.starter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.ios.Ios
import ui.feice.mochi.m3.M3ControlStyle
import ui.feice.mochi.m3.Material
import ui.feice.mochi.theme.MochiListStyle
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.MochiLookScope
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiTheme

// 「随心配」文档的例子。文档里的片段取自 snippet 标记之间，由 check_docs.py 核对是否一致。

@Composable
private fun App() = Unit

@Composable
private fun SettingsPreview() = Unit

@Composable
internal fun LookSnippet() {
    // snippet: look
    MochiTheme(look = MochiLooks.Ios) { App() }
    // end snippet
}

// snippet: look-customize
private val MyLook = MochiLooks.Ios.customize {
    colors = MochiLookColors.Wallpaper // 从壁纸取色
    lists = MochiListStyle.Separate // 列表每行分开
    controls = M3ControlStyle // Material 3 的开关、进度条和输入框等
    glass = null // 不用液态玻璃
}
// end snippet

@Composable
internal fun CustomLookSnippet() {
    MochiTheme(look = MyLook) { App() }
}

@Composable
internal fun SwitchLookSnippet() {
    // snippet: look-switch
    var look by remember { mutableStateOf(MochiLooks.Mochi) }

    MochiTheme(look = look) {
        MochiButton(onClick = { look = MochiLooks.Ios }) { Text("换成 iOS") }
    }
    // end snippet
}

@Composable
internal fun LookScopeSnippet() {
    // snippet: look-scope
    MochiLookScope(MochiLooks.Material) { SettingsPreview() }
    // end snippet
}
