// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.material3.ColorScheme
import ui.feice.mochi.theme.MochiColorScheme

/**
 * 将已有的 Material 3 配色转换为 Mochi 配色，无需进入组合。
 * [dark] 只设置明暗标记。两端共享的界面可用 [materialMochiColorScheme] 读取当前主题。
 */
public fun ColorScheme.toMochiColorScheme(dark: Boolean = isDarkScheme): MochiColorScheme = mochiColors(dark)
