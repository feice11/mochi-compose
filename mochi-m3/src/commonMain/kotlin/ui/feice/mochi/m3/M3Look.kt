// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import ui.feice.mochi.theme.MochiListStyle
import ui.feice.mochi.theme.MochiLook
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiTopBarStyle

/**
 * Material 3 外观：从壁纸取色，表面带主题色调，列表每行分开，开关、滑块、进度条和输入框等控件使用 Material 3 的样式。
 * 全部由 Mochi 绘制，不需要 Google 的 `material3` 库。
 *
 * ```kotlin
 * // 换成应用自己的主题色
 * val look = MochiLooks.Material.customize {
 *     colors = MochiLookColors.seed(Color(0xFF6750A4), tonalSurfaces = true)
 * }
 * MochiTheme(look = look) { App() }
 * ```
 */
public val MochiLooks.Material: MochiLook get() = MaterialLook

private val MaterialLook: MochiLook = MochiLooks.Mochi.customize {
    colors = MochiLookColors.wallpaper(tonalSurfaces = true)
    lists = MochiListStyle.Separate
    controls = M3ControlStyle
    topBar = MochiTopBarStyle.SolidFade
}
