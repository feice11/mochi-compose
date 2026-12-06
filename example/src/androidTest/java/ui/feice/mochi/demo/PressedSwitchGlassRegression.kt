// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.filters.SdkSuppress
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.ios.MochiIosTheme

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
        val track = face(0.09f)
        assertTrue("Checked track is visible through the thumb: $held", held.green - held.red > 0.04f)
        assertTrue("A lens is drawn over the track: $held vs $track", abs(held.red - track.red) + abs(held.blue - track.blue) > 0.025f)
        control.performTouchInput { moveTo(Offset(width * 0.12f, centerY)) }
        ui.mainClock.advanceTimeBy(350)
        control.performTouchInput { up() }
        ui.mainClock.advanceTimeBy(900)
        control.assertIsOff()
        assertWhite(face(0.32f))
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

    private fun face(x: Float): Color {
        val pixels = ui.onNodeWithTag("switch").captureToImage().toPixelMap()
        return pixels[(pixels.width * x).toInt(), pixels.height / 2]
    }

    private fun assertWhite(color: Color) {
        assertTrue("Expected an opaque white thumb, got $color", minOf(color.red, color.green, color.blue) > 0.9f)
    }
}
