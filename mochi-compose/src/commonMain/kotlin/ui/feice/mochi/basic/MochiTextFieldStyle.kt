// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 输入框的外形，由 [MochiControlStyle.textFieldStyle] 返回，用来给 [MochiTextField] 换一套样子。
 * 只改颜色时不需要它，给输入框传 `colors` 即可。
 *
 * @property colors 各部分的颜色。
 * @property shape 底色的形状。
 * @property decoration 画在底色上面、文字下面的内容，例如底部的指示线。只用来绘制，不要改变大小。
 * @property minHeight 单行时的高度。放在列表卡片里时不使用，保持 [MochiTextFieldDefaults.Height]，避免撑高卡片。
 * @property horizontalPadding 文字离左右边的距离。
 * @property leadingInset 行首图标离左边的距离。调用方自己指定了 `leadingInset` 时以调用方为准。
 * @property leadingGap 行首图标与文字之间的距离。
 * @property trailingInset 行尾按钮离右边的距离。
 * @property supportingGap 下方说明文字离输入框的距离。
 */
@Immutable
public class MochiTextFieldStyle(
    public val colors: MochiTextFieldColors,
    public val shape: Shape = MochiTextFieldDefaults.Shape,
    public val decoration: Modifier = Modifier,
    public val minHeight: Dp = MochiTextFieldDefaults.Height,
    public val horizontalPadding: Dp = MochiTextFieldDefaults.HorizontalPadding,
    public val leadingInset: Dp = MochiTextFieldDefaults.LeadingIconInset,
    public val leadingGap: Dp = 10.dp,
    public val trailingInset: Dp = MochiTextFieldDefaults.TrailingInset,
    public val supportingGap: Dp = 6.dp,
)
