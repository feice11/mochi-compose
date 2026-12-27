// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ui.feice.mochi.basic.LocalMochiControlStyle
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiControlStyle
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiStepSlider
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTriStateCheckbox
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiListStyle
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

/** 提供 [M3ControlStyle] 后，Mochi 的开关、滑块和勾选框换成 M3 样式，并保留原来的取值行为。 */
@OptIn(InternalComposeUiApi::class)
class M3ControlStyleTest {
    @Test
    fun switchTakesMaterialSizeOnlyWhenProvided() {
        assertEquals(IntSize(64, 28), switchSize(null))
        assertEquals(IntSize(52, 32), switchSize(M3ControlStyle))
    }

    /** 配色自带开关颜色时（例如 iOS 的绿色），换成 M3 控件后仍跟着用。 */
    @Test
    fun switchFollowsTheControlPalette() {
        val palette = MochiControlPalette(thumb = Color.White, switchTrack = Color.Green)
        val pixels = scene(M3ControlStyle) {
            CompositionLocalProvider(LocalMochiControlPalette provides palette) { MochiSwitch(true, {}) }
        }.use {
            it.settle()
            it.render(200_000_000L).toComposeImageBitmap().toPixelMap()
        }
        assertEquals(Color.Green, pixels[12, 22])
    }

    @Test
    fun materialLookBundlesEveryPart() {
        val look = MochiLooks.Material
        assertEquals(MochiListStyle.Separate, look.lists)
        assertEquals<MochiControlStyle?>(M3ControlStyle, look.controls)
        assertTrue(look.colors.tonalSurfaces)
        assertEquals(null, look.glass)
    }

    @Test
    fun sliderKeepsItsHeight() {
        assertEquals(sliderSize(null), sliderSize(M3ControlStyle))
    }

    @Test
    fun tapNearDetentReportsTheDetent() {
        var value by mutableFloatStateOf(0f)
        var finished = 0
        scene(M3ControlStyle) {
            MochiSlider(value, { value = it }, Modifier.width(200.dp), detents = listOf(0.5f), onValueChangeFinished = { finished++ })
        }.use { it.tap(Offset(103f, 22f)) }
        assertEquals(0.5f, value)
        assertEquals(1, finished)
    }

    @Test
    fun centeredSliderCoversNegativeValues() {
        var value by mutableFloatStateOf(0f)
        scene(M3ControlStyle) {
            MochiSlider(value, { value = it }, Modifier.width(200.dp), valueRange = -1f..1f, origin = 0f)
        }.use { it.tap(Offset(50f, 22f)) }
        assertEquals(-0.5f, value, 0.02f)
    }

    @Test
    fun stepSliderReportsWholeSteps() {
        var step by mutableIntStateOf(0)
        scene(M3ControlStyle) { MochiStepSlider(step, { step = it }, count = 3, Modifier.width(200.dp)) }.use { it.tap(Offset(110f, 22f)) }
        assertEquals(1, step)
        var side by mutableIntStateOf(0)
        scene(M3ControlStyle) { MochiStepSlider(side, { side = it }, count = 2, Modifier.width(200.dp)) }.use { it.tap(Offset(150f, 22f)) }
        assertEquals(1, side)
    }

    @Test
    fun switchTogglesOnTap() {
        var on by mutableStateOf(false)
        scene(M3ControlStyle) { MochiSwitch(on, { on = it }) }.use { it.tap(Offset(26f, 16f)) }
        assertTrue(on)
    }

    @Test
    fun checkboxKeepsItsSizeAndTogglesOnTap() {
        for (style in listOf(null, M3ControlStyle)) {
            var on by mutableStateOf(false)
            var size = IntSize.Zero
            scene(style) { MochiCheckbox(on, { on = it }, Modifier.onSizeChanged { size = it }) }.use { it.tap(Offset(12f, 12f)) }
            assertEquals(IntSize(24, 24), size)
            assertTrue(on)
        }
    }

    @Test
    fun displayOnlyCheckboxesKeepTheirSize() {
        for (style in listOf(null, M3ControlStyle)) {
            var single = IntSize.Zero
            var group = IntSize.Zero
            scene(style) {
                MochiCheckbox(true, null, Modifier.onSizeChanged { single = it })
                MochiTriStateCheckbox(ToggleableState.Indeterminate, null, Modifier.onSizeChanged { group = it })
            }.use { it.settle() }
            assertEquals(IntSize(24, 24), single)
            assertEquals(IntSize(24, 24), group)
        }
    }

    @Test
    fun triStateCheckboxReportsTap() {
        var taps = 0
        scene(M3ControlStyle) { MochiTriStateCheckbox(ToggleableState.Indeterminate, { taps++ }) }.use { it.tap(Offset(22f, 22f)) }
        assertEquals(1, taps)
    }

    @Test
    fun textFieldFitsInsideHorizontalScroll() {
        var size = IntSize.Zero
        scene(null) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                M3TextField("", {}, Modifier.onSizeChanged { size = it })
            }
        }.use { it.settle() }
        assertEquals(M3TextFieldDefaults.MinWidth.value.toInt(), size.width)
    }

    private fun switchSize(style: MochiControlStyle?): IntSize {
        var size = IntSize.Zero
        scene(style) { MochiSwitch(true, {}, Modifier.onSizeChanged { size = it }) }.use { it.settle() }
        return size
    }

    private fun sliderSize(style: MochiControlStyle?): IntSize {
        var size = IntSize.Zero
        scene(style) { MochiSlider(0.5f, {}, Modifier.width(200.dp).onSizeChanged { size = it }) }.use { it.settle() }
        return size
    }

    private fun scene(style: MochiControlStyle?, content: @Composable () -> Unit) =
        ImageComposeScene(width = 240, height = 120, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiControlStyle provides style) { Column { content() } }
            }
        }

    private fun ImageComposeScene.settle(from: Long = 0L) = repeat(8) { render((from + it * 16L) * 1_000_000L).close() }

    private fun ImageComposeScene.tap(position: Offset) {
        settle()
        sendPointerEvent(PointerEventType.Press, position, timeMillis = 128L)
        render(144_000_000L).close()
        sendPointerEvent(PointerEventType.Release, position, timeMillis = 160L)
        settle(176L)
    }
}
