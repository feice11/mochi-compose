// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ui.feice.mochi.basic.MochiGlassSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.ios.MochiIosTheme

@SdkSuppress(minSdkVersion = 33)
class GlassSegmentedRegression {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private val labels = persistentListOf("MIDDLE", "WINDOW", "OTHER")
    private var refraction by mutableFloatStateOf(0f)

    @Test
    fun refractionMovesGlyphsInsideTheHeldLens() {
        val selector = show()
        selector.performTouchInput { down(Offset(width / 6f, centerY)) }
        settle()
        selector.performTouchInput { moveTo(Offset(width * 0.325f, centerY)) }
        settle()
        val flat = pixels(selector)
        ui.runOnIdle { refraction = 22f }
        settle()
        val bent = pixels(selector)
        selector.performTouchInput { up() }
        settle()

        var uncovered = 0
        var covered = 0
        var ink = 0
        var movedOutsideLens = 0
        for (y in flat.height / 4 until flat.height * 3 / 4) {
            for (x in 0 until flat.width) {
                val before = isLabel(flat[x, y])
                val after = isLabel(bent[x, y])
                if (x >= flat.width * 2 / 3) {
                    if (before != after) movedOutsideLens++
                } else {
                    if (before) ink++
                    if (before && !after) uncovered++
                    if (!before && after) covered++
                }
            }
        }
        assertTrue("Missing label ink in the two inner segments", ink > flat.width / 4)
        val minimum = (ink / 40).coerceAtLeast(3)
        assertTrue("Expected displaced glyph edges, old=$uncovered new=$covered ink=$ink", uncovered >= minimum && covered >= minimum)
        assertTrue("Refraction changed the uncovered third label: $movedOutsideLens pixels", movedOutsideLens <= minimum)
    }

    @Test
    fun selectedThumbClearsOnPressAndRestoresOnRelease() {
        val selector = show(pressScale = 1.3f)
        val restImage = pixels(selector)
        val rest = selectedFill(restImage)
        selector.performTouchInput { down(Offset(width / 6f, centerY)) }
        settle()
        val heldImage = pixels(selector)
        val held = selectedFill(heldImage)
        selector.performTouchInput { up() }
        settle()
        val released = selectedFill(pixels(selector))
        val restLabel = firstLabelWidth(restImage)
        val heldLabel = firstLabelWidth(heldImage)
        assertTrue("The 1.3× lens should magnify the held label: $restLabel to $heldLabel", restLabel > 0 && heldLabel > restLabel * 1.12f)
        assertTrue("Expected the solid selected thumb at rest", rest > 10)
        assertTrue("The solid thumb remained over the held lens: $held / $rest", held < rest / 5)
        assertTrue("Released thumb did not restore: $released / $rest", released >= rest * 0.9f)
    }

    @Test
    fun nonGlassMaterialKeepsTheSolidThumb() {
        val selector = show(glass = false)
        val rest = selectedFill(pixels(selector))
        selector.performTouchInput { down(Offset(width / 6f, centerY)) }
        settle()
        val held = selectedFill(pixels(selector))
        selector.performTouchInput { up() }
        settle()
        assertTrue("The solid fallback disappeared while held: $held / $rest", rest > 10 && held >= rest * 0.8f)
    }

    @Test
    fun rtlDragCommitsTheLogicalLastSegmentOnRelease() {
        val selector = show(rtl = true, pressScale = 1.5f)
        selector.performTouchInput { down(Offset(width * 5f / 6f, centerY)) }
        settle()
        assertOuterEdgesClear(selector)
        val announced = ui.onNodeWithText(labels.first()).fetchSemanticsNode().config[SemanticsProperties.Text]
        assertEquals(listOf(labels.first()), announced.map { it.text })
        selector.performTouchInput { moveTo(Offset(width / 2f, centerY)) }
        settle()
        selector.performTouchInput { moveTo(Offset(width / 6f, centerY)) }
        settle()
        selector.performTouchInput { up() }
        settle()
        ui.onNodeWithText(labels.last()).assertIsSelected()
        assertEquals(1, selections)
        selector.performTouchInput { down(Offset(width / 6f, centerY)) }
        settle()
        assertOuterEdgesClear(selector)
        selector.performTouchInput { up() }
        settle()
    }

    private fun assertOuterEdgesClear(selector: SemanticsNodeInteraction) {
        val scene = ui.onNodeWithTag("scene")
        val origin = scene.fetchSemanticsNode().boundsInWindow.topLeft
        val frame = selector.fetchSemanticsNode().boundsInWindow.translate(-origin)
        val image = pixels(scene)
        val allowance = with(ui.density) { 2.dp.roundToPx() }
        var escaped = 0
        for (y in frame.top.toInt() until frame.bottom.toInt()) {
            for (x in 0 until image.width) {
                if (x >= frame.left - allowance && x < frame.right + allowance) continue
                val color = image[x, y]
                if (maxOf(color.red, color.green, color.blue) > 0.065f) escaped++
            }
        }
        assertEquals("The 150% selection extended past the track", 0, escaped)
    }

    private var selections = 0

    private fun show(glass: Boolean = true, rtl: Boolean = false, pressScale: Float = 1f): SemanticsNodeInteraction {
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                var selection by remember { mutableIntStateOf(0) }
                MochiIosTheme(isDark = true, glass = glass) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        Box(Modifier.fillMaxSize().testTag("scene").background(Color.Black), contentAlignment = Alignment.Center) {
                            MochiGlassSegmentedControl(
                                selectedIndex = selection,
                                onSelect = {
                                    selection = it
                                    selections++
                                },
                                items = labels,
                                modifier = Modifier.width(240.dp).testTag("selector"),
                                colors = MochiSegmentedDefaults.colors(
                                    track = Color(0xff171717),
                                    thumb = Color.Magenta,
                                    content = Color.Green,
                                    selectedContent = Color.Green,
                                ),
                                behavior = MochiSegmentedDefaults.behavior(pressScale = pressScale),
                                refraction = refraction.dp,
                            )
                        }
                    }
                }
            }
        }
        ui.mainClock.autoAdvance = false
        settle()
        return ui.onNodeWithTag("selector")
    }

    private fun settle() {
        ui.mainClock.advanceTimeBy(900)
        ui.waitForIdle()
    }

    private fun pixels(node: SemanticsNodeInteraction): PixelMap = node.captureToImage().toPixelMap()

    private fun isLabel(color: Color): Boolean = color.green - color.red > 0.25f && color.green - color.blue > 0.25f

    private fun firstLabelWidth(image: PixelMap): Int {
        val columns = (0 until image.width / 3).filter { x ->
            (image.height / 4 until image.height * 3 / 4).any { y -> isLabel(image[x, y]) }
        }
        return if (columns.isEmpty()) 0 else columns.last() - columns.first() + 1
    }

    private fun selectedFill(image: PixelMap): Int {
        var count = 0
        for (x in image.width / 16 until image.width / 4) {
            for (y in image.height / 4 until image.height * 3 / 4) {
                val color = image[x, y]
                if (color.red - color.green > 0.35f && color.blue - color.green > 0.35f) count++
            }
        }
        return count
    }
}
