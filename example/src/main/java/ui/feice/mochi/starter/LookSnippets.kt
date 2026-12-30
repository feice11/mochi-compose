// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.starter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiControlStyle
import ui.feice.mochi.basic.MochiTextFieldColors
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.basic.MochiTextFieldStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.ios.Ios
import ui.feice.mochi.m3.M3ControlStyle
import ui.feice.mochi.m3.Material
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiListStyle
import ui.feice.mochi.theme.MochiLook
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
    controls = M3ControlStyle // Material 3 的开关、滑块和进度条等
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

// snippet: look-user

/** 用户在设置里改过的项，没改过的是 null。 */
private data class UserLook(val lists: MochiListStyle? = null, val glass: Boolean? = null)

/** 先用预设，再盖上用户改过的项。 */
private fun MochiLook.with(user: UserLook): MochiLook = customize {
    user.lists?.let { lists = it }
    user.glass?.let { glass = if (it) MochiGlassDefaults.Regular else null }
}
// end snippet

@Composable
private fun UserLookSnippet(user: UserLook) {
    MochiTheme(look = MochiLooks.Ios.with(user)) { App() }
}

// snippet: control-style

/** Material 3 的控件，再给输入框换一种外形。 */
object MyControls : MochiControlStyle by M3ControlStyle {
    @Composable
    override fun textFieldStyle(enabled: Boolean, focused: Boolean, isError: Boolean, colors: MochiTextFieldColors?, shape: Shape?) =
        MochiTextFieldStyle(
            colors = colors ?: MochiTextFieldDefaults.colors(),
            shape = shape ?: MochiRoundedRectangle(16.dp),
            minHeight = 56.dp,
        )
}
// end snippet
