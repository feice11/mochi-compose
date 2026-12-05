// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.ClipboardManager
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule

class IntegrationGuideRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun aboutGuideShowsAndCopiesTheSameKotlinInEveryLanguage() {
        for (locale in DemoLocale.entries) {
            ui.runOnIdle { DemoLanguage.select(locale) }
            ui.activityRule.scenario.recreate()
            val about = ui.runOnIdle { tr("关于") }
            val guide = ui.runOnIdle { tr("应用接入指南") }
            val heading = ui.runOnIdle { tr("按下时的玻璃拇指") }
            val expand = ui.runOnIdle { tr("显示代码") }
            val copy = ui.runOnIdle { tr("复制代码") }
            val aboutButtons = ui.onAllNodes(hasContentDescription(about))
            val visibleAbout = aboutButtons.fetchSemanticsNodes().indices.first { aboutButtons[it].isDisplayed() }
            aboutButtons[visibleAbout].performClick()
            scrollTo(hasText(guide))
            ui.onNodeWithText(guide, useUnmergedTree = true).performTouchInput { click() }
            val show = "$expand · $heading"
            scrollTo(hasContentDescription(show))
            ui.onNodeWithContentDescription(show).assertIsDisplayed().performClick()
            val sample = ui.onNode(hasText("fun AudioSettingsApp()", substring = true), useUnmergedTree = true)
            val code = sample.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
            assertTrue(code.contains("MochiIosTheme(glass = true)"))
            val copyAction = "$copy · $heading"
            scrollTo(hasContentDescription(copyAction))
            ui.onNodeWithContentDescription(copyAction).performClick()
            ui.runOnIdle {
                val clipboard = ui.activity.getSystemService(ClipboardManager::class.java)
                val clip = requireNotNull(clipboard?.primaryClip)
                assertEquals(heading, clip.description.label.toString())
                assertEquals(code, clip.getItemAt(0).text.toString())
            }
        }
    }

    private fun scrollTo(target: SemanticsMatcher) {
        val lists = ui.onAllNodes(hasScrollToIndexAction())
        val visibleList = lists.fetchSemanticsNodes().indices.last { lists[it].isDisplayed() }
        lists[visibleList].performScrollToNode(target)
    }
}
