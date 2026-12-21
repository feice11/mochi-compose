// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.util.Locale
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiScreenCorners
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@Stable
private class RecompTracker {
    var count: Int = 0
    fun reset(): Int {
        val c = count
        count = 0
        return c
    }
}

@OptIn(ExperimentalComposeUiApi::class)
class PerfNavTest {
    private val threadBean = ManagementFactory.getThreadMXBean() as ThreadMXBean
    private val phoneCorners = MochiScreenCorners(36f, 36f, 36f, 36f)
    private val tabs = persistentListOf(
        MochiTabItem("首页") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("发现") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("设置") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
    )

    private data class PerfMetrics(
        val name: String,
        val frames: Int,
        val meanMs: Double,
        val p50Ms: Double,
        val p95Ms: Double,
        val recompPerFrame: Double,
        val totalRecomp: Long,
        val allocBytesPerFrame: Long,
    )

    // 测速要渲染几百帧，平时跳过；设置环境变量 MOCHI_PERF=1 时才跑。
    @org.junit.Before
    fun requirePerfFlag() = org.junit.Assume.assumeTrue(System.getenv("MOCHI_PERF") == "1")

    @Test
    fun benchmarkAllNavigationScenarios() {
        val slide = measurePageSlidePushPop()
        val morph = measureSourceCardMorph()
        val back = measurePredictiveAndSwipeBack()
        val titleCollapse = measureLargeTitleCollapse()
        val firstFrame = measureNewPageFirstFrame()

        assertTrue(slide.meanMs > 0.0)
        assertTrue(morph.meanMs > 0.0)
        assertTrue(back.meanMs > 0.0)
        assertTrue(titleCollapse.meanMs > 0.0)
        assertTrue(firstFrame.meanMs > 0.0)
    }

