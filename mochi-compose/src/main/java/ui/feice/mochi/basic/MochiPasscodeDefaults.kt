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

/** 密码圆点（[MochiPasscodeField]）的配色。 */
@Immutable
public data class MochiPasscodeColors(
    /** 已输入的实心圆 */
    val fill: Color,
    /** 未输入的空心圆描边 */
    val outline: Color,
)

/** [MochiPasscodeField] 与 [MochiPasscodePad] 的尺寸、动效时长与配色默认值。 */
public object MochiPasscodeDefaults {
    /** 圆点直径（iOS 锁屏约 13pt，近似） */
    public val DotSize: Dp = 13.dp

    /** 相邻圆点之间的空隙（近似） */
    public val DotSpacing: Dp = 16.dp

    /** 空心圆的描边粗细（近似） */
    public val OutlineWidth: Dp = 1.25.dp

    /** 输错时抖动的起始振幅：振幅一开始就在衰减，第一下实际摆到约 0.8 倍（近似） */
    public val ShakeAmplitude: Dp = 24.dp

    /** 输错时抖动的总时长：约 4 次往复，逐次衰减（近似 iOS） */
    public const val ShakeMillis: Int = 500

    /** 抖动里的往复次数 */
    public const val ShakeCycles: Int = 4

    /** 最后一位圆点填上后，等多久再开始抖动（先看清输满了，近似） */
    public const val RejectDelayMillis: Long = 120L

    /** [MochiPasscodePad] 标题到圆点的距离（近似） */
    public val TitleSpacing: Dp = 20.dp

    /** [MochiPasscodePad] 圆点到键盘第一行的距离（近似） */
    public val KeypadSpacing: Dp = 52.dp

    /** 放在主题底色上：圆点用正文色 */
    @Composable
    public fun colors(
        fill: Color = MochiTheme.colorScheme.onSurface,
        outline: Color = MochiTheme.colorScheme.onSurface,
    ): MochiPasscodeColors = remember(fill, outline) { MochiPasscodeColors(fill, outline) }

    /** 放在壁纸、照片或深色色块上（iOS 锁屏）：白色圆点 */
    @Composable
    public fun wallpaperColors(fill: Color = Color.White, outline: Color = Color.White): MochiPasscodeColors =
        remember(fill, outline) { MochiPasscodeColors(fill, outline) }
}
