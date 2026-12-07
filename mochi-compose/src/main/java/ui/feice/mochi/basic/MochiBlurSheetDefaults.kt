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

/** 毛玻璃底部面板的停靠档位。 */
public enum class MochiBlurSheetDetent {
    /** 收起隐藏。 */
    Hidden,

    /** 半屏档位。 */
    Half,

    /** 全屏展开档位。 */
    Expanded,
}

/**
 * 毛玻璃底部面板配色。
 *
 * @property sheetContainerColor 面板底色
 * @property headerTintColor 面板头部随列表滚动渐显的衬底色
 * @property handleColor 顶部拖拽横条颜色
 * @property frostedScrimColor 启用毛玻璃时的后方压暗色
 * @property fallbackScrimColor Android 12 以下无模糊时的后方压暗色
 */
@Immutable
public data class MochiBlurSheetColors(
    public val sheetContainerColor: Color,
    public val headerTintColor: Color,
    public val handleColor: Color,
    public val frostedScrimColor: Color,
    public val fallbackScrimColor: Color,
)

/** 毛玻璃底部面板默认参数。 */
public object MochiBlurSheetDefaults {
    /** 面板头部渐变模糊的最大高斯 sigma。 */
    public val MaxHeaderBlurSigma: Dp = 24.dp

    /** 后方页面毛玻璃最大半径。 */
    public val MaxBackdropBlurRadius: Dp = 20.dp

    /** 面板顶部圆角半径。 */
    public val TopCornerRadius: Dp = 28.dp

    /** 半屏高度比例。 */
    public const val HalfFraction: Float = 0.54f

    /** 全屏展开高度比例。 */
    public const val ExpandedFraction: Float = 0.92f

    /** 当前主题下的默认配色。 */
    @Composable
    public fun colors(
        sheetContainerColor: Color = MochiDefaults.sheetBackground(),
        headerTintColor: Color = if (MochiTheme.colorScheme.isDark) {
            MochiDefaults.sheetBackground().copy(alpha = 0.90f)
        } else {
            androidx.compose.ui.graphics.lerp(MochiDefaults.sheetBackground(), Color.White, 0.72f).copy(alpha = 0.90f)
        },
        handleColor: Color = MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f),
        frostedScrimColor: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.scrim.copy(alpha = 0.48f)
        } else {
            Color.White.copy(alpha = 0.28f)
        },
        fallbackScrimColor: Color = MochiTheme.colorScheme.scrim.copy(
            alpha = if (MochiTheme.colorScheme.isDark) 0.68f else 0.44f,
        ),
    ): MochiBlurSheetColors = remember(sheetContainerColor, headerTintColor, handleColor, frostedScrimColor, fallbackScrimColor) {
        MochiBlurSheetColors(sheetContainerColor, headerTintColor, handleColor, frostedScrimColor, fallbackScrimColor)
    }
}
