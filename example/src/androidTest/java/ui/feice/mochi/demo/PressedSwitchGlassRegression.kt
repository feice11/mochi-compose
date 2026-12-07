// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import kotlin.math.roundToInt
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow

@SdkSuppress(minSdkVersion = 33)
class PressedSwitchGlassRegression {
    @get:Rule
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun heldThumbShowsTrackAndReleasedThumbBecomesWhite() {
        setSwitch(glass = true)
        val control = ui.onNodeWithTag("switch").assertIsOn()
        ui.mainClock.autoAdvance = false
        assertWhite(face(0.68f))
        control.performTouchInput { down(Offset(width * 0.68f, centerY)) }
        ui.mainClock.advanceTimeBy(500)
        val held = face(0.68f)
        assertTrue("Checked track is visible through the thumb: $held", held.green - held.red > 0.04f)
        control.performTouchInput { moveTo(Offset(width * 0.12f, centerY)) }
        ui.mainClock.advanceTimeBy(350)
        control.performTouchInput { up() }
        ui.mainClock.advanceTimeBy(900)
        control.assertIsOff()
        assertWhite(face(0.32f))
    }

    @Test
    fun darkSheetSwitchShowsOneGreenTrackThroughTheHeldLens() {
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                MochiIosTheme(isDark = true, glass = true) {
                    val state = rememberMochiSheetState(listOf(MochiSheetDetent.Large))
                    Box(Modifier.fillMaxSize().mochiSheetBackdrop(state).background(Color.Black))
                    LaunchedEffect(state) { state.show() }
                    MochiSheet(state) {
                        MochiListCard {
                            MochiListRow("Auto-Join", trailing = { MochiSwitch(true, {}, Modifier.testTag("auto-join")) })
                        }
                    }
                }
            }
        }
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        ui.mainClock.advanceTimeBy(1200)
        val control = ui.onNodeWithTag("auto-join", useUnmergedTree = true)
        control.performTouchInput { down(Offset(width * 0.68f, centerY)) }
        ui.mainClock.advanceTimeBy(700)
        val frame = pixels("auto-join")
        control.performTouchInput { up() }

        fun green(x: Int, y: Int): Float {
            val color = frame[x, y]
            return color.green - (color.red + color.blue) / 2f
        }
        val bandStrength = green(frame.width / 2, frame.height / 2)
        assertTrue("The track should show through the held thumb", bandStrength > 0.30f)
        val columns = (frame.width * 0.46f).toInt() until (frame.width * 0.69f).toInt()
        val transitionHeights = columns.map { x ->
            (0 until frame.height).count { y -> green(x, y) / bandStrength in 0.24f..0.82f }
        }.sorted()
        val median = transitionHeights[transitionHeights.size / 2]
        assertTrue("A duplicate green contour occupied $median of ${frame.height} pixels", median < frame.height * 0.12f)
    }

    @Test
    fun heldLensBendsBackdropBandsAtTheInnerRim() {
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                MochiIosTheme(isDark = false, glass = true) {
                    val backdrop = rememberMochiBackdrop()
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(96.dp).mochiBackdropSource(backdrop)) {
                            val stripe = 4.dp.roundToPx().coerceAtLeast(1)
                            for (x in 0 until size.width.roundToInt() step stripe) {
                                drawRect(
                                    color = if (x / stripe % 2 == 0) Color.Red else Color.Blue,
                                    topLeft = Offset(x.toFloat(), 0f),
                                    size = Size(stripe.toFloat(), size.height),
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.size(64.dp, 28.dp).testTag("bareBands"))
                            CompositionLocalProvider(
                                LocalMochiBackdrop provides backdrop,
                                LocalLayoutDirection provides LayoutDirection.Ltr,
                            ) {
                                MochiSwitch(
                                    checked = true,
                                    onCheckedChange = {},
                                    modifier = Modifier.testTag("switch"),
                                    colors = MochiSwitchDefaults.colors(checkedTrack = Color.Transparent, thumb = Color.White),
                                )
                            }
                        }
                    }
                }
            }
        }
        ui.waitForIdle()
        val reference = pixels("bareBands")
        val control = ui.onNodeWithTag("switch")
        ui.mainClock.autoAdvance = false
        control.performTouchInput { down(Offset(width * 0.68f, centerY)) }
        ui.mainClock.advanceTimeBy(700)
        val held = pixels("switch")
        control.performTouchInput { up() }
        ui.mainClock.advanceTimeBy(900)

        var unchangedOutside = 0
        var outside = 0
        var redToBlue = 0
        var blueToRed = 0
        var rim = 0
        for (y in 0 until held.height) {
            val relativeY = (y + 0.5f) / held.height
            for (x in 0 until held.width) {
                val relativeX = (x + 0.5f) / held.width
                val before = band(reference[x, y])
                val after = band(held[x, y])
                if (relativeX in 0.02f..0.10f && relativeY in 0.25f..0.75f) {
                    outside++
                    if (before != 0 && before == after) unchangedOutside++
                }
                if (relativeX in 0.18f..0.39f && relativeY in 0.08f..0.92f) {
                    rim++
                    if (before == 1 && after == -1) redToBlue++
                    if (before == -1 && after == 1) blueToRed++
                }
            }
        }
        assertTrue("Uncovered bands moved: $unchangedOutside of $outside unchanged", outside > 0 && unchangedOutside >= 0.95f * outside)
        assertTrue(
            "No opposing band displacements at the curved rim: $redToBlue red to blue, $blueToRed blue to red in $rim pixels",
            redToBlue > 0 && blueToRed > 0 && redToBlue + blueToRed > 0.03f * rim,
        )
    }

    private fun band(color: Color): Int = when {
        color.red - color.blue > 0.18f -> 1
        color.blue - color.red > 0.18f -> -1
        else -> 0
    }

    @Test
    fun fastThumbDragCommitsAtReleaseInBothDirections() {
        setSwitch(glass = true)
        val control = ui.onNodeWithTag("switch").assertIsOn()
        ui.mainClock.autoAdvance = false
        fun dragThumb(from: Float, to: Float) {
            control.performTouchInput {
                down(Offset(width * from, centerY))
                moveTo(Offset(width * to, centerY), delayMillis = 1L)
                up()
            }
            ui.mainClock.advanceTimeBy(900)
        }
        dragThumb(0.68f, 0.32f)
        control.assertIsOff()
        dragThumb(0.32f, 0.68f)
        control.assertIsOn()
    }

    @Test
    fun disablingGlassKeepsOpaqueThumbWhileHeld() {
        setSwitch(glass = false)
        ui.mainClock.autoAdvance = false
        val control = ui.onNodeWithTag("switch")
        control.performTouchInput { down(Offset(width * 0.68f, centerY)) }
        ui.mainClock.advanceTimeBy(500)
        assertWhite(face(0.68f))
        control.performTouchInput { up() }
        ui.mainClock.advanceTimeBy(900)
        control.assertIsOff()
    }

    private fun setSwitch(glass: Boolean) {
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                MochiIosTheme(isDark = false, glass = glass) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        var checked by remember { mutableStateOf(true) }
                        MochiSwitch(checked, { checked = it }, Modifier.testTag("switch"))
                    }
                }
            }
        }
        ui.waitForIdle()
    }

    private fun pixels(tag: String): PixelMap = ui.onNodeWithTag(tag, useUnmergedTree = true).captureToImage().toPixelMap()

    private fun face(x: Float): Color {
        val pixels = pixels("switch")
        return pixels[(pixels.width * x).toInt(), pixels.height / 2]
    }

    private fun assertWhite(color: Color) {
        assertTrue("Expected an opaque white thumb, got $color", minOf(color.red, color.green, color.blue) > 0.9f)
    }
}
