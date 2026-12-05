// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DemoLocalizationRegression {
    @get:Rule(order = 0)
    val language: TestRule = DemoLocaleRule(DemoLocale.English)

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun spanishAndEnglishDictionariesCoverTheSameKeys() {
        val groups = mapOf(
            "core" to (demoStringsCore to spanishStringsCore),
            "controls" to (demoStringsControls to spanishStringsControls),
            "effects" to (demoStringsEffects to spanishStringsEffects),
            "lists" to (demoStringsLists to spanishStringsLists),
            "navigation" to (demoStringsNavigation to spanishStringsNavigation),
            "inputs" to (demoStringsInputs to spanishStringsInputs),
            "about" to (demoStringsAbout to spanishStringsAbout),
            "additions" to (demoStringsAdditions to spanishStringsAdditions),
        )
        for ((group, dictionaries) in groups) {
            assertEquals(group, dictionaries.first.keys, dictionaries.second.keys)
        }
    }

    @Test
    fun themeSelectionChangesTheCatalogAndSurvivesRecreation() {
        switchLanguage("Theme", "Español", "Componentes", DemoLocale.Spanish)
        switchLanguage("Tema", "简体中文", "组件", DemoLocale.Chinese)
        switchLanguage("主题", "English", "Components", DemoLocale.English)
    }

    @Test
    fun upgradeRetainsThePreviouslySelectedEnglishOrChinesePreference() {
        val settings = ui.activity.getSharedPreferences("demo_language", Context.MODE_PRIVATE)
        for ((wasEnglish, components) in listOf(false to "组件", true to "Components")) {
            settings.edit().remove("language").putBoolean("english", wasEnglish).commit()
            ui.activityRule.scenario.recreate()
            ui.onNodeWithContentDescription(components).assertIsDisplayed()
        }
    }

    private fun switchLanguage(theme: String, choice: String, components: String, expected: DemoLocale) {
        ui.onNodeWithContentDescription(theme).performClick()
        ui.onNode(hasText(choice) and hasClickAction()).performClick()
        ui.waitUntil(8_000) { ui.onAllNodes(hasContentDescription(components)).fetchSemanticsNodes().isNotEmpty() }
        ui.activityRule.scenario.recreate()
        ui.onNodeWithContentDescription(components).assertIsDisplayed()
        ui.runOnIdle { assertEquals(expected, DemoLanguage.locale) }
    }

    @Test
    fun toolbarSearchAndKeyboardActionUseTheSelectedLanguage() {
        for ((locale, search, done) in listOf(
            Triple(DemoLocale.English, "Search", "Done"),
            Triple(DemoLocale.Spanish, "Buscar", "Listo"),
            Triple(DemoLocale.Chinese, "搜索", "完成"),
        )) {
            openComponent(locale, "工具栏")
            scrollTo(search)
            ui.onNodeWithText(search, useUnmergedTree = true).assertIsDisplayed().performTouchInput { click() }
            val action = hasText(done) and hasClickAction()
            ui.waitUntil(8_000) { ui.onAllNodes(action).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(action).assertIsDisplayed().performClick()
            ui.waitUntil(8_000) { ui.onAllNodes(action).fetchSemanticsNodes().isEmpty() }
            returnToCatalog()
        }
    }

    @Test
    fun listDisclosureAndItsNestedRowsUseTheSelectedLanguage() {
        for ((locale, display, light) in listOf(
            Triple(DemoLocale.English, "Display & Brightness", "Light"),
            Triple(DemoLocale.Spanish, "Pantalla y brillo", "Claro"),
            Triple(DemoLocale.Chinese, "显示与亮度", "浅色"),
        )) {
            openComponent(locale, "列表")
            scrollTo(display)
            ui.onNode(hasText(display) and hasClickAction()).performClick()
            scrollTo(light)
            ui.onNodeWithText(light).assertIsDisplayed()
            returnToCatalog()
        }
    }

    @Test
    fun tintedButtonLabelFitsOnOneLine() {
        val labels = listOf(
            DemoLocale.English to "Tinted",
            DemoLocale.Spanish to "Tintado",
            DemoLocale.Chinese to "玻璃填充",
        )
        for ((locale, label) in labels) {
            openComponent(locale, "按钮")
            scrollTo(label)
            val layouts = mutableListOf<TextLayoutResult>()
            val text = ui.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
            text.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals(label, 1, layout.lineCount)
            assertFalse(label, layout.hasVisualOverflow || layout.isLineEllipsized(0))
            returnToCatalog()
        }
    }

    private fun openComponent(locale: DemoLocale, chineseTitle: String) {
        ui.runOnIdle { DemoLanguage.select(locale) }
        ui.activityRule.scenario.recreate()
        val title = ui.runOnIdle { tr(chineseTitle) }
        scrollTo(title)
        ui.onNode(hasText(title) and hasClickAction()).performClick()
    }

    private fun returnToCatalog() {
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithContentDescription(ui.runOnIdle { tr("组件") }).assertIsDisplayed()
    }

    private fun scrollTo(label: String) {
        val verticalList = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)
        ui.onAllNodes(verticalList).onFirst().performScrollToNode(hasText(label))
    }
}
