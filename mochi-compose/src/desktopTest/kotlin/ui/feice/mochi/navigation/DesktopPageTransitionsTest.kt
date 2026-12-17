// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopTopBarScaffold
import ui.feice.mochi.window.mochiKeyboardBackShortcut
import ui.feice.mochi.window.mochiMouseBackButton
import ui.feice.mochi.window.rememberMochiWindowBackState

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class DesktopPageTransitionsTest {
    @Test
    fun desktopDefaultUsesTopToBottomVerticalWithSquareCornersStationaryTopBarAndZeroUnderScale() {
        assertEquals(MochiPageTransition.DesktopVertical, MochiPageTransition.PlatformDefault)
        assertFalse(platformUsesSlideFallbackCorner)

        val sceneW = 540
        val sceneH = 360
        val topBarH = 46
        var hostLeftPx = 80
        val rootPageBg = Color(0xFFF2F3F7)
        val childPageBg = Color(0xFFEAF1FB)
        val childHeaderAccent = Color(0xFF1E5EFF)

        lateinit var nav: MochiNavigator
        var defaultTransitionFromTheme: MochiPageTransition? = null

        val scene = ImageComposeScene(width = sceneW, height = sceneH, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = MochiMaterials(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.Frosted)),
                    systemBarAppearance = false,
                ) {
                    defaultTransitionFromTheme = MochiNavDefaults.defaultTransition()
                    nav = rememberMochiNavigator("overview")
                    DesktopVerticalStage(
                        navigator = nav,
                        rootPageBg = rootPageBg,
                        childPageBg = childPageBg,
                        childHeaderAccent = childHeaderAccent,
                        topBarHeightDp = topBarH,
                        onHostLeftMeasured = { hostLeftPx = it },
                    )
                }
            }
        }

        try {
            var clock = 0L
            fun stepFrame(): BufferedImage {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                return Trans18FilmstripWriter.captureBufferedImage(scene, clock)
            }

            // 预热静止根页
            val settledRoot = run {
                repeat(4) { stepFrame() }
                stepFrame()
            }
            assertEquals(MochiPageTransition.DesktopVertical, defaultTransitionFromTheme)

            // 使用 3× 慢放捕获足够稠密的真实弹簧中间帧，同时验证 durationScale
            nav.durationScale = 3f
            nav.push("pipeline-detail")
            Snapshot.sendApplyNotifications()

            val pushEntry = nav.entries.last()
            assertEquals(MochiPageTransition.DesktopVertical, nav.effectiveTransition(pushEntry))

            val pushFrames = ArrayList<CapturedAnimFrame>(96)
            pushFrames += CapturedAnimFrame(0f, settledRoot)

            var checkedMidPushGeometry = false
            for (frameIdx in 0 until 130) {
                val img = stepFrame()
                val p = pushEntry.progress.value.coerceIn(0f, 1f)
                pushFrames += CapturedAnimFrame(p, img)

                if (!checkedMidPushGeometry && p in 0.44f..0.58f) {
                    checkedMidPushGeometry = true
                    val bodyH = sceneH - topBarH
                    val boundaryY = topBarH + (bodyH * p).roundToInt()

                    // 1. 顶栏不被负向 translationY 的进入页面越界污染（顶栏中部背景保持浅灰而非子页亮蓝横幅）
                    val topBarSample = Color(img.getRGB(hostLeftPx + 160, 10))
                    assertFalse(
                        "顶栏区域不得被向上偏移的进入页内容越界覆盖: $topBarSample",
                        isCloseColor(topBarSample, childHeaderAccent, tolerance = 0.12f),
                    )

                    // 2. 子页已进入区域 [topBarH, boundaryY] 对应子页局部坐标 [bodyH*(1-p), bodyH]，四角保持 100% 直角贴窗口与侧栏，不附加 28dp 圆角遮罩：
                    //    - 左上角 (hostLeftPx + 2, topBarH + 2) 与右上角 (sceneW - 2, topBarH + 2) 均为子页实心底色 childPageBg
                    //    - 当前滑入前缘左下角 (hostLeftPx + 2, boundaryY - 3) 与右下角 (sceneW - 2, boundaryY - 3) 同样为直角实心 childPageBg
                    val topLeftCorner = Color(img.getRGB(hostLeftPx + 2, topBarH + 2))
                    val topRightCorner = Color(img.getRGB(sceneW - 2, topBarH + 2))
                    val bottomLeftCorner = Color(img.getRGB(hostLeftPx + 2, boundaryY - 3))
                    val bottomRightCorner = Color(img.getRGB(sceneW - 2, boundaryY - 3))
                    assertColorApprox("桌面纵向推入左上角必须直角贴合侧栏与顶栏", childHeaderAccent, topLeftCorner, 0.04f)
                    assertColorApprox("桌面纵向推入右上角必须直角贴合窗口右缘与顶栏", childHeaderAccent, topRightCorner, 0.04f)
                    assertColorApprox("桌面纵向推入当前底边左角必须保持直角无圆角缺口", childPageBg, bottomLeftCorner, 0.04f)
                    assertColorApprox("桌面纵向推入当前底边右角必须保持直角无圆角缺口", childPageBg, bottomRightCorner, 0.04f)

                    // 3. 底层窗口绝不缩放，且无黑边、白边或缝隙：
                    //    若底层被缩放到 < 1.0，则左右两侧 (hostLeftPx + 2) 与 (sceneW - 2) 会露出两侧黑边/深色底衬，不再与中心背景同色
                    val underSampleY = (boundaryY + 28).coerceAtMost(sceneH - 6)
                    val underLeftEdge = Color(img.getRGB(hostLeftPx + 2, underSampleY))
                    val underRightEdge = Color(img.getRGB(sceneW - 2, underSampleY))
                    val underCenterBg = Color(img.getRGB(sceneW - 24, sceneH - 8))
                    assertColorApprox("底层页面左缘不得因缩放露出黑边或白边", underCenterBg, underLeftEdge, 0.03f)
                    assertColorApprox("底层页面右缘不得因缩放露出黑边或白边", underCenterBg, underRightEdge, 0.03f)
                    assertTrue(
                        "底层页面应带柔和压暗遮罩且不发黑（亮度低于原底色但高于 0.72）: $underCenterBg",
                        underCenterBg.red in 0.72f..0.94f,
                    )
                }

                if (!nav.isTransitioning && p >= 0.999f && frameIdx > 12) {
                    // 再推进数帧让顶栏 MochiBlurText 面包屑彻底收束落定
                    repeat(10) { pushFrames += CapturedAnimFrame(1f, stepFrame()) }
                    break
                }
            }

            assertTrue("推入过程中必须命中最接近 50% 的中间几何校验帧", checkedMidPushGeometry)
            assertEquals(1f, pushEntry.progress.value, 1e-3f)

            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "01-desktop-vertical-push-frames.jpg",
                sheetTitle = "BRIEF18 桌面端默认纵向推入（DesktopVertical Push 直角贴窗与顶栏联动）",
                rows = listOf(
                    FilmstripRow(
                        title = "DesktopVertical — Push（推入子页：自顶栏下沿由上往下进入）",
                        subtitle = "0% / 25% / 50% / 75% / 100%   全屏直角 0px 圆角，底层窗口 1.0x 不缩放，顶栏返回按钮与面包屑模糊过渡",
                        frames = Trans18FilmstripWriter.pickFiveFrames(pushFrames, listOf(0f, 0.25f, 0.50f, 0.75f, 1f)),
                    ),
                ),
            )

            // 现执行返回（Pop）：验证完全落定态顶部色带直角贴合顶栏下沿，且返回方向按 push/pop 对称向上退出
            val settledChild = stepFrame()
            assertColorApprox("落定态子页左上角直角贴合顶栏下沿", childHeaderAccent, Color(settledChild.getRGB(hostLeftPx + 2, topBarH + 2)), 0.04f)
            assertColorApprox("落定态子页右上角直角贴合窗口右缘", childHeaderAccent, Color(settledChild.getRGB(sceneW - 2, topBarH + 2)), 0.04f)
            val popFrames = ArrayList<CapturedAnimFrame>(96)
            popFrames += CapturedAnimFrame(1f, settledChild)

            assertTrue(nav.pop())
            Snapshot.sendApplyNotifications()

            var checkedMidPopGeometry = false
            for (frameIdx in 0 until 130) {
                val img = stepFrame()
                val p = if (pushEntry in nav.entries) pushEntry.progress.value.coerceIn(0f, 1f) else 0f
                popFrames += CapturedAnimFrame(p, img)

                if (!checkedMidPopGeometry && p in 0.42f..0.58f) {
                    checkedMidPopGeometry = true
                    val bodyH = sceneH - topBarH
                    val boundaryY = topBarH + (bodyH * p).roundToInt()
                    val bottomRightCorner = Color(img.getRGB(sceneW - 2, boundaryY - 3))
                    assertColorApprox("桌面纵向退出中途底边右角同样保持直角", childPageBg, bottomRightCorner, 0.04f)
                }

                if (!nav.isTransitioning && nav.entries.size == 1) {
                    repeat(10) { popFrames += CapturedAnimFrame(0f, stepFrame()) }
                    break
                }
            }

            assertTrue("退出过程中必须命中最接近 50% 的中间几何校验帧", checkedMidPopGeometry)
            assertEquals(listOf("overview"), nav.backStack)

            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "02-desktop-vertical-pop-frames.jpg",
                sheetTitle = "BRIEF18 桌面端默认纵向返回（DesktopVertical Pop 对称自下往上收起）",
                rows = listOf(
                    FilmstripRow(
                        title = "DesktopVertical — Pop（返回上级：正文自下往上对称收起）",
                        subtitle = "0%（返回起点） / 25% / 50% / 75% / 100%（回到根页）   无残帧，无黑边白边，面包屑平滑退回",
                        frames = Trans18FilmstripWriter.pickFiveFrames(popFrames, listOf(1f, 0.75f, 0.50f, 0.25f, 0f)),
                    ),
                ),
            )
        } finally {
            scene.close()
        }
    }

    @Test
    fun predictiveBackMouseBackButtonAndAltLeftDriveSameVerticalTransitionOnDesktop() {
        val dispatcher = NavigationEventDispatcher()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
        val predictiveInput = TestPredictiveNavigationInput()
        dispatcher.addInput(predictiveInput)

        val focusRequester = FocusRequester()
        lateinit var nav: MochiNavigator

        val scene = ImageComposeScene(width = 480, height = 320, density = Density(1f)) {
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides owner,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val backState = rememberMochiWindowBackState()
                    nav = rememberMochiNavigator("overview")
                    LaunchedEffect(Unit) { focusRequester.requestFocus() }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .focusRequester(focusRequester)
                            .focusable()
                            .mochiKeyboardBackShortcut { backState.navigateBack() }
                            .mochiMouseBackButton { backState.navigateBack() },
                    ) {
                        DesktopVerticalStage(
                            navigator = nav,
                            rootPageBg = Color(0xFFF2F3F7),
                            childPageBg = Color(0xFFEAF1FB),
                            childHeaderAccent = Color(0xFF1E5EFF),
                            topBarHeightDp = 46,
                        )
                    }
                }
            }
        }

        try {
            var clock = 0L
            fun stepFrames(count: Int = 1) {
                repeat(count) {
                    Snapshot.sendApplyNotifications()
                    clock += 16_000_000L
                    scene.render(clock).close()
                }
            }

            fun pushAndSettleChild() {
                nav.push("pipeline-detail")
                stepFrames(55)
                assertEquals(listOf("overview", "pipeline-detail"), nav.backStack)
                assertEquals(1f, nav.entries.last().progress.value, 1e-3f)
            }

            stepFrames(5)

            // 1. 预测性返回手势进度实时驱动 DesktopVertical 纵向进度，取消后弹回 1f，再次拖动并提交后完成纵向退出
            pushAndSettleChild()
            val entry1 = nav.entries.last()
            predictiveInput.start()
            stepFrames(2)
            predictiveInput.progress(0.42f)
            stepFrames(6)
            assertTrue(
                "预测性返回手势应实时驱动 DesktopVertical 进度下降（实测 ${entry1.progress.value}）",
                entry1.progress.value in 0.45f..0.82f,
            )
            predictiveInput.cancel()
            stepFrames(45)
            assertEquals("取消预测性返回后应恢复到完全打开态", 1f, entry1.progress.value, 1e-3f)

            predictiveInput.start()
            stepFrames(2)
            predictiveInput.progress(0.48f)
            stepFrames(5)
            val midBeforeCommit = entry1.progress.value
            assertTrue(midBeforeCommit < 0.80f)
            predictiveInput.complete()
            stepFrames(2)
            assertTrue("提交预测性返回后应从当前纵向进度连续向上收起，不得跳回 1f", entry1.progress.value <= midBeforeCommit + 0.02f)
            stepFrames(45)
            assertEquals(listOf("overview"), nav.backStack)

            // 2. 鼠标侧边后退键（PointerButton.Back）触发同一套 DesktopVertical 纵向退出
            pushAndSettleChild()
            val entry2 = nav.entries.last()
            scene.sendPointerEvent(
                eventType = PointerEventType.Press,
                position = Offset(260f, 180f),
                buttons = PointerButtons(isBackPressed = true),
                button = PointerButton.Back,
                type = PointerType.Mouse,
            )
            scene.sendPointerEvent(
                eventType = PointerEventType.Release,
                position = Offset(260f, 180f),
                buttons = PointerButtons(),
                button = PointerButton.Back,
                type = PointerType.Mouse,
            )
            stepFrames(6)
            assertTrue("鼠标侧键应启动纵向退出动画（closing=true，progress 递减）", entry2.closing && entry2.progress.value < 0.95f)
            stepFrames(50)
            assertEquals(listOf("overview"), nav.backStack)

            // 3. Alt+← 桌面快捷键触发同一套 DesktopVertical 纵向退出
            pushAndSettleChild()
            val entry3 = nav.entries.last()
            val altLeft = KeyEvent(
                key = Key.DirectionLeft,
                type = KeyEventType.KeyDown,
                isAltPressed = true,
            )
            assertTrue(scene.sendKeyEvent(altLeft))
            stepFrames(6)
            assertTrue("Alt+← 应启动纵向退出动画（closing=true，progress 递减）", entry3.closing && entry3.progress.value < 0.95f)
            stepFrames(50)
            assertEquals(listOf("overview"), nav.backStack)
        } finally {
            dispatcher.removeInput(predictiveInput)
            scene.close()
        }
    }

    private class TestPredictiveNavigationInput : NavigationEventInput() {
        fun start() {
            dispatchOnBackStarted(NavigationEvent())
        }

        fun progress(p: Float) {
            dispatchOnBackProgressed(NavigationEvent(progress = p))
        }

        fun complete() {
            dispatchOnBackCompleted()
        }

        fun cancel() {
            dispatchOnBackCancelled()
        }
    }

    private fun isCloseColor(a: Color, b: Color, tolerance: Float): Boolean =
        abs(a.red - b.red) <= tolerance &&
            abs(a.green - b.green) <= tolerance &&
            abs(a.blue - b.blue) <= tolerance

    private fun assertColorApprox(message: String, expected: Color, actual: Color, tolerance: Float) {
        assertTrue(
            "$message — 期望 (${expected.red}, ${expected.green}, ${expected.blue})，实测 (${actual.red}, ${actual.green}, ${actual.blue})",
            isCloseColor(expected, actual, tolerance),
        )
    }
}

