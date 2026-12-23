// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 给悬浮在页面之上的共享顶栏让位。尺寸相对内容区计算，不含侧栏。 */
@Immutable
public class MochiTitleBarReservation(
    /** 从内容区起始边到历史按钮组外缘，含起始边距。 */
    public val leadingWidth: Dp,
    /** 顶部标签栏的完整宽度。 */
    public val centerWidth: Dp,
    /** 标签栏相对内容区中心向末端的偏移量。 */
    public val centerOffset: Dp = 0.dp,
)

/** 为子页面的标题栏预留共用按钮和标签栏的位置。默认不占位，面板内部自动忽略。 */
public val LocalMochiTitleBarReservation: ProvidableCompositionLocal<MochiTitleBarReservation?> =
    staticCompositionLocalOf { null }

internal data class TitleSlots(val leading: Int, val title: Int, val titleWidth: Int, val actionsWidth: Int)

internal fun tabletTitleSlots(
    width: Int,
    leadingWidth: Int,
    centerWidth: Int,
    centerOffset: Int,
    navigationWidth: Int,
    padding: Int,
    gap: Int,
): TitleSlots {
    // width 已扣除两侧相同的内边距。导航示例自己的返回键与全局历史分开保留。
    val left = ((width - centerWidth) / 2 + centerOffset).coerceIn(0, width)
    val leading = (leadingWidth - padding + gap).coerceIn(0, left)
    val title = leading + if (navigationWidth > 0) navigationWidth + gap else 0
    return TitleSlots(leading, title, (left - title - gap).coerceAtLeast(0), (width - left - centerWidth - gap).coerceAtLeast(0))
}
