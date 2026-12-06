// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ui.feice.mochi.basic.MochiIntensitySlider
import ui.feice.mochi.basic.MochiIntensitySliderDefaults
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.basic.MochiStepSlider
import ui.feice.mochi.basic.MochiStepSliderDefaults
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.ios.iosMaterials
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials

@SdkSuppress(minSdkVersion = 33)
class SliderPressedThumbRegression {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun intensityRailReachesBothEndsInLightAndDarkAndBothDirections() {
        var scenario by mutableIntStateOf(0)
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                key(scenario) {
                    val rtl = scenario % 2 == 1
                    var intensity by remember { mutableFloatStateOf(1f) }
                    MochiIosTheme(isDark = scenario >= 2, glass = true) {
                        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                MochiListSection(Modifier.width(304.dp)) {
                                    MochiListSliderRow(intensity, { intensity = it }, Modifier.testTag("hdr"), title = "Intensity")
                                }
                            }
                        }
                    }
                }
            }
        }
        ui.mainClock.autoAdvance = false
        for (example in 0..3) {
            ui.runOnIdle { scenario = example }
            ui.mainClock.advanceTimeBy(1000)
            ui.waitForIdle()
            val node = progressNode("hdr")
            assertEquals(
                "Maximum initial intensity in scenario $example",
                1f,
                node.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current,
                0f,
            )
            val rtl = example % 2 == 1
            var current = 1f
            for (end in listOf(0f, 1f)) {
                val width = node.fetchSemanticsNode().boundsInWindow.width
                val edgeInset = with(ui.density) { 10.dp.toPx() }
                val thumbX = (width * (if (rtl) 1f - current else current)).coerceIn(edgeInset, width - edgeInset)
                node.performTouchInput { down(Offset(thumbX, centerY)) }
                ui.mainClock.advanceTimeBy(80)
                val destination = if ((end == 0f) != rtl) 0f else width - 1f
                val travel = destination - thumbX
                for (step in 1..5) {
                    node.performTouchInput { moveTo(Offset(thumbX + travel * step / 5f, centerY), delayMillis = 16) }
                    ui.mainClock.advanceTimeBy(16)
                }
                ui.waitForIdle()
                val heldValue = node.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
                assertEquals("Scenario $example drag from $current to $end while held", end, heldValue, 0.001f)
                node.performTouchInput { up() }
                ui.mainClock.advanceTimeBy(900)
                val releasedValue = node.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
                assertEquals("Scenario $example retained the endpoint on release", end, releasedValue, 0.001f)
                node.performTouchInput {
                    val edge = 10.dp.toPx()
                    val x = if ((end == 0f) != rtl) edge else width - edge
                    down(Offset(x, centerY))
                }
                ui.mainClock.advanceTimeBy(700)
                val image = node.captureToImage().toPixelMap()
                node.performTouchInput { up() }
                ui.mainClock.advanceTimeBy(900)
                val allowance = with(ui.density) { 3.dp.roundToPx() }
                val active = (0 until image.width).filter { x ->
                    val color = image[x, image.height / 2]
                    color.blue - color.red > 0.35f && color.green - color.red > 0.20f
                }
                if (end == 0f) {
                    assertTrue("A blue stub remained at zero in scenario $example: ${active.size} pixels", active.size <= allowance)
                } else {
                    assertTrue("The full intensity rail must be blue", active.size >= image.width - 2 * allowance)
                    assertTrue("The full rail left an empty end", active.first() < allowance && active.last() >= image.width - allowance)
                }
                current = end
            }
        }
    }

    @Test
    fun darkListSliderMagnifiesTheRailAtTheCurvedEdge() {
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                MochiIosTheme(isDark = true, glass = true) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        MochiListSection(Modifier.width(304.dp)) {
                            MochiListSliderRow(0.5f, {}, Modifier.testTag("spacing"), title = "Button spacing")
                        }
                    }
                }
            }
        }
        ui.mainClock.autoAdvance = false
        ui.mainClock.advanceTimeBy(900)
        val slider = progressNode("spacing")
        slider.performTouchInput { down(center) }
        ui.mainClock.advanceTimeBy(700)
        val pixels = slider.captureToImage().toPixelMap()
        slider.performTouchInput { up() }

        fun railHeight(x: Int): Int = (0 until pixels.height).count { y ->
            val color = pixels[x, y]
            color.blue - color.red > 0.35f && color.green - color.red > 0.22f
        }
        val exposed = railHeight(pixels.width / 4)
        val edgeStart = pixels.width / 2 - with(ui.density) { 32.dp.roundToPx() }
        val edgeEnd = pixels.width / 2 - with(ui.density) { 9.dp.roundToPx() }
        val bentColumns = (edgeStart..edgeEnd).count { x -> railHeight(x) > 1.65f * exposed }
        assertTrue("The blue rail must be visible outside the thumb", exposed > 0)
        assertTrue(
            "The curved edge should magnify a band of the rail; enlarged columns: $bentColumns",
            bentColumns >= with(ui.density) { 2.dp.roundToPx() },
        )
    }

    @Test
    fun liquidThumbRevealsTheTrackThenRestoresTheSolidColor() {
        show(glass = true)
        for (tag in listOf("continuous", "discrete", "intensity")) {
            val node = ui.onNodeWithTag(tag)
            assertTrue("$tag rest", solidThumbCoverage(tag) > 0.9f)
            node.performTouchInput { down(center) }
            ui.mainClock.advanceTimeBy(800)
            assertTrue("$tag pressed", solidThumbCoverage(tag) < 0.1f)
            node.performTouchInput { up() }
            ui.mainClock.advanceTimeBy(1000)
            assertTrue("$tag released", solidThumbCoverage(tag) > 0.9f)
        }
    }

    @Test
    fun solidModeRetainsThumbsAndRtlDragDecreasesValues() {
        show(glass = false, rtl = true)
        for (tag in listOf("continuous", "discrete", "intensity")) {
            val node = ui.onNodeWithTag(tag)
            val progress = progressNode(tag)
            val before = progress.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
            node.performTouchInput { down(center) }
            ui.mainClock.advanceTimeBy(800)
            assertTrue("$tag solid mode", solidThumbCoverage(tag) > 0.9f)
            node.performTouchInput {
                moveTo(center + Offset(width * 0.15f, 0f))
                moveTo(center + Offset(width * 0.4f, 0f))
                up()
            }
            ui.mainClock.advanceTimeBy(1000)
            val after = progress.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
            assertTrue("$tag RTL drag from $before to $after", after < before)
        }
    }

    @Test
    fun firstThumbDragUsesTheWholeHorizontalDistance() {
        show(glass = true)
        val control = ui.onNodeWithTag("continuous")
        val width = control.fetchSemanticsNode().boundsInRoot.width
        val distance = width * 0.12f
        control.performTouchInput {
            down(center)
            moveTo(center + Offset(distance, 0f))
            up()
        }
        ui.mainClock.advanceTimeBy(500)
        val value = progressNode("continuous").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(0.5f + distance / width, value, 0.01f)
    }

    private fun progressNode(tag: String) = ui.onNode(
        (hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
        useUnmergedTree = true,
    )

    private fun show(glass: Boolean, rtl: Boolean = false) {
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                val materials = if (glass) iosMaterials().copy(control = MochiGlassDefaults.Regular) else MochiMaterials()
                MochiIosTheme(isDark = false, materials = materials) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        Sliders()
                    }
                }
            }
        }
        ui.mainClock.autoAdvance = false
        ui.mainClock.advanceTimeBy(1000)
    }

    @Composable
    private fun Sliders() {
        var regular by remember { mutableFloatStateOf(0.5f) }
        var step by remember { mutableIntStateOf(1) }
        var intensity by remember { mutableFloatStateOf(0.5f) }
        Column(Modifier.width(280.dp).background(Color.White)) {
            MochiSlider(regular, {
                regular = it
            }, Modifier.testTag("continuous"), colors = MochiSliderDefaults.colors(thumb = Color.Magenta))
            MochiStepSlider(step, {
                step = it
            }, 3, Modifier.testTag("discrete"), colors = MochiStepSliderDefaults.colors(thumb = Color.Magenta))
            MochiIntensitySlider(intensity, {
                intensity = it
            }, Modifier.testTag("intensity"), colors = MochiIntensitySliderDefaults.colors().copy(thumb = Color.Magenta))
        }
    }

    private fun solidThumbCoverage(tag: String): Float {
        val pixels = ui.onNodeWithTag(tag).captureToImage().toPixelMap()
        val cx = pixels.width / 2
        val cy = pixels.height / 2
        var matches = 0
        for (y in cy - 3..cy + 3) {
            for (x in cx - 3..cx + 3) {
                val color = pixels[x, y]
                if (color.red > 0.75f && color.blue > 0.75f && color.green < 0.25f) matches++
            }
        }
        return matches / 49f
    }
}
