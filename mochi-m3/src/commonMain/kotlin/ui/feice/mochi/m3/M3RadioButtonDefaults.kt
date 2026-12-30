// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * [M3RadioButton] 的颜色。通常用 [M3RadioButtonDefaults.colors] 创建。
 *
 * @property selected 选中时外圈和圆点的颜色。
 * @property unselected 未选中时外圈的颜色。
 * @property disabledSelected 禁用且选中时的颜色。
 * @property disabledUnselected 禁用且未选中时的颜色。
 */
@Immutable
public class M3RadioButtonColors(
    public val selected: Color,
    public val unselected: Color,
    public val disabledSelected: Color,
    public val disabledUnselected: Color,
) {
    internal fun mark(enabled: Boolean, selected: Boolean): Color = when {
        !enabled -> if (selected) disabledSelected else disabledUnselected
        selected -> this.selected
        else -> unselected
    }

    override fun equals(other: Any?): Boolean = other is M3RadioButtonColors &&
        other.selected == selected &&
        other.unselected == unselected &&
        other.disabledSelected == disabledSelected &&
        other.disabledUnselected == disabledUnselected

    override fun hashCode(): Int =
        ((selected.hashCode() * 31 + unselected.hashCode()) * 31 + disabledSelected.hashCode()) * 31 + disabledUnselected.hashCode()
}

/** [M3RadioButton] 的默认尺寸和颜色。 */
public object M3RadioButtonDefaults {
    /** 圆圈的直径。 */
    public val Size: Dp = 20.dp

    /** 选中时中间圆点的直径。 */
    public val DotSize: Dp = 10.dp

    /** 圆圈的线宽。 */
    public val StrokeWidth: Dp = 2.dp

    /** 可以点击时预留的最小触控范围。 */
    public val TouchSize: Dp = 44.dp

    /**
     * 创建单选按钮的颜色，没有传入的取自当前主题。
     *
     * @param selected 选中时外圈和圆点的颜色。
     * @param unselected 未选中时外圈的颜色。
     * @param disabledSelected 禁用且选中时的颜色。
     * @param disabledUnselected 禁用且未选中时的颜色。
     */
    @Composable
    public fun colors(
        selected: Color = MochiTheme.colorScheme.primary,
        unselected: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledSelected: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledUnselected: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
    ): M3RadioButtonColors = M3RadioButtonColors(selected, unselected, disabledSelected, disabledUnselected)
}
