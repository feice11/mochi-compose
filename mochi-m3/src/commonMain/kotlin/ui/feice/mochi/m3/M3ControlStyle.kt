// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiCheckboxColors
import ui.feice.mochi.basic.MochiCheckboxDefaults
import ui.feice.mochi.basic.MochiControlStyle
import ui.feice.mochi.basic.MochiProgressDefaults
import ui.feice.mochi.basic.MochiRadioButtonColors
import ui.feice.mochi.basic.MochiRadioButtonDefaults
import ui.feice.mochi.basic.MochiSliderColors
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.basic.MochiSwitchColors
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.basic.MochiTextFieldColors
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.basic.MochiTextFieldStyle
import ui.feice.mochi.m3.parts.m3FieldIndicator
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile

/**
 * 把页面里的常用 Mochi 控件一次换成 Material 3 的样子，不用逐个改名：
 *
 * - 开关、滑块、勾选框和单选按钮换成 [M3Switch]、[M3Slider]、[M3Checkbox] 和 [M3RadioButton]。
 * - 进度条和进度环换成 [M3WavyProgressBar] 和 [M3WavyProgressRing]，转圈图标换成 [M3LoadingIndicator]。
 * - 输入框换成 [M3TextField] 的底色、圆角和底部指示线。
 *
 * 按钮、搜索栏、列表里的输入行、验证码、仪表盘、列表和配色保持不变。
 *
 * ```kotlin
 * val look = MochiLooks.Mochi.customize { controls = M3ControlStyle }
 * MochiTheme(look = look) { App() }
 * ```
 *
 * 只换一部分界面时，用 [ui.feice.mochi.basic.LocalMochiControlStyle] 包住那一部分。某一块想保持 Mochi 的样子，在那里提供 `null`。
 *
 * 替换后的滑块不显示数值气泡，高度与 Mochi 滑块相同。从中间开始填充和吸附点照常有效。
 * 调用处传入的颜色和尺寸会保留，软弹程度等只属于 Mochi 外观的参数不起作用。
 */
