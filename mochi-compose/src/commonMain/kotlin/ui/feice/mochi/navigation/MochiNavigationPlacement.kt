// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults

/** 应用的主导航放在哪里、占多少地方。 */
public enum class MochiNavigationPlacement {
    /** 底部标签栏，手机和窄窗口用 */
    BottomBar,

    /** 窄侧栏 [MochiNavigationRail]，只放几个顶层入口，占 88dp */
    Rail,

    /** 宽侧栏，除了顶层入口还能展开整份目录，占三百多 dp */
    Sidebar,
}

/** 按场景挑选主导航的规则。 */
public object MochiNavigationPlacementDefaults {
    /** 宽侧栏连同两侧留白默认按这么宽估算 */
    public val SidebarWidth: Dp = 320.dp

    /**
     * 按可用宽度和内容挑一种主导航。
     *
     * - 不足 [MochiDefaults.MediumWidth]：底栏。[preferred] 指定了侧栏也一样，放不下
     * - 应用用 [preferred] 指定了：照指定的来
     * - 有整份目录要常驻（[hasDirectory]），而且让出侧栏后正文仍有 [MochiDefaults.ExpandedWidth]：宽侧栏
     * - 其余：窄侧栏
     *
     * 判断依据是正文还剩多宽。侧栏不该把两列正文挤成一列。
     *
     * @param availableWidth 扣除左右安全区后的宽度，可用 [MochiDefaults.availableWidth]
     * @param hasDirectory 除顶层入口外，是否还有邮箱文件夹、播放列表这类需要随时切换的二级条目
     */
    public fun resolve(
        availableWidth: Dp,
        hasDirectory: Boolean = false,
        preferred: MochiNavigationPlacement? = null,
        sidebarWidth: Dp = SidebarWidth,
    ): MochiNavigationPlacement = when {
        availableWidth < MochiDefaults.MediumWidth -> MochiNavigationPlacement.BottomBar
        preferred != null -> preferred
        hasDirectory && availableWidth - sidebarWidth >= MochiDefaults.ExpandedWidth -> MochiNavigationPlacement.Sidebar
        else -> MochiNavigationPlacement.Rail
    }
}