    /**
     * 场景 1：页面侧推（IosPush + 物理圆角裁剪 + 液态玻璃共享顶栏按钮分裂/汇合 + 底层视差压暗），连续 480 帧。
     */
    private fun measurePageSlidePushPop(): PerfMetrics {
        val tracker = RecompTracker()
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 540, height = 960, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(
                        glass = MochiGlass(style = MochiGlassStyle.Regular),
                        scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                    ),
                    systemBarAppearance = false,
                ) {
                    SideEffect { tracker.count++ }
                    nav = rememberMochiNavigator("root")
                    MochiNavHost(navigator = nav, corners = phoneCorners) { route ->
                        SideEffect { tracker.count++ }
                        if (route == "root") {
                            SlideBenchmarkPage(
                                title = "组件目录",
                                isRoot = true,
                                tracker = tracker,
                            )
                        } else {
                            SlideBenchmarkPage(
                                title = "详情页 $route",
                                isRoot = false,
                                tracker = tracker,
                            )
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun stepFrame(): Triple<Long, Int, Long> {
                clock += 16_666_667L
                tracker.reset()
                val tid = Thread.currentThread().id
                val mem0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                val dt = System.nanoTime() - t0
                val alloc = (threadBean.getThreadAllocatedBytes(tid) - mem0).coerceAtLeast(0L)
                val recomp = tracker.reset()
                return Triple(dt, recomp, alloc)
            }

            // 预热 1 轮完整 push + pop（60 帧）使 JIT 与纹理缓存进入稳态
            repeat(4) { stepFrame() }
            nav.push("warmup")
            repeat(30) { stepFrame() }
            nav.pop()
            repeat(36) { stepFrame() }

            val totalFrames = 480
            val timesNs = LongArray(totalFrames)
            val recomps = IntArray(totalFrames)
            val allocs = LongArray(totalFrames)
            var idx = 0
            repeat(8) { cycle ->
                nav.push("detail-$cycle")
                repeat(30) {
                    val (dt, rc, al) = stepFrame()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                nav.pop()
                repeat(30) {
                    val (dt, rc, al) = stepFrame()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
            }
            var drain = 0
            while ((nav.entries.size > 1 || nav.isTransitioning) && drain++ < 60) {
                stepFrame()
            }
            stepFrame()
            return reportMetrics("page_slide_push_pop", timesNs, recomps, allocs)
        } finally {
            runCatching { scene.close() }
        }
    }

    /**
     * 场景 2：来源卡片变形（mochiNavSource + mochiNavSharedElement + 底部玻璃标签栏收起代画 + 顶栏遮挡物渐隐），连续 480 帧。
     */
    private fun measureSourceCardMorph(): PerfMetrics {
        val tracker = RecompTracker()
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 540, height = 960, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(
                        glass = MochiGlass(style = MochiGlassStyle.Regular),
                        scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                    ),
                    systemBarAppearance = false,
                ) {
                    SideEffect { tracker.count++ }
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(navigator = nav, corners = phoneCorners) { route ->
                        SideEffect { tracker.count++ }
                        if (route == "home") {
                            MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                                SourceHomeBenchmarkPage(tracker = tracker)
                            }
                        } else {
                            SourceDetailBenchmarkPage(route = route, tracker = tracker)
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun stepFrame(): Triple<Long, Int, Long> {
                clock += 16_666_667L
                tracker.reset()
                val tid = Thread.currentThread().id
                val mem0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                val dt = System.nanoTime() - t0
                val alloc = (threadBean.getThreadAllocatedBytes(tid) - mem0).coerceAtLeast(0L)
                val recomp = tracker.reset()
                return Triple(dt, recomp, alloc)
            }

            // 预热 1 轮展开 + 收回
            repeat(4) { stepFrame() }
            nav.push("detail-warm", from = "card-0")
            repeat(36) { stepFrame() }
            nav.pop()
            var warmDrain = 0
            while ((nav.entries.size > 1 || nav.isTransitioning) && warmDrain++ < 60) {
                stepFrame()
            }
            stepFrame()

            val totalFrames = 480
            val timesNs = LongArray(totalFrames)
            val recomps = IntArray(totalFrames)
            val allocs = LongArray(totalFrames)
            var idx = 0
            repeat(8) { cycle ->
                val cardKey = "card-${cycle % 4}"
                nav.push("detail-$cycle", from = cardKey)
                repeat(30) {
                    val (dt, rc, al) = stepFrame()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                nav.pop()
                repeat(30) {
                    val (dt, rc, al) = stepFrame()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                var cycleDrain = 0
                while ((nav.entries.size > 1 || nav.isTransitioning) && cycleDrain++ < 60) {
                    stepFrame()
                }
            }
            stepFrame()
            return reportMetrics("source_card_morph", timesNs, recomps, allocs)
        } finally {
            runCatching { scene.close() }
        }
    }

    /**
     * 场景 3：预测性返回与全屏跟手滑动返回（含侧推页跟手拖动 + 来源变形页跟手缩小偏移），连续 480 帧。
     */
    private fun measurePredictiveAndSwipeBack(): PerfMetrics {
        val tracker = RecompTracker()
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 540, height = 960, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(
                        glass = MochiGlass(style = MochiGlassStyle.Regular),
                        scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                    ),
                    systemBarAppearance = false,
                ) {
                    SideEffect { tracker.count++ }
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(navigator = nav, corners = phoneCorners) { route ->
                        SideEffect { tracker.count++ }
                        when (route) {
                            "home" -> MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                                SourceHomeBenchmarkPage(tracker = tracker)
                            }

                            "slide-detail" -> SlideBenchmarkPage(
                                title = "侧推返回测试",
                                isRoot = false,
                                tracker = tracker,
                            )

                            else -> SourceDetailBenchmarkPage(route = route, tracker = tracker)
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun stepPlain() {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            fun stepMeasured(): Triple<Long, Int, Long> {
                clock += 16_666_667L
                tracker.reset()
                val tid = Thread.currentThread().id
                val mem0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                val dt = System.nanoTime() - t0
                val alloc = (threadBean.getThreadAllocatedBytes(tid) - mem0).coerceAtLeast(0L)
                val recomp = tracker.reset()
                return Triple(dt, recomp, alloc)
            }

            repeat(4) { stepPlain() }
            nav.push("slide-detail")
            repeat(34) { stepPlain() }

            // 预热一次跟手拖动与取消回弹
            scene.sendPointerEvent(PointerEventType.Press, Offset(32f, 480f), timeMillis = clock / 1_000_000L, type = PointerType.Touch)
            for (step in 1..15) {
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    Offset(32f + step * 20f, 480f),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Touch,
                )
                stepPlain()
            }
            for (step in 14 downTo 1) {
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    Offset(32f + step * 20f, 480f),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Touch,
                )
                stepPlain()
            }
            scene.sendPointerEvent(PointerEventType.Release, Offset(40f, 480f), timeMillis = clock / 1_000_000L, type = PointerType.Touch)
            repeat(28) { stepPlain() }

            val totalFrames = 480
            val timesNs = LongArray(totalFrames)
            val recomps = IntArray(totalFrames)
            val allocs = LongArray(totalFrames)
            var idx = 0

            // 前 240 帧：侧推页 6 轮跟手拖动（向右拖开 25 帧 + 向左甩回取消恢复 15 帧）
            repeat(6) {
                var x = 28f
                scene.sendPointerEvent(PointerEventType.Press, Offset(x, 480f), timeMillis = clock / 1_000_000L, type = PointerType.Touch)
                repeat(25) {
                    x += 16f
                    scene.sendPointerEvent(
                        PointerEventType.Move,
                        Offset(x, 480f),
                        timeMillis = (clock + 8_000_000L) / 1_000_000L,
                        type = PointerType.Touch,
                    )
                    val (dt, rc, al) = stepMeasured()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                repeat(5) {
                    x -= 48f
                    scene.sendPointerEvent(
                        PointerEventType.Move,
                        Offset(x, 480f),
                        timeMillis = (clock + 8_000_000L) / 1_000_000L,
                        type = PointerType.Touch,
                    )
                    val (dt, rc, al) = stepMeasured()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                scene.sendPointerEvent(
                    PointerEventType.Release,
                    Offset(x, 480f),
                    timeMillis = (clock + 8_000_000L) / 1_000_000L,
                    type = PointerType.Touch,
                )
                repeat(10) {
                    val (dt, rc, al) = stepMeasured()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                repeat(18) { stepPlain() }
            }

            // 切到来源卡片页，测后 240 帧：来源变形页 6 轮预测性跟手拖动 + 取消弹回
            nav.pop()
            repeat(34) { stepPlain() }
            nav.push("source-back", from = "card-0")
            repeat(36) { stepPlain() }

            repeat(6) {
                var x = 28f
                var y = 480f
                scene.sendPointerEvent(PointerEventType.Press, Offset(x, y), timeMillis = clock / 1_000_000L, type = PointerType.Touch)
                repeat(25) {
                    x += 14f
                    y += 3f
                    scene.sendPointerEvent(
                        PointerEventType.Move,
                        Offset(x, y),
                        timeMillis = (clock + 8_000_000L) / 1_000_000L,
                        type = PointerType.Touch,
                    )
                    val (dt, rc, al) = stepMeasured()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                repeat(5) {
                    x -= 45f
                    scene.sendPointerEvent(
                        PointerEventType.Move,
                        Offset(x, y),
                        timeMillis = (clock + 8_000_000L) / 1_000_000L,
                        type = PointerType.Touch,
                    )
                    val (dt, rc, al) = stepMeasured()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                scene.sendPointerEvent(
                    PointerEventType.Release,
                    Offset(x, y),
                    timeMillis = (clock + 8_000_000L) / 1_000_000L,
                    type = PointerType.Touch,
                )
                repeat(10) {
                    val (dt, rc, al) = stepMeasured()
                    timesNs[idx] = dt
                    recomps[idx] = rc
                    allocs[idx] = al
                    idx++
                }
                repeat(18) { stepPlain() }
            }
            return reportMetrics("predictive_swipe_back", timesNs, recomps, allocs)
        } finally {
            runCatching { scene.close() }
        }
    }

    /**
     * 场景 4：大标题折叠与展开（MochiLargeTitleScaffold + 副标题 + 液态玻璃顶栏按钮 + 渐进边缘模糊 + 列表卡片），连续 480 帧。
     */
    private fun measureLargeTitleCollapse(): PerfMetrics {
        val tracker = RecompTracker()
        val scrollState = ScrollState(initial = 0)
        val scene = ImageComposeScene(width = 540, height = 960, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(
                        glass = MochiGlass(style = MochiGlassStyle.Regular),
                        scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                    ),
                    systemBarAppearance = false,
                ) {
                    SideEffect { tracker.count++ }
                    val nav = rememberMochiNavigator("catalog")
                    MochiNavHost(navigator = nav, corners = phoneCorners) {
                        SideEffect { tracker.count++ }
                        MochiLargeTitleScaffold(
                            title = "组件与导航目录",
                            subtitle = "大标题折叠模糊交接基准",
                            scrollState = scrollState,
                            navigationIcon = {
                                SideEffect { tracker.count++ }
                                MochiBackButton(onClick = {})
                            },
                            actions = {
                                SideEffect { tracker.count++ }
                                MochiBarButton(text = "筛选", onClick = {}, navId = "filter")
                            },
                        ) {
                            SideEffect { tracker.count++ }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                repeat(18) { i ->
                                    SideEffect { tracker.count++ }
                                    NavBenchCard(
                                        index = i,
                                        title = "导航性能测试条目 #$i",
                                        subtitle = "滚动折叠与渐进边缘模糊采样负载",
                                        trailing = "启用",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun stepScroll(delta: Float, record: Boolean): Triple<Long, Int, Long> {
                clock += 16_666_667L
                if (!record) {
                    scrollState.dispatchRawDelta(delta)
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    return Triple(0L, 0, 0L)
                }
                tracker.reset()
                val tid = Thread.currentThread().id
                val mem0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                scrollState.dispatchRawDelta(delta)
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                val dt = System.nanoTime() - t0
                val alloc = (threadBean.getThreadAllocatedBytes(tid) - mem0).coerceAtLeast(0L)
                val recomp = tracker.reset()
                return Triple(dt, recomp, alloc)
            }

            // 预热 60 帧（覆盖展开 -> 完全折叠 -> 列表深滚 -> 回顶展开）
            for (i in 0 until 30) stepScroll(10f, record = false)
            for (i in 0 until 30) stepScroll(-10f, record = false)

            val totalFrames = 480
            val timesNs = LongArray(totalFrames)
            val recomps = IntArray(totalFrames)
            val allocs = LongArray(totalFrames)
            for (i in 0 until totalFrames) {
                // 每 80 帧一个完整折叠+深滚+展开周期（40 帧向下滚 320px，40 帧向上滚回 0px）
                val phase = i % 80
                val delta = if (phase < 40) 8f else -8f
                val (dt, rc, al) = stepScroll(delta, record = true)
                timesNs[i] = dt
                recomps[i] = rc
                allocs[i] = al
            }
            return reportMetrics("large_title_collapse", timesNs, recomps, allocs)
        } finally {
            runCatching { scene.close() }
        }
    }

    /**
     * 场景 5：进入新页面时的首帧耗时（首次组合 + 测量布局 + 圆角遮罩与共享顶栏接管 + 首帧渲染），连续测量 200 次全新路由进入首帧。
     */
    private fun measureNewPageFirstFrame(): PerfMetrics {
        val tracker = RecompTracker()
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 540, height = 960, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(
                        glass = MochiGlass(style = MochiGlassStyle.Regular),
                        scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                    ),
                    systemBarAppearance = false,
                ) {
                    SideEffect { tracker.count++ }
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(navigator = nav, corners = phoneCorners) { route ->
                        SideEffect { tracker.count++ }
                        if (route == "home") {
                            SourceHomeBenchmarkPage(tracker = tracker)
                        } else {
                            MochiLargeTitleScaffold(
                                title = "新页面 $route",
                                subtitle = "首帧组合与排版耗时测试",
                                navigationIcon = {
                                    SideEffect { tracker.count++ }
                                    MochiBackButton()
                                },
                                actions = {
                                    SideEffect { tracker.count++ }
                                    MochiBarIconButton(onClick = {}, navId = "more", contentKey = "more") {
                                        Box(Modifier.size(16.dp).background(Color(0xFF1F6FEB), CircleShape))
                                    }
                                },
                            ) {
                                SideEffect { tracker.count++ }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    repeat(8) { idx ->
                                        SideEffect { tracker.count++ }
                                        NavBenchCard(
                                            index = idx,
                                            title = "$route 设置项 #$idx",
                                            subtitle = "首帧渲染负载卡片",
                                            trailing = "默认值",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun stepUnmeasured() {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }

            fun settleToHome() {
                var guard = 0
                while ((nav.entries.size > 1 || nav.isTransitioning) && guard++ < 80) {
                    stepUnmeasured()
                }
                stepUnmeasured()
            }

            // 预热 8 次新页面进入与退出
            repeat(4) { stepUnmeasured() }
            repeat(8) { w ->
                if (w % 2 == 0) {
                    nav.push("warm-slide-$w")
                } else {
                    nav.push("warm-src-$w", from = "card-0")
                }
                var openGuard = 0
                while (nav.isTransitioning && openGuard++ < 60) {
                    stepUnmeasured()
                }
                nav.pop()
                settleToHome()
            }

            // 正式测量 120 次全新路由进入首帧（60 次侧推新页 + 60 次来源变形新页）
            val samples = 120
            val timesNs = LongArray(samples)
            val recomps = IntArray(samples)
            val allocs = LongArray(samples)
            for (i in 0 until samples) {
                tracker.reset()
                clock += 16_666_667L
                val tid = Thread.currentThread().id
                val mem0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                if (i % 2 == 0) {
                    nav.push("fresh-slide-$i")
                } else {
                    nav.push("fresh-source-$i", from = "card-${i % 4}")
                }
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                timesNs[i] = System.nanoTime() - t0
                allocs[i] = (threadBean.getThreadAllocatedBytes(tid) - mem0).coerceAtLeast(0L)
                recomps[i] = tracker.reset()

                // 完整推进完成打开与退出回到干净的 home 静止态，准备下一次全新路由首帧测量
                var openGuard = 0
                while (nav.isTransitioning && openGuard++ < 60) {
                    stepUnmeasured()
                }
                nav.pop()
                settleToHome()
            }
            return reportMetrics("new_page_first_frame", timesNs, recomps, allocs)
        } finally {
            runCatching { scene.close() }
        }
    }

    private fun reportMetrics(name: String, timesNs: LongArray, recomps: IntArray, allocs: LongArray): PerfMetrics {
        val sortedNs = timesNs.sortedArray()
        val n = timesNs.size
        val meanMs = timesNs.average() / 1_000_000.0
        val p50Ms = sortedNs[n / 2] / 1_000_000.0
        val p95Ms = sortedNs[((n * 95) / 100).coerceAtMost(n - 1)] / 1_000_000.0
        val totalRecomp = recomps.sumOf { it.toLong() }
        val recompPerFrame = totalRecomp.toDouble() / n
        val avgAllocBytes = (allocs.sumOf { it } / n)
        println(
            String.format(
                Locale.US,
                "PERF_NAV [%s]: frames=%d, mean=%.3fms, p50=%.3fms, p95=%.3fms, recomp/frame=%.2f (total=%d), alloc/frame=%dB (%.1fKB)",
                name,
                n,
                meanMs,
                p50Ms,
                p95Ms,
                recompPerFrame,
                totalRecomp,
                avgAllocBytes,
                avgAllocBytes / 1024.0,
            ),
        )
        return PerfMetrics(name, n, meanMs, p50Ms, p95Ms, recompPerFrame, totalRecomp, avgAllocBytes)
    }
}

@Composable
private fun SlideBenchmarkPage(title: String, isRoot: Boolean, tracker: RecompTracker) {
    SideEffect { tracker.count++ }
    MochiCompactTitleScaffold(
        title = title,
        navigationIcon = if (!isRoot) {
            {
                SideEffect { tracker.count++ }
                MochiBackButton()
            }
        } else {
            null
        },
        actions = {
            SideEffect { tracker.count++ }
            if (isRoot) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiBarButton(text = "编辑", onClick = {}, navId = "edit")
                    MochiBarIconButton(onClick = {}, navId = "add", contentKey = "plus") {
                        Box(Modifier.size(16.dp).background(Color(0xFF1F6FEB), CircleShape))
                    }
                }
            } else {
                MochiBarIconButton(onClick = {}, navId = "more", contentKey = "dots") {
                    Box(Modifier.size(16.dp).background(Color(0xFF1D624E), CircleShape))
                }
            }
        },
    ) {
        SideEffect { tracker.count++ }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(10) { idx ->
                SideEffect { tracker.count++ }
                NavBenchCard(
                    index = idx,
                    title = "$title 条目 #$idx",
                    subtitle = "侧推转场与共享顶栏基准负载",
                    trailing = "详情",
                )
            }
        }
    }
}

@Composable
private fun SourceHomeBenchmarkPage(tracker: RecompTracker) {
    SideEffect { tracker.count++ }
    val palette = remember {
        listOf(Color(0xFF3C5B85), Color(0xFF1D624E), Color(0xFFB85D3B), Color(0xFF6B4E9B))
    }
    MochiCompactTitleScaffold(
        title = "卡片广场",
        actions = {
            SideEffect { tracker.count++ }
            MochiBarButton(text = "管理", onClick = {}, navId = "manage")
        },
    ) {
        SideEffect { tracker.count++ }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { idx ->
                SideEffect { tracker.count++ }
                MochiSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .mochiNavSource("card-$idx", 22.dp, Color.White),
                    shape = MochiRoundedRectangle(22.dp),
                    color = Color.White,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .mochiNavSharedElement(
                                    key = "hero-$idx",
                                    shape = MochiRoundedRectangle(14.dp),
                                )
                                .background(palette[idx % palette.size], MochiRoundedRectangle(14.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("来源变形卡片 #$idx")
                            Text("连续曲率 G2 展开与共享封面飞行", color = Color(0xFF6E6E73))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceDetailBenchmarkPage(route: String, tracker: RecompTracker) {
    SideEffect { tracker.count++ }
    val heroIdx = (route.hashCode() and 0x7FFFFFFF) % 4
    MochiCompactTitleScaffold(
        title = "卡片详情",
        navigationIcon = {
            SideEffect { tracker.count++ }
            MochiBackButton()
        },
    ) {
        SideEffect { tracker.count++ }
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .mochiNavSharedElement(
                    key = "hero-$heroIdx",
                    shape = MochiRoundedRectangle(24.dp),
                )
                .background(Color(0xFF3C5B85), MochiRoundedRectangle(24.dp)),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(8) { idx ->
                SideEffect { tracker.count++ }
                NavBenchCard(
                    index = idx,
                    title = "详情属性 #$idx",
                    subtitle = "容器展开期间平滑交叉显影",
                    trailing = "正常",
                )
            }
        }
    }
}

@Composable
private fun NavBenchCard(index: Int, title: String, subtitle: String, trailing: String) {
    val accent = when (index and 3) {
        0 -> Color(0xFF3C5B85)
        1 -> Color(0xFF1D624E)
        2 -> Color(0xFFB85D3B)
        else -> Color(0xFF6B4E9B)
    }
    MochiSurface(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = MochiRoundedRectangle(20.dp),
        color = Color.White,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).background(accent, MochiRoundedRectangle(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title)
                Text(subtitle, color = Color(0xFF6E6E73))
            }
            Spacer(Modifier.width(8.dp))
            Text(trailing, color = Color(0xFF6E6E73))
        }
    }
}
