// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3.parts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.util.fastCoerceIn
import ui.feice.mochi.m3.M3TextFieldDefaults

/**
 * 填充式输入框底部的指示线：未聚焦时整条 1dp，聚焦时 2dp 从 [originX] 向两侧展开。
 *
 * @param originX 展开的起点，`null` 表示从中间展开。
 */
internal fun DrawScope.drawM3FieldIndicator(restColor: Color, focusColor: Color, focusProgress: Float, originX: Float?) {
    val baseWidth = M3TextFieldDefaults.UnfocusedOutlineWidth.toPx()
    drawRect(color = restColor, topLeft = Offset(0f, size.height - baseWidth), size = Size(size.width, baseWidth))
    if (focusProgress <= 0f) return
    val lineWidth = M3TextFieldDefaults.FocusedOutlineWidth.toPx()
    val origin = (originX ?: (size.width / 2f)).fastCoerceIn(0f, size.width)
    val left = origin * (1f - focusProgress)
    val right = origin + (size.width - origin) * focusProgress
    drawRect(color = focusColor, topLeft = Offset(left, size.height - lineWidth), size = Size(right - left, lineWidth))
}
