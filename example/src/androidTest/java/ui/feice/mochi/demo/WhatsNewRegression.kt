// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import ui.feice.mochi.demo.catalog.catalogSearchTitle

@RunWith(AndroidJUnit4::class)
class WhatsNewRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English, listView = true)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun dismissFromSearchAndOpenTheSwitchDemoFromAbout() {
        val title = ui.runOnIdle { tr("更新内容") }
        openFromSearch("Novedades")
        val header = ui.onNode(hasText(title) and !hasClickAction())
        val glassHandles = hasText("Glass handles") and hasClickAction()
        val code = hasText("MochiIosTheme(glass = true)", substring = true)
        header.assertIsDisplayed()
        scrollToSheetItem(glassHandles)
        ui.onNode(glassHandles).assertIsDisplayed()
        scrollToSheetItem(hasText("Developer note"))
        ui.onNodeWithText("Developer note").assertIsDisplayed()
        scrollToSheetItem(code)
        ui.onNode(code).assertIsDisplayed()
        header.assertIsDisplayed()
        back()
        header.assertDoesNotExist()
        ui.onNode(hasSetTextAction() and hasText("Novedades")).assertIsDisplayed()
        back()
        ui.onNodeWithContentDescription("About").performClick()
        settle()
        ui.onNode(hasText(title) and hasClickAction()).performClick()
        settle()
        scrollToSheetItem(glassHandles)
        ui.onNode(glassHandles).assertIsDisplayed().performClick()
        settle()
        assertPainted(ui.onNodeWithText("Airplane Mode"))
        ui.onNodeWithText("Glass handles").assertDoesNotExist()
        back()
        ui.onNode(hasText(title) and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun fullUpdateSheetScalesTheAboutPageThenRestoresIt() {
        ui.onNodeWithContentDescription("About").performClick()
        settle()
        val title = ui.runOnIdle { tr("更新内容") }
        val trigger = hasText(title) and hasClickAction()
        scrollToSheetItem(trigger)
        val row = ui.onNode(trigger)
        val before = row.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        row.performClick()
        settle()
        assertPainted(ui.onNode(hasText(title) and !hasClickAction()))
        val expanded = row.fetchSemanticsNode().boundsInRoot
        assertEquals(before.width * 0.93f, expanded.width, 2f)
        assertEquals(before.center.x, expanded.center.x, 2f)
        ui.onNodeWithText("Done", useUnmergedTree = true).performTouchInput { click() }
        settle()
        assertPainted(row)
        val restored = row.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(before.width, restored.width, 2f)
        assertEquals(before.top, restored.top, 2f)
    }

    @Test
    fun reopeningDuringDismissalDoesNotOpenThePreviousSelection() {
        ui.onNodeWithContentDescription("About").performClick()
        settle()
        val title = ui.runOnIdle { tr("更新内容") }
        val row = ui.onNode(hasText(title) and hasClickAction())
        row.performClick()
        settle()
        ui.mainClock.autoAdvance = false
        val example = ui.onNode(hasText("Button group playground") and hasClickAction())
        example.performClick()
        ui.mainClock.advanceTimeByFrame()
        ui.waitForIdle()
        row.performSemanticsAction(SemanticsActions.OnClick)
        settle()
        ui.onNodeWithText("Done", useUnmergedTree = true).performTouchInput { click() }
        settle()
        ui.onNodeWithText("New Note").assertDoesNotExist()
        assertPainted(row)
        back()
        ui.onNodeWithContentDescription("About").assertIsDisplayed()
    }

    @Test
    fun glassButtonPagePaintsAfterReopeningUpdates() {
        val prefs = ui.activity.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        val overrides = mapOf(
            "style" to "Ios",
            "nothingMode" to "Light",
            "iosGlass" to true,
            "iosFrostedGlass" to false,
            "mochiSerif" to true,
            "floatingControlsOnly" to true,
            "scrollEdgeEnabled" to true,
        )
        val previous = prefs.all.filterKeys { it in overrides }
        fun set(values: Map<String, *>) {
            with(prefs.edit()) {
                for (key in overrides.keys) {
                    when (val value = values[key]) {
                        is String -> putString(key, value)
                        is Boolean -> putBoolean(key, value)
                        null -> remove(key)
                    }
                }
                commit()
            }
        }
        try {
            set(overrides)
            ui.activityRule.scenario.recreate()
            ui.onNodeWithContentDescription("About").performClick()
            settle()
            val updates = ui.onNode(hasText(ui.runOnIdle { tr("更新内容") }) and hasClickAction())
            updates.performClick()
            settle()
            ui.onNodeWithText("Done", useUnmergedTree = true).performTouchInput { click() }
            settle()
            updates.performClick()
            settle()
            ui.onNode(hasText("Button group playground") and hasClickAction()).performClick()
            settle()
            assertPainted(ui.onNodeWithText("New Note", useUnmergedTree = true))
            back()
            assertPainted(updates)
        } finally {
            set(previous)
        }
    }

    @Test
    fun spanishAndChineseFindLocalizedUpdatesWithAnEnglishQuery() {
        for ((locale, title) in listOf(DemoLocale.Spanish to "Novedades", DemoLocale.Chinese to "更新内容")) {
            ui.runOnIdle { DemoLanguage.select(locale) }
            ui.activityRule.scenario.recreate()
            openFromSearch("release notes")
            val sheetHeader = ui.onNode(hasText(title) and !hasClickAction(), useUnmergedTree = false)
            sheetHeader.assertIsDisplayed()
            back()
            back()
        }
    }

    // Hidden page layers can keep their semantics after the window has gone blank.
    private fun assertPainted(node: SemanticsNodeInteraction) {
        val visible = node.assertIsDisplayed()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val bounds = visible.fetchSemanticsNode().boundsInWindow
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(), bounds.right.roundToInt(), bounds.bottom.roundToInt())
        val image = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        try {
            val result = AtomicInteger(-1)
            ui.runOnIdle { PixelCopy.request(ui.activity.window, region, image, result::set, Handler(Looper.getMainLooper())) }
            ui.waitUntil(timeoutMillis = 5_000) { result.get() >= 0 }
            assertEquals(PixelCopy.SUCCESS, result.get())
            var darkest = 1f
            var lightest = 0f
            for (y in 0 until image.height) {
                for (x in 0 until image.width) {
                    val light = Color.luminance(image.getPixel(x, y))
                    darkest = minOf(darkest, light)
                    lightest = maxOf(lightest, light)
                }
            }
            assertTrue("The visible title or row must paint text against its background", lightest - darkest > 0.15f)
        } finally {
            image.recycle()
        }
    }

    private fun scrollToSheetItem(target: SemanticsMatcher) {
        val lists = ui.onAllNodes(hasScrollToIndexAction())
        val sheetList = lists.fetchSemanticsNodes().indices.last { lists[it].isDisplayed() }
        lists[sheetList].performScrollToNode(target)
    }

    private fun openFromSearch(query: String) {
        val search = ui.runOnIdle { catalogSearchTitle() }
        val about = ui.runOnIdle { tr("关于") }
        val title = ui.runOnIdle { tr("更新内容") }
        ui.onNodeWithContentDescription(search).performClick()
        settle()
        ui.onNode(hasSetTextAction()).performTextReplacement(query)
        ui.onNode(hasText(title) and hasText(about) and hasClickAction()).performClick()
        settle()
    }

    private fun back() {
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    private fun settle() = ui.mainClock.advanceTimeBy(1_500)
}
