// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class MochiNavigationRailDesktopTest {
    @Test
    fun dockedRailTopAlignsIntegratesCanvasSupportsGroupDividersFooterAndFloatingFallback() {
        var selected by mutableIntStateOf(0)
        var footerClicks by mutableIntStateOf(0)
        var style by mutableStateOf(MochiNavigationRailStyle.Docked)
        val itemCentersY = FloatArray(4)
        var footerBounds = androidx.compose.ui.geometry.Rect.Zero
        val canvasColor = Color(0xFFF2F2F7)

        val destinations = persistentListOf(
            MochiTabItem("游戏") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[0] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("整合包") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[1] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("模组") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[2] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
            MochiTabItem("存档") { tint ->
                Box(
                    Modifier
                        .size(20.dp)
                        .onGloballyPositioned { itemCentersY[3] = it.boundsInRoot().center.y }
                        .background(tint, CircleShape),
                )
            },
        )
        val settingsItem = MochiTabItem("设置") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) }

        val scene = ImageComposeScene(width = 720, height = 540, density = Density(1f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Row(Modifier.fillMaxSize().background(canvasColor)) {
                    MochiNavigationRail(
                        items = destinations,
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        style = style,
                        dividersAfter = setOf(1),
                        footer = {
                            MochiNavigationRailItem(
                                item = settingsItem,
                                onClick = { footerClicks++ },
                                modifier = Modifier.onGloballyPositioned { footerBounds = it.boundsInRoot() },
                            )
                        },
                    )
                    Box(Modifier.fillMaxSize())
                }
            }
        }

        try {
            var clock = 0L
            fun advance(frames: Int = 1) {
                repeat(frames) {
                    clock += 16_000_000L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }

            advance(4)
            val dockedTopIconY = itemCentersY[0]
            val gap01 = itemCentersY[1] - itemCentersY[0]
            val gap12 = itemCentersY[2] - itemCentersY[1]

            // 1. 默认 Docked 样式：首项顶部对齐、分组分隔线拉开间距、底部固定项贴近底端
            assertTrue("Expected top-aligned first icon in Docked style, got y=$dockedTopIconY", dockedTopIconY < 40f)
            assertTrue("Expected divider gap between item 1 and 2 ($gap12 > $gap01 + 12)", gap12 > gap01 + 12f)
            assertTrue("Expected footer pinned near bottom, got $footerBounds", footerBounds.bottom > 510f)

            // 2. 像素断言：贴边样式无白色悬浮胶囊底板（侧栏下方空白区与页面画布底色一致），且分隔线区域画出了分隔细线
            val dockedPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val railEmptyBg = dockedPixels[44, 380]
            assertTrue(
                "Expected docked rail background integrated with page canvas, got $railEmptyBg",
                abs(railEmptyBg.red - canvasColor.red) < 0.02f &&
                    abs(railEmptyBg.green - canvasColor.green) < 0.02f &&
                    abs(railEmptyBg.blue - canvasColor.blue) < 0.02f,
            )
            // 选中胶囊位于首项图标外侧（x=24, y=dockedTopIconY）应呈现主题胶囊指示底色（区别于裸画布底色）
            val pillSample = dockedPixels[24, dockedTopIconY.toInt()]
            assertTrue(
                "Expected selected indicator capsule around first icon, got $pillSample vs $canvasColor",
                abs(
                    pillSample.red - canvasColor.red,
                ) + abs(pillSample.green - canvasColor.green) + abs(pillSample.blue - canvasColor.blue) >
                    0.03f,
            )

            // 3. 跨分组分隔线竖向拖选能精确选中索引 2（「模组」）
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(44f, itemCentersY[0]), timeMillis = clock / 1_000_000L)
            advance(2)
            for (stepIdx in 1..10) {
                val y = itemCentersY[0] + (itemCentersY[2] - itemCentersY[0]) * (stepIdx / 10f)
                scene.sendPointerEvent(PointerEventType.Move, position = Offset(44f, y), timeMillis = clock / 1_000_000L)
                advance(2)
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(44f, itemCentersY[2]), timeMillis = clock / 1_000_000L)
            advance(20)
            assertEquals(2, selected)

            // 4. 点击底部固定项独立触发，不篡改主导航选中项
            val footerCenter = footerBounds.center
            scene.sendPointerEvent(PointerEventType.Press, position = footerCenter, timeMillis = clock / 1_000_000L)
            advance(1)
            scene.sendPointerEvent(PointerEventType.Release, position = footerCenter, timeMillis = clock / 1_000_000L)
            advance(4)
            assertEquals(1, footerClicks)
            assertEquals(2, selected)

            // 5. 切换为 Floating 悬浮胶囊样式：项目垂直居中（首项明显下移）且侧栏带白色容器底色
            style = MochiNavigationRailStyle.Floating
            advance(4)
            assertTrue(
                "Expected Floating style to center items vertically, got y=${itemCentersY[0]} vs docked=$dockedTopIconY",
                itemCentersY[0] > dockedTopIconY + 60f,
            )
            val floatingPixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val floatingCardPixel = floatingPixels[20, itemCentersY[1].toInt()]
            assertTrue(
                "Expected white capsule container in Floating style, got $floatingCardPixel",
                floatingCardPixel.red > 0.98f && floatingCardPixel.green > 0.98f && floatingCardPixel.blue > 0.98f,
            )
        } finally {
            scene.close()
        }
    }
}
