// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 景深卡片切换堆叠的配色配置。
 *
 * @property containerColor 卡片默认容器底色
 * @property contentColor 卡片默认前景色
 * @property depthFogColor 后层卡片随景深叠加的空气透视雾化色
 * @property borderColor 卡片边缘细描边色
 */
@Immutable
public data class MochiDepthStackColors(
    public val containerColor: Color,
    public val contentColor: Color,
    public val depthFogColor: Color,
    public val borderColor: Color,
)

/** 景深卡片切换堆叠默认参数与配色工厂。 */
public object MochiDepthStackDefaults {
    /** 默认同时可见卡片层数（含清晰顶卡）。 */
    public const val VisibleCount: Int = 3

    /** 每往后一层的模糊半径增量。 */
    public val BlurStep: Dp = 4.dp

    /** 每往后一层的等比缩小步长。 */
    public const val ScaleStep: Float = 0.065f

    /** 每往后一层向上露出的叠边间距。 */
    public val VerticalOffset: Dp = 18.dp

    /** 卡片 G2 连续圆角半径。 */
    public val CornerRadius: Dp = 28.dp

    /** 甩动切换卡片的速度阈值。 */
    public val FlingVelocityThreshold: Dp = 820.dp

    /** 解析当前主题下的景深卡片配色。 */
    @Composable
    public fun colors(
        containerColor: Color = MochiDefaults.groupedContainer(),
        contentColor: Color = MochiTheme.colorScheme.onSurface,
        depthFogColor: Color = if (MochiTheme.colorScheme.isDark) {
            Color.Black.copy(alpha = 0.28f)
        } else {
            MochiTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.34f)
        },
        borderColor: Color = if (MochiTheme.colorScheme.isDark) {
            Color.White.copy(alpha = 0.14f)
        } else {
            MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
        },
    ): MochiDepthStackColors = remember(containerColor, contentColor, depthFogColor, borderColor) {
        MochiDepthStackColors(containerColor, contentColor, depthFogColor, borderColor)
    }
}
