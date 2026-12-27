// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** [M3WavyProgressBar] 和 [M3WavyProgressRing] 的默认尺寸。 */
public object M3WavyProgressDefaults {
    /** 进度条的线条粗细。 */
    public val BarStrokeWidth: Dp = 4.dp

    /** 进度条的波浪高度，从中心线向上、向下各偏移这么多。 */
    public val BarAmplitude: Dp = 3.dp

    /** 进度条相邻两个波峰的距离。 */
    public val BarWavelength: Dp = 24.dp

    /** 进度条已完成和未完成部分之间的空隙。 */
    public val TrackGap: Dp = 6.dp

    /** 进度环的直径。 */
    public val RingSize: Dp = 48.dp

    /** 进度环的线条粗细。 */
    public val RingStrokeWidth: Dp = 4.dp

    /** 进度环的波浪高度。 */
    public val RingAmplitude: Dp = 2.2.dp

    /** 进度环一整圈的波浪数。 */
    public const val RingWaves: Int = 8
}
