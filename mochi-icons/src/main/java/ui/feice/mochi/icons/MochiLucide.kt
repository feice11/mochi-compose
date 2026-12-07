// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiIconProvider
import ui.feice.mochi.theme.LocalMochiSymbolWeight
import ui.feice.mochi.theme.MochiIconProvider

/**
 * 内置的全套 [Lucide](https://lucide.dev) 矢量图标集（ISC 协议），版本 [Version]：2,170 个主图标（支持 321 个官方别名与旧版 Ionicons 名称兼容）。
 * 数据是模块内单份紧凑文本资源（约 446KB），首次使用时按需解析路径，启动时可在后台调用 [preload]。
 *
 * 默认使用 `1.5dp` 描边线宽并做光学归一；同时完整保留 `LocalMochiSymbolWeight` 动态字重线宽与 `LocalMochiIconDraw` 逐笔描绘动画。
 */
public object MochiLucide {
    public const val Version: String = "1.86.0"

    /**
     * 可直接传给 [ui.feice.mochi.theme.ProvideMochiIcons] 的内置提供者，将 `mochi-compose` 内部语义槽位替换为 Lucide 矢量。
     * 注意内部直接访问 [IconStore]，避免在 [LocalMochiIconProvider] 已挂载自身时产生无限递归。
     */
    public val Provider: MochiIconProvider = MochiIconProvider { key, filled ->
        val context = LocalContext.current
        val weight = LocalMochiSymbolWeight.current
        val style = if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline
        remember(key, style, weight) {
            IconStore.vector(context, key, style, weight.weight, optical = false, legacy = false)
        }
    }

    /** 全部主图标，按名字排序（首次调用会读取资源，建议放到后台线程） */
    public fun catalog(context: Context): List<MochiIconInfo> = IconStore.index(context)

    /** 是否存在该名称对应的图标（优先匹配 Lucide 主名与官方别名，兼容旧版 Ionicons 名） */
    public fun exists(context: Context, name: String): Boolean = IconStore.exists(context, name, legacy = false)

    /** 将传入的图标名、历史别名或旧版 Ionicons 名解析为最终的 Lucide 主图标名；无法识别时返回 null */
    public fun resolveName(context: Context, name: String): String? = IconStore.resolveName(context, name, legacy = false)

    /**
     * 取一个 Lucide 图标矢量：
     * - [MochiIconStyle.Outline]：圆角描边，线宽随 [weight] 缩放（常规字重下 1.5dp）
     * - [MochiIconStyle.Filled]：核心闭合/状态图标采用几何实心镂空变体，其余线条图标采用 2.25dp 重磅描边
     * - [MochiIconStyle.Sharp]：方线头与尖角拐角描边
     */
    public fun vector(
        context: Context,
        name: String,
        style: MochiIconStyle = MochiIconStyle.Outline,
        weight: FontWeight = FontWeight.Normal,
        optical: Boolean = true,
    ): ImageVector? = IconStore.vector(context, name, style, weight.weight, optical, legacy = false)

    /** 按名字、英文标签、中文关键词搜索（排序规则同 [MochiIonicons.search]） */
    public fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo> = MochiIonicons.search(catalog, query)

    /** 在后台预热矢量表与搜索索引 */
    public suspend fun preload(context: Context) {
        MochiIonicons.preload(context)
    }
}

/** [MochiLucideIcon] 的默认值 */
public object MochiLucideDefaults {
    /** 17sp 正文旁边的符号框（iOS body 文字旁的符号大小） */
    public val Size: Dp = 22.dp
}

/**
 * 取一个内置 Lucide 图标矢量，描边粗细跟随 [LocalMochiSymbolWeight]。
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
    val context = LocalContext.current
    val weight = LocalMochiSymbolWeight.current
    return remember(name, style, optical, weight) { MochiLucide.vector(context, name, style, weight, optical) }
}

/**
 * 画一个内置 Lucide 图标（名字见 [MochiLucide.catalog]）。默认描边、22dp、使用当前内容色。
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
        check(!LocalContext.current.isDebuggable()) { "没有叫 \"$name\" 的图标，名字见 MochiLucide.catalog()" }
        return
    }
    RenderMochiVectorIcon(vector, tint, size, contentDescription, modifier)
}
