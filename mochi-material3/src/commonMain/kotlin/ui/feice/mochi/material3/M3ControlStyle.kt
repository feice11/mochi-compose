// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.MochiControlStyle
import ui.feice.mochi.basic.MochiSliderColors
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.basic.MochiSwitchColors
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.utils.MochiHapticProfile

/**
 * 把页面里的 Mochi 开关和滑块一次换成 Material 3 的样子：开关用 [M3Switch]，滑块用 [M3Slider]。
 * 只换这两种控件，按钮、列表和配色保持不变。
 *
 * ```kotlin
 * CompositionLocalProvider(LocalMochiControlStyle provides M3ControlStyle) {
 *     // 这里的 MochiSwitch 和 MochiSlider 都是 Material 3 样式
 *     SettingsPage()
 * }
 * ```
 *
 * 替换后的滑块不显示数值气泡，高度与 Mochi 滑块相同。从中间开始填充和吸附点照常有效。
 * 调用处传入的轨道和拇指颜色会保留，软弹程度等只属于 Mochi 外观的参数不起作用。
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
        val defaults = M3SwitchDefaults.colors()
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
        M3Switch(checked, onCheckedChange, modifier, enabled, palette, hapticProfile)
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
}

/** 调用方改过这个颜色就用它，没改过就用 M3 自己的。 */
private fun Color.unless(default: Color, fallback: Color): Color = if (this == default) fallback else this
