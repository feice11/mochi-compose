// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme

/** 转场途中连续点击：下层页不会把同一页推两次，返回按钮仍然能用。 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class NavRepeatedTapDesktopTest {
    private lateinit var nav: MochiNavigator

    private inner class Stage(card: Boolean = false) : AutoCloseable {
        private var time = 0L
        private val scene = ImageComposeScene(400, 800, Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme {
                    nav = rememberMochiNavigator("0")
                    MochiNavHost(nav) { route ->
                        val next = { nav.push("${route.toInt() + 1}", from = if (card) "card$route" else null) }
                        Box(Modifier.fillMaxSize().then(if (card) Modifier else Modifier.clickable(onClick = next))) {
                            if (card) {
                                Box(
                                    Modifier
                                        .offset(20.dp, 200.dp)
                                        .size(360.dp, 200.dp)
                                        .mochiNavSource("card$route", 20.dp, Color.White)
                                        .clickable(onClick = next),
                                )
                            }
                            MochiBackButton(Modifier.offset(16.dp, 16.dp))
                        }
                    }
                }
            }
        }

        fun frames(count: Int) = repeat(count) {
            Snapshot.sendApplyNotifications()
            time += 16
            scene.render(time * 1_000_000).close()
            // 侧推按墙上时间走
            Thread.sleep(4)
        }

        fun tap(x: Float, y: Float) {
            scene.sendPointerEvent(PointerEventType.Press, Offset(x, y), timeMillis = time, type = PointerType.Touch)
            scene.sendPointerEvent(PointerEventType.Release, Offset(x, y), timeMillis = time + 1, type = PointerType.Touch)
        }

        override fun close() = scene.close()
    }

    private fun assertNoRepeats(label: String) = assertEquals(label, nav.backStack.distinct(), nav.backStack)

    @Test
    fun tappingDuringAPushNeverOpensTheSamePageTwice() {
        for (x in listOf(40f, 200f, 340f)) {
            for (gap in listOf(1, 4, 8, 20)) {
                Stage().use { stage ->
                    stage.frames(20)
                    repeat(5) {
                        stage.tap(x, 300f)
                        stage.frames(gap)
                    }
                    assertNoRepeats("x=$x gap=$gap")
                }
            }
        }
    }

    @Test
    fun tappingACardWhileItExpandsOpensItOnce() {
        for (gap in listOf(1, 4, 8)) {
            Stage(card = true).use { stage ->
                stage.frames(20)
                repeat(4) {
                    stage.tap(200f, 300f)
                    stage.frames(gap)
                }
                assertNoRepeats("gap=$gap")
            }
        }
    }

    @Test
    fun theNewPageAcceptsTapsBeforeThePushEnds() {
        Stage().use { stage ->
            stage.frames(20)
            nav.durationScale = 4f
            stage.tap(340f, 300f)
            var waited = 0
            while (nav.backStack.size < 3 && waited++ < 200) {
                stage.frames(2)
                stage.tap(380f, 300f)
            }
            assertEquals(listOf("0", "1", "2"), nav.backStack.take(3))
            assertEquals(true, nav.isTransitioning)
        }
    }

    @Test
    fun backStillWorksRightAfterAPushStarts() {
        Stage().use { stage ->
            stage.frames(20)
            stage.tap(200f, 300f)
            stage.frames(200)
            assertEquals(listOf("0", "1"), nav.backStack)
            stage.tap(200f, 300f)
            stage.frames(3)
            assertEquals(listOf("0", "1", "2"), nav.backStack)
            stage.tap(38f, 38f)
            assertEquals(listOf("0", "1"), nav.backStack)
        }
    }

    @Test
    fun thePageBelowAcceptsTapsAgainAfterGoingBack() {
        Stage().use { stage ->
            stage.frames(20)
            stage.tap(200f, 300f)
            stage.frames(200)
            nav.pop()
            stage.frames(200)
            stage.tap(200f, 300f)
            assertEquals(listOf("0", "1"), nav.backStack)
        }
    }
}
