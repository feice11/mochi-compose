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
 * 聚光检视舞台配色配置。
 *
 * @property scrimColor 启用毛玻璃时的背景压暗色
 * @property fallbackScrimColor Android 12 以下无模糊时的背景压暗色
 */
@Immutable
public data class MochiSpotlightColors(public val scrimColor: Color, public val fallbackScrimColor: Color)

/** 聚光检视舞台默认参数。 */
public object MochiSpotlightDefaults {
    /** 全屏背景毛玻璃目标高斯半径。 */
    public val BlurRadius: Dp = 18.dp

    /** 聚焦元素的放大比例。 */
    public const val FocusScale: Float = 1.06f

    /** 拖拽释放退出的距离阈值。 */
    public val DismissDragThreshold: Dp = 92.dp

    /** 解析当前主题下的聚光检视配色。 */
    @Composable
    public fun colors(
        scrimColor: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.scrim.copy(alpha = 0.44f)
        } else {
            Color.White.copy(alpha = 0.30f)
        },
        fallbackScrimColor: Color = MochiTheme.colorScheme.scrim.copy(
            alpha = if (MochiTheme.colorScheme.isDark) 0.66f else 0.44f,
        ),
    ): MochiSpotlightColors = remember(scrimColor, fallbackScrimColor) {
        MochiSpotlightColors(scrimColor, fallbackScrimColor)
    }
}
