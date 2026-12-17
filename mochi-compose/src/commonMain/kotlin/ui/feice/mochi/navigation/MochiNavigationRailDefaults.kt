// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiTheme

/** 常驻侧栏的容器与排布样式。 */
public enum class MochiNavigationRailStyle {
    /** 贴紧起始边通高排布，项目自顶部对齐，背景与页面画布一体（玻璃主题下使用栏玻璃材质）。 */
    Docked,

    /** 垂直居中的独立悬浮容器。 */
    Floating,
}

/** 常驻侧栏的选中块形状。 */
public enum class MochiNavigationRailIndicator {
    /** 包裹图标与文字的连续曲率圆角方块。 */
    Tile,

    /** 仅包裹图标的连续圆角小胶囊。 */
    Pill,
}

/** 常驻侧栏的几何尺寸、默认外观与配色。 */
public object MochiNavigationRailDefaults {
    /** 默认容器样式。 */
    public val Style: MochiNavigationRailStyle = MochiNavigationRailStyle.Docked

    /** 默认选中块形状。 */
    public val Indicator: MochiNavigationRailIndicator = MochiNavigationRailIndicator.Tile

    /** 默认是否采用实心抬升底块与实心图标表达选中项。 */
    public const val SolidSelected: Boolean = true

    /** 默认宽度，可用外层 width 调整。 */
    public val Width: Dp = 88.dp

    /** 每个目的地的最小高度。 */
    public val MinItemHeight: Dp = 52.dp

    /** 方块选中指示器的宽度。 */
    public val TileWidth: Dp = 64.dp

    /** 带文字时方块选中指示器的基准高度。 */
    public val TileHeight: Dp = 60.dp

    /** 仅图标时方块选中指示器的高度。 */
    public val TileIconOnlyHeight: Dp = 56.dp

    /** 方块选中指示器的连续曲率圆角半径。 */
    public val TileCornerRadius: Dp = 18.dp

    /** 胶囊选中指示器的宽度。 */
    public val IndicatorWidth: Dp = 56.dp

    /** 胶囊选中指示器的高度。 */
    public val IndicatorHeight: Dp = 32.dp

    /** 分组分隔线的宽度。 */
    public val DividerWidth: Dp = 32.dp

    /** 侧栏内容与边界的距离。 */
    public val Padding: Dp = 8.dp

    /**
     * 与底部 [MochiTabBarDefaults.colors] 同源的常驻侧栏配色：
     * - [solidSelected] 为 `true` 时直接复用底栏配色（`indicator = secondaryContainer`、`selectedContent = tabSelected ?: onSecondaryContainer`，玻璃模式下同底栏）；
     * - [solidSelected] 为 `false` 时不画选中底块（`indicator = Color.Transparent`），选中图标与文字使用强调色（`tabSelected ?: primary`）。
     */
    @Composable
    public fun colors(
        solidSelected: Boolean = SolidSelected,
        @Suppress("UNUSED_PARAMETER") style: MochiNavigationRailStyle = Style,
        container: Color = Color.Unspecified,
        indicator: Color = Color.Unspecified,
        selectedContent: Color = Color.Unspecified,
        content: Color = Color.Unspecified,
        shadow: Color = Color.Unspecified,
        badge: Color = Color.Unspecified,
        onBadge: Color = Color.Unspecified,
    ): MochiTabBarColors {
        val base = MochiTabBarDefaults.colors()
        val accent = LocalMochiControlPalette.current?.tabSelected?.takeIf { it.isSpecified }
            ?: MochiTheme.colorScheme.primary
        val resolvedContainer = if (container.isSpecified) container else base.container
        val resolvedIndicator = when {
            indicator.isSpecified -> indicator
            solidSelected -> base.indicator
            else -> Color.Transparent
        }
        val resolvedSelectedContent = when {
            selectedContent.isSpecified -> selectedContent
            solidSelected -> base.selectedContent
            else -> accent
        }
        val resolvedContent = if (content.isSpecified) content else base.content
        val resolvedShadow = if (shadow.isSpecified) shadow else base.shadow
        val resolvedBadge = if (badge.isSpecified) badge else base.badge
        val resolvedOnBadge = if (onBadge.isSpecified) onBadge else base.onBadge
        return remember(
            resolvedContainer,
            resolvedIndicator,
            resolvedSelectedContent,
            resolvedContent,
            resolvedShadow,
            resolvedBadge,
            resolvedOnBadge,
        ) {
            MochiTabBarColors(
                container = resolvedContainer,
                indicator = resolvedIndicator,
                selectedContent = resolvedSelectedContent,
                content = resolvedContent,
                shadow = resolvedShadow,
                badge = resolvedBadge,
                onBadge = resolvedOnBadge,
            )
        }
    }
}