@Composable
private fun DesktopVerticalStage(
    navigator: MochiNavigator,
    rootPageBg: Color,
    childPageBg: Color,
    childHeaderAccent: Color,
    topBarHeightDp: Int,
    onHostLeftMeasured: (Int) -> Unit = {},
) {
    val railItems = remember {
        persistentListOf(
            MochiTabItem("流水线") { tint -> Box(Modifier.size(16.dp).background(tint, CircleShape)) },
            MochiTabItem("制品") { tint -> Box(Modifier.size(16.dp).background(tint, CircleShape)) },
            MochiTabItem("设置") { tint -> Box(Modifier.size(16.dp).background(tint, CircleShape)) },
        )
    }
    MochiDesktopTopBarScaffold(
        background = rootPageBg,
        topBar = {
            MochiDesktopTopBar(
                navigator = navigator,
                routeTitle = { route ->
                    when (route) {
                        "overview" -> "构建流水线"
                        "pipeline-detail" -> "桌面端归档产物"
                        else -> route
                    }
                },
                onMinimize = {},
                onToggleMaximize = {},
                onClose = {},
                background = rootPageBg,
                height = topBarHeightDp.dp,
            )
        },
        navigationRail = {
            MochiNavigationRail(
                items = railItems,
                selectedIndex = 0,
                onSelect = {},
            )
        },
    ) {
        MochiNavHost(
            navigator = navigator,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        onHostLeftMeasured(coords.positionInWindow().x.roundToInt())
                    }
                },
        ) { route ->
            when (route) {
                "overview" -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(rootPageBg)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "最近构建任务",
                            style = MochiTheme.textStyles.titleSmall,
                            color = MochiTheme.colorScheme.onSurface,
                        )
                        MochiListSection {
                            MochiListRow(
                                title = "桌面端归档产物",
                                subtitle = "Windows x64 安装包与校验清单",
                                value = "已完成",
                                chevron = true,
                                onClick = { navigator.push("pipeline-detail") },
                            )
                            MochiListRow(
                                title = "基准帧率回归",
                                subtitle = "Skia 渲染管线 120Hz 采样",
                                value = "通过",
                            )
                        }
                    }
                }

                "pipeline-detail" -> {
                    val currentEntry = LocalMochiNavEntry.current
                    SideEffect {
                        currentEntry?.pageBackground = childPageBg
                    }
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(childPageBg),
                    ) {
                        // 顶部满幅实心色带：既提供清晰的视觉锚点，也便于像素级检测左上/右上角是否被任何隐藏圆角裁切
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .background(childHeaderAccent)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "归档包 #2048 校验通过",
                                style = MochiTheme.textStyles.subhead,
                                color = Color.White,
                            )
                            Text(
                                text = "SHA-256 已签名",
                                style = MochiTheme.textStyles.labelSmall,
                                color = Color.White.copy(alpha = 0.86f),
                            )
                        }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MochiSurface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MochiRoundedRectangle(14.dp),
                                color = MochiTheme.colorScheme.surfaceContainerLowest,
                            ) {
                                Column(
                                    Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "产物摘要",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "mochi-desktop-1.4.0-windows-x64.msi（42.8 MB）",
                                        style = MochiTheme.textStyles.labelSmall,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}
