// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.TabBarLink
import ui.feice.mochi.theme.MochiTheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w920dp-h860dp-land-mdpi")
class RailInteractionTest {
    @get:Rule val rule = createComposeRule()

    private fun frames(count: Int) {
        repeat(count) {
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }

    private val tabs = persistentListOf(
        MochiTabItem("One") {},
        MochiTabItem("Two") {},
        MochiTabItem("Three") {},
        MochiTabItem("Four") {},
    )

    @Test
    fun slidingFromAnotherCellCommitsOnceAtFractionalDensity() {
        var page by mutableIntStateOf(0)
        val commits = mutableListOf<Int>()
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalDensity provides Density(2.625f)) {
                    MochiNavigationRail(tabs, page, {
                        page = it
                        commits.add(it)
                    }, Modifier.height(300.dp).testTag("rail"))
                }
            }
        }
        rule.onNodeWithTag("rail").performTouchInput {
            swipe(Offset(centerX, centerY - 84f), Offset(centerX, centerY + 252f), 320)
        }
        rule.onNodeWithText("Four").assertIsSelected()
        rule.runOnIdle { assertEquals(listOf(3), commits) }
    }

    @Test
    fun disabledAndUnselectedRailDoNotPickFirstItem() {
        var page by mutableIntStateOf(-1)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiNavigationRail(tabs, page, { page = it }, Modifier.height(310.dp).testTag("rail"), enabled = false)
            }
        }
        rule.onNodeWithTag("rail").performTouchInput {
            swipe(Offset(centerX, centerY - 90f), Offset(centerX, centerY + 90f), 220)
        }
        rule.runOnIdle { assertEquals(-1, page) }
    }

    @Test
    fun resizeReversesBeforeSettlingAndRebuildKeepsTheSelectedPage() {
        var wide by mutableStateOf(false)
        val restore = StateRestorationTester(rule)
        restore.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTabScaffold(tabs, adaptiveNavigation = wide, modifier = Modifier.size(800.dp, 420.dp)) {
                    Box(Modifier.fillMaxSize().testTag("page$it"))
                }
            }
        }
        fun bodyWidth() = rule.onNodeWithTag("page0").fetchSemanticsNode().size.width
        val initial = bodyWidth()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { wide = true }
        frames(6)
        val middle = bodyWidth()
        assertTrue("initial=$initial middle=$middle", middle in (initial - 87) until initial)
        rule.runOnIdle { wide = false }
        frames(1)
        assertTrue(bodyWidth() < initial)
        rule.runOnIdle { wide = true }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(initial - 88, bodyWidth())
        rule.onNodeWithText("Three").performClick()
        rule.onNodeWithTag("page2").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { wide = false }
        frames(5)
        restore.emulateSavedInstanceStateRestore()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("page2").assertIsDisplayed()
        rule.runOnIdle { wide = true }
        rule.onNodeWithText("Three").assertIsSelected()
    }

    @Test
    fun dragCanInterruptThePreviousSelectionAndReleaseTheWarmupLayer() {
        var target by mutableIntStateOf(0)
        val link = TabBarLink(0)
        val pages = listOf(0, 1, 2)
        val commits = mutableListOf<Int>()
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTabPageTransition(
                    targetState = target,
                    pages = pages,
                    onPageChange = {
                        target = it
                        commits.add(it)
                    },
                    background = Color.Black,
                    modifier = Modifier.size(400.dp, 300.dp).testTag("host"),
                    link = link,
                    linkIndex = { it },
                ) { page ->
                    Box(Modifier.fillMaxSize().testTag("page$page"))
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { target = 1 }
        frames(6)
        rule.onNodeWithTag("page1").assertExists()
        rule.onNodeWithTag("host").performTouchInput {
            swipe(Offset(width * 0.92f, centerY), Offset(width * 0.08f, centerY), 210)
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(2), commits)
            assertEquals(2, link.started)
            assertEquals(-1, link.pending)
            assertTrue(link.swipe.isNaN())
        }
        rule.onNodeWithTag("page2").assertIsDisplayed()
        rule.onNodeWithTag("page1").assertIsNotDisplayed()
        rule.onNodeWithTag("page0").assertIsNotDisplayed()
    }

    @Test
    fun shrinkingTheTabListNeverCallsContentWithAStaleIndex() {
        var items by mutableStateOf(tabs)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTabScaffold(items, Modifier.size(800.dp, 400.dp)) { index ->
                    Box(Modifier.fillMaxSize().testTag(items[index].label))
                }
            }
        }
        rule.onNodeWithText("Four").performClick()
        rule.onNodeWithTag("Four").assertIsDisplayed()
        rule.runOnIdle { items = persistentListOf(tabs.first()) }
        rule.onNodeWithTag("One").assertIsDisplayed()
        rule.runOnIdle { items = persistentListOf() }
        rule.waitForIdle()
    }

    @Test
    fun railSupportsAllConfigurableModesRapidClicksAndMidFlightInterruption() {
        var selected by mutableIntStateOf(0)
        var style by mutableStateOf(MochiNavigationRailDefaults.Style)
        var indicator by mutableStateOf(MochiNavigationRailDefaults.Indicator)
        var solidSelected by mutableStateOf(MochiNavigationRailDefaults.SolidSelected)
        var behavior by mutableStateOf(MochiTabBarDefaults.behavior())

        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiNavigationRail(
                    items = tabs,
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    modifier = Modifier.height(360.dp).testTag("railModes"),
                    behavior = behavior,
                    style = style,
                    indicator = indicator,
                    solidSelected = solidSelected,
                    dividersAfter = setOf(1),
                )
            }
        }

        // 跨多项点击并在飞行中途打断改点另一项
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Four").performClick()
        frames(4)
        assertEquals(3, selected)
        rule.onNodeWithText("Two").performClick()
        frames(3)
        assertEquals(1, selected)
        rule.onNodeWithText("Three").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Three").assertIsSelected()
        assertEquals(2, selected)

        // 依次切换 Floating、Pill、非实心、仅选中文字与仅图标，验证状态与无障碍语义全程连贯
        rule.runOnIdle {
            style = MochiNavigationRailStyle.Floating
            indicator = MochiNavigationRailIndicator.Pill
            solidSelected = false
            behavior = MochiTabBarDefaults.behavior(selectedLabelOnly = true)
        }
        rule.waitForIdle()
        rule.onNodeWithText("Three").assertIsSelected()

        rule.runOnIdle {
            behavior = MochiTabBarDefaults.iconOnlyBehavior()
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("One")
            .assertContentDescriptionEquals("One")
            .performClick()
            .assertIsSelected()
        assertEquals(0, selected)
    }
}
