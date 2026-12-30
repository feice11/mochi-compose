// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiProgressDefaults
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.MochiWavyProgressRing
import ui.feice.mochi.theme.MochiTheme

/**
 * 已完成部分带波浪的横向进度条，能明显看出任务仍在进行，适合播放和下载。
 * 页面里需要更安静的样式时用 [MochiProgressBar]。
 *
 * ```kotlin
 * M3WavyProgressBar(progress = downloaded, active = !paused)
 * ```
 *
 * @param progress 完成的比例，范围 `0f` 到 `1f`。传 `null` 表示进度未知。
 * @param active 是否显示波浪。暂停时传 `false`，波浪会变平。
 * @param color 已完成部分的颜色。
 * @param trackColor 未完成部分的颜色。
 * @param strokeWidth 线条粗细。
 * @param amplitude 波浪高度。
 * @param wavelength 相邻两个波峰的距离。
 * @param gap 已完成和未完成部分之间的空隙。
 */
@Suppress("DEPRECATION")
@Composable
public fun M3WavyProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = MochiProgressDefaults.TrackAlpha),
    strokeWidth: Dp = M3WavyProgressDefaults.BarStrokeWidth,
    amplitude: Dp = M3WavyProgressDefaults.BarAmplitude,
    wavelength: Dp = M3WavyProgressDefaults.BarWavelength,
    gap: Dp = M3WavyProgressDefaults.TrackGap,
) {
    MochiWavyProgressBar(
        progress = progress,
        modifier = modifier,
        active = active,
        color = color,
        trackColor = trackColor,
        strokeWidth = strokeWidth,
        amplitude = amplitude,
        wavelength = wavelength,
        gap = gap,
    )
}

/**
 * 已完成部分带波浪的环形进度，中间可以放百分比或图标。需要更安静的样式时用 [MochiProgressRing]。
 *
 * @param progress 完成的比例，范围 `0f` 到 `1f`。传 `null` 表示进度未知。
 * @param active 是否显示波浪。暂停时传 `false`，波浪会变平。
 * @param size 圆环直径。
 * @param strokeWidth 圆环粗细。
 * @param amplitude 波浪高度。
 * @param waves 一整圈有几个波浪。
 * @param color 已完成部分的颜色。
 * @param trackColor 未完成部分的颜色。
 * @param content 圆环中间的内容。
 */
@Suppress("DEPRECATION")
@Composable
public fun M3WavyProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    size: Dp = M3WavyProgressDefaults.RingSize,
    strokeWidth: Dp = M3WavyProgressDefaults.RingStrokeWidth,
    amplitude: Dp = M3WavyProgressDefaults.RingAmplitude,
    waves: Int = M3WavyProgressDefaults.RingWaves,
    color: Color = MochiTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = MochiProgressDefaults.TrackAlpha),
    content: (@Composable () -> Unit)? = null,
) {
    MochiWavyProgressRing(
        progress = progress,
        modifier = modifier,
        active = active,
        size = size,
        strokeWidth = strokeWidth,
        amplitude = amplitude,
        waves = waves,
        color = color,
        trackColor = trackColor,
        content = content,
    )
}
