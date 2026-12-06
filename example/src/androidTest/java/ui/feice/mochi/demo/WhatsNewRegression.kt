// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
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
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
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
        ui.onNodeWithText("Airplane Mode").assertIsDisplayed()
        ui.onNodeWithText("Glass handles").assertDoesNotExist()
        back()
        ui.onNode(hasText(title) and hasClickAction()).assertIsDisplayed()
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
