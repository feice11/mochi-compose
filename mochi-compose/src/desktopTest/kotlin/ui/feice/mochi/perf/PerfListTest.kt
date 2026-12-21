// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlin.math.abs
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.MochiScrollTransitions
import ui.feice.mochi.effect.scroll.MochiStretchyHeader
import ui.feice.mochi.effect.scroll.mochiScrollIndicator
import ui.feice.mochi.effect.scroll.mochiScrollTransition
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.effect.scroll.rememberMochiStretchyHeaderState
import ui.feice.mochi.list.LocalMochiListItemSpacing
import ui.feice.mochi.list.MochiEditableGrid
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiReorderState
import ui.feice.mochi.list.MochiSwipeAction
import ui.feice.mochi.list.MochiSwipeRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.mochiReorderable
import ui.feice.mochi.list.rememberMochiReorderState
import ui.feice.mochi.list.rows
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class PerfListTest {
    private val threadBean = ManagementFactory.getThreadMXBean() as ThreadMXBean

    private data class PerfMetrics(
        val name: String,
        val frames: Int,
        val meanMs: Double,
        val p50Ms: Double,
        val p95Ms: Double,
        val recompositionsPerFrame: Double,
        val allocatedBytesPerFrame: Long,
    )

    // 测速要渲染几百帧，平时跳过；设置环境变量 MOCHI_PERF=1 时才跑。
    @org.junit.Before
    fun requirePerfFlag() = org.junit.Assume.assumeTrue(System.getenv("MOCHI_PERF") == "1")

    @Test
    fun benchmarkAllListAndScrollScenarios() {
        val scrollMetrics = measureLongListScroll()
        val overscrollMetrics = measureOverscrollBounce()
        val swipeMetrics = measureSwipeActionAndDelete()
        val reorderMetrics = measureListDragReorder()
        val gridMetrics = measureEditableGridDragReorder()

        assertTrue(scrollMetrics.meanMs > 0.0)
        assertTrue(overscrollMetrics.meanMs > 0.0)
        assertTrue(swipeMetrics.meanMs > 0.0)
        assertTrue(reorderMetrics.meanMs > 0.0)
        assertTrue(gridMetrics.meanMs > 0.0)
    }

    /**
     * 场景 1：长列表滚动（400 帧）
     * 覆盖：LazyColumn + mochiListSection (160 行) + MochiSwipeRow + MochiListRow +
     * MochiOverscrollEffect + MochiFlingBehavior + mochiScrollIndicator (AccumulatedLayoutMetrics) + mochiVelocityBlur
     */
    private fun measureLongListScroll(): PerfMetrics {
        val listState = LazyListState()
        val recompositions = IntArray(1)
        val rowData = List(160) { idx ->
            Triple("列表设置项 #$idx", if (idx % 2 == 0) "辅助说明文本与状态描述 #$idx" else null, "值 ${idx % 10}")
        }
        val swipeActions = listOf(
            MochiSwipeAction("删除", Color(0xFFE53935), onClick = {}, removesRow = true),
            MochiSwipeAction("归档", Color(0xFF1E88E5), onClick = {}),
        )
        val itemSpacing = 8.dp
        val scene = ImageComposeScene(width = 720, height = 1280, density = Density(2f)) {
            recompositions[0]++
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    val overscroll = rememberMochiOverscrollEffect()
                    CompositionLocalProvider(LocalMochiListItemSpacing provides itemSpacing) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MochiTheme.colorScheme.surface)
                                .mochiVelocityBlur(listState)
                                .mochiScrollIndicator(listState, overscroll = overscroll),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(itemSpacing),
                            overscrollEffect = overscroll,
                            flingBehavior = MochiScrollDefaults.flingBehavior(),
                        ) {
                            mochiListSection(key = "perf_main", header = "核心列表项", footer = "共 160 条记录") {
                                rows(rowData, key = { it.first }) { (title, sub, valueText) ->
                                    recompositions[0]++
                                    MochiSwipeRow(actions = swipeActions) {
                                        MochiListRow(
                                            title = title,
                                            subtitle = sub,
                                            value = valueText,
                                            chevron = true,
                                            leading = {
                                                Box(Modifier.size(20.dp).background(Color(0xFF1F6FEB), CircleShape))
                                            },
                                            leadingStyle = MochiListLeadingStyle.Symbol,
                                            onClick = {},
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
            var clockNs = 0L
            val frameStepNs = 16_666_667L
            val centerX = 360f
            var touchY = 960f
            var touching = false

            fun stepGesture(frameIndex: Int) {
                // 每 50 帧一个手势周期：第 0 帧按下，1..32 帧连续滑动，第 33 帧抬手触发惯性 Fling，34..49 帧惯性滑行
                // 前半程向上滑（列表向下滚），后半程向下滑（列表滚回顶部）
                val cycle = frameIndex / 50
                val inCycle = frameIndex % 50
                val direction = if ((cycle / 2) % 2 == 0) -1f else 1f
                when (inCycle) {
                    0 -> {
                        touchY = if (direction < 0f) 1040f else 240f
                        touching = true
                        scene.sendPointerEvent(
                            PointerEventType.Press,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    in 1..32 -> {
                        touchY += direction * 24f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    33 -> {
                        touchY += direction * 28f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                        touching = false
                    }
                }
            }

            // 首帧初始化与预热 100 帧
            clockNs += frameStepNs
            Snapshot.sendApplyNotifications()
            scene.render(clockNs).close()
            for (i in 0 until 100) {
                clockNs += frameStepNs
                stepGesture(i)
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
            }
            if (touching) {
                scene.sendPointerEvent(
                    PointerEventType.Release,
                    position = Offset(centerX, touchY),
                    timeMillis = clockNs / 1_000_000L,
                    type = PointerType.Touch,
                )
                touching = false
            }

            // 正式采样 400 帧
            val sampleFrames = 400
            val timesNs = LongArray(sampleFrames)
            val allocBytes = LongArray(sampleFrames)
            val tid = Thread.currentThread().id
            val recompStart = recompositions[0]
            var maxVisibleIdx = 0

            for (i in 0 until sampleFrames) {
                clockNs += frameStepNs
                val a0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                stepGesture(i)
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
                timesNs[i] = System.nanoTime() - t0
                allocBytes[i] = threadBean.getThreadAllocatedBytes(tid) - a0
                if (listState.firstVisibleItemIndex > maxVisibleIdx) {
                    maxVisibleIdx = listState.firstVisibleItemIndex
                }
            }
            val recompDelta = recompositions[0] - recompStart
            assertTrue("长列表基准必须实际滚过多行，当前 maxVisibleIdx=$maxVisibleIdx", maxVisibleIdx >= 15)
            return summarize("long_list_scroll", timesNs, allocBytes, recompDelta)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 2：越界拉伸、跟手回推与弹簧回弹（360 帧）
     * 覆盖：MochiOverscrollEffect + OffsetOverscrollEffect + MochiStretchyHeader +
     * mochiScrollIndicator (越界压短) + mochiScrollTransition
     */
    private fun measureOverscrollBounce(): PerfMetrics {
        val listState = LazyListState()
        val recompositions = IntArray(1)
        lateinit var overscroll: MochiOverscrollEffect
        val scene = ImageComposeScene(width = 720, height = 1280, density = Density(2f)) {
            recompositions[0]++
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    overscroll = rememberMochiOverscrollEffect()
                    val headerState = rememberMochiStretchyHeaderState(listState)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MochiTheme.colorScheme.surface)
                            .mochiScrollIndicator(listState, overscroll = overscroll),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        overscrollEffect = overscroll,
                        flingBehavior = MochiScrollDefaults.flingBehavior(),
                    ) {
                        item(key = "header") {
                            MochiStretchyHeader(
                                height = 220.dp,
                                state = headerState,
                                overscroll = overscroll,
                                overlay = {
                                    Text(
                                        "弹性头图预览",
                                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                                        color = Color.White,
                                    )
                                },
                            ) {
                                Box(Modifier.fillMaxSize().background(Color(0xFF1F6FEB)))
                            }
                        }
                        items(18, key = { it }) { idx ->
                            recompositions[0]++
                            Box(
                                Modifier
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .mochiScrollTransition(transition = MochiScrollTransitions.edgeFade()),
                            ) {
                                MochiListCard {
                                    MochiListRow(
                                        title = "越界联动卡片 #$idx",
                                        subtitle = "验证越界拉伸与回弹期间零多余重组",
                                        value = "详情",
                                        chevron = true,
                                        onClick = {},
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var clockNs = 0L
            val frameStepNs = 16_666_667L
            val centerX = 360f
            var touchY = 320f

            fun stepOverscrollCycle(frameInCycle: Int) {
                // 60 帧一轮：0 按下 -> 1..20 下拉越界 -> 21..28 跟手回推 -> 29 释放 -> 30..59 弹簧回弹至 0
                when (frameInCycle) {
                    0 -> {
                        touchY = 320f
                        scene.sendPointerEvent(
                            PointerEventType.Press,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    in 1..20 -> {
                        touchY += 22f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    in 21..28 -> {
                        touchY -= 16f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    29 -> {
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = Offset(centerX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                    }
                }
            }

            clockNs += frameStepNs
            Snapshot.sendApplyNotifications()
            scene.render(clockNs).close()

            // 预热 1 轮（60 帧）
            for (i in 0 until 60) {
                clockNs += frameStepNs
                stepOverscrollCycle(i)
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
            }

            // 正式采样 6 轮 = 360 帧
            val sampleFrames = 360
            val timesNs = LongArray(sampleFrames)
            val allocBytes = LongArray(sampleFrames)
            val tid = Thread.currentThread().id
            val recompStart = recompositions[0]
            var peakOverscroll = 0f

            for (i in 0 until sampleFrames) {
                clockNs += frameStepNs
                val a0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                stepOverscrollCycle(i % 60)
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
                timesNs[i] = System.nanoTime() - t0
                allocBytes[i] = threadBean.getThreadAllocatedBytes(tid) - a0
                val cur = abs(overscroll.offset.y)
                if (cur > peakOverscroll) peakOverscroll = cur
            }
            val recompDelta = recompositions[0] - recompStart
            assertTrue("越界基准必须实际拉出橡皮筋位移，peakOverscroll=$peakOverscroll", peakOverscroll > 20f)
            return summarize("overscroll_bounce", timesNs, allocBytes, recompDelta)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 3：滑动操作展开、收回与全滑删除收起（360 帧）
     * 覆盖：MochiListSection + MochiSwipeRow (3 个胶囊按钮 + 全滑武装 + 高度收起删除动画) + MochiListRow
     */
    private fun measureSwipeActionAndDelete(): PerfMetrics {
        val items = mutableStateListOf<Int>().apply { addAll(0 until 16) }
        var nextId = 100
        var deletedCount = 0
        val recompositions = IntArray(1)
        val rowBounds = HashMap<Int, Rect>()

        val scene = ImageComposeScene(width = 720, height = 1280, density = Density(2f)) {
            recompositions[0]++
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MochiTheme.colorScheme.surface)
                        .padding(16.dp),
                ) {
                    MochiListSection(header = "消息列表", animateHeight = true) {
                        for (id in items) {
                            androidx.compose.runtime.key(id) {
                                recompositions[0]++
                                val actions = remember(id) {
                                    listOf(
                                        MochiSwipeAction(
                                            label = "删除",
                                            color = Color(0xFFE53935),
                                            removesRow = true,
                                            onClick = {
                                                deletedCount++
                                                items.remove(id)
                                                items.add(nextId++)
                                            },
                                        ),
                                        MochiSwipeAction(
                                            label = "置顶",
                                            color = Color(0xFFFB8C00),
                                            onClick = {},
                                        ),
                                        MochiSwipeAction(
                                            label = "归档",
                                            color = Color(0xFF1E88E5),
                                            onClick = {},
                                        ),
                                    )
                                }
                                MochiSwipeRow(
                                    actions = actions,
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        rowBounds[id] = coords.boundsInRoot()
                                    },
                                ) {
                                    MochiListRow(
                                        title = "可左滑会话 #$id",
                                        subtitle = "向左滑动露出三颗弹性胶囊按钮或全滑删除",
                                        value = "12:30",
                                        onClick = {},
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var clockNs = 0L
            val frameStepNs = 16_666_667L
            var touchX = 640f
            var touchY = 300f

            fun targetRowCenterY(slotIndex: Int): Float {
                val targetId = items.getOrNull(slotIndex) ?: items.first()
                return rowBounds[targetId]?.center?.y ?: 300f
            }

            // 120 帧一个完整组合周期：
            // 0..59 帧：左滑露出 3 颗胶囊按钮 -> 略微回拖 -> 松手吸附打开 -> 再次右滑收回
            // 60..119 帧：对第 2 行做全滑超过阈值武装 -> 松手触发滑出与高度收起删除 -> 新行补位
            fun stepSwipeCycle(frameInCycle: Int) {
                when (frameInCycle) {
                    0 -> {
                        touchX = 640f
                        touchY = targetRowCenterY(1)
                        scene.sendPointerEvent(
                            PointerEventType.Press,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    in 1..18 -> {
                        touchX -= 22f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    in 19..24 -> {
                        touchX += 10f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    25 -> {
                        // 静止一帧消除反向瞬时速度，让其稳定停在打开态
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                    }

                    40 -> {
                        // 轻点已打开行空白处触发平滑收回
                        val tapPos = Offset(120f, touchY)
                        scene.sendPointerEvent(
                            PointerEventType.Press,
                            position = tapPos,
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = tapPos,
                            timeMillis = (clockNs / 1_000_000L) + 4L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                    }

                    60 -> {
                        touchX = 660f
                        touchY = targetRowCenterY(2)
                        scene.sendPointerEvent(
                            PointerEventType.Press,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    in 61..80 -> {
                        // 左滑 20 * 30 = 600px (> 60% 宽度且超过三按钮展开阈值，进入全滑武装)
                        touchX -= 30f
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    81 -> {
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = Offset(touchX, touchY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                    }
                }
            }

            clockNs += frameStepNs
            Snapshot.sendApplyNotifications()
            scene.render(clockNs).close()

            // 预热 1 轮（120 帧）
            for (i in 0 until 120) {
                clockNs += frameStepNs
                stepSwipeCycle(i)
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
            }

            // 正式采样 3 轮 = 360 帧
            val sampleFrames = 360
            val timesNs = LongArray(sampleFrames)
            val allocBytes = LongArray(sampleFrames)
            val tid = Thread.currentThread().id
            val recompStart = recompositions[0]
            val deletedBefore = deletedCount

            for (i in 0 until sampleFrames) {
                clockNs += frameStepNs
                val a0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                stepSwipeCycle(i % 120)
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
                timesNs[i] = System.nanoTime() - t0
                allocBytes[i] = threadBean.getThreadAllocatedBytes(tid) - a0
            }
            val recompDelta = recompositions[0] - recompStart
            assertTrue("左滑删除基准必须完成至少 2 次全滑删除收起，实际=${deletedCount - deletedBefore}", deletedCount - deletedBefore >= 2)
            return summarize("swipe_action_delete", timesNs, allocBytes, recompDelta)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 4：列表行长按拖拽排序（300 帧）
     * 覆盖：MochiListCard + mochiReorderable (10 行，浮起阴影 + 跨行让位弹簧 + 松手落位)
     */
    private fun measureListDragReorder(): PerfMetrics {
        val items = mutableStateListOf<Int>().apply { addAll(0 until 10) }
        var moveCount = 0
        val recompositions = IntArray(1)
        val rowCenters = HashMap<Int, Offset>()
        lateinit var reorderState: MochiReorderState

        val scene = ImageComposeScene(width = 720, height = 1280, density = Density(2f)) {
            recompositions[0]++
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                reorderState = rememberMochiReorderState { from, to ->
                    moveCount++
                    items.add(to, items.removeAt(from))
                }
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MochiTheme.colorScheme.surface)
                        .padding(16.dp),
                ) {
                    val colors = ui.feice.mochi.list.MochiListDefaults.colors()
                    MochiListCard(colors = colors, showDividers = !reorderState.isDragging, animateHeight = false) {
                        items.forEachIndexed { index, id ->
                            androidx.compose.runtime.key(id) {
                                recompositions[0]++
                                MochiListRow(
                                    title = "可排序分组项 #$id",
                                    value = "拖拽",
                                    chevron = true,
                                    colors = colors,
                                    onClick = {},
                                    modifier = Modifier
                                        .mochiReorderable(reorderState, key = id, index = index, liftedColor = colors.container)
                                        .onGloballyPositioned { coords ->
                                            rowCenters[id] = coords.boundsInRoot().center
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
        try {
            var clockNs = 0L
            val frameStepNs = 16_666_667L

            fun pump(frames: Int = 1) {
                repeat(frames) {
                    clockNs += frameStepNs
                    Snapshot.sendApplyNotifications()
                    scene.render(clockNs).close()
                }
            }

            pump(2)
            val startId = items[1]
            val startPos = checkNotNull(rowCenters[startId])
            val bottomPos = checkNotNull(rowCenters[items[8]])
            val topPos = checkNotNull(rowCenters[items[0]])

            // 触发长按进入拖拽态（墙钟等待一次长按超时，不计入采样帧）
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = startPos,
                timeMillis = clockNs / 1_000_000L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            pump(2)
            Thread.sleep(560L)
            pump(3)
            assertTrue("长按后应进入拖拽排序状态", reorderState.draggingKey != null)

            // 预热拖动 40 帧
            var curY = startPos.y
            for (i in 0 until 40) {
                curY += if (i < 20) 10f else -10f
                clockNs += frameStepNs
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(startPos.x, curY),
                    timeMillis = clockNs / 1_000_000L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
            }

            // 正式采样 300 帧：0..259 帧在列表上下往返跨越 8 行，第 260 帧在底部目标行释放，261..299 帧采样落位动画
            val sampleFrames = 300
            val timesNs = LongArray(sampleFrames)
            val allocBytes = LongArray(sampleFrames)
            val tid = Thread.currentThread().id
            val recompStart = recompositions[0]

            for (i in 0 until sampleFrames) {
                clockNs += frameStepNs
                val a0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                when {
                    i < 260 -> {
                        // 三角波在 topPos.y 与 bottomPos.y 之间往返，最后停在 bottomPos.y
                        val phase = (i % 130) / 130f
                        val wave = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                        val targetY = if (i >= 195) {
                            val t = (i - 195) / 64f
                            topPos.y + (bottomPos.y - topPos.y) * t.coerceIn(0f, 1f)
                        } else {
                            topPos.y + (bottomPos.y - topPos.y) * wave
                        }
                        curY = targetY
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = Offset(startPos.x, curY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    i == 260 -> {
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = Offset(startPos.x, curY),
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                    }
                }
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
                timesNs[i] = System.nanoTime() - t0
                allocBytes[i] = threadBean.getThreadAllocatedBytes(tid) - a0
            }
            val recompDelta = recompositions[0] - recompStart
            assertTrue("拖拽排序释放后应提交重排回调，moveCount=$moveCount", moveCount >= 1)
            return summarize("list_drag_reorder", timesNs, allocBytes, recompDelta)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 5：可编辑卡片网格拖拽排序（300 帧）
     * 覆盖：MochiEditableGrid (10 张多跨度卡片，二维跨格重排飞行动画 + 浮起阴影 + 松手落位)
     */
    private fun measureEditableGridDragReorder(): PerfMetrics {
        var gridItems by mutableStateOf((0 until 10).toImmutableList())
        val itemSpans = intArrayOf(1, 1, 2, 1, 1, 1, 2, 1, 1, 1)
        var moveCount = 0
        val recompositions = IntArray(1)
        var gridBounds = Rect.Zero

        val scene = ImageComposeScene(width = 720, height = 1280, density = Density(2f)) {
            recompositions[0]++
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MochiTheme.colorScheme.surface)
                        .padding(16.dp),
                ) {
                    MochiEditableGrid(
                        items = gridItems,
                        key = { it },
                        span = { itemSpans[it] },
                        onSpanChange = { id, newSpan -> itemSpans[id] = newSpan },
                        onMove = { from, to ->
                            moveCount++
                            gridItems = gridItems.toMutableList().apply { add(to, removeAt(from)) }.toImmutableList()
                        },
                        modifier = Modifier.onGloballyPositioned { gridBounds = it.boundsInRoot() },
                    ) { id, span ->
                        recompositions[0]++
                        Column(Modifier.padding(14.dp)) {
                            Text("快捷卡片 #$id")
                            Text("跨度 $span 列", color = MochiTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        try {
            var clockNs = 0L
            val frameStepNs = 16_666_667L

            fun pump(frames: Int = 1) {
                repeat(frames) {
                    clockNs += frameStepNs
                    Snapshot.sendApplyNotifications()
                    scene.render(clockNs).close()
                }
            }

            pump(2)
            // 首张卡片左上中心区（避开右下角调宽手柄）
            val startPos = Offset(gridBounds.left + 90f, gridBounds.top + 80f)
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = startPos,
                timeMillis = clockNs / 1_000_000L,
                type = PointerType.Touch,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            pump(2)
            Thread.sleep(560L)
            pump(3)

            // 预热拖动 40 帧
            var curPos = startPos
            for (i in 0 until 40) {
                val dx = if (i < 20) 12f else -12f
                curPos += Offset(dx, 6f * if (i < 20) 1f else -1f)
                clockNs += frameStepNs
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = curPos,
                    timeMillis = clockNs / 1_000_000L,
                    type = PointerType.Touch,
                    buttons = PointerButtons(isPrimaryPressed = true),
                    button = PointerButton.Primary,
                )
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
            }

            // 正式采样 300 帧：二维巡游跨越网格多行多列，第 260 帧在右下区域释放
            val sampleFrames = 300
            val timesNs = LongArray(sampleFrames)
            val allocBytes = LongArray(sampleFrames)
            val tid = Thread.currentThread().id
            val recompStart = recompositions[0]
            val minX = gridBounds.left + 90f
            val maxX = (gridBounds.right - 110f).coerceAtLeast(minX + 100f)
            val minY = gridBounds.top + 80f
            val maxY = (gridBounds.top + 780f).coerceAtLeast(minY + 200f)

            for (i in 0 until sampleFrames) {
                clockNs += frameStepNs
                val a0 = threadBean.getThreadAllocatedBytes(tid)
                val t0 = System.nanoTime()
                when {
                    i < 260 -> {
                        val tx = ((i % 86) / 86f).let { if (it < 0.5f) it * 2f else (1f - it) * 2f }
                        val ty = ((i % 130) / 130f).let { if (it < 0.5f) it * 2f else (1f - it) * 2f }
                        curPos = if (i >= 220) {
                            val t = ((i - 220) / 39f).coerceIn(0f, 1f)
                            Offset(minX + (maxX - minX) * t, minY + (maxY - minY) * t)
                        } else {
                            Offset(minX + (maxX - minX) * tx, minY + (maxY - minY) * ty)
                        }
                        scene.sendPointerEvent(
                            PointerEventType.Move,
                            position = curPos,
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = true),
                            button = PointerButton.Primary,
                        )
                    }

                    i == 260 -> {
                        scene.sendPointerEvent(
                            PointerEventType.Release,
                            position = curPos,
                            timeMillis = clockNs / 1_000_000L,
                            type = PointerType.Touch,
                            buttons = PointerButtons(isPrimaryPressed = false),
                            button = PointerButton.Primary,
                        )
                    }
                }
                Snapshot.sendApplyNotifications()
                scene.render(clockNs).close()
                timesNs[i] = System.nanoTime() - t0
                allocBytes[i] = threadBean.getThreadAllocatedBytes(tid) - a0
            }
            val recompDelta = recompositions[0] - recompStart
            assertTrue("网格拖拽排序释放后应提交重排回调，moveCount=$moveCount", moveCount >= 1)
            return summarize("grid_drag_reorder", timesNs, allocBytes, recompDelta)
        } finally {
            scene.close()
        }
    }

    private fun summarize(name: String, timesNs: LongArray, allocBytes: LongArray, totalRecompositions: Int): PerfMetrics {
        val sortedTimes = timesNs.sortedArray()
        val frames = timesNs.size
        val meanMs = timesNs.average() / 1_000_000.0
        val p50Ms = sortedTimes[frames / 2] / 1_000_000.0
        val p95Ms = sortedTimes[(frames * 95) / 100] / 1_000_000.0
        val recompPerFrame = totalRecompositions.toDouble() / frames
        val meanAllocBytes = (allocBytes.sum() / frames)
        println(
            "PERF_LIST [$name] frames=$frames mean=${"%.3f".format(meanMs)}ms " +
                "p50=${"%.3f".format(p50Ms)}ms p95=${"%.3f".format(p95Ms)}ms " +
                "recomp/frame=${"%.3f".format(recompPerFrame)} (total=$totalRecompositions) " +
                "alloc/frame=${meanAllocBytes}B",
        )
        return PerfMetrics(
            name = name,
            frames = frames,
            meanMs = meanMs,
            p50Ms = p50Ms,
            p95Ms = p95Ms,
            recompositionsPerFrame = recompPerFrame,
            allocatedBytesPerFrame = meanAllocBytes,
        )
    }
}
