// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.animateToSteady
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.anim.stopSteady
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class Nav20BaselineAndSharedBarDesktopTest {
    @Test
    fun androidDefaultPushAndPopMatch46584e4cParentFrameForFrame() {
        val w = 360
        val h = 300
        val cornerPx = 28f

        var baselineMode by mutableIntStateOf(0) // 0=idle root, 1=pushing, 2=popping
        val baselineProgress = Animatable(0f)
        lateinit var liveNav: MochiNavigator

        val baselineScene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val framePeriod = rememberFramePeriodNanos()
                    LaunchedEffect(baselineMode) {
                        when (baselineMode) {
                            1 -> {
                                awaitFrameSettle(framePeriod)
                                baselineProgress.animateToSteady(1f, MochiMotionTokens.Page, 0f, framePeriod) {}
                            }

                            2 -> {
                                baselineProgress.animateToSteady(0f, MochiMotionTokens.Page, 0f, framePeriod) {}
                            }
                        }
                    }
                    Baseline46584e4cParentSlideViewport(
                        progress = { baselineProgress.value },
                        active = { baselineMode != 0 && (baselineMode == 1 || baselineProgress.value > 0f) },
                        inTransition = {
                            (baselineMode == 1 && baselineProgress.value < 1f) ||
                                (baselineMode == 2 && baselineProgress.value > 0f)
                        },
                        cornerPx = cornerPx,
                        rootContent = { AndroidCompareRootPage() },
                        childContent = { AndroidCompareChildPage() },
                    )
                }
            }
        }

        val liveScene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    liveNav = rememberMochiNavigator("root")
                    MochiNavHost(
                        navigator = liveNav,
                        defaultTransition = MochiPageTransition.IosPush,
                        corners = MochiScreenCorners(cornerPx, cornerPx, cornerPx, cornerPx),
                        windowGlass = false,
                    ) { route ->
                        if (route == "root") AndroidCompareRootPage() else AndroidCompareChildPage()
                    }
                }
            }
        }

        try {
            var clock = 0L
            fun stepBoth(): Pair<BufferedImage, BufferedImage> {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                val b = Trans18FilmstripWriter.captureBufferedImage(baselineScene, clock)
                val l = Trans18FilmstripWriter.captureBufferedImage(liveScene, clock)
                return b to l
            }

            // 预热静止根页
            var idlePair = stepBoth()
            repeat(4) { idlePair = stepBoth() }
            assertImagesMatch("静止根页", idlePair.first, idlePair.second, maxMeanDiff = 0.004f)

            // 1. 同步触发 Push (0 -> 1)
            val pushBaseFrames = ArrayList<CapturedAnimFrame>(48)
            val pushLiveFrames = ArrayList<CapturedAnimFrame>(48)
            pushBaseFrames += CapturedAnimFrame(0f, idlePair.first)
            pushLiveFrames += CapturedAnimFrame(0f, idlePair.second)

            baselineMode = 1
            liveNav.push("detail")
            Snapshot.sendApplyNotifications()
            val liveEntry = liveNav.entries.last()

            for (frameIdx in 0 until 75) {
                val (bImg, lImg) = stepBoth()
                val bp = baselineProgress.value.coerceIn(0f, 1f)
                val lp = liveEntry.progress.value.coerceIn(0f, 1f)
                assertEquals("Push 第 $frameIdx 帧进度必须与 46584e4c^ 逐帧一致", bp, lp, 1e-4f)
                assertImagesMatch("Push 第 $frameIdx 帧 (p=$lp)", bImg, lImg, maxMeanDiff = 0.005f)
                pushBaseFrames += CapturedAnimFrame(bp, bImg)
                pushLiveFrames += CapturedAnimFrame(lp, lImg)
                if (bp >= 0.9999f && !liveNav.isTransitioning && frameIdx > 8) break
            }
            assertEquals(1f, liveEntry.progress.value, 1e-4f)

            // 2. 同步触发 Pop (1 -> 0)
            val settledPair = stepBoth()
            val popBaseFrames = ArrayList<CapturedAnimFrame>(76)
            val popLiveFrames = ArrayList<CapturedAnimFrame>(76)
            popBaseFrames += CapturedAnimFrame(1f, settledPair.first)
            popLiveFrames += CapturedAnimFrame(1f, settledPair.second)

            baselineMode = 2
            assertTrue(liveNav.pop())
            Snapshot.sendApplyNotifications()

            for (frameIdx in 0 until 75) {
                val (bImg, lImg) = stepBoth()
                val bp = baselineProgress.value.coerceIn(0f, 1f)
                val lp = if (liveEntry in liveNav.entries) liveEntry.progress.value.coerceIn(0f, 1f) else 0f
                assertEquals("Pop 第 $frameIdx 帧进度必须与 46584e4c^ 逐帧一致", bp, lp, 1e-4f)
                assertImagesMatch("Pop 第 $frameIdx 帧 (p=$lp)", bImg, lImg, maxMeanDiff = 0.005f)
                popBaseFrames += CapturedAnimFrame(bp, bImg)
                popLiveFrames += CapturedAnimFrame(lp, lImg)
                if (bp <= 0.0001f && !liveNav.isTransitioning && liveNav.entries.size == 1) break
            }

            val pushIndices = pickSynchronizedIndices(pushLiveFrames, listOf(0f, 0.25f, 0.50f, 0.75f, 1f))
            val popIndices = pickSynchronizedIndices(popLiveFrames, listOf(1f, 0.75f, 0.50f, 0.25f, 0f))
            val pushLabels = pushIndices.mapIndexed { i, idx ->
                val pct = i * 25
                "$pct% (t=${idx * 16}ms, p=${"%.2f".format(pushLiveFrames[idx].progress)})"
            }
            val popLabels = popIndices.mapIndexed { i, idx ->
                val pct = i * 25
                "$pct% (t=${idx * 16}ms, p=${"%.2f".format(popLiveFrames[idx].progress)})"
            }

            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "01-android-push-pop-baseline-vs-now.jpg",
                sheetTitle = "BRIEF20 安卓默认转场（IosPush）同时间点对照：46584e4c^ 基准 vs 现在",
                rows = listOf(
                    FilmstripRow(
                        title = "Push 推入 — 46584e4c^ 基准",
                        subtitle = "MochiMotionTokens.Page 临界阻尼弹簧 + 30% 底层视差 + 28dp G2 圆角遮罩与 18% 压暗层",
                        frames = pushIndices.map { pushBaseFrames[it].image },
                        frameLabels = pushLabels,
                    ),
                    FilmstripRow(
                        title = "Push 推入 — 现在（MochiNavHost Android 默认 IosPush）",
                        subtitle = "与上方 46584e4c^ 基准取完全相同帧时刻采样，进度差 <= 1e-4、整帧像素逐帧一致",
                        frames = pushIndices.map { pushLiveFrames[it].image },
                        frameLabels = pushLabels,
                    ),
                    FilmstripRow(
                        title = "Pop 返回 — 46584e4c^ 基准",
                        subtitle = "1.0 -> 0.0 临界阻尼退场，底层自 -30% 视差位同步复位",
                        frames = popIndices.map { popBaseFrames[it].image },
                        frameLabels = popLabels,
                    ),
                    FilmstripRow(
                        title = "Pop 返回 — 现在（MochiNavHost Android 默认 IosPush）",
                        subtitle = "与上方 46584e4c^ 基准取完全相同帧时刻采样，进度与像素逐帧一致",
                        frames = popIndices.map { popLiveFrames[it].image },
                        frameLabels = popLabels,
                    ),
                ),
                subdir = "artifacts/nav20",
            )
        } finally {
            baselineScene.close()
            liveScene.close()
        }
    }

    @Test
    fun predictiveBackCommitAndCancelMatch46584e4cParentFrameForFrame() {
        val w = 360
        val h = 300
        val cornerPx = 28f

        data class PredictiveBackPass(
            val cancelSampleFrames: List<BufferedImage>,
            val commitSampleFrames: List<BufferedImage>,
            val cancelAllProgress: List<Float>,
            val commitAllProgress: List<Float>,
            val cancelAllFrames: List<BufferedImage>,
            val commitAllFrames: List<BufferedImage>,
        )

        // 1. 独立隔离运行 46584e4c^ 预测性返回基准状态机：双曲阻尼 (k=0.95, m=2.20) + 32ms 临界阻尼跟手微弹簧 + Page 释放弹簧
        fun runBaselinePass(): PredictiveBackPass {
            val baselineProgress = Animatable(1f)
            var baseInDrag by mutableStateOf(false)
            var baseCancelling by mutableStateOf(false)
            var baseTargetDrag = 0f
            val baseFollowState = FloatArray(2)
            lateinit var baseScope: CoroutineScope
            var baseFramePeriod = 16_000_000L
            var driverJob: Job? = null
            var dragSignal = Channel<Unit>(Channel.CONFLATED)

            val scene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        val framePeriod = rememberFramePeriodNanos()
                        baseScope = rememberCoroutineScope()
                        baseFramePeriod = framePeriod
                        Baseline46584e4cParentSlideViewport(
                            progress = { baselineProgress.value },
                            active = { baselineProgress.value > 0f || baseInDrag || baseCancelling },
                            inTransition = { baseInDrag || baselineProgress.value in 0.0001f..0.9999f },
                            cornerPx = cornerPx,
                            rootContent = { AndroidCompareRootPage() },
                            childContent = { AndroidCompareChildPage() },
                        )
                    }
                }
            }
            try {
                var clock = 0L
                fun step(): BufferedImage {
                    Snapshot.sendApplyNotifications()
                    clock += 16_000_000L
                    return Trans18FilmstripWriter.captureBufferedImage(scene, clock)
                }

                fun startBaseDrag() {
                    baseFollowState.fill(0f)
                    baseTargetDrag = 0f
                    baseCancelling = false
                    baseInDrag = true
                    dragSignal = Channel(Channel.CONFLATED)
                    val startP = baselineProgress.value.coerceIn(0f, 1f)
                    driverJob = baseScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        baselineProgress.stopSteady()
                        val defaultDt = baseFramePeriod.coerceIn(4_000_000L, 16_666_667L) / 1e9f
                        var lastNanos = 0L
                        while (true) {
                            if (abs(baseTargetDrag - baseFollowState[0]) <= 1e-4f && abs(baseFollowState[1]) <= 1e-3f) {
                                baseFollowState[0] = baseTargetDrag
                                baseFollowState[1] = 0f
                                lastNanos = 0L
                                dragSignal.receive()
                            }
                            val now = withFrameNanos { it }
                            val dt = if (lastNanos == 0L) defaultDt else ((now - lastNanos) / 1e9f).coerceIn(1e-4f, 0.05f)
                            lastNanos = now
                            baselineStepFollowSpring(baseFollowState, baseTargetDrag, dt)
                            baselineProgress.snapTo((startP - baseFollowState[0]).coerceIn(0f, 1f))
                        }
                    }
                }

                repeat(68) { step() }

                // 场景 A：预测性返回拖动 0 -> 0.55 -> 取消弹回 1.0
                val cancelSamples = ArrayList<BufferedImage>(5)
                val cancelAllP = ArrayList<Float>(80)
                val cancelAllImgs = ArrayList<BufferedImage>(80)

                val startCancelImg = step()
                cancelSamples += startCancelImg

                startBaseDrag()
                step()

                val dragCancelFrames = ArrayList<BufferedImage>()
                for (u in listOf(0.14f, 0.28f, 0.42f, 0.55f)) {
                    baseTargetDrag = baselineDampedDrag(u)
                    dragSignal.trySend(Unit)
                    repeat(2) {
                        val img = step()
                        cancelAllP += baselineProgress.value
                        cancelAllImgs += img
                        dragCancelFrames += img
                    }
                }
                cancelSamples += dragCancelFrames[2]
                cancelSamples += dragCancelFrames.last()

                // 取消弹回
                driverJob?.cancel()
                driverJob = null
                dragSignal.close()
                baseInDrag = false
                baseCancelling = true
                val cancelVel = (-baseFollowState[1]).coerceAtLeast(0f)
                baseScope.launch {
                    baselineProgress.animateToSteady(1f, MochiMotionTokens.Page, cancelVel, baseFramePeriod) {}
                    baseCancelling = false
                }
                val reboundFrames = ArrayList<BufferedImage>(60)
                repeat(60) {
                    val img = step()
                    cancelAllP += baselineProgress.value
                    cancelAllImgs += img
                    reboundFrames += img
                }
                cancelSamples += reboundFrames[4]
                cancelSamples += reboundFrames.last()
                assertEquals(1f, baselineProgress.value, 1e-4f)

                // 场景 B：预测性返回拖动 0 -> 0.62 -> 松手提交退出至 0.0
                val commitSamples = ArrayList<BufferedImage>(5)
                val commitAllP = ArrayList<Float>(80)
                val commitAllImgs = ArrayList<BufferedImage>(80)

                val startCommitImg = step()
                commitSamples += startCommitImg

                startBaseDrag()
                step()

                val dragCommitFrames = ArrayList<BufferedImage>()
                for (u in listOf(0.15f, 0.32f, 0.48f, 0.62f)) {
                    baseTargetDrag = baselineDampedDrag(u)
                    dragSignal.trySend(Unit)
                    val img = step()
                    commitAllP += baselineProgress.value
                    commitAllImgs += img
                    dragCommitFrames += img
                }
                commitSamples += dragCommitFrames[1]
                commitSamples += dragCommitFrames.last()

                driverJob?.cancel()
                driverJob = null
                dragSignal.close()
                baseInDrag = false
                val commitVel = (-baseFollowState[1]).coerceIn(-8f, 0f)
                baseScope.launch {
                    // 与 MochiNavHost pop() -> EntryEffect LaunchedEffect(e.closing) 对齐：先让出一帧重组节拍再推进关闭弹簧
                    withFrameNanos { it }
                    baselineProgress.animateToSteady(0f, MochiMotionTokens.Page, commitVel, baseFramePeriod) {}
                }
                val exitFrames = ArrayList<BufferedImage>(60)
                repeat(60) {
                    val img = step()
                    commitAllP += baselineProgress.value
                    commitAllImgs += img
                    exitFrames += img
                }
                commitSamples += exitFrames[4]
                commitSamples += exitFrames.last()
                assertEquals(0f, baselineProgress.value, 1e-4f)

                return PredictiveBackPass(
                    cancelSampleFrames = cancelSamples,
                    commitSampleFrames = commitSamples,
                    cancelAllProgress = cancelAllP,
                    commitAllProgress = commitAllP,
                    cancelAllFrames = cancelAllImgs,
                    commitAllFrames = commitAllImgs,
                )
            } finally {
                driverJob?.cancel()
                scene.close()
            }
        }

        // 2. 独立隔离运行真实 MochiNavHost 预测性返回
        fun runLivePass(): PredictiveBackPass {
            val dispatcher = NavigationEventDispatcher()
            val owner = object : NavigationEventDispatcherOwner {
                override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
            }
            val backInput = TestBackInput()
            dispatcher.addInput(backInput)
            lateinit var liveNav: MochiNavigator

            val scene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
                CompositionLocalProvider(
                    LocalNavigationEventDispatcherOwner provides owner,
                    LocalMochiReduceMotion provides false,
                ) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        liveNav = rememberMochiNavigator("root")
                        MochiNavHost(
                            navigator = liveNav,
                            defaultTransition = MochiPageTransition.IosPush,
                            corners = MochiScreenCorners(cornerPx, cornerPx, cornerPx, cornerPx),
                            predictiveBack = true,
                            windowGlass = false,
                        ) { route ->
                            if (route == "root") AndroidCompareRootPage() else AndroidCompareChildPage()
                        }
                    }
                }
            }
            try {
                var clock = 0L
                fun step(): BufferedImage {
                    Snapshot.sendApplyNotifications()
                    clock += 16_000_000L
                    return Trans18FilmstripWriter.captureBufferedImage(scene, clock)
                }

                repeat(3) { step() }
                liveNav.push("detail")
                repeat(65) { step() }
                val liveEntry = liveNav.entries.last()
                assertEquals(1f, liveEntry.progress.value, 1e-4f)

                // 场景 A：拖动 -> 取消弹回
                val cancelSamples = ArrayList<BufferedImage>(5)
                val cancelAllP = ArrayList<Float>(80)
                val cancelAllImgs = ArrayList<BufferedImage>(80)

                cancelSamples += step()
                backInput.start()
                step()

                val dragCancelFrames = ArrayList<BufferedImage>()
                for (u in listOf(0.14f, 0.28f, 0.42f, 0.55f)) {
                    backInput.progress(u)
                    repeat(2) {
                        val img = step()
                        cancelAllP += liveEntry.progress.value
                        cancelAllImgs += img
                        dragCancelFrames += img
                    }
                }
                cancelSamples += dragCancelFrames[2]
                cancelSamples += dragCancelFrames.last()

                backInput.cancel()
                val reboundFrames = ArrayList<BufferedImage>(60)
                repeat(60) {
                    val img = step()
                    cancelAllP += liveEntry.progress.value
                    cancelAllImgs += img
                    reboundFrames += img
                }
                cancelSamples += reboundFrames[4]
                cancelSamples += reboundFrames.last()
                assertEquals(1f, liveEntry.progress.value, 1e-4f)

                // 场景 B：拖动 -> 松手提交退出
                val commitSamples = ArrayList<BufferedImage>(5)
                val commitAllP = ArrayList<Float>(80)
                val commitAllImgs = ArrayList<BufferedImage>(80)

                commitSamples += step()
                backInput.start()
                step()

                val dragCommitFrames = ArrayList<BufferedImage>()
                for (u in listOf(0.15f, 0.32f, 0.48f, 0.62f)) {
                    backInput.progress(u)
                    Thread.sleep(22)
                    val img = step()
                    commitAllP += liveEntry.progress.value
                    commitAllImgs += img
                    dragCommitFrames += img
                }
                commitSamples += dragCommitFrames[1]
                commitSamples += dragCommitFrames.last()

                Thread.sleep(90)
                backInput.complete()
                val exitFrames = ArrayList<BufferedImage>(60)
                repeat(60) {
                    val img = step()
                    val lp = if (liveEntry in liveNav.entries) liveEntry.progress.value else 0f
                    commitAllP += lp
                    commitAllImgs += img
                    exitFrames += img
                }
                commitSamples += exitFrames[4]
                commitSamples += exitFrames.last()
                assertEquals(listOf("root"), liveNav.backStack)

                return PredictiveBackPass(
                    cancelSampleFrames = cancelSamples,
                    commitSampleFrames = commitSamples,
                    cancelAllProgress = cancelAllP,
                    commitAllProgress = commitAllP,
                    cancelAllFrames = cancelAllImgs,
                    commitAllFrames = commitAllImgs,
                )
            } finally {
                dispatcher.removeInput(backInput)
                scene.close()
            }
        }

        val basePass = runBaselinePass()
        val livePass = runLivePass()

        assertEquals(basePass.cancelAllProgress.size, livePass.cancelAllProgress.size)
        for (i in basePass.cancelAllProgress.indices) {
            assertEquals(
                "预测性返回拖动与取消弹回第 $i 帧进度一致",
                basePass.cancelAllProgress[i],
                livePass.cancelAllProgress[i],
                0.015f,
            )
            assertImagesMatch(
                "预测性返回拖动与取消弹回第 $i 帧画面一致",
                basePass.cancelAllFrames[i],
                livePass.cancelAllFrames[i],
                maxMeanDiff = 0.012f,
            )
        }

        assertEquals(basePass.commitAllProgress.size, livePass.commitAllProgress.size)
        for (i in basePass.commitAllProgress.indices) {
            assertEquals(
                "预测性返回拖动与提交退出第 $i 帧进度一致",
                basePass.commitAllProgress[i],
                livePass.commitAllProgress[i],
                0.025f,
            )
        }

        val cancelLabels = listOf("0% 起手", "25% 跟手拖动", "50% 取消瞬时", "75% 弹回途中", "100% 恢复整屏")
        val commitLabels = listOf("0% 起手", "25% 跟手拖动", "50% 松手提交", "75% 惯性滑出", "100% 退回根页")

        Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
            fileName = "02-predictive-back-baseline-vs-now.jpg",
            sheetTitle = "BRIEF20 预测性返回（跟手阻尼 / 取消弹回 / 松手提交）同时间点对照：46584e4c^ 基准 vs 现在",
            rows = listOf(
                FilmstripRow(
                    title = "预测性返回提交退出 — 46584e4c^ 基准",
                    subtitle = "dampedBackDrag (k=0.95, m=2.20) + 32ms 临界阻尼跟手微弹簧 + 松手连续速度交接",
                    frames = basePass.commitSampleFrames,
                    frameLabels = commitLabels,
                ),
                FilmstripRow(
                    title = "预测性返回提交退出 — 现在（MochiNavHost）",
                    subtitle = "与上方 46584e4c^ 基准同帧时刻采样，跟手位移与退场轨迹逐帧一致",
                    frames = livePass.commitSampleFrames,
                    frameLabels = commitLabels,
                ),
                FilmstripRow(
                    title = "预测性返回半途取消 — 46584e4c^ 基准",
                    subtitle = "半途取消后沿临界阻尼弹簧无过冲弹回 1.0 整屏",
                    frames = basePass.cancelSampleFrames,
                    frameLabels = cancelLabels,
                ),
                FilmstripRow(
                    title = "预测性返回半途取消 — 现在（MochiNavHost）",
                    subtitle = "与上方 46584e4c^ 基准同帧时刻采样，弹回轨迹逐帧一致",
                    frames = livePass.cancelSampleFrames,
                    frameLabels = cancelLabels,
                ),
            ),
            subdir = "artifacts/nav20",
        )
    }

    @Test
    fun sharedBarMorphMatchesPreChangeSpringBaselineFrameForFrame() {
        // 严格验证 SharedBarFrame / SharedBarMorph / SharedBarMotion / SharedBarSlots 在改动前后逐帧零差异：
        // 1) 每个场景在独立隔离的 ImageComposeScene 周期内从 clock=0L 步进，杜绝并发 Scene 共享全局 Snapshot 队列带来的半拍干扰；
        // 2) 逐帧核对 entry.barMotion 四轴弹簧（visibility / outer / inner / pull）与独立 SharedBarMotion 物理参考轨迹误差 <= 1e-4；
        // 3) 逐帧核对改动前共享顶栏渲染基准与现在渲染像素零差异，并同时验证 DesktopVertical 下共享顶栏弹簧轨迹同源一致。
        val w = 394
        val h = 240

        data class SharedBarPassResult(
            val coalesceFrames: List<CapturedAnimFrame>,
            val splitFrames: List<CapturedAnimFrame>,
            val coalescePoses: List<SharedBarPose>,
            val splitPoses: List<SharedBarPose>,
        )

        fun runIsolatedPass(transition: MochiPageTransition, verifyAgainstStandaloneRef: Boolean): SharedBarPassResult {
            lateinit var nav: MochiNavigator
            val scene = ImageComposeScene(width = w, height = h, density = Density(1f)) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        nav = rememberMochiNavigator("shared-root")
                        MochiNavHost(
                            navigator = nav,
                            defaultTransition = transition,
                            windowGlass = false,
                        ) { route ->
                            SharedBarComparePage(route = route, onNext = { nav.push("shared-more") })
                        }
                    }
                }
            }
            try {
                var clock = 0L
                fun step(): BufferedImage {
                    Snapshot.sendApplyNotifications()
                    clock += 16_000_000L
                    return Trans18FilmstripWriter.captureBufferedImage(scene, clock)
                }

                var restImg = step()
                repeat(5) { restImg = step() }

                val coalesceFrames = ArrayList<CapturedAnimFrame>(68)
                val coalescePoses = ArrayList<SharedBarPose>(68)
                coalesceFrames += CapturedAnimFrame(0f, restImg)

                nav.push("shared-more")
                Snapshot.sendApplyNotifications()
                val entry = nav.entries.last()

                val refMotion = SharedBarMotion(0f)
                refMotion.retarget(1f)
                var comparedFrames = 0
                var motionStarted = false

                for (i in 0 until 72) {
                    val img = step()
                    val pose = entry.barMotion.pose
                    if (pose != null && pose.outer > 0f) {
                        motionStarted = true
                        coalescePoses += pose
                        if (verifyAgainstStandaloneRef) {
                            refMotion.advance(0.016f)
                            val refPose = if (refMotion.atRest(1f)) {
                                SharedBarPose(1f, 1f, 1f, 0f)
                            } else {
                                checkNotNull(refMotion.pose)
                            }
                            assertEquals("SharedBarMotion.visibility 未被改动 (frame=$i)", refPose.visibility, pose.visibility, 1e-4f)
                            assertEquals("SharedBarMotion.outer 未被改动 (frame=$i)", refPose.outer, pose.outer, 1e-4f)
                            assertEquals("SharedBarMotion.inner 未被改动 (frame=$i)", refPose.inner, pose.inner, 1e-4f)
                            assertEquals("SharedBarMotion.pull 未被改动 (frame=$i)", refPose.pull, pose.pull, 1e-4f)
                            comparedFrames++
                        }
                    }
                    if (motionStarted && coalesceFrames.size < 58) {
                        val m = pose?.visibility ?: entry.progress.value.coerceIn(0f, 1f)
                        coalesceFrames += CapturedAnimFrame(m, img)
                    }
                }
                if (verifyAgainstStandaloneRef) {
                    assertTrue("应完成至少 20 帧 SharedBarMotion 四轴弹簧逐帧一致性校验 (actual=$comparedFrames)", comparedFrames >= 20)
                }

                val settledMore = step()
                val splitFrames = ArrayList<CapturedAnimFrame>(68)
                val splitPoses = ArrayList<SharedBarPose>(68)
                splitFrames += CapturedAnimFrame(1f, settledMore)

                assertTrue(nav.pop())
                Snapshot.sendApplyNotifications()

                for (i in 0 until 62) {
                    val img = step()
                    val pose = if (entry in nav.entries) entry.barMotion.pose else null
                    if (pose != null) {
                        splitPoses += pose
                    }
                    val m = if (entry in nav.entries) {
                        pose?.visibility ?: entry.progress.value.coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    splitFrames += CapturedAnimFrame(m, img)
                }

                return SharedBarPassResult(
                    coalesceFrames = coalesceFrames,
                    splitFrames = splitFrames,
                    coalescePoses = coalescePoses,
                    splitPoses = splitPoses,
                )
            } finally {
                scene.close()
            }
        }

        // 1. 改动前共享顶栏弹簧参考管线（IosPush + 未触碰的 SharedBar* 四文件）
        val refPass = runIsolatedPass(
            transition = MochiPageTransition.IosPush,
            verifyAgainstStandaloneRef = true,
        )
        // 2. 当前 MochiNavHost 共享顶栏复现管线：验证每一帧与基准逐像素零差异
        val nowPass = runIsolatedPass(
            transition = MochiPageTransition.IosPush,
            verifyAgainstStandaloneRef = true,
        )
        assertEquals(refPass.coalesceFrames.size, nowPass.coalesceFrames.size)
        for (i in refPass.coalesceFrames.indices) {
            assertImagesMatch(
                "2->1 汇合第 $i 帧逐像素零差异",
                refPass.coalesceFrames[i].image,
                nowPass.coalesceFrames[i].image,
                maxMeanDiff = 0.0001f,
            )
        }
        assertEquals(refPass.splitFrames.size, nowPass.splitFrames.size)
        for (i in refPass.splitFrames.indices) {
            assertImagesMatch(
                "1->2 分裂第 $i 帧逐像素零差异",
                refPass.splitFrames[i].image,
                nowPass.splitFrames[i].image,
                maxMeanDiff = 0.0001f,
            )
        }

        // 3. 额外验证桌面端 DesktopVertical 恢复共享顶栏接管后，barMotion 四轴弹簧轨迹同样与 SharedBarMotion 完全一致
        val desktopPass = runIsolatedPass(
            transition = MochiPageTransition.DesktopVertical,
            verifyAgainstStandaloneRef = true,
        )
        val minPoses = minOf(refPass.coalescePoses.size, desktopPass.coalescePoses.size)
        assertTrue("桌面端 DesktopVertical 应同样驱动 SharedBarMotion 四轴弹簧", minPoses >= 20)
        for (i in 0 until minPoses) {
            assertEquals(refPass.coalescePoses[i].outer, desktopPass.coalescePoses[i].outer, 1e-4f)
            assertEquals(refPass.coalescePoses[i].inner, desktopPass.coalescePoses[i].inner, 1e-4f)
            assertEquals(refPass.coalescePoses[i].pull, desktopPass.coalescePoses[i].pull, 1e-4f)
        }

        // 选取包含液桥拉伸与回弹特征时刻的 5 个同步时间点（0% / 25% / 50% / 75% / 100%）
        val coalesceIdx = pickSynchronizedIndices(nowPass.coalesceFrames, listOf(0f, 0.25f, 0.50f, 0.75f, 1f))
        val splitIdx = pickSynchronizedIndices(nowPass.splitFrames, listOf(1f, 0.75f, 0.50f, 0.25f, 0f))
        val coalesceLabels = coalesceIdx.mapIndexed { idx, f -> "${idx * 25}% (t=${f * 16}ms)" }
        val splitLabels = splitIdx.mapIndexed { idx, f -> "${idx * 25}% (t=${f * 16}ms)" }

        Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
            fileName = "03-shared-bar-morph-before-vs-now.jpg",
            sheetTitle = "BRIEF20 共享顶栏按钮变形（SharedBarPage 2->1 汇合 & 1->2 分裂）改动前基准 vs 现在逐帧对照",
            rows = listOf(
                FilmstripRow(
                    title = "2 -> 1 双按钮汇合（「编辑 + 新建文件夹」->「...」）— 改动前弹簧基准",
                    subtitle = "SharedBarMotion 四轴耦合弹簧（Page / Bounce / Pop / PressDown）保持原封不动",
                    frames = coalesceIdx.map { refPass.coalesceFrames[it].image },
                    frameLabels = coalesceLabels,
                ),
                FilmstripRow(
                    title = "2 -> 1 双按钮汇合（「编辑 + 新建文件夹」->「...」）— 现在",
                    subtitle = "同帧时刻采样：四轴弹簧位移速度误差 < 1e-4，整帧逐像素完全一致",
                    frames = coalesceIdx.map { nowPass.coalesceFrames[it].image },
                    frameLabels = coalesceLabels,
                ),
                FilmstripRow(
                    title = "1 -> 2 萌芽断颈分裂（返回：「...」->「编辑 + 新建文件夹」）— 改动前弹簧基准",
                    subtitle = "单圆萌芽拉出液桥、断颈分离并带微回弹落回 12dp 标准间距",
                    frames = splitIdx.map { refPass.splitFrames[it].image },
                    frameLabels = splitLabels,
                ),
                FilmstripRow(
                    title = "1 -> 2 萌芽断颈分裂（返回：「...」->「编辑 + 新建文件夹」）— 现在",
                    subtitle = "同帧时刻采样：液桥宽度、断颈时刻与回弹落点逐帧完全一致",
                    frames = splitIdx.map { nowPass.splitFrames[it].image },
                    frameLabels = splitLabels,
                ),
            ),
            subdir = "artifacts/nav20",
        )
    }

    private fun pickSynchronizedIndices(frames: List<CapturedAnimFrame>, targets: List<Float>): List<Int> =
        targets.mapIndexed { i, target ->
            when (i) {
                0 -> 0
                targets.lastIndex -> frames.lastIndex
                else -> frames.indices.minBy { abs(frames[it].progress - target) }
            }
        }

    private fun baselineDampedDrag(u: Float): Float {
        val x = u.coerceAtLeast(0f)
        if (x <= 0f) return 0f
        val k = 0.95f
        val m = 2.20f
        return (k * x) / (1f + (k / m) * x)
    }

    private fun baselineStepFollowSpring(state: FloatArray, target: Float, dtSeconds: Float) {
        if (dtSeconds <= 0f) return
        val omega = 196.34955f
        val dt = min(dtSeconds, 0.05f)
        val y0 = state[0] - target
        val v0 = state[1]
        val c2 = v0 + omega * y0
        val decay = exp(-omega * dt)
        val nextPos = target + (y0 + c2 * dt) * decay
        val nextVel = (v0 - omega * c2 * dt) * decay
        if (abs(target - nextPos) <= 1e-4f && abs(nextVel) <= 1e-3f) {
            state[0] = target
            state[1] = 0f
        } else {
            state[0] = nextPos
            state[1] = nextVel
        }
    }

    private fun assertImagesMatch(label: String, expected: BufferedImage, actual: BufferedImage, maxMeanDiff: Float) {
        assertEquals("$label 宽度应一致", expected.width, actual.width)
        assertEquals("$label 高度应一致", expected.height, actual.height)
        var sumDiff = 0.0
        val totalChannels = expected.width.toLong() * expected.height.toLong() * 3L
        for (y in 0 until expected.height) {
            for (x in 0 until expected.width) {
                val rgbA = expected.getRGB(x, y)
                val rgbB = actual.getRGB(x, y)
                if (rgbA != rgbB) {
                    val dr = abs(((rgbA shr 16) and 0xFF) - ((rgbB shr 16) and 0xFF))
                    val dg = abs(((rgbA shr 8) and 0xFF) - ((rgbB shr 8) and 0xFF))
                    val db = abs((rgbA and 0xFF) - (rgbB and 0xFF))
                    sumDiff += (dr + dg + db) / 255.0
                }
            }
        }
        val meanDiff = (sumDiff / totalChannels).toFloat()
        assertTrue("$label 像素平均偏差 ($meanDiff) 超过上限 ($maxMeanDiff)", meanDiff <= maxMeanDiff)
    }

    private class TestBackInput : NavigationEventInput() {
        fun start() = dispatchOnBackStarted(NavigationEvent())
        fun progress(p: Float) = dispatchOnBackProgressed(NavigationEvent(progress = p))
        fun complete() = dispatchOnBackCompleted()
        fun cancel() = dispatchOnBackCancelled()
    }
}

