// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassBlobs
import ui.feice.mochi.effect.glass.MochiGlassCapsule
import ui.feice.mochi.effect.glass.MochiGlassGroup
import ui.feice.mochi.effect.glass.MochiGlassGroupState
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.MochiVibrant
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.mochiGlassItem
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.mochiProgressiveBlur
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class PerfGlassTest {
    private data class PerfMetrics(
        val name: String,
        val frames: Int,
        val meanMs: Double,
        val p50Ms: Double,
        val p95Ms: Double,
        val recompPerFrame: Double,
        val allocBytesPerFrame: Long,
    )

    private val tabs = persistentListOf(
        MochiTabItem("首页") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("发现") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("玻璃") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        MochiTabItem("设置") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
    )

    private val threadBean: ThreadMXBean = ManagementFactory.getThreadMXBean() as ThreadMXBean

    private fun currentThreadAllocatedBytes(): Long = threadBean.getThreadAllocatedBytes(Thread.currentThread().id)

    // 测速要渲染几百帧，平时跳过；设置环境变量 MOCHI_PERF=1 时才跑。
    @org.junit.Before
    fun requirePerfFlag() = org.junit.Assume.assumeTrue(System.getenv("MOCHI_PERF") == "1")

    @Test
    fun benchmarkGlassAndMaskWorkloads() {
        val scrollMetrics = measureGlassScrollTopBarAndTabBar(warmupFrames = 60, measuredFrames = 240)
        val dragPressMetrics = measureGlassTabLensDragAndSurfacePress(warmupFrames = 60, measuredFrames = 240)
        val morphMetrics = measureGlassGroupBlobsAndProgressiveBlur(warmupFrames = 60, measuredFrames = 240)
        val vibrantFrostedMetrics = measureThickFrostedAndVibrantAnimation(warmupFrames = 60, measuredFrames = 240)

        val all = listOf(scrollMetrics, dragPressMetrics, morphMetrics, vibrantFrostedMetrics)
        println("========== PERF_GLASS_SUMMARY_BEGIN ==========")
        for (m in all) {
            println(
                "PERF_GLASS [${m.name}] frames=${m.frames} " +
                    "mean=${"%.3f".format(m.meanMs)}ms " +
                    "p50=${"%.3f".format(m.p50Ms)}ms " +
                    "p95=${"%.3f".format(m.p95Ms)}ms " +
                    "recomp/frame=${"%.3f".format(m.recompPerFrame)} " +
                    "alloc/frame=${m.allocBytesPerFrame}B (${"%.2f".format(m.allocBytesPerFrame / 1024.0)}KB)",
            )
            assertTrue("Expected positive mean frame time for ${m.name}", m.meanMs > 0.0)
        }
        println("========== PERF_GLASS_SUMMARY_END ==========")
    }

    /**
     * 场景 1：列表连续滚动 + 顶栏渐变边缘模糊 (GradientBlur) + 顶栏多个液态玻璃按钮 + 底部液态玻璃标签栏 + 滚动渐隐遮罩 (mochiScrollFadeMask)
     */
    private fun measureGlassScrollTopBarAndTabBar(warmupFrames: Int, measuredFrames: Int): PerfMetrics {
        val scrollState = ScrollState(initial = 0)
        var recompositions = 0
        val width = 480
        val height = 720
        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            SideEffect { recompositions++ }
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(
                    glass = MochiGlass(style = MochiGlassStyle.Regular),
                    scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.GradientBlur),
                ),
                systemBarAppearance = false,
            ) {
                MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                    MochiCompactTitleScaffold(
                        title = "液态玻璃性能",
                        scrollState = scrollState,
                        navigationIcon = {
                            SideEffect { recompositions++ }
                            MochiBarButton(text = "返回", onClick = {})
                        },
                        actions = {
                            SideEffect { recompositions++ }
                            MochiBarButton(text = "筛选", onClick = {})
                            Spacer(Modifier.width(6.dp))
                            MochiBarButton(text = "更多", onClick = {})
                        },
                    ) {
                        Box(Modifier.fillMaxWidth().mochiScrollFadeMask(scrollState)) {
                            SideEffect { recompositions++ }
                            PerfBackdropCards()
                        }
                    }
                }
            }
        }
        try {
            val centerX = width * 0.5f
            var touchY = height * 0.55f
            var clock = 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = Offset(centerX, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )

            fun stepFrame(index: Int): Long {
                val phase = index % 80
                val delta = if (phase < 40) 5f else -5f
                clock += 16_666_667L
                touchY -= delta
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(centerX, touchY),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Touch,
                )
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }

            repeat(warmupFrames) { i -> stepFrame(i) }

            System.gc()
            val recompStart = recompositions
            val allocStart = currentThreadAllocatedBytes()
            val samplesNs = LongArray(measuredFrames)
            for (i in 0 until measuredFrames) {
                samplesNs[i] = stepFrame(warmupFrames + i)
            }
            val allocTotal = (currentThreadAllocatedBytes() - allocStart).coerceAtLeast(0L)
            val recompTotal = recompositions - recompStart

            scene.sendPointerEvent(
                PointerEventType.Release,
                position = Offset(centerX, touchY),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Touch,
            )
            return summarize("glass_scroll_topbar_tabbar", samplesNs, recompTotal, allocTotal)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 2：液态玻璃标签栏按压透镜连续拖拽 + 浮层 MochiGlassSurface 按压光晕 + MochiGlassCapsule 平移采样
     */
    private fun measureGlassTabLensDragAndSurfacePress(warmupFrames: Int, measuredFrames: Int): PerfMetrics {
        val scrollState = ScrollState(initial = 120)
        val capsuleOffset = mutableFloatStateOf(0f)
        val interactionSource = MutableInteractionSource()
        var recompositions = 0
        val width = 480
        val height = 420
        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            SideEffect { recompositions++ }
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                systemBarAppearance = false,
            ) {
                val extraBackdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    MochiTabScaffold(items = tabs, adaptiveNavigation = false) {
                        MochiCompactTitleScaffold(title = "透镜拖拽", scrollState = scrollState) {
                            Box(Modifier.fillMaxWidth().mochiBackdropSource(extraBackdrop)) {
                                SideEffect { recompositions++ }
                                PerfBackdropCards(count = 12)
                            }
                        }
                    }
                    MochiGlassSurface(
                        backdrop = extraBackdrop,
                        cornerRadius = 18.dp,
                        interactionSource = interactionSource,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 72.dp, end = 20.dp)
                            .size(112.dp, 44.dp),
                    ) {
                        SideEffect { recompositions++ }
                        Text("按压光晕")
                    }
                    MochiGlassCapsule(
                        backdrop = extraBackdrop,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 72.dp, start = 20.dp)
                            .offset { IntOffset(capsuleOffset.floatValue.roundToInt(), 0) }
                            .size(96.dp, 44.dp),
                    ) {
                        SideEffect { recompositions++ }
                        Text("胶囊")
                    }
                }
            }
        }
        try {
            var clock = 0L
            val barY = height - 48f
            var currentPress: PressInteraction.Press? = null

            fun stepFrame(index: Int): Long {
                val phase = index % 60
                val t = if (phase < 30) phase / 30f else (60 - phase) / 30f
                val x = 84f + t * 312f
                capsuleOffset.floatValue = sin(index * 0.1f) * 36f
                if (index % 30 == 0) {
                    val p = PressInteraction.Press(Offset(56f, 22f))
                    currentPress = p
                    interactionSource.tryEmit(p)
                } else if (index % 30 == 15) {
                    currentPress?.let { interactionSource.tryEmit(PressInteraction.Release(it)) }
                    currentPress = null
                }
                scene.sendPointerEvent(PointerEventType.Move, position = Offset(x, barY), timeMillis = clock / 1_000_000L)
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }

            repeat(6) {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(84f, barY), timeMillis = clock / 1_000_000L)

            repeat(warmupFrames) { i -> stepFrame(i) }

            System.gc()
            val recompStart = recompositions
            val allocStart = currentThreadAllocatedBytes()
            val samplesNs = LongArray(measuredFrames)
            for (i in 0 until measuredFrames) {
                samplesNs[i] = stepFrame(warmupFrames + i)
            }
            val allocTotal = (currentThreadAllocatedBytes() - allocStart).coerceAtLeast(0L)
            val recompTotal = recompositions - recompStart

            scene.sendPointerEvent(PointerEventType.Release, position = Offset(240f, barY), timeMillis = clock / 1_000_000L)
            return summarize("glass_tab_lens_drag_and_press", samplesNs, recompTotal, allocTotal)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 3：MochiGlassGroup 多块融合弹簧运动 + MochiGlassBlobs 动态融球并集 + mochiProgressiveBlur 渐进模糊动画
     */
    private fun measureGlassGroupBlobsAndProgressiveBlur(warmupFrames: Int, measuredFrames: Int): PerfMetrics {
        val groupState = MochiGlassGroupState()
        val groupItems = List(5) { idx ->
            groupState.item(cornerRadius = if (idx % 2 == 0) null else 16.dp).also {
                groupState.place(it, Offset(90f + idx * 72f, 110f), Size(56f, 56f), snap = true)
            }
        }
        val animPhase = mutableFloatStateOf(0f)
        var recompositions = 0
        val width = 520
        val height = 460
        val blobScratch = ArrayList<MochiBlob>(4)

        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            SideEffect { recompositions++ }
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                systemBarAppearance = false,
            ) {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .mochiBackdropSource(backdrop)
                            .mochiProgressiveBlur(
                                edges = MochiFadeEdges.vertical(44.dp),
                                blur = 12.dp,
                                amount = { 0.55f + 0.45f * (0.5f + 0.5f * sin(animPhase.floatValue)) },
                            ),
                    ) {
                        SideEffect { recompositions++ }
                        PerfBackdropCards(count = 10)
                    }
                    MochiGlassGroup(
                        state = groupState,
                        backdrop = backdrop,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        SideEffect { recompositions++ }
                        for (i in groupItems.indices) {
                            Box(
                                Modifier.mochiGlassItem(groupState, groupItems[i]),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("#$i")
                            }
                        }
                    }
                    MochiGlassBlobs(
                        backdrop = backdrop,
                        modifier = Modifier.fillMaxSize(),
                        fuse = { 26f },
                        blobs = {
                            val p = animPhase.floatValue
                            val spread = 24f + 44f * (0.5f + 0.5f * sin(p))
                            blobScratch.clear()
                            blobScratch += MochiBlob(Rect(190f, 270f, 330f, 334f), 32f)
                            blobScratch += MochiBlob(Rect(190f - spread - 48f, 278f, 190f - spread, 326f), 24f)
                            blobScratch += MochiBlob(Rect(330f + spread, 278f, 330f + spread + 48f, 326f), 24f)
                            blobScratch += MochiBlob(Rect(236f, 334f + spread * 0.45f, 284f, 382f + spread * 0.45f), 24f)
                            blobScratch
                        },
                    )
                }
            }
        }
        try {
            var clock = 0L
            fun stepFrame(index: Int): Long {
                val p = index * (2f * PI.toFloat() / 60f)
                animPhase.floatValue = p
                for (i in groupItems.indices) {
                    val angle = p + i * 0.7f
                    val cx = 110f + i * 74f + cos(angle) * 26f
                    val cy = 115f + sin(angle * 1.3f) * 18f
                    groupState.place(groupItems[i], Offset(cx, cy), Size(56f, 56f), snap = false)
                }
                if (index % 40 == 0) {
                    groupState.press(groupItems[1], Offset(184f, 115f))
                } else if (index % 40 == 18) {
                    groupState.release(groupItems[1])
                }
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }

            repeat(warmupFrames) { i -> stepFrame(i) }

            System.gc()
            val recompStart = recompositions
            val allocStart = currentThreadAllocatedBytes()
            val samplesNs = LongArray(measuredFrames)
            for (i in 0 until measuredFrames) {
                samplesNs[i] = stepFrame(warmupFrames + i)
            }
            val allocTotal = (currentThreadAllocatedBytes() - allocStart).coerceAtLeast(0L)
            val recompTotal = recompositions - recompStart

            return summarize("glass_group_blobs_prog_blur", samplesNs, recompTotal, allocTotal)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 4：大块 Thick / Frosted 玻璃表面动态缩放淡入淡出 + MochiVibrant 活力矩阵遮罩平移
     */
    private fun measureThickFrostedAndVibrantAnimation(warmupFrames: Int, measuredFrames: Int): PerfMetrics {
        val progress = mutableFloatStateOf(0.5f)
        var recompositions = 0
        val width = 480
        val height = 520
        val vibrantMatrix = listOf(
            1.25f, -0.15f, -0.10f, 0f, 0.08f,
            -0.10f, 1.20f, -0.10f, 0f, 0.08f,
            -0.10f, -0.15f, 1.30f, 0f, 0.10f,
            0f, 0f, 0f, 1f, 0f,
        )
        val thickGlass = MochiGlass(style = MochiGlassStyle.Thick, tint = Color(0x220A84FF), adaptive = false)
        val frostedGlass = MochiGlass(style = MochiGlassStyle.Frosted, adaptive = false)

        val scene = ImageComposeScene(width = width, height = height, density = Density(1.5f)) {
            SideEffect { recompositions++ }
            MochiTheme(
                colors = lightColorScheme(),
                materials = mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular)),
                systemBarAppearance = false,
            ) {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        SideEffect { recompositions++ }
                        PerfBackdropCards(count = 10)
                    }
                    MochiGlassSurface(
                        material = thickGlass,
                        backdrop = backdrop,
                        cornerRadius = 28.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 36.dp)
                            .graphicsLayer {
                                val p = progress.floatValue
                                translationY = (1f - p) * 24f
                                scaleX = 0.94f + 0.06f * p
                                scaleY = 0.94f + 0.06f * p
                            }
                            .size(260.dp, 150.dp),
                    ) {
                        SideEffect { recompositions++ }
                        Text("厚实染色液态玻璃面板")
                    }
                    MochiGlassSurface(
                        material = frostedGlass,
                        backdrop = backdrop,
                        cornerRadius = 22.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset { IntOffset(((progress.floatValue - 0.5f) * 60f).roundToInt(), 56) }
                            .size(220.dp, 92.dp),
                    ) {
                        SideEffect { recompositions++ }
                        Text("毛玻璃快路径表面")
                    }
                    MochiVibrant(
                        backdrop = backdrop,
                        matrix = vibrantMatrix,
                        blur = 10.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 28.dp)
                            .offset { IntOffset(((0.5f - progress.floatValue) * 48f).roundToInt(), 0) }
                            .size(220.dp, 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SideEffect { recompositions++ }
                        Text("MochiVibrant 活力文字遮罩")
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun stepFrame(index: Int): Long {
                val p = 0.5f + 0.45f * sin(index * (2f * PI.toFloat() / 60f))
                progress.floatValue = p
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                val t0 = System.nanoTime()
                scene.render(clock).close()
                return System.nanoTime() - t0
            }

            repeat(warmupFrames) { i -> stepFrame(i) }

            System.gc()
            val recompStart = recompositions
            val allocStart = currentThreadAllocatedBytes()
            val samplesNs = LongArray(measuredFrames)
            for (i in 0 until measuredFrames) {
                samplesNs[i] = stepFrame(warmupFrames + i)
            }
            val allocTotal = (currentThreadAllocatedBytes() - allocStart).coerceAtLeast(0L)
            val recompTotal = recompositions - recompStart

            return summarize("glass_thick_frosted_vibrant", samplesNs, recompTotal, allocTotal)
        } finally {
            scene.close()
        }
    }

    private fun summarize(name: String, samplesNs: LongArray, recompTotal: Int, allocTotalBytes: Long): PerfMetrics {
        val sorted = samplesNs.sortedArray()
        val n = samplesNs.size
        val meanMs = samplesNs.average() / 1_000_000.0
        val p50Ms = sorted[n / 2] / 1_000_000.0
        val p95Ms = sorted[(n * 95) / 100] / 1_000_000.0
        return PerfMetrics(
            name = name,
            frames = n,
            meanMs = meanMs,
            p50Ms = p50Ms,
            p95Ms = p95Ms,
            recompPerFrame = recompTotal.toDouble() / n.toDouble(),
            allocBytesPerFrame = allocTotalBytes / n,
        )
    }
}

@Composable
private fun PerfBackdropCards(count: Int = 24) {
    val palette = rememberCardGradients
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(count) { idx ->
            MochiSurface(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = MochiRoundedRectangle(20.dp),
                color = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(38.dp).background(palette[idx % palette.size], MochiRoundedRectangle(12.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("液态玻璃高对比基准卡片 #$idx")
                        Text("折射模糊金字塔与边缘遮罩连续帧采样", color = Color(0xFF6E6E73))
                    }
                }
            }
        }
    }
}

private val rememberCardGradients = listOf(
    Brush.linearGradient(listOf(Color(0xFF1F6FEB), Color(0xFF26C6DA))),
    Brush.linearGradient(listOf(Color(0xFFD93829), Color(0xFFFFB300))),
    Brush.linearGradient(listOf(Color(0xFF1D624E), Color(0xFF81C784))),
    Brush.linearGradient(listOf(Color(0xFF6B4E9B), Color(0xFFEC407A))),
)
