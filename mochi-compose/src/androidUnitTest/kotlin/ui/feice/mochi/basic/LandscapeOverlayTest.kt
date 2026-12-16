// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w900dp-h320dp-land-xhdpi")
class LandscapeOverlayTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun expandedSheetIsCenteredAndCapped() {
        lateinit var sheet: MochiSheetState
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().testTag("window"))
                    sheet = rememberMochiSheetState(listOf(MochiSheetDetent.Large))
                    MochiSheet(sheet) { Box(Modifier.fillMaxSize().testTag("body")) }
                }
            }
        }
        rule.runOnIdle { sheet.show() }
        val window = rule.onNodeWithTag("window").fetchSemanticsNode().boundsInWindow
        val body = rule.onNodeWithTag("body").fetchSemanticsNode().boundsInWindow
        assertEquals(with(rule.density) { 640.dp.toPx() }, body.width, 1f)
        assertTrue(body.left > window.left && body.right < window.right)
    }

    @Test
    fun dialogScrollsTheIconAndMessageWithoutLosingActions() {
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize())
                    MochiDialog(
                        visible = true,
                        onDismissRequest = {},
                        title = "选择相册",
                        icon = { Box(Modifier.size(64.dp).testTag("icon")) },
                        message = "说明".repeat(80),
                        actions = persistentListOf(MochiDialogAction("选择"), MochiDialogAction("取消")),
                    ) { Text("末行") }
                }
            }
        }
        val icon = rule.onNodeWithTag("icon").fetchSemanticsNode().boundsInWindow
        val title = rule.onNodeWithText("选择相册").fetchSemanticsNode().boundsInWindow
        assertTrue(icon.right < title.left)
        rule.onNodeWithText("末行").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("选择").assertIsDisplayed()
    }

    @Test
    fun overflowingActionsCanScrollAndStillReceiveClicks() {
        var selected = 0
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize())
                    MochiDialog(
                        visible = true,
                        onDismissRequest = {},
                        title = "移到相册",
                        actions = (1..7).map { i -> MochiDialogAction("相册 $i") { selected = i } }.toImmutableList(),
                    )
                }
            }
        }
        rule.onNodeWithText("相册 7").performScrollTo().assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(7, selected) }
    }
}
