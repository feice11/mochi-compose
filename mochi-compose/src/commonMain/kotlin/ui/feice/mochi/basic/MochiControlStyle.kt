// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import ui.feice.mochi.utils.MochiHapticProfile

/**
 * 开关、滑块和勾选框的整套外观。通过 [LocalMochiControlStyle] 提供后，页面里的 [MochiSwitch]、[MochiCheckbox]、
 * [MochiTriStateCheckbox]、[MochiSlider]、[MochiVerticalSlider]、[MochiStepSlider] 和列表里的滑块行都换成它，
 * 不需要改动调用处。
 *
 * Material 3 的样式直接用 `mochi-material3` 模块的 `M3ControlStyle`。自己实现时，尺寸应与原控件接近，
 * 滑块高度建议为 44dp，这样不会撑高列表行。
 */
public interface MochiControlStyle {
    /**
     * 绘制开关。
     *
     * @param checked 当前是否打开。
     * @param onCheckedChange 切换时调用，参数是新值。为 `null` 时只显示状态，不处理点击。
     * @param modifier 应用在开关最外层。
     * @param enabled 是否可以操作。
     * @param colors 调用方指定的颜色。`null` 表示使用这套外观自己的默认配色。
     * @param hapticProfile 切换时的震动方式。
     */
    @Composable
    public fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiSwitchColors?,
        hapticProfile: MochiHapticProfile,
    )

    /**
     * 绘制勾选框。[MochiCheckbox] 和 [MochiTriStateCheckbox] 共用，前者只会传入选中和未选中。
     *
     * @param state 选中、未选中或部分选中。
     * @param onClick 点击时调用。为 `null` 时只显示状态，不处理点击。
     * @param modifier 应用在勾选框最外层。
     * @param enabled 是否可以操作。
     * @param colors 调用方指定的颜色。`null` 表示使用这套外观自己的默认配色。
     */
    @Composable
    public fun Checkbox(state: ToggleableState, onClick: (() -> Unit)?, modifier: Modifier, enabled: Boolean, colors: MochiCheckboxColors?)

    /**
     * 绘制横向滑块。竖向滑块会把它旋转后使用。
     *
     * @param value 当前值，已经收进 [valueRange]。
     * @param onValueChange 拖动时持续调用，参数是新值。
     * @param modifier 应用在滑块最外层。
     * @param enabled 是否可以操作。
     * @param valueRange 数值范围，起点一定小于终点。
     * @param steps 两端之间的停顿点数量。`0` 表示可以停在任意位置。
     * @param origin 填充的起点。`null` 表示从最小值开始填充。
     * @param detents 拖到附近时会吸住的值，只在 [steps] 为 `0` 时有效。
     * @param onValueChangeFinished 手指松开后调用。
     * @param colors 调用方指定的颜色。`null` 表示使用这套外观自己的默认配色。
     * @param hapticProfile 拖动时的震动方式。
     */
    @Composable
    public fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        origin: Float?,
        detents: List<Float>,
        onValueChangeFinished: (() -> Unit)?,
        colors: MochiSliderColors?,
        hapticProfile: MochiHapticProfile,
    )
}

/**
 * 页面里的开关、滑块和勾选框使用哪套外观。默认为 `null`，使用 Mochi 自己的外观。
 *
 * 可以包住整个应用，也可以只包住一部分；想让某一块保持 Mochi 的样子，在那里提供 `null`：
 *
 * ```kotlin
 * CompositionLocalProvider(LocalMochiControlStyle provides M3ControlStyle) {
 *     SettingsPage()
 * }
 * ```
 */
public val LocalMochiControlStyle: ProvidableCompositionLocal<MochiControlStyle?> = staticCompositionLocalOf { null }

/** 换了外观的勾选框仍按 Mochi 勾选圈的大小占位，触控范围可以更大，这样不会改变所在行的高度和对齐。 */
internal fun Modifier.checkboxFootprint(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val size = MochiCheckboxDefaults.Size.roundToPx()
    val width = constraints.constrainWidth(size)
    val height = constraints.constrainHeight(size)
    layout(width, height) { placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2) }
}
