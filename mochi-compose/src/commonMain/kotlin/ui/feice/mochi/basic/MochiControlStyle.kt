// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile

/**
 * 常用控件的整套外观。通过 [LocalMochiControlStyle] 提供后，页面里的这些控件都换成它，不需要改动调用处：
 *
 * - [MochiSwitch]、[MochiCheckbox]、[MochiTriStateCheckbox] 和 [MochiRadioButton]。
 * - [MochiSlider]、[MochiVerticalSlider]、[MochiStepSlider] 和列表里的滑块行。
 * - [MochiProgressBar]、整圈的 [MochiProgressRing] 和 [MochiActivityIndicator]，包括按钮、列表和下拉刷新里的。
 * - [MochiTextField]，以及用它做成的 [MochiIntField]、[MochiSuggestionField] 和 [MochiDialogTextField]。
 *
 * Material 3 的样式直接用 `mochi-m3` 模块的 `M3ControlStyle`。自己实现时，[Switch]、[Checkbox] 和 [Slider] 必须写，
 * 其余不写就保持 Mochi 的样子。尺寸应与原控件接近，滑块高度建议为 44dp，这样不会撑高列表行。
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

    /**
     * 绘制单选按钮。不实现时保持 Mochi 的样子。
     *
     * @param selected 当前选项是否选中。
     * @param onClick 点击时调用。为 `null` 时只显示状态，不处理点击，占位固定为 [MochiRadioButtonDefaults.Size]。
     * @param modifier 应用在单选按钮最外层。
     * @param enabled 是否可以操作。
     * @param colors 调用方指定的颜色。`null` 表示使用这套外观自己的默认配色。
     */
    @Composable
    public fun RadioButton(
        selected: Boolean,
        onClick: (() -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiRadioButtonColors?,
    ) {
        PlainRadioButton(selected, onClick, enabled, colors ?: MochiRadioButtonDefaults.colors(), modifier)
    }

    /**
     * 绘制横向进度条。不实现时保持 Mochi 的样子。
     *
     * @param progress 完成的比例，已经收进 `0f..1f`。`null` 表示进度未知。
     * @param modifier 应用在进度条最外层。
     * @param color 已完成部分的颜色。[Color.Unspecified] 表示调用方没有指定。
     * @param trackColor 未完成部分的颜色。[Color.Unspecified] 表示调用方没有指定。
     * @param height 进度条占用的高度。
     */
    @Composable
    public fun ProgressBar(progress: Float?, modifier: Modifier, color: Color, trackColor: Color, height: Dp) {
        val fill = color.takeOrElse { MochiTheme.colorScheme.primary }
        PlainProgressBar(progress, fill, trackColor.takeOrElse { progressTrack(fill) }, height, modifier)
    }

    /**
     * 绘制进度环。带开口的圆环和仪表盘不会调用它，始终保持 Mochi 的样子。不实现时也保持 Mochi 的样子。
     *
     * @param progress 完成的比例，已经收进 `0f..1f`。`null` 表示进度未知。
     * @param modifier 应用在圆环最外层。
     * @param size 圆环直径。
     * @param strokeWidth 圆环粗细。
     * @param color 已完成部分的颜色。[Color.Unspecified] 表示调用方没有指定。
     * @param trackColor 未完成部分的颜色。[Color.Unspecified] 表示调用方没有指定。
     * @param content 圆环中间的内容。
     */
    @Composable
    public fun ProgressRing(
        progress: Float?,
        modifier: Modifier,
        size: Dp,
        strokeWidth: Dp,
        color: Color,
        trackColor: Color,
        content: (@Composable () -> Unit)?,
    ) {
        val fill = color.takeOrElse { MochiTheme.colorScheme.primary }
        PlainProgressRing(progress, size, strokeWidth, fill, trackColor.takeOrElse { progressTrack(fill) }, 360f, modifier, content)
    }

    /**
     * 绘制转圈图标。不实现时保持 Mochi 的样子。
     *
     * @param modifier 应用在图标最外层。
     * @param size 图标边长。
     * @param color 图标颜色。[Color.Unspecified] 表示调用方没有指定。
     * @param reveal 不为 `null` 时图标不转动，按返回值显示一部分，范围 `0f` 到 `1f`。下拉刷新时使用。
     */
    @Composable
    public fun ActivityIndicator(modifier: Modifier, size: Dp, color: Color, reveal: (() -> Float)?) {
        PlainActivityIndicator(size, color.takeOrElse { MochiProgressDefaults.activityColor() }, modifier, reveal)
    }

    /**
     * 决定输入框的外形和配色。返回 `null` 时保持 Mochi 的样子，不实现时也是如此。
     *
     * 文字、光标、键盘和按钮仍由 [MochiTextField] 处理，所以应用开着时更换外观，正在输入的文字、选区和焦点都不受影响。
     *
     * @param enabled 是否可以输入。为 `false` 时整个输入框会自动变淡，不用再单独处理。
     * @param focused 是否正在输入。
     * @param isError 是否有错误。
     * @param colors 调用方指定的颜色。`null` 表示使用这套外观自己的默认配色。
     * @param shape 调用方指定的形状。`null` 表示使用这套外观自己的形状。
     */
    @Composable
    public fun textFieldStyle(
        enabled: Boolean,
        focused: Boolean,
        isError: Boolean,
        colors: MochiTextFieldColors?,
        shape: Shape?,
    ): MochiTextFieldStyle? = null
}

/**
 * 页面里的开关、滑块、进度条和输入框等控件使用哪套外观，完整范围见 [MochiControlStyle]。默认为 `null`，使用 Mochi 自己的外观。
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

/** 换了外观的勾选框和单选按钮仍按 Mochi 勾选圈的大小占位，触控范围可以更大，这样不会改变所在行的高度和对齐。 */
internal fun Modifier.checkboxFootprint(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val size = MochiCheckboxDefaults.Size.roundToPx()
    val width = constraints.constrainWidth(size)
    val height = constraints.constrainHeight(size)
    layout(width, height) { placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2) }
}
