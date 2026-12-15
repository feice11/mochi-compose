// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import ui.feice.mochi.theme.MochiIconProvider

/** 内置 Lucide 矢量图标集。 */
public actual object MochiLucide {
    /** 内置数据版本。 */
    public actual const val Version: String = LucideVersion

    /** 可安装到 Mochi 主题的图标提供者。 */
    public actual val Provider: MochiIconProvider = lucideProvider

    /** 全部主图标，按名字排序（首次调用会读取资源，建议放到后台线程） */
    public fun catalog(context: Context): List<MochiIconInfo> = IconStore.index(context.iconAssets())

    /** 是否存在该名称对应的图标（优先匹配 Lucide 主名与官方别名，兼容旧版 Ionicons 名） */
    public fun exists(context: Context, name: String): Boolean = IconStore.exists(context.iconAssets(), name, legacy = false)

    /** 将传入的图标名、历史别名或旧版 Ionicons 名解析为最终的 Lucide 主图标名；无法识别时返回 null */
    public fun resolveName(context: Context, name: String): String? = IconStore.resolveName(context.iconAssets(), name, legacy = false)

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
    ): ImageVector? = IconStore.vector(context.iconAssets(), name, style, weight.weight, optical, legacy = false)

    /** 按名字、英文标签和中文关键词搜索。 */
    public actual fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo> = searchIcons(catalog, query)

    /** 在后台预热矢量表与搜索索引。 */
    public suspend fun preload(context: Context) {
        preloadIcons(context.iconAssets())
    }
}
