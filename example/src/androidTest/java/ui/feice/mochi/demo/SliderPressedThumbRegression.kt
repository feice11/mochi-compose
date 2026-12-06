// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials

@SdkSuppress(minSdkVersion = 33)
class SliderPressedThumbRegression {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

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
        val travel = width - with(ui.density) { MochiSliderDefaults.ThumbWidth.toPx() }
        val distance = width * 0.12f
        control.performTouchInput {
            down(center)
            moveTo(center + Offset(distance, 0f))
            up()
        }
        ui.mainClock.advanceTimeBy(500)
        val value = progressNode("continuous").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals(0.5f + distance / travel, value, 0.01f)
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
