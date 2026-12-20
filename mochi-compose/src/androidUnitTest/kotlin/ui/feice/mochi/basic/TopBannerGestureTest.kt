// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
class TopBannerGestureTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun upwardSwipeDoesNotDragAndRetractsWithEntrySpringBeforeRelease() {
        val gesture = TopBannerGesture()
        val opening = MochiSpringState(0f)
        val closing = MochiSpringState(1f)
        var dismissals = 0
        rule.setContent {
            val scope = rememberCoroutineScope()
            Box(
                Modifier.fillMaxSize().testTag("surface").pointerInput(Unit) {
                    gesture.detect(
                        input = this,
                        scope = scope,
                        id = 1L,
                        reduceMotion = false,
                        glow = null,
                        pressScale = 1.04f,
                        pullLimit = 14.dp,
                        translationY = { 0f },
                        onTap = { error("Swipe must not tap") },
                        onDismiss = {
                            dismissals++
                            scope.launch { opening.animateTo(1f, TopBannerEnterSpring) }
                            scope.launch { gesture.retract(1L, closing) }
                        },
                    )
                },
            )
        }
        val surface = rule.onNodeWithTag("surface")
        rule.mainClock.autoAdvance = false
        surface.performTouchInput {
            down(center)
            moveBy(Offset(0f, -2f))
        }
        rule.mainClock.advanceTimeBy(32L)
        rule.runOnIdle {
            assertEquals(0, dismissals)
            assertEquals(0f, gesture.drag.value, 0f)
        }
        surface.performTouchInput { moveBy(Offset(0f, -20f)) }
        repeat(16) {
            rule.mainClock.advanceTimeByFrame()
            rule.runOnIdle {
                assertEquals(1, dismissals)
                assertEquals(0f, gesture.drag.value, 0f)
                assertEquals(1f - opening.value, closing.value, 0.001f)
            }
        }
        assertTrue(closing.value < 0.5f)
        surface.performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { assertEquals(1, dismissals) }
    }

    @Test
    fun notificationDismissesWhileFingerIsDownWithoutOpeningAction() {
        lateinit var state: MochiNotificationState
        var clicks = 0
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    state = rememberMochiNotificationState()
                    MochiNotificationHost(state)
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { state.show("Banner", message = "New message", durationMillis = 60_000L, onClick = { clicks++ }) }
        repeat(30) {
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()
        }
        rule.runOnIdle { assertTrue(state.isVisible) }
        val banner = rule.onNode(hasClickAction())
        banner.performTouchInput {
            down(center)
            moveBy(Offset(0f, -20f))
        }
        rule.runOnIdle {
            assertFalse(state.isVisible)
            assertEquals(0, clicks)
        }
        banner.performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.mainClock.advanceTimeBy(1200L)
        banner.assertDoesNotExist()
    }

    @Test
    fun toastKeepsDownwardPullAndTapAndDismissesOnSwipe() {
        lateinit var state: MochiToastState
        var clicks = 0
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                state = rememberMochiToastState()
                MochiToastHost(state)
            }
        }
        fun show() {
            rule.runOnIdle { state.show("Toast", durationMillis = 60_000L, onClick = { clicks++ }) }
            rule.mainClock.advanceTimeBy(1200L)
        }
        show()
        val toast = rule.onNodeWithText("Toast")
        toast.performTouchInput {
            down(center)
            moveBy(Offset(0f, 30f))
            up()
        }
        rule.mainClock.advanceTimeBy(1000L)
        rule.runOnIdle {
            assertTrue(state.current != null)
            assertEquals(0, clicks)
        }
        toast.performTouchInput {
            down(center)
            up()
        }
        rule.mainClock.advanceTimeBy(1000L)
        toast.assertDoesNotExist()
        assertEquals(1, clicks)
        show()
        toast.performTouchInput {
            down(center)
            moveBy(Offset(0f, -20f))
            up()
        }
        rule.mainClock.advanceTimeBy(1200L)
        toast.assertDoesNotExist()
        assertEquals(1, clicks)
    }
}