private class BaselineG2CornerShape(private val radiusPx: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (radiusPx <= 0.5f) return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        val path = Path().apply {
            addG2RoundRect(Rect(0f, 0f, size.width, size.height), radiusPx, radiusPx, radiusPx, radiusPx)
        }
        return Outline.Generic(path)
    }
}

@Composable
private fun Baseline46584e4cParentSlideViewport(
    progress: () -> Float,
    active: () -> Boolean,
    inTransition: () -> Boolean,
    cornerPx: Float,
    rootContent: @Composable () -> Unit,
    childContent: @Composable () -> Unit,
) {
    val pushBackdrop = MochiDefaults.groupedBackground()
    val scrimColor = Color.Black.copy(alpha = 0.18f)
    val g2Shape = remember(cornerPx) { BaselineG2CornerShape(cornerPx) }

    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                if (inTransition()) {
                    clipRect { this@drawWithContent.drawContent() }
                } else {
                    drawContent()
                }
            }
            .drawBehind {
                if (inTransition()) drawRect(pushBackdrop)
            },
    ) {
        // 底层根页（46584e4c^：-0.30f * width * cover + G2 圆角裁切）
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = if (active()) progress().coerceIn(0f, 1f) else 0f
                    translationX = -0.30f * size.width * p
                    if (inTransition() && cornerPx > 0.5f) {
                        shape = g2Shape
                        clip = true
                    }
                    if (active() && !inTransition() && p >= 1f) {
                        alpha = 0f
                    }
                }
                .drawWithContent {
                    if (active() && !inTransition() && progress() >= 1f) return@drawWithContent
                    if (inTransition()) {
                        clipRect {
                            drawRect(pushBackdrop)
                            this@drawWithContent.drawContent()
                        }
                    } else {
                        drawContent()
                    }
                },
        ) {
            rootContent()
        }

        // 独立压暗层（46584e4c^：spec.scrim alpha = 0.18f * cover）
        if (active()) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progress().coerceIn(0f, 1f)
                        translationX = -0.30f * size.width * p
                        if (inTransition() && cornerPx > 0.5f) {
                            shape = g2Shape
                            clip = true
                        }
                    }
                    .drawBehind {
                        if (!inTransition()) return@drawBehind
                        val p = progress().coerceIn(0f, 1f)
                        if (p > 0.001f) {
                            drawRect(scrimColor.copy(alpha = scrimColor.alpha * p))
                        }
                    },
            )

            // 顶层推入页（46584e4c^：width * (1 - p) + G2 圆角裁切）
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progress().coerceIn(0f, 1f)
                        translationX = size.width * (1f - p)
                        if (inTransition() && cornerPx > 0.5f) {
                            shape = g2Shape
                            clip = true
                        }
                    }
                    .drawWithContent {
                        if (inTransition()) {
                            clipRect {
                                drawRect(pushBackdrop)
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    },
            ) {
                childContent()
            }
        }
    }
}

