// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.theme.MochiTheme

/**
 * [M3LoadingIndicator] 和 [M3ContainedLoadingIndicator] 的颜色。
 *
 * @property indicator 图标颜色。
 * @property container 底块颜色，透明时不显示底块。
 */
@Immutable
public class M3LoadingIndicatorColors(public val indicator: Color, public val container: Color) {
    override fun equals(other: Any?): Boolean =
        other is M3LoadingIndicatorColors && other.indicator == indicator && other.container == container

    override fun hashCode(): Int = indicator.hashCode() * 31 + container.hashCode()
}

/** 变形加载图标的默认尺寸、形状和颜色。 */
public object M3LoadingIndicatorDefaults {
    /** 不带底色时的边长。 */
    public val Size: Dp = 38.dp

    /** 带底色时，底块的边长。 */
    public val ContainerSize: Dp = 48.dp

    /** 带底色时，图标的边长。 */
    public val ContainedIndicatorSize: Dp = 28.dp

    /** 底块的形状。 */
    public val ContainerShape: Shape = MochiCapsule

    /** 进度未知时，依次循环的形状。 */
    public val IndeterminateShapes: ImmutableList<MochiPolygon> by lazy {
        persistentListOf(
            MochiExpressiveShapes.SoftBurst,
            MochiExpressiveShapes.Cookie9Sided,
            MochiExpressiveShapes.Pentagon,
            MochiExpressiveShapes.Pill,
            MochiExpressiveShapes.Sunny,
            MochiExpressiveShapes.Cookie4Sided,
            MochiExpressiveShapes.Oval,
        )
    }

    /** 知道进度时，从开始到完成依次经过的形状。 */
    public val DeterminateShapes: ImmutableList<MochiPolygon> by lazy {
        persistentListOf(MochiExpressiveShapes.Circle.rotated(18f), MochiExpressiveShapes.SoftBurst)
    }

    /**
     * 不带底色的颜色。
     *
     * @param indicator 图标颜色。
     */
    @Composable
    public fun colors(indicator: Color = MochiTheme.colorScheme.primary): M3LoadingIndicatorColors =
        M3LoadingIndicatorColors(indicator, Color.Transparent)

    /**
     * 带底色的颜色。
     *
     * @param indicator 图标颜色。
     * @param container 底块颜色。
     */
    @Composable
    public fun containedColors(
        indicator: Color = MochiTheme.colorScheme.onPrimaryContainer,
        container: Color = MochiTheme.colorScheme.primaryContainer,
    ): M3LoadingIndicatorColors = M3LoadingIndicatorColors(indicator, container)
}
