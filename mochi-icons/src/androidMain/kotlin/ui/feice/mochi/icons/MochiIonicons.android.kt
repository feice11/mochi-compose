// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight

/** 兼容旧版 Ionicons 名称的 Lucide 图标入口。 */
public actual object MochiIonicons {
    /** 内置数据版本。 */
    public actual const val Version: String = LucideVersion

    /** 全部图标，按名字排序（会读资源，第一次调用放到后台线程） */
    public fun catalog(context: Context): List<MochiIconInfo> = IconStore.index(context.iconAssets())

    /** 有没有叫这个名字的图标（支持 Lucide 名、旧 Ionicons 基础名及 `-outline` / `-sharp` 全名） */
    public fun exists(context: Context, name: String): Boolean = IconStore.exists(context.iconAssets(), name, legacy = true)

    /**
     * 取一个图标。[name] 写基础名（"heart"）时按 [style] 选画法；
     * 写带后缀的旧全名（"heart-outline" / "add-sharp"）时固定为对应画法。[weight] 让描边跟着旁边文字的字重变粗变细。
     * 名字不存在返回 null
     */
    public fun vector(
        context: Context,
        name: String,
        style: MochiIconStyle = MochiIconStyle.Outline,
        weight: FontWeight = FontWeight.Normal,
        optical: Boolean = true,
    ): ImageVector? = IconStore.vector(context.iconAssets(), name, style, weight.weight, optical, legacy = true)

    /** 按名字、英文标签和中文关键词搜索。 */
    public actual fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo> = searchIcons(catalog, query)

    /** 在后台预热矢量表与搜索索引。 */
    public suspend fun preload(context: Context) {
        preloadIcons(context.iconAssets())
    }
}
