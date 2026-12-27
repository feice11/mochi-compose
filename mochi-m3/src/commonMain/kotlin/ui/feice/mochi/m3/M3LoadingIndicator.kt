// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiContainedMorphIndicator
import ui.feice.mochi.basic.MochiMorphIndicator
import ui.feice.mochi.basic.MochiMorphIndicatorColors
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.shape.MochiPolygon

/**
 * 在几种形状之间循环变化的加载图标，表示正在处理，不知道要多久。适合页面中央较大的加载状态，
 * 列表行里用更小的 [MochiActivityIndicator]。
 *
 * @param size 图标边长。
 * @param colors 图标颜色。
 * @param shapes 依次变化的形状，至少两种。
 */
@Suppress("DEPRECATION")
@Composable
public fun M3LoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = M3LoadingIndicatorDefaults.Size,
    colors: M3LoadingIndicatorColors = M3LoadingIndicatorDefaults.colors(),
    shapes: ImmutableList<MochiPolygon> = M3LoadingIndicatorDefaults.IndeterminateShapes,
) {
    MochiMorphIndicator(
        modifier = modifier,
        size = size,
        colors = MochiMorphIndicatorColors(colors.indicator, colors.container),
        polygons = shapes,
    )
}

/**
 * 随进度改变形状的加载图标，适合能算出进度的任务，例如下拉刷新的过程。需要让用户读出具体进度时用 [MochiProgressRing]。
 *
 * @param progress 返回完成的比例，范围 `0f` 到 `1f`。
 * @param size 图标边长。
 * @param colors 图标颜色。
 * @param shapes 从开始到完成依次经过的形状，至少两种。
 */
@Suppress("DEPRECATION")
@Composable
public fun M3LoadingIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    size: Dp = M3LoadingIndicatorDefaults.Size,
    colors: M3LoadingIndicatorColors = M3LoadingIndicatorDefaults.colors(),
    shapes: ImmutableList<MochiPolygon> = M3LoadingIndicatorDefaults.DeterminateShapes,
) {
    MochiMorphIndicator(
        progress = progress,
        modifier = modifier,
        size = size,
        colors = MochiMorphIndicatorColors(colors.indicator, colors.container),
        polygons = shapes,
    )
}

/**
 * 带底色的加载图标，放在图片或卡片上方时更容易看清。
 *
 * @param containerSize 底块的边长。
 * @param indicatorSize 图标边长。
 * @param colors 图标和底块的颜色。
 * @param containerShape 底块的形状。
 * @param shapes 依次变化的形状，至少两种。
 */
@Suppress("DEPRECATION")
@Composable
public fun M3ContainedLoadingIndicator(
    modifier: Modifier = Modifier,
    containerSize: Dp = M3LoadingIndicatorDefaults.ContainerSize,
    indicatorSize: Dp = M3LoadingIndicatorDefaults.ContainedIndicatorSize,
    colors: M3LoadingIndicatorColors = M3LoadingIndicatorDefaults.containedColors(),
    containerShape: Shape = M3LoadingIndicatorDefaults.ContainerShape,
    shapes: ImmutableList<MochiPolygon> = M3LoadingIndicatorDefaults.IndeterminateShapes,
) {
    MochiContainedMorphIndicator(
        modifier = modifier,
        containerSize = containerSize,
        indicatorSize = indicatorSize,
        colors = MochiMorphIndicatorColors(colors.indicator, colors.container),
        containerShape = containerShape,
        polygons = shapes,
    )
}

/**
 * 带底色、随进度改变形状的加载图标。
 *
 * @param progress 返回完成的比例，范围 `0f` 到 `1f`。
 * @param containerSize 底块的边长。
 * @param indicatorSize 图标边长。
 * @param colors 图标和底块的颜色。
 * @param containerShape 底块的形状。
 * @param shapes 从开始到完成依次经过的形状，至少两种。
 */
@Suppress("DEPRECATION")
@Composable
public fun M3ContainedLoadingIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    containerSize: Dp = M3LoadingIndicatorDefaults.ContainerSize,
    indicatorSize: Dp = M3LoadingIndicatorDefaults.ContainedIndicatorSize,
    colors: M3LoadingIndicatorColors = M3LoadingIndicatorDefaults.containedColors(),
    containerShape: Shape = M3LoadingIndicatorDefaults.ContainerShape,
    shapes: ImmutableList<MochiPolygon> = M3LoadingIndicatorDefaults.DeterminateShapes,
) {
    MochiContainedMorphIndicator(
        progress = progress,
        modifier = modifier,
        containerSize = containerSize,
        indicatorSize = indicatorSize,
        colors = MochiMorphIndicatorColors(colors.indicator, colors.container),
        containerShape = containerShape,
        polygons = shapes,
    )
}