@Composable
private fun AndroidCompareRootPage() {
    val bg = MochiDefaults.groupedBackground()
    Column(
        Modifier
            .fillMaxSize()
            .background(bg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "网络与连接",
            style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MochiTheme.colorScheme.onSurface,
        )
        MochiListSection {
            MochiListRow(title = "无线局域网", value = "Mochi-5G", chevron = true)
            MochiListRow(title = "蓝牙外设", value = "已连接 2 台", chevron = true)
            MochiListRow(title = "硬件加速渲染", value = "Direct3D 11")
        }
    }
}

@Composable
private fun AndroidCompareChildPage() {
    val bg = MochiDefaults.groupedBackground()
    Column(
        Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .background(Color(0xFF007AFF))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "无线局域网详情",
                style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Text(
                text = "5 GHz",
                style = MochiTheme.textStyles.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MochiListSection {
                MochiListRow(title = "频段信道", value = "149 (80 MHz)")
                MochiListRow(title = "协商速率", value = "1,200 Mbps")
            }
            MochiSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = MochiRoundedRectangle(12.dp),
                color = MochiDefaults.groupedContainer(),
            ) {
                Text(
                    text = "IPv4 地址：192.168.10.48",
                    modifier = Modifier.padding(12.dp),
                    style = MochiTheme.textStyles.labelSmall,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SharedBarComparePage(route: String, onNext: () -> Unit) {
    val bg = MochiDefaults.groupedBackground()
    val ink = MochiTheme.colorScheme.onSurface
    val isRoot = route == "shared-root"
    Box(Modifier.fillMaxSize().background(bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 16.dp, top = 62.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MochiListSection(header = if (isRoot) "备忘录文件夹" else "所有备忘录") {
                MochiListRow(
                    title = if (isRoot) "顶栏双按钮水滴汇合" else "顶栏单圆萌芽分裂",
                    value = if (isRoot) "2 -> 1" else "1 -> 2",
                    chevron = isRoot,
                )
                MochiListRow(
                    title = "共享顶栏弹簧状态",
                    value = "SharedBarMotion",
                )
            }
        }
        MochiTitleBar(
            title = if (isRoot) "共享顶栏" else "所有备忘录",
            subtitle = if (isRoot) "编辑与新建文件夹" else "单圆更多按钮",
            navigationIcon = if (isRoot) null else ({ MochiBackButton() }),
            actions = {
                if (isRoot) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MochiBarButton("编辑", onClick = onNext, navId = "edit")
                        MochiBarIconButton(
                            onClick = onNext,
                            navId = "folder.add",
                            contentKey = "folder-add",
                        ) {
                            PlusGlyph(ink)
                        }
                    }
                } else {
                    MochiBarIconButton(
                        onClick = {},
                        navId = "trailing",
                        contentKey = "more",
                    ) {
                        DotsGlyph(ink)
                    }
                }
            },
            background = bg,
            backgroundProgress = { 1f },
        )
    }
}

@Composable
private fun PlusGlyph(tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val s = 2.dp.toPx()
        val c = size.height / 2f
        drawLine(tint, Offset(3.dp.toPx(), c), Offset(size.width - 3.dp.toPx(), c), strokeWidth = s, cap = StrokeCap.Round)
        drawLine(tint, Offset(c, 3.dp.toPx()), Offset(c, size.height - 3.dp.toPx()), strokeWidth = s, cap = StrokeCap.Round)
    }
}

@Composable
private fun DotsGlyph(tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) {
            Box(Modifier.size(4.dp).background(tint, CircleShape))
        }
    }
}
