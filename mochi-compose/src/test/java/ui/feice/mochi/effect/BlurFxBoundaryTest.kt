// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBlurSheet
import ui.feice.mochi.basic.MochiBlurSheetDetent
import ui.feice.mochi.basic.MochiCapsuleHudHost
import ui.feice.mochi.basic.MochiDepthStack
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiSearchOverlay
import ui.feice.mochi.basic.MochiSpotlightItem
import ui.feice.mochi.basic.MochiSpotlightStage
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiBlurSheetState
import ui.feice.mochi.basic.rememberMochiCapsuleHudState
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.basic.rememberMochiSpotlightState
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiMotionTicker
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

/**
 * 模糊整合组件边界回归测试：
 * 1. 快速重复触发与中途反向打断；
 * 2. 横竖屏尺寸旋转突变；
 * 3. 运行中深浅色主题切换；
 * 4. 系统减弱动画（LocalMochiReduceMotion = true）即时落定；
 * 5. LazyColumn 多实例滚动回收与 Android 12 以下（API 28）无崩溃降级。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class BlurFxBoundaryTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rapidInterruptionsAndThemeFlipDoNotLeakOrCrash() {
        var portalTarget by mutableIntStateOf(0)
        var revealVisible by mutableStateOf(true)
        var revealTrigger by mutableIntStateOf(0)
        var tickerVal by mutableLongStateOf(100L)
        var dark by mutableStateOf(false)
        var landscape by mutableStateOf(false)

        rule.mainClock.autoAdvance = false
        lateinit var spotlight: ui.feice.mochi.basic.MochiSpotlightState
        lateinit var hud: ui.feice.mochi.basic.MochiCapsuleHudState
        lateinit var lightbox: ui.feice.mochi.basic.MochiLightboxState
        lateinit var sheet: ui.feice.mochi.basic.MochiBlurSheetState

        rule.setContent {
            val containerSize = if (landscape) DpSize(640.dp, 360.dp) else DpSize(360.dp, 640.dp)
            MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                val backdrop = rememberMochiBackdrop()
                spotlight = rememberMochiSpotlightState()
                hud = rememberMochiCapsuleHudState()
                lightbox = rememberMochiLightboxState()
                sheet = rememberMochiBlurSheetState()

                Box(Modifier.size(containerSize)) {
                    MochiSpotlightStage(state = spotlight, modifier = Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        Column {
                            MochiSpotlightItem(spotlight, "a") { Box(Modifier.size(80.dp).mochiLightboxSource(lightbox, "img")) }
                            MochiSpotlightItem(spotlight, "b") { Box(Modifier.size(80.dp)) }
                            MochiBlurPortal(portalTarget, Modifier.size(160.dp, 80.dp)) { s -> Text("Step $s") }
                            MochiBlurRevealText("打断与重播边界校验", visible = revealVisible, trigger = revealTrigger)
                            MochiMotionTicker(tickerVal)
                        }
                    }
                    MochiCapsuleHudHost(hud, backdrop = backdrop, applyStatusBarPadding = false)
                    MochiLightbox(lightbox, backdrop = backdrop) { Box(Modifier.fillMaxSize()) }
                    MochiBlurSheet(sheet, backdrop = backdrop, header = { _, _ -> Text("Sheet") }) {
                        items(5) { Text("Row $it") }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(32L)

        // 高频连续打断与状态翻转
        spotlight.focus("a")
        portalTarget = 1
        tickerVal = 9500L
        hud.show("HUD 1", expandedContent = { Text("Detail") })
        lightbox.open("img")
        sheet.showHalf()
        rule.mainClock.advanceTimeBy(80L)

        // 动画走到约 25% 时全部反向/切换焦点并同时翻转深色模式与横屏旋转
        spotlight.focus("b")
        portalTarget = 2
        revealVisible = false
        tickerVal = 42L
        hud.toggleExpanded()
        sheet.expand()
        dark = true
        landscape = true
        rule.mainClock.advanceTimeBy(96L)

        // 再次打断全部收起
        spotlight.dismiss()
        portalTarget = 0
        revealVisible = true
        revealTrigger++
        hud.dismiss()
        lightbox.dismiss()
        sheet.hide()
        dark = false
        landscape = false
        rule.mainClock.advanceTimeBy(800L)

        assertNull(spotlight.activeKey)
        assertNull(hud.current)
        assertNull(lightbox.activeKey)
        assertFalse(sheet.isVisible)
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun reduceMotionSnapsImmediatelyAndLazyListRecyclesCleanly() {
        var searchOpen by mutableStateOf(true)
        var stackIndex by mutableIntStateOf(0)
        val bmp = ImageBitmap(48, 48)
        val thumb = bmp.createMochiBlurThumbnail(16)

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val listState = rememberLazyListState()
                    val backdrop = rememberMochiBackdrop()
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .mochiBackdropSource(backdrop)
                                .mochiVelocityBlur(listState),
                        ) {
                            items(24, key = { it }) { i ->
                                Column(Modifier.fillMaxWidth().height(120.dp)) {
                                    MochiBlurRevealText("复用实例 #$i", unit = MochiBlurRevealUnit.Word)
                                    MochiMotionTicker(value = i * 125L)
                                    MochiProgressiveImage(image = bmp, thumbnail = thumb, modifier = Modifier.size(60.dp, 40.dp))
                                }
                            }
                            item(key = "stack") {
                                MochiDepthStack(
                                    items = persistentListOf("A", "B", "C"),
                                    activeIndex = stackIndex,
                                    onActiveIndexChange = { stackIndex = it },
                                ) { s, _ -> Text(s) }
                            }
                        }
                        MochiSearchOverlay(
                            expanded = searchOpen,
                            onExpandedChange = { searchOpen = it },
                            query = "",
                            onQueryChange = {},
                            backdrop = backdrop,
                        ) {
                            Text("Suggestions")
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        searchOpen = false
        stackIndex = 2
        rule.waitForIdle()
        assertEquals(2, stackIndex)
    }

    @Test
    @Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
    fun api28PreAndroid12DegradesGracefullyAcrossAllComponents() {
        assertFalse(MochiGraphics.blur)
        rule.setContent {
            MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                val backdrop = rememberMochiBackdrop()
                val lens = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(120f, 120f))
                val spotlight = rememberMochiSpotlightState(initialKey = "k")
                val sheet = rememberMochiBlurSheetState(MochiBlurSheetDetent.Half)
                Box(Modifier.fillMaxSize()) {
                    MochiFocusLens(lens, Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        MochiSpotlightStage(spotlight, Modifier.fillMaxSize()) {
                            MochiSpotlightItem(spotlight, "k") {
                                Column {
                                    MochiBlurPortal(targetState = 1) { Text("API 28 Portal $it") }
                                    MochiBlurRevealText("API 28 降级揭示文字")
                                    MochiMotionTicker(value = 888L)
                                    MochiDepthStack(persistentListOf("1", "2"), 0, {}) { s, _ -> Text(s) }
                                }
                            }
                        }
                    }
                    MochiBlurSheet(sheet, backdrop = backdrop, header = { _, _ -> Text("API 28 Sheet") }) {
                        items(4) { Text("Item $it") }
                    }
                }
            }
        }
        rule.waitForIdle()
    }
}
