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
 * 顶部胶囊配色。
 *
 * @property frostedContainerColor 启用毛玻璃时的胶囊底色
 * @property solidContainerColor 无模糊或 Android 12 以下时的实色底色
 * @property contentColor 主文字与图标颜色
 * @property secondaryColor 辅助文字颜色
 * @property borderColor 胶囊描边颜色
 */
@Immutable
public data class MochiCapsuleHudColors(
    public val frostedContainerColor: Color,
    public val solidContainerColor: Color,
    public val contentColor: Color,
    public val secondaryColor: Color,
    public val borderColor: Color,
)

/** 顶部胶囊默认参数。 */
public object MochiCapsuleHudDefaults {
    /** 胶囊背景毛玻璃半径。 */
    public val SurfaceBlurRadius: Dp = 24.dp

    /** 紧凑态圆角半径。 */
    public val CompactCornerRadius: Dp = 22.dp

    /** 展开态圆角半径。 */
    public val ExpandedCornerRadius: Dp = 26.dp

    /** 距状态栏下沿外边距。 */
    public val TopMargin: Dp = 10.dp

    /** 当前主题下的默认配色。 */
    @Composable
    public fun colors(
        frostedContainerColor: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f)
        } else {
            Color.White.copy(alpha = 0.84f)
        },
        solidContainerColor: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.surfaceContainerHigh
        } else {
            MochiTheme.colorScheme.surface
        },
        contentColor: Color = MochiTheme.colorScheme.onSurface,
        secondaryColor: Color = MochiTheme.colorScheme.onSurfaceVariant,
        borderColor: Color = if (MochiTheme.colorScheme.isDark) {
            Color.White.copy(alpha = 0.16f)
        } else {
            MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        },
    ): MochiCapsuleHudColors = remember(frostedContainerColor, solidContainerColor, contentColor, secondaryColor, borderColor) {
        MochiCapsuleHudColors(frostedContainerColor, solidContainerColor, contentColor, secondaryColor, borderColor)
    }
}
