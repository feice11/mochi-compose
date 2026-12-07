// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * 搜索浮层配色。
 *
 * @property frostedOverlayColor 启用毛玻璃时的覆盖底色
 * @property fallbackOverlayColor Android 12 以下无模糊时的覆盖底色
 * @property barContainerColor 顶部搜索栏底色
 * @property contentColor 主文字颜色
 * @property secondaryColor 辅助文字颜色
 */
@Immutable
public data class MochiSearchOverlayColors(
    public val frostedOverlayColor: Color,
    public val fallbackOverlayColor: Color,
    public val barContainerColor: Color,
    public val contentColor: Color,
    public val secondaryColor: Color,
)

/** 搜索浮层默认参数。 */
public object MochiSearchOverlayDefaults {
    /** 全屏背景毛玻璃半径。 */
    public val BlurRadius: Dp = 26.dp

    /** 下拉收起距离阈值。 */
    public val PullDismissThreshold: Dp = 84.dp

    /** 当前主题下的默认配色。 */
    @Composable
    public fun colors(
        frostedOverlayColor: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.86f)
        } else {
            Color.White.copy(alpha = 0.80f)
        },
        fallbackOverlayColor: Color = MochiTheme.colorScheme.surface.copy(alpha = 0.96f),
        barContainerColor: Color = MochiTheme.colorScheme.surfaceContainerHigh,
        contentColor: Color = MochiTheme.colorScheme.onSurface,
        secondaryColor: Color = MochiTheme.colorScheme.onSurfaceVariant,
    ): MochiSearchOverlayColors = remember(frostedOverlayColor, fallbackOverlayColor, barContainerColor, contentColor, secondaryColor) {
        MochiSearchOverlayColors(frostedOverlayColor, fallbackOverlayColor, barContainerColor, contentColor, secondaryColor)
    }
}
