// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.filters.SdkSuppress
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.pages.ToolbarPage
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator

@SdkSuppress(minSdkVersion = 33)
class ToolbarMenuHandoffRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun dismissalKeepsTheFloatingToolbarGlyphAndGlassVisible() {
        val toolbar = catalog.single { it.id == "toolbar" }
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                MochiIosTheme(isDark = false, glass = true) {
                    MochiNavHost(rememberMochiNavigator("toolbar")) { ToolbarPage(toolbar) }
                }
            }
        }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("More"))
        val more = ui.onNodeWithContentDescription("More")
        val resting = sample(more)
        assertTrue("The source toolbar must have arrow ink", resting.ink > 0)
        repeat(2) { cycle ->
            more.performSemanticsAction(SemanticsActions.OnClick)
            ui.onNodeWithText("Rename").assertExists()
            ui.mainClock.autoAdvance = false
            ui.mainClock.advanceTimeBy(1_200)
            if (cycle == 0) {
                ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            } else {
                ui.onNodeWithContentDescription("Close menu").performSemanticsAction(SemanticsActions.OnClick)
            }
            val recent = ArrayDeque<Frame>()
            var ended = false
            for (frame in 0 until 90) {
                ui.mainClock.advanceTimeByFrame()
                recent.addLast(sample(more))
                if (recent.size > 3) recent.removeFirst()
                if (ui.onAllNodesWithText("Rename").fetchSemanticsNodes().isEmpty()) {
                    ended = true
                    break
                }
            }
            assertTrue("The toolbar menu must finish closing", ended)
            repeat(2) {
                ui.mainClock.advanceTimeByFrame()
                recent.addLast(sample(more))
            }
            recent.forEach { actual ->
                assertTrue("The arrow disappeared at handoff: $resting → $actual", actual.ink >= resting.ink * 0.6f)
                assertTrue("The glass flashed at handoff: $resting → $actual", abs(actual.light - resting.light) < 0.12f)
            }
            ui.mainClock.autoAdvance = true
        }
    }

    private data class Frame(val ink: Int, val light: Float)

    private fun sample(trigger: SemanticsNodeInteraction): Frame {
        val image = trigger.captureToImage().toPixelMap()
        var ink = 0
        var light = 0f
        var count = 0
        for (y in image.height / 6 until image.height * 5 / 6) {
            for (x in image.width / 6 until image.width * 5 / 6) {
                val color = image[x, y]
                if (maxOf(color.red, color.green, color.blue) < 0.2f) ink++
                light += (color.red + color.green + color.blue) / 3f
                count++
            }
        }
        return Frame(ink, light / count)
    }
}
