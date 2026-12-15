// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiIconProvider
import ui.feice.mochi.theme.MochiIconProvider

/**
 * 内置的全套 [Lucide](https://lucide.dev) 矢量图标集（ISC 协议），版本 [Version]：2,170 个主图标（支持 321 个官方别名与旧版 Ionicons 名称兼容）。
 * 首次使用时按需解析路径。Android 使用 Context 读取 assets，桌面端通过类加载器读取同一套资源。
 *
 * 默认使用 `1.5dp` 描边线宽并做光学归一；同时完整保留 `LocalMochiSymbolWeight` 动态字重线宽与 `LocalMochiIconDraw` 逐笔描绘动画。
 */
public expect object MochiLucide {
    /** 内置数据版本。 */
    public val Version: String

    /** 可直接传给 [ui.feice.mochi.theme.ProvideMochiIcons] 的内置图标提供者。 */
    public val Provider: MochiIconProvider

    /** 按名字、英文标签、中文关键词搜索（排序规则同 [MochiIonicons.search]）。 */
    public fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo>
}

internal const val LucideVersion = "1.86.0"

// 提供者直接访问内置资源，避免主题安装自身时递归解析。
internal val lucideProvider: MochiIconProvider = MochiIconProvider { key, filled ->
    val style = if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline
    rememberBuiltInIcon(key, style, optical = false, legacy = false)
}

/** [MochiLucideIcon] 的默认值 */
public object MochiLucideDefaults {
    /** 17sp 正文旁边的符号框（iOS body 文字旁的符号大小） */
    public val Size: Dp = 22.dp
}

/**
 * 取一个内置 Lucide 图标矢量，描边粗细跟随 [ui.feice.mochi.theme.LocalMochiSymbolWeight]。
 * 当前主题安装了自定义 [MochiIconProvider]（且非 [MochiLucide.Provider] 本身）并识别该名字时优先使用主题图标。
 */
@Composable
public fun rememberMochiLucideIcon(
    name: String,
    style: MochiIconStyle = LocalMochiIconStyle.current,
    optical: Boolean = true,
): ImageVector? {
    val provider = LocalMochiIconProvider.current
    if (provider != null && provider !== MochiLucide.Provider) {
        provider.resolve(name, style == MochiIconStyle.Filled)?.let { return it }
    }
    return rememberBuiltInIcon(name, style, optical, legacy = false)
}

/**
 * 画一个内置 Lucide 图标（名字见 `MochiLucide.catalog`）。默认描边、22dp、使用当前内容色。
 * 外层提供了 [ui.feice.mochi.theme.LocalMochiIconDraw]（如对话框顶部图标插槽）时自动按进度逐笔描绘出场。
 */
@Composable
public fun MochiLucideIcon(
    name: String,
    modifier: Modifier = Modifier,
    style: MochiIconStyle = LocalMochiIconStyle.current,
    tint: Color = LocalContentColor.current,
    size: Dp = MochiLucideDefaults.Size,
    contentDescription: String? = null,
    optical: Boolean = true,
) {
    val vector = rememberMochiLucideIcon(name, style, optical)
    if (vector == null) {
        check(!isIconDebuggable()) { "没有叫 \"$name\" 的图标，名字见 MochiLucide.catalog()" }
        return
    }
    RenderMochiVectorIcon(vector, tint, size, contentDescription, modifier)
}
