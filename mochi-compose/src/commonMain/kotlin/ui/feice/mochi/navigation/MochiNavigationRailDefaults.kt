// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTabBarColors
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
     * 按当前主题明暗、[style] 与 [solidSelected] 生成常驻侧栏配色：
     * - [solidSelected] 为 `true` 时，选中块采用比背景亮一档的不透明实色底，图标与文字使用主前景色；
     * - [solidSelected] 为 `false` 时，选中块采用淡强调色半透明底，图标与文字使用强调色；
     * - 未选中项统一使用 `onSurfaceVariant` 次要灰且无底块。
     */
    @Composable
    public fun colors(
        solidSelected: Boolean = SolidSelected,
        style: MochiNavigationRailStyle = Style,
        container: Color = defaultContainerColor(solidSelected, style),
        indicator: Color = defaultIndicatorColor(solidSelected, style),
        selectedContent: Color = defaultSelectedContentColor(solidSelected),
        content: Color = MochiTheme.colorScheme.onSurfaceVariant,
        shadow: Color = MochiTheme.colorScheme.shadow,
        badge: Color = MochiTheme.colorScheme.error,
        onBadge: Color = MochiTheme.colorScheme.onError,
    ): MochiTabBarColors = remember(container, indicator, selectedContent, content, shadow, badge, onBadge) {
        MochiTabBarColors(container, indicator, selectedContent, content, shadow, badge, onBadge)
    }

    @Composable
    @ReadOnlyComposable
    private fun defaultContainerColor(solidSelected: Boolean, style: MochiNavigationRailStyle): Color {
        val cs = MochiTheme.colorScheme
        val floating = style == MochiNavigationRailStyle.Floating
        return when {
            !floating -> if (cs.isDark) cs.surfaceContainerLowest else cs.surfaceContainer
            solidSelected -> if (cs.isDark) cs.surfaceContainer else cs.surfaceContainerLow
            else -> if (cs.isDark) cs.surfaceContainerHigh else cs.surfaceContainerLowest
        }
    }

    @Composable
    @ReadOnlyComposable
    private fun defaultIndicatorColor(solidSelected: Boolean, style: MochiNavigationRailStyle): Color {
        val cs = MochiTheme.colorScheme
        if (solidSelected) {
            val floating = style == MochiNavigationRailStyle.Floating
            return when {
                cs.isDark && floating -> cs.surfaceContainerHighest
                cs.isDark -> cs.surfaceContainerHigh
                else -> cs.surfaceContainerLowest
            }
        }
        val accent = LocalMochiControlPalette.current?.tabSelected?.takeIf { it.isSpecified } ?: cs.primary
        return accent.copy(alpha = if (cs.isDark) 0.22f else 0.14f)
    }

    @Composable
    @ReadOnlyComposable
    private fun defaultSelectedContentColor(solidSelected: Boolean): Color {
        val cs = MochiTheme.colorScheme
        if (solidSelected) return cs.onSurface
        return LocalMochiControlPalette.current?.tabSelected?.takeIf { it.isSpecified } ?: cs.primary
    }

    @Composable
    @ReadOnlyComposable
    internal fun indicatorBorderColor(solidSelected: Boolean): Color {
        if (!solidSelected) return Color.Transparent
        return if (MochiTheme.colorScheme.isDark) {
            Color.White.copy(alpha = 0.09f)
        } else {
            Color.Black.copy(alpha = 0.06f)
        }
    }
}