public object M3ControlStyle : MochiControlStyle {
    @Composable
    override fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiSwitchColors?,
        hapticProfile: MochiHapticProfile,
    ) {
        val own = M3SwitchDefaults.colors()
        val theme = LocalMochiControlPalette.current
        // 配色自带开关颜色时跟着用，例如 iOS 的绿色
        val defaults = remember(own, theme) {
            val track = theme?.switchTrack ?: Color.Unspecified
            if (theme != null && track.isSpecified) own.copy(checkedTrack = track, checkedThumb = theme.thumb) else own
        }
        val base = MochiSwitchDefaults.colors()
        val palette = remember(defaults, colors, base) {
            if (colors == null) {
                defaults
            } else {
                defaults.copy(
                    checkedThumb = colors.thumb.unless(base.thumb, defaults.checkedThumb),
                    checkedTrack = colors.checkedTrack.unless(base.checkedTrack, defaults.checkedTrack),
                    uncheckedTrack = colors.uncheckedTrack.unless(base.uncheckedTrack, defaults.uncheckedTrack),
                )
            }
        }
        M3Switch(checked, onCheckedChange, modifier.trackHeight(), enabled, palette, hapticProfile)
    }

    @Composable
    override fun Checkbox(
        state: ToggleableState,
        onClick: (() -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiCheckboxColors?,
    ) {
        val defaults = M3CheckboxDefaults.colors()
        val base = MochiCheckboxDefaults.colors()
        val palette = remember(defaults, colors, base) {
            if (colors == null) {
                defaults
            } else {
                defaults.copy(
                    checkedBox = colors.checked.unless(base.checked, defaults.checkedBox),
                    checkedBorder = colors.checked.unless(base.checked, defaults.checkedBorder),
                    checkedCheck = colors.checkmark.unless(base.checkmark, defaults.checkedCheck),
                    uncheckedBorder = colors.ring.unless(base.ring, defaults.uncheckedBorder),
                )
            }
        }
        M3TriStateCheckbox(state, onClick, modifier, enabled, palette)
    }

    @Composable
    override fun Slider(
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
    ) {
        val defaults = M3SliderDefaults.colors()
        val base = MochiSliderDefaults.colors()
        val palette = remember(defaults, colors, base) {
            if (colors == null) {
                defaults
            } else {
                val active = colors.activeTrack.unless(base.activeTrack, defaults.activeTrack)
                val inactive = colors.inactiveTrack.unless(base.inactiveTrack, defaults.inactiveTrack)
                defaults.copy(
                    activeTrack = active,
                    inactiveTrack = inactive,
                    // 没有单独指定手柄颜色时，手柄跟着轨道走
                    handle = colors.thumb.unless(base.thumb, active),
                    activeStopIndicator = inactive,
                    inactiveStopIndicator = active,
                )
            }
        }
        M3SliderImpl(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = palette,
            hapticProfile = hapticProfile,
            origin = origin,
            detents = detents,
            showValueIndicator = false,
        )
    }

    @Composable
    override fun RadioButton(
        selected: Boolean,
        onClick: (() -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiRadioButtonColors?,
    ) {
        val defaults = M3RadioButtonDefaults.colors()
        val base = MochiRadioButtonDefaults.colors()
        val palette = if (colors == null) {
            defaults
        } else {
            M3RadioButtonDefaults.colors(
                selected = colors.selected.unless(base.selected, defaults.selected),
                unselected = colors.unselected.unless(base.unselected, defaults.unselected),
            )
        }
        M3RadioButton(selected, onClick, modifier, enabled, palette)
    }

    @Composable
    override fun ProgressBar(progress: Float?, modifier: Modifier, color: Color, trackColor: Color, height: Dp) {
        val fill = color.takeOrElse { MochiTheme.colorScheme.primary }
        val stroke = if (height == MochiProgressDefaults.BarHeight) M3WavyProgressDefaults.BarStrokeWidth else height
        M3WavyProgressBar(
            progress = progress,
            modifier = modifier.barFootprint(height),
            color = fill,
            trackColor = trackColor.takeOrElse { fill.copy(alpha = fill.alpha * MochiProgressDefaults.TrackAlpha) },
            strokeWidth = stroke,
            // 细条的波浪跟着变小，粗条的波浪拉长
            amplitude = minOf(M3WavyProgressDefaults.BarAmplitude, stroke * WaveToStroke),
            wavelength = M3WavyProgressDefaults.BarWavelength * (stroke / M3WavyProgressDefaults.BarStrokeWidth).coerceAtLeast(1f),
        )
    }

    @Composable
    override fun ProgressRing(
        progress: Float?,
        modifier: Modifier,
        size: Dp,
        strokeWidth: Dp,
        color: Color,
        trackColor: Color,
        content: (@Composable () -> Unit)?,
    ) {
        val fill = color.takeOrElse { MochiTheme.colorScheme.primary }
        val scale = size / M3WavyProgressDefaults.RingSize
        val thickness = (strokeWidth / M3WavyProgressDefaults.RingStrokeWidth).coerceAtLeast(1f)
        M3WavyProgressRing(
            progress = progress,
            modifier = modifier,
            size = size,
            strokeWidth = strokeWidth,
            // 小圆环上的波浪会挤成一团，画成平滑的圆弧；线条越粗，波浪越浅、越少
            amplitude = if (size < MinWavyRingSize) 0.dp else M3WavyProgressDefaults.RingAmplitude * scale.coerceAtMost(1f) / thickness,
            waves = (M3WavyProgressDefaults.RingWaves * scale / thickness).roundToInt().coerceAtLeast(MinRingWaves),
            color = fill,
            trackColor = trackColor.takeOrElse { fill.copy(alpha = fill.alpha * MochiProgressDefaults.TrackAlpha) },
            content = content,
        )
    }

    @Composable
    override fun ActivityIndicator(modifier: Modifier, size: Dp, color: Color, reveal: (() -> Float)?) {
        val colors = M3LoadingIndicatorDefaults.colors(color.takeOrElse { MochiTheme.colorScheme.primary })
        if (reveal == null) {
            M3LoadingIndicator(modifier, size, colors)
        } else {
            // 下拉的距离不是任务进度，读屏仍按「正在处理」念
            M3LoadingIndicator(reveal, modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }, size, colors)
        }
    }

    @Composable
    override fun textFieldStyle(
        enabled: Boolean,
        focused: Boolean,
        isError: Boolean,
        colors: MochiTextFieldColors?,
        shape: Shape?,
    ): MochiTextFieldStyle {
        val own = M3TextFieldDefaults.colors()
        val base = MochiTextFieldDefaults.colors()
        val defaults = MochiTextFieldColors(
            container = own.unfocusedContainer,
            content = own.unfocusedText,
            placeholder = own.unfocusedPlaceholder,
            cursor = own.cursor,
            icon = own.unfocusedLeadingIcon,
            error = own.errorSupporting,
            errorContainer = own.errorContainer,
            supporting = own.unfocusedSupporting,
        )
        val palette = remember(defaults, colors, base) {
            if (colors == null) {
                defaults
            } else {
                val container = colors.container.unless(base.container, defaults.container)
                MochiTextFieldColors(
                    container = container,
                    content = colors.content.unless(base.content, defaults.content),
                    placeholder = colors.placeholder.unless(base.placeholder, defaults.placeholder),
                    cursor = colors.cursor.unless(base.cursor, defaults.cursor),
                    icon = colors.icon.unless(base.icon, defaults.icon),
                    error = colors.error.unless(base.error, defaults.error),
                    errorContainer = colors.errorContainer.unless(base.errorContainer, container),
                    supporting = colors.supporting.unless(base.supporting, defaults.supporting),
                )
            }
        }
        val outline = shape ?: M3TextFieldDefaults.Shape
        val decoration = m3FieldIndicator(
            enabled = enabled,
            focused = focused,
            isError = isError,
            shape = outline,
            restColor = own.unfocusedIndicator,
            hoverColor = MochiTheme.colorScheme.onSurface,
            focusColor = palette.cursor,
            errorColor = palette.error,
        )
        return remember(palette, outline, decoration) {
            MochiTextFieldStyle(
                colors = palette,
                shape = outline,
                decoration = decoration,
                minHeight = M3TextFieldDefaults.ContainerMinHeight,
                horizontalPadding = M3TextFieldDefaults.ContentPadding,
                leadingInset = M3TextFieldDefaults.ContentPadding,
                leadingGap = M3TextFieldDefaults.IconTextGap,
                supportingGap = M3TextFieldDefaults.SupportingTopPadding,
            )
        }
    }
}

/** 波浪高度相对线条粗细的比例，与默认的 3dp 和 4dp 相同。 */
private const val WaveToStroke = 0.75f

/** 小于这个直径的进度环不画波浪。 */
private val MinWavyRingSize = 40.dp

/** 线条很粗时至少有几个波浪。 */
private const val MinRingWaves = 4

/** 只占原来进度条的高度，波浪画到上下的空隙里，这样不会撑高列表行。 */
private fun Modifier.barFootprint(barHeight: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val height = constraints.constrainHeight(barHeight.roundToPx())
    layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
}

/** 只按轨道高度占位，触控范围仍是完整的 44dp，这样不会撑高列表行。 */
private fun Modifier.trackHeight(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = minOf(placeable.height, M3SwitchDefaults.TrackHeight.roundToPx()).coerceAtLeast(constraints.minHeight)
    layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
}

/** 调用方改过这个颜色就用它，没改过就用 M3 自己的。 */
private fun Color.unless(default: Color, fallback: Color): Color = if (this == default) fallback else this
