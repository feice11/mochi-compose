// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@Serializable
private object TypedHomeKey

@Serializable
private data class TypedDetailKey(val id: Long)

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiTypedNavigatorTest {
    @get:Rule val rule = createComposeRule()

    private fun setContent(nav: (MochiTypedNavigator) -> Unit = {}) {
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val navigator = rememberMochiTypedNavigator(TypedHomeKey)
                nav(navigator)
                MochiTypedNavHost(
                    navigator,
                    fallback = { route -> Text("unavailable $route") },
                ) {
                    entry<TypedHomeKey> { Text("home") }
                    entry<TypedDetailKey> { key -> Text("detail ${key.id}") }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun pushPopAndPopToMapToTypedBackStack() {
        lateinit var nav: MochiTypedNavigator
        setContent { nav = it }

        rule.runOnIdle { assertEquals(listOf(TypedHomeKey), nav.backStack) }
        rule.onNodeWithText("home").assertIsDisplayed()

        rule.runOnIdle { nav.push(TypedDetailKey(1L)) }
        rule.waitForIdle()
        rule.runOnIdle { nav.push(TypedDetailKey(2L)) }
        rule.waitForIdle()

        rule.runOnIdle {
            assertEquals(listOf(TypedHomeKey, TypedDetailKey(1L), TypedDetailKey(2L)), nav.backStack)
            assertEquals(TypedDetailKey(2L), nav.current)
            assertTrue(nav.canPop)
        }
        rule.onNodeWithText("detail 2").assertIsDisplayed()

        rule.runOnIdle { assertTrue(nav.popTo(0)) }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(TypedHomeKey), nav.backStack)
            assertFalse(nav.canPop)
            assertFalse(nav.popTo(0))
        }
        rule.onNodeWithText("home").assertIsDisplayed()
    }

    @Test
    fun restoredStackDecodesBackToTypedKeys() {
        val restoration = StateRestorationTester(rule)
        var nav: MochiTypedNavigator? = null
        restoration.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val navigator = rememberMochiTypedNavigator(TypedHomeKey)
                nav = navigator
                MochiTypedNavHost(navigator) {
                    entry<TypedHomeKey> { Text("home") }
                    entry<TypedDetailKey> { key -> Text("detail ${key.id}") }
                }
            }
        }
        rule.runOnIdle { nav!!.push(TypedDetailKey(42L)) }
        rule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        rule.runOnIdle {
            assertEquals(listOf(TypedHomeKey, TypedDetailKey(42L)), nav!!.backStack)
            assertEquals(TypedDetailKey(42L), nav!!.current)
        }
        rule.onNodeWithText("detail 42").assertIsDisplayed()
    }

    @Test
    fun unregisteredStringRouteFallsBackAndDecodesToNull() {
        lateinit var nav: MochiTypedNavigator
        setContent { nav = it }

        rule.runOnIdle { nav.mochiNavigator.push("legacy/route") }
        rule.waitForIdle()

        rule.onNodeWithText("unavailable legacy/route").assertIsDisplayed()
        rule.runOnIdle {
            assertNull(nav.decodeRoute("legacy/route"))
            val route = nav.mochiNavigator.backStack.first()
            assertEquals(TypedHomeKey, nav.decodeRoute(route))
        }
    }
}
