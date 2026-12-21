// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiBottomToolbar
import ui.feice.mochi.basic.MochiFloatingToolbar
import ui.feice.mochi.basic.MochiKeyboardToolbar
import ui.feice.mochi.basic.MochiSearchToolbar
import ui.feice.mochi.basic.MochiSelectionToolbar
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarBehavior
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabBarScrollBehavior
import ui.feice.mochi.basic.MochiTabBarSearch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class, InternalComposeTracingApi::class)
class PerfBarsTest {
    private data class ScenarioMetrics(
        val name: String,
        val frames: Int,
        val meanMs: Double,
        val p95Ms: Double,
        val basicRecompPerFrame: Double,
        val totalRecompPerFrame: Double,
        val allocBytesPerFrame: Long,
    )

    private object RecompTracer : CompositionTracer {
        var active: Boolean = false
        var basicCount: Long = 0L
        var totalCount: Long = 0L

        override fun isTraceInProgress(): Boolean = active

        override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
            if (!active) return
            totalCount++
            if (info.startsWith("ui.feice.mochi.basic.")) {
                basicCount++
            }
        }

        override fun traceEventEnd() = Unit
    }

    private val threadMxBean: ThreadMXBean = ManagementFactory.getThreadMXBean() as ThreadMXBean

    private val fiveTabs = persistentListOf(
        MochiTabItem(
            label = "组件目录",
            selectedIcon = { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
            badge = "3",
        ) { tint -> Box(Modifier.size(20.dp).background(tint, MochiRoundedRectangle(6.dp))) },
        MochiTabItem(
            label = "液态玻璃",
            selectedIcon = { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
        ) { tint -> Box(Modifier.size(20.dp).background(tint, MochiRoundedRectangle(6.dp))) },
        MochiTabItem(
            label = "导航架构",
            selectedIcon = { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
            badge = "",
        ) { tint -> Box(Modifier.size(20.dp).background(tint, MochiRoundedRectangle(6.dp))) },
        MochiTabItem(
            label = "动效曲线",
            selectedIcon = { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
        ) { tint -> Box(Modifier.size(20.dp).background(tint, MochiRoundedRectangle(6.dp))) },
        MochiTabItem(
            label = "系统设置",
            selectedIcon = { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
            badge = "99+",
        ) { tint -> Box(Modifier.size(20.dp).background(tint, MochiRoundedRectangle(6.dp))) },
    )

    private val fixedRowTabs = persistentListOf("全部", "未读", "星标", "归档", "提及")
    private val scrollableRowTabs = List(12) { "分类标签 #$it" }.toImmutableList()

    // 测速要渲染几百帧，平时跳过；设置环境变量 MOCHI_PERF=1 时才跑。
    @org.junit.Before
    fun requirePerfFlag() = org.junit.Assume.assumeTrue(System.getenv("MOCHI_PERF") == "1")

    @Test
    fun benchmarkAllBarScenarios() {
        val results = listOf(
            benchmarkTabBarSwitch(
                name = "solid_tabbar_switch",
                glass = false,
                behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
                toggleSearch = false,
            ),
            benchmarkTabBarSwitch(
                name = "glass_tabbar_switch_search",
                glass = true,
                behavior = MochiTabBarDefaults.behavior(showLabels = true, selectedLabelOnly = true),
                toggleSearch = true,
            ),
            benchmarkTabBarPressDrag(
                name = "solid_tabbar_press_drag",
                glass = false,
                behavior = MochiTabBarDefaults.behavior(showLabels = true, selectedLabelOnly = true),
            ),
            benchmarkTabBarPressDrag(
                name = "glass_tabbar_press_drag",
                glass = true,
                behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
            ),
            benchmarkTabBarScrollCollapse(
                name = "tabbar_scroll_collapse",
            ),
            benchmarkTabRowSwitch(
                name = "tabrow_switch",
            ),
            benchmarkToolbarsInteractive(
                name = "toolbars_interactive",
            ),
        )

        println("================ PERF_BARS_SUMMARY_BEGIN ================")
        for (r in results) {
            println(
                String.format(
                    Locale.US,
                    "PERF_BARS | %-28s | frames=%d | mean=%.3f ms | p95=%.3f ms | basicRecomp=%.2f/f | totalRecomp=%.2f/f | alloc=%d B/f (%.2f KB/f)",
                    r.name,
                    r.frames,
                    r.meanMs,
                    r.p95Ms,
                    r.basicRecompPerFrame,
                    r.totalRecompPerFrame,
                    r.allocBytesPerFrame,
                    r.allocBytesPerFrame / 1024.0,
                ),
            )
            assertTrue("Expected positive mean frame time for ${r.name}", r.meanMs > 0.0)
        }
        println("================ PERF_BARS_SUMMARY_END ================")
    }

    private fun benchmarkTabBarSwitch(
        name: String,
        glass: Boolean,
        behavior: MochiTabBarBehavior,
        toggleSearch: Boolean,
    ): ScenarioMetrics {
        val warmupFrames = 30
        val measureFrames = 300
        val jumpOrder = intArrayOf(0, 1, 3, 2, 4, 0, 2, 4, 1, 3)

        fun runPass(traceRecomp: Boolean): ScenarioMetrics {
            var selectedIndex by mutableIntStateOf(0)
            var searchActive by mutableStateOf(false)
            var searchQuery by mutableStateOf("")
            var scrollOffsetPx by mutableFloatStateOf(0f)

            val materials = if (glass) {
                mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular))
            } else {
                MochiMaterials()
            }

            val scene = ImageComposeScene(width = 480, height = 300, density = Density(1.5f)) {
                MochiTheme(colors = lightColorScheme(), materials = materials, systemBarAppearance = false) {
                    val backdrop = if (glass) rememberMochiBackdrop(Color(0xFFF2F2F7)) else null
                    Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .then(if (backdrop != null) Modifier.mochiBackdropSource(backdrop) else Modifier),
                        ) {
                            BackdropStripeField(offsetY = { scrollOffsetPx })
                        }
                        CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                            MochiTabBar(
                                selectedIndex = selectedIndex,
                                onSelect = { selectedIndex = it },
                                items = fiveTabs,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                                behavior = behavior,
                                windowInsets = WindowInsets(0, 0, 0, 0),
                                search = MochiTabBarSearch(
                                    active = searchActive,
                                    onActiveChange = { searchActive = it },
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                ),
                                accessory = { inline ->
                                    Row(
                                        Modifier.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(Modifier.size(if (inline) 20.dp else 28.dp).background(Color(0xFF3D7BF7), CircleShape))
                                        Text(if (inline) "正在播放" else "正在播放 · 液态玻璃交响曲")
                                    }
                                },
                            )
                        }
                    }
                }
            }

            return executeFrames(
                name = name,
                scene = scene,
                warmupFrames = warmupFrames,
                measureFrames = measureFrames,
                traceRecomp = traceRecomp,
            ) { frame, _ ->
                scrollOffsetPx = (sin(frame * 0.05f) * 40f)
                if (frame % 24 == 0) {
                    val step = (frame / 24) % jumpOrder.size
                    selectedIndex = jumpOrder[step]
                }
                if (toggleSearch && frame % 72 == 36) {
                    searchActive = !searchActive
                    if (searchActive) searchQuery = "Mochi ${frame / 72}" else searchQuery = ""
                }
            }
        }

        val timed = runPass(traceRecomp = false)
        val traced = runPass(traceRecomp = true)
        return timed.copy(
            basicRecompPerFrame = traced.basicRecompPerFrame,
            totalRecompPerFrame = traced.totalRecompPerFrame,
        )
    }

    private fun benchmarkTabBarPressDrag(name: String, glass: Boolean, behavior: MochiTabBarBehavior): ScenarioMetrics {
        val warmupFrames = 30
        val measureFrames = 300
        val sceneW = 480
        val sceneH = 300
        val barY = sceneH - 54f

        fun runPass(traceRecomp: Boolean): ScenarioMetrics {
            var selectedIndex by mutableIntStateOf(0)
            var scrollOffsetPx by mutableFloatStateOf(0f)

            val materials = if (glass) {
                mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular))
            } else {
                MochiMaterials()
            }

            val scene = ImageComposeScene(width = sceneW, height = sceneH, density = Density(1.5f)) {
                MochiTheme(colors = lightColorScheme(), materials = materials, systemBarAppearance = false) {
                    val backdrop = if (glass) rememberMochiBackdrop(Color(0xFFF2F2F7)) else null
                    Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .then(if (backdrop != null) Modifier.mochiBackdropSource(backdrop) else Modifier),
                        ) {
                            BackdropStripeField(offsetY = { scrollOffsetPx })
                        }
                        CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                            MochiTabBar(
                                selectedIndex = selectedIndex,
                                onSelect = { selectedIndex = it },
                                items = fiveTabs,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                                behavior = behavior,
                                windowInsets = WindowInsets(0, 0, 0, 0),
                            )
                        }
                    }
                }
            }

            var pressed = false
            return executeFrames(
                name = name,
                scene = scene,
                warmupFrames = warmupFrames,
                measureFrames = measureFrames,
                traceRecomp = traceRecomp,
                onFinish = { clock ->
                    if (pressed) {
                        scene.sendPointerEvent(PointerEventType.Release, position = Offset(270f, barY), timeMillis = clock / 1_000_000L)
                    }
                },
            ) { frame, clock ->
                scrollOffsetPx = (frame % 120) * 1.5f
                // 每 90 帧完成一次：按下 -> 从左外侧橡皮筋滑到右外侧橡皮筋再滑回 -> 松手 -> 再按下，覆盖按压起落与连续滑选全程
                val cycle = frame % 90
                when (cycle) {
                    0 -> {
                        scene.sendPointerEvent(PointerEventType.Press, position = Offset(72f, barY), timeMillis = clock / 1_000_000L)
                        pressed = true
                    }

                    in 1..74 -> {
                        val u = cycle / 74f
                        val wave = if (u <= 0.5f) u * 2f else (1f - u) * 2f
                        // 横跨 [-16, sceneW + 16] 以覆盖首尾橡皮筋越界与全部 5 个标签格
                        val x = -16f + wave * (sceneW + 32f)
                        val dy = sin(cycle * 0.2f) * 8f
                        scene.sendPointerEvent(PointerEventType.Move, position = Offset(x, barY + dy), timeMillis = clock / 1_000_000L)
                    }

                    75 -> {
                        val releaseX = 64f + ((frame / 90) % 5) * 86f
                        scene.sendPointerEvent(PointerEventType.Move, position = Offset(releaseX, barY), timeMillis = clock / 1_000_000L)
                        scene.sendPointerEvent(PointerEventType.Release, position = Offset(releaseX, barY), timeMillis = clock / 1_000_000L)
                        pressed = false
                    }
                }
            }
        }

        val timed = runPass(traceRecomp = false)
        val traced = runPass(traceRecomp = true)
        return timed.copy(
            basicRecompPerFrame = traced.basicRecompPerFrame,
            totalRecompPerFrame = traced.totalRecompPerFrame,
        )
    }

    private fun benchmarkTabBarScrollCollapse(name: String): ScenarioMetrics {
        val warmupFrames = 30
        val measureFrames = 300

        fun runPass(traceRecomp: Boolean): ScenarioMetrics {
            var selectedIndex by mutableIntStateOf(1)
            var scrollOffsetPx by mutableFloatStateOf(0f)
            var scrollBehaviorRef: MochiTabBarScrollBehavior? = null
            var searchActive by mutableStateOf(false)
            var query by mutableStateOf("")

            val scene = ImageComposeScene(width = 480, height = 320, density = Density(1.5f)) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                    systemBarAppearance = false,
                ) {
                    val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                    val scrollBehavior = rememberMochiTabBarScrollBehavior()
                    scrollBehaviorRef = scrollBehavior
                    Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) {
                        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                            BackdropStripeField(offsetY = { scrollOffsetPx })
                        }
                        CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                            MochiTabBar(
                                selectedIndex = selectedIndex,
                                onSelect = { selectedIndex = it },
                                items = fiveTabs,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                                scrollBehavior = scrollBehavior,
                                windowInsets = WindowInsets(0, 0, 0, 0),
                                search = MochiTabBarSearch(
                                    active = searchActive,
                                    onActiveChange = { searchActive = it },
                                    query = query,
                                    onQueryChange = { query = it },
                                ),
                                accessory = { inline ->
                                    Row(
                                        Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(Modifier.size(if (inline) 18.dp else 26.dp).background(Color(0xFF1D624E), CircleShape))
                                        Text(if (inline) "迷你播放" else "迷你播放条 · 向下滚动自动收起同行")
                                    }
                                },
                            )
                        }
                    }
                }
            }

            return executeFrames(
                name = name,
                scene = scene,
                warmupFrames = warmupFrames,
                measureFrames = measureFrames,
                traceRecomp = traceRecomp,
            ) { frame, _ ->
                // 每 60 帧切换滚动方向：前 30 帧向下滚（dy < 0 触发收起），后 30 帧向上滚（dy > 0 触发展开）
                val downward = (frame / 30) % 2 == 0
                val dy = if (downward) -18f else 18f
                scrollOffsetPx += dy * 0.5f
                scrollBehaviorRef?.nestedScrollConnection?.onPostScroll(
                    consumed = Offset(0f, dy),
                    available = Offset.Zero,
                    source = NestedScrollSource.UserInput,
                )
            }
        }

        val timed = runPass(traceRecomp = false)
        val traced = runPass(traceRecomp = true)
        return timed.copy(
            basicRecompPerFrame = traced.basicRecompPerFrame,
            totalRecompPerFrame = traced.totalRecompPerFrame,
        )
    }

    private fun benchmarkTabRowSwitch(name: String): ScenarioMetrics {
        val warmupFrames = 30
        val measureFrames = 300

        fun runPass(traceRecomp: Boolean): ScenarioMetrics {
            var fixedSelected by mutableIntStateOf(0)
            var scrollableSelected by mutableIntStateOf(0)

            val scene = ImageComposeScene(width = 480, height = 200, density = Density(1.5f)) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Column(
                        Modifier.fillMaxSize().background(Color.White).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MochiTabRow(
                            tabs = fixedRowTabs,
                            selectedIndex = fixedSelected,
                            onSelect = { fixedSelected = it },
                            scrollable = false,
                        )
                        MochiTabRow(
                            tabs = scrollableRowTabs,
                            selectedIndex = scrollableSelected,
                            onSelect = { scrollableSelected = it },
                            scrollable = true,
                        )
                    }
                }
            }

            return executeFrames(
                name = name,
                scene = scene,
                warmupFrames = warmupFrames,
                measureFrames = measureFrames,
                traceRecomp = traceRecomp,
            ) { frame, _ ->
                if (frame % 18 == 0) {
                    val step = frame / 18
                    fixedSelected = (step * 2 + 1) % fixedRowTabs.size
                    scrollableSelected = (step * 3 + 1) % scrollableRowTabs.size
                }
            }
        }

        val timed = runPass(traceRecomp = false)
        val traced = runPass(traceRecomp = true)
        return timed.copy(
            basicRecompPerFrame = traced.basicRecompPerFrame,
            totalRecompPerFrame = traced.totalRecompPerFrame,
        )
    }

    private fun benchmarkToolbarsInteractive(name: String): ScenarioMetrics {
        val warmupFrames = 30
        val measureFrames = 300

        fun runPass(traceRecomp: Boolean): ScenarioMetrics {
            var scrollOffsetPx by mutableFloatStateOf(0f)
            var selectionTitle by mutableStateOf<String?>("已选择 1 项")
            var searchQuery by mutableStateOf("")

            val scene = ImageComposeScene(width = 480, height = 420, density = Density(1.5f)) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                    systemBarAppearance = false,
                ) {
                    MochiToolbarScaffold(
                        toolbar = {
                            Column(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                MochiFloatingToolbar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                                    MochiBarGroupItem(onClick = {}) {
                                        Box(Modifier.size(18.dp).background(Color(0xFF1F6FEB), CircleShape))
                                    }
                                    MochiBarGroupItem(onClick = {}) {
                                        Box(Modifier.size(18.dp).background(Color(0xFF1D624E), CircleShape))
                                    }
                                    MochiBarGroupItem(onClick = {}) {
                                        Box(Modifier.size(18.dp).background(Color(0xFFB85D3B), CircleShape))
                                    }
                                }
                                MochiSelectionToolbar(
                                    title = selectionTitle,
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                    leading = {
                                        MochiBarButton(text = "全选", onClick = {})
                                    },
                                    trailing = {
                                        MochiBarIconButton(onClick = {}) {
                                            Box(Modifier.size(18.dp).background(Color(0xFFD93829), CircleShape))
                                        }
                                    },
                                )
                                MochiSearchToolbar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                    leading = {
                                        MochiBarIconButton(onClick = {}) {
                                            Box(Modifier.size(18.dp).background(Color(0xFF3C5B85), CircleShape))
                                        }
                                    },
                                )
                                MochiBottomToolbar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                                    MochiBarGroup {
                                        MochiBarGroupItem(onClick = {}) {
                                            Box(Modifier.size(18.dp).background(Color(0xFF6B4E9B), CircleShape))
                                        }
                                        MochiBarGroupItem(onClick = {}) {
                                            Box(Modifier.size(18.dp).background(Color(0xFF1F6FEB), CircleShape))
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    MochiBarButton(text = "完成", onClick = {})
                                }
                                MochiKeyboardToolbar(
                                    onDone = {},
                                    onPrevious = {},
                                    onNext = {},
                                )
                            }
                        },
                    ) {
                        BackdropStripeField(offsetY = { scrollOffsetPx })
                    }
                }
            }

            return executeFrames(
                name = name,
                scene = scene,
                warmupFrames = warmupFrames,
                measureFrames = measureFrames,
                traceRecomp = traceRecomp,
            ) { frame, _ ->
                // 每帧滚动底层内容，同时高频更新搜索栏输入与多选栏计数标题
                scrollOffsetPx = (sin(frame * 0.07f) * 90f)
                if (frame % 6 == 0) {
                    val step = frame / 6
                    searchQuery = "关键词${step % 20}"
                }
                if (frame % 15 == 0) {
                    val count = (frame / 15) % 6
                    selectionTitle = if (count == 0) null else "已选择 $count 项"
                }
            }
        }

        val timed = runPass(traceRecomp = false)
        val traced = runPass(traceRecomp = true)
        return timed.copy(
            basicRecompPerFrame = traced.basicRecompPerFrame,
            totalRecompPerFrame = traced.totalRecompPerFrame,
        )
    }

    private fun executeFrames(
        name: String,
        scene: ImageComposeScene,
        warmupFrames: Int,
        measureFrames: Int,
        traceRecomp: Boolean,
        onFinish: (Long) -> Unit = {},
        onBeforeFrame: (frameIndex: Int, clockNanos: Long) -> Unit,
    ): ScenarioMetrics {
        val tid = Thread.currentThread().id
        var clock = 0L
        val frameStepNanos = 16_666_667L

        Composer.setTracer(if (traceRecomp) RecompTracer else null)
        RecompTracer.active = false
        try {
            // 初始首帧挂载
            clock += frameStepNanos
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()

            for (i in 0 until warmupFrames) {
                clock += frameStepNanos
                onBeforeFrame(i, clock)
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }

            if (!traceRecomp) {
                System.gc()
            }
            RecompTracer.basicCount = 0L
            RecompTracer.totalCount = 0L
            RecompTracer.active = traceRecomp

            val frameTimesNs = LongArray(measureFrames)
            val allocStart = threadMxBean.getThreadAllocatedBytes(tid)

            for (i in 0 until measureFrames) {
                clock += frameStepNanos
                val t0 = System.nanoTime()
                onBeforeFrame(warmupFrames + i, clock)
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                frameTimesNs[i] = System.nanoTime() - t0
            }

            val allocTotal = (threadMxBean.getThreadAllocatedBytes(tid) - allocStart).coerceAtLeast(0L)
            RecompTracer.active = false
            onFinish(clock)

            val sorted = frameTimesNs.sortedArray()
            val meanMs = frameTimesNs.average() / 1_000_000.0
            val p95Ms = sorted[(sorted.size * 95) / 100] / 1_000_000.0
            return ScenarioMetrics(
                name = name,
                frames = measureFrames,
                meanMs = meanMs,
                p95Ms = p95Ms,
                basicRecompPerFrame = RecompTracer.basicCount.toDouble() / measureFrames,
                totalRecompPerFrame = RecompTracer.totalCount.toDouble() / measureFrames,
                allocBytesPerFrame = allocTotal / measureFrames,
            )
        } finally {
            RecompTracer.active = false
            Composer.setTracer(null)
            scene.close()
        }
    }
}

@Composable
private fun BackdropStripeField(offsetY: () -> Float) {
    val palette = rememberPalette()
    Column(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, offsetY().roundToInt()) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(10) { idx ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(Color.White, MochiRoundedRectangle(16.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(32.dp).background(palette[idx % palette.size], MochiRoundedRectangle(10.dp)))
                Text("背景卡片 #$idx · 液态玻璃实时折射测试")
            }
        }
    }
}

@Composable
private fun rememberPalette(): List<Color> = androidx.compose.runtime.remember {
    listOf(
        Color(0xFF1F6FEB),
        Color(0xFFD96B38),
        Color(0xFF1D624E),
        Color(0xFF6B4E9B),
    )
}
