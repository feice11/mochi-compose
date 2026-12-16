// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 常驻侧栏的容器与排布样式。 */
public enum class MochiNavigationRailStyle {
    /** 贴紧起始边通高排布，项目自顶部对齐，背景与页面画布一体（玻璃主题下使用栏玻璃材质）。 */
    Docked,

    /** 垂直居中的独立胶囊容器。 */
    Floating,
}

/** 常驻侧栏的几何尺寸与默认样式。 */
public object MochiNavigationRailDefaults {
    /** 默认外观样式。 */
    public val Style: MochiNavigationRailStyle = MochiNavigationRailStyle.Docked

    /** 默认宽度，可用外层 width 调整。 */
    public val Width: Dp = 88.dp

    /** 每个目的地的最小高度。 */
    public val MinItemHeight: Dp = 52.dp

    /** 贴边样式下选中胶囊的宽度。 */
    public val IndicatorWidth: Dp = 56.dp

    /** 贴边样式下选中胶囊的高度。 */
    public val IndicatorHeight: Dp = 32.dp

    /** 分组分隔线的宽度。 */
    public val DividerWidth: Dp = 32.dp

    /** 侧栏内容与边界的距离。 */
    public val Padding: Dp = 8.dp
}
