// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.material3.MochiMaterialTheme

/** 手柄画成红色，按像素量它的位置和宽度。白背景下光晕被钳到白色，不干扰取样。 */
@OptIn(ExperimentalComposeUiApi::class)
class M3SliderMotionTest {
    private var value by mutableFloatStateOf(0.5f)
    private var steps by mutableIntStateOf(0)

    @Test
    fun pressNarrowsTheHandle() = withScene { frame, scene ->
        repeat(5) { frame() }
        val rest = frame().handle()
        assertTrue(abs(rest.width - 4 * Scale.toInt()) <= 2, "resting handle should be 4dp wide, was ${rest.width / Scale} dp")
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        send(PointerEventType.Press, TrackLeft + TrackWidth / 2f)
        val pressed = List(40) { frame().handle() }.last()
        assertTrue(pressed.width <= 3 * Scale.toInt(), "handle should narrow to 2dp while pressed, was ${pressed.width / Scale} dp")
        send(PointerEventType.Release, TrackLeft + TrackWidth / 2f)
        repeat(40) { frame() }
        assertTrue(abs(frame().handle().width - 4 * Scale.toInt()) <= 2, "handle should return to 4dp after release")
    }

    @Test
    fun scrollingPastDoesNotShowTheHeldLook() = withScene { frame, scene ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, y: Float) = scene.sendPointerEvent(
            type,
            Offset(TrackLeft + TrackWidth / 2f, y),
            timeMillis = time,
            type = PointerType.Touch,
        ).also { time += 16 }
        // 手指按在手柄上，紧接着往上滑去滚动页面
        send(PointerEventType.Press, RowY.toFloat())
        frame()
        send(PointerEventType.Move, RowY - 60f * Scale)
        val widths = List(40) { frame().handle().width }
        send(PointerEventType.Release, RowY - 60f * Scale)
        assertTrue(
            widths.all {
                abs(it - 4 * Scale.toInt()) <= 2
            },
            "handle must not narrow while values scroll by, narrowest ${widths.min() / Scale} dp",
        )
    }

    /** 停在两端时手柄外缘与轨道两头对齐，不伸到外面。 */
    @Test
    fun handleStaysInsideTheTrackAtBothEnds() = withScene { frame, _ ->
        value = 0f
        repeat(90) { frame() }
        val left = frame().handle().left
        assertTrue(abs(left - TrackLeft) <= 1f, "handle should start at the track edge, was ${(left - TrackLeft) / Scale} dp off")
        value = 1f
        repeat(90) { frame() }
        val right = frame().handle().right + 1
        assertTrue(abs(right - TrackLeft - TrackWidth) <= 1f, "handle should end at the track edge, right edge $right")
    }

    @Test
    fun tapJumpsWithSpringOvershoot() = withScene { frame, scene ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 点按轨道 0.8 处：手柄弹簧跳过去
        val tapX = TrackLeft + TrackWidth * 0.8f
        send(PointerEventType.Press, tapX)
        send(PointerEventType.Release, tapX)
        val centers = List(90) { frame().handle().center }
        val target = tapX
        val past = (centers.max() - target) / Scale
        assertTrue(past in 0.5f..12f, "snapping to the touch point should overshoot slightly, was $past dp")
        assertTrue(centers.takeLast(20).all { abs(it - target) < 2f }, "must not wobble after settling")
        assertEquals(0.8f, value, 0.02f)
    }

    @Test
    fun handleStretchesOnlyWhileMoving() = withScene { frame, scene ->
        repeat(5) { frame() }
        val rest = frame().handle()
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        val tapX = TrackLeft + TrackWidth * 0.95f
        send(PointerEventType.Press, tapX)
        send(PointerEventType.Release, tapX)
        val handles = List(90) { frame().handle() }
        val widest = handles.maxOf { it.width }
        // 拉长与运动模糊共用同一速度源，红色域在飞行中应明显变宽
        assertTrue(widest > rest.width + Scale.toInt(), "handle should stretch during fast drags, widest ${widest / Scale} dp")
        assertTrue(abs(handles.last().width - 4 * Scale.toInt()) <= 2, "handle should return to 4dp after settling")
    }

    @Test
    fun draggingPastTheEndPullsTheWholeTrack() = withScene { frame, scene ->
        value = 0.5f
        repeat(5) { frame() }
        val rest = frame().track()
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        send(PointerEventType.Press, TrackLeft + TrackWidth / 2f)
        for (step in 1..40) {
            send(PointerEventType.Move, TrackLeft + TrackWidth / 2f + step * 20f)
            frame()
        }
        val pulled = frame().track()
        // 拉右端时整条轨道被带走并拉长，左缘跟着往右移（左缘远离手柄，不受运动模糊干扰）
        val trail = (pulled.first - rest.first) / Scale
        // 实测带出约 3dp；下限留出抗锯齿余量，不带轨道的变异值为 0
        assertTrue(trail in 2f..12f, "dragging past the end should pull the whole track, left edge moved $trail dp")
        send(PointerEventType.Release, TrackLeft + TrackWidth / 2f + 800f)
        repeat(120) { frame() }
        val settled = frame().track()
        assertEquals(rest.first, settled.first, "left edge must snap back after release")
        // 手柄外缘贴着轨道右端，轨道让出整个手柄（4dp）与一侧间隙（6dp），不再有越界位移
        assertTrue(
            abs(settled.last - (rest.last - 10 * Scale.toInt())) <= 3,
            "track should settle at the end gap after release, right edge ${settled.last}",
        )
        assertEquals(1f, value, 0.001f)
    }

    @Test
    fun dragReleaseStaysWhereTheFingerLeft() = withScene { frame, scene ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 按住手柄往右拖：从手柄起拖要先走完触摸阈值，之后手柄相对手指的位置保持不变
        val startX = TrackLeft + TrackWidth / 2f
        send(PointerEventType.Press, startX)
        for (step in 1..6) {
            send(PointerEventType.Move, startX + step * 20f)
            frame()
        }
        val expected = startX + 120f - TouchSlop
        send(PointerEventType.Release, startX + 120f)
        val centers = List(60) { frame().handle().center }
        // 拖动中位置由用户的手决定，松手就停在原地：不弹簧滑向别处，也不过冲
        assertTrue(
            centers.all {
                abs(it - expected) <= Scale
            },
            "should stay where the finger left ($expected), was ${centers.min()}..${centers.max()}",
        )
        assertEquals(progressAt((expected - TrackLeft) / Scale), value, 0.01f)
    }

    @Test
    fun steppedHandleFollowsFingerUntilRelease() = withScene { frame, scene ->
        steps = 3
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        val startX = TrackLeft + TrackWidth / 2f
        send(PointerEventType.Press, startX)
        for (step in 1..4) {
            send(PointerEventType.Move, startX + step * 20f)
            frame()
        }
        // 手指把柄带到约 0.655：不在刻度上。按住期间手柄一直跟在手指处，不吸附到 0.75
        val fingerX = startX + 80f - TouchSlop
        val held = List(20) { frame().handle().center }
        assertTrue(held.all { abs(it - fingerX) <= Scale }, "handle should follow the finger at $fingerX, was ${held.min()}..${held.max()}")
        send(PointerEventType.Release, startX + 80f)
        repeat(60) { frame() }
        assertEquals(TrackLeft + (2f + 96f * 0.75f) * Scale, frame().handle().center, Scale, "should snap to the 0.75 tick after release")
        assertEquals(0.75f, value, 0.001f)
    }

    @Test
    fun rangeDragBlursOnlyTheMovingHandle() = withRangeScene { frame, scene, _, _ ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 快速拖动终点手柄（初始 0.7）：被拖的那只带着运动模糊变宽，停在 0.3 的起点手柄保持 4dp
        val endX = TrackLeft + TrackWidth * 0.7f
        val startCx = TrackLeft + TrackWidth * 0.3f
        send(PointerEventType.Press, endX)
        val staticWidths = mutableListOf<Int>()
        val movingWidths = mutableListOf<Int>()
        for (step in 1..5) {
            val fingerX = endX + step * 30f
            send(PointerEventType.Move, fingerX)
            val pixels = frame()
            val movingCx = fingerX - TouchSlop
            staticWidths += pixels.redRun(startCx - 24f, startCx + 24f)
            movingWidths += pixels.redRun(movingCx - 24f, movingCx + 24f)
        }
        send(PointerEventType.Release, endX + 150f)
        assertTrue(staticWidths.all { it <= 4 * Scale + 1 }, "the idle handle must not blur, widths $staticWidths")
        // 速度是平滑升上去的，起步第一帧还看不出来；之后被拖的手柄明显比静止的那只宽
        assertTrue(
            movingWidths.drop(1).min() > staticWidths.max() + 8,
            "the dragged handle should show motion blur, static ${staticWidths.max()} moving $movingWidths",
        )
    }

    @Test
    fun stepsSettleOnTickPosition() = withScene { frame, scene ->
        steps = 3
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 刻度在 0.25 / 0.5 / 0.75：从轨道 0.6 处起拖，手柄直接跟到手指处（拖动中不吸附），松手时吸附到最近的 0.5
        send(PointerEventType.Press, TrackLeft + TrackWidth * 0.6f)
        for (step in 1..5) {
            send(PointerEventType.Move, TrackLeft + TrackWidth * 0.6f - step * 4f)
            frame()
        }
        send(PointerEventType.Release, TrackLeft + TrackWidth * 0.6f - 20f)
        repeat(90) { frame() }
        val settled = frame().handle().center
        assertEquals(TrackLeft + TrackWidth / 2f, settled, 2f * Scale, "should settle on the 0.5 tick")
        assertEquals(0.5f, value, 0.001f)
    }

    @Test
    fun stepDotShrinksNextToARestingHandle() = withScene { frame, _ ->
        steps = 9
        // 中点刻度在轨道 50dp 处；手柄停在 38dp 时，点缩到一半大小，左右对称
        value = progressAt(38f)
        repeat(90) { frame() }
        assertHalfSizedDot(frame(), TrackLeft + 50f * Scale)
    }

    @Test
    fun stepDotShrinksSmoothlyUnderThePassingHandle() = withScene { frame, scene ->
        steps = 9
        // 手柄从 35dp 起拖，慢速越过 50dp 处的中点刻度
        value = progressAt(35f)
        repeat(90) { frame() }
        val dotL = TrackLeft + 47f * Scale
        val dotR = TrackLeft + 53f * Scale
        val full = frame().greenRun(dotL, dotR)
        assertTrue(full >= 3 * Scale, "dot should start fully visible, was ${full / Scale} dp")
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        send(PointerEventType.Press, TrackLeft + 35f * Scale)
        frame()
        val runs = mutableListOf<Int>()
        var finger = 35f
        while (finger <= 62f) {
            finger += 0.5f
            send(PointerEventType.Move, TrackLeft + finger * Scale)
            runs += frame().greenRun(dotL, dotR)
        }
        send(PointerEventType.Release, TrackLeft + 62f * Scale)
        // 大小必须逐渐变化：相邻两帧的可见宽度差远小于一整颗点，不允许整颗闪现或闪没
        val pop = runs.zipWithNext().firstOrNull { (a, b) -> abs(a - b) >= full * 3 / 5 }
        assertTrue(pop == null, "dot visibility must change gradually while the handle passes: $runs")
        assertTrue(runs.any { it in 1 until full }, "dot should pass through intermediate sizes: $runs")
    }

    @Test
    fun pressedHandleLetsACoveredDotPeekOut() = withScene { frame, scene ->
        steps = 9
        // 手柄停在 41dp，距中点刻度（50dp）9dp：没按住时它不显示
        value = progressAt(41f)
        repeat(90) { frame() }
        val dotL = TrackLeft + 47f * Scale
        val dotR = TrackLeft + 53f * Scale
        assertEquals(0, frame().greenRun(dotL, dotR), "dot must be fully covered while resting")
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 按住手柄：手柄收窄，刻度点露出一个小点，而不是整颗冒出来
        send(PointerEventType.Press, TrackLeft + 41f * Scale)
        val peek = List(40) { frame().greenRun(dotL, dotR) }.last()
        assertTrue(peek in 1..(2 * Scale.toInt()), "pressing should reveal only a small dot, was ${peek / Scale} dp")
        send(PointerEventType.Release, TrackLeft + 41f * Scale)
    }

    @Test
    fun rangeStepDotShrinksNextToARestingHandle() = withRangeScene(0.3f..progressAt(62f), steps = 9) { frame, _, _, _ ->
        repeat(90) { frame() }
        // 中点刻度在 50dp 处；终点手柄停在 62dp，点缩到一半大小
        assertHalfSizedDot(frame(), TrackLeft + 50f * Scale)
    }

    @Test
    fun rangeHandleOvershootNeverCrossesTheOtherHandle() = withRangeScene(0f..1f) { frame, _, current, update ->
        repeat(5) { frame() }
        // 起点手柄从最左端弹到 0.98：弹簧过冲会冲到 1.1 左右，必须贴在 1.0 的终点手柄上，不能飞过去
        update(0.98f..1f)
        val endRight = TrackLeft + TrackWidth
        val frames = List(30) { frame().redRight() }
        val farthest = frames.max()
        // 撞上终点手柄的那一帧还带着运动模糊拖尾，最多超出一个模糊半径（3dp）
        assertTrue(
            farthest <= endRight + 3 * Scale,
            "overshooting start handle must not fly past the end handle, farthest ${(farthest - endRight) / Scale} dp beyond",
        )
        // 贴住之后没有位移，不该继续拖着模糊尾巴
        val pinned = frames.drop(12).max()
        assertTrue(pinned <= endRight, "the pinned handle must not leave a blur trail, rightmost ${(pinned - endRight) / Scale} dp beyond")
        repeat(90) { frame() }
        assertEquals(0.98f, current().start, 0.001f)
    }

    @Test
    fun rangeDragDuringOtherHandleOvershootKeepsWorking() = withRangeScene(0f..1f) { frame, scene, current, update ->
        repeat(5) { frame() }
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, RowY.toFloat()), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        // 起点手柄冲过 1.0 的那段时间里去拖终点手柄：此刻两只手柄贴在一起，往右拖取终点手柄再拖回来
        update(0.98f..1f)
        repeat(12) { frame() }
        // 按在组件右缘以内：恰好在边缘的触点落在布局范围之外，不会被命中
        val endX = TrackLeft + TrackWidth - 1f
        send(PointerEventType.Press, endX)
        for (step in 1..4) {
            send(PointerEventType.Move, endX + step * 20f)
            frame()
        }
        for (step in 1..20) {
            send(PointerEventType.Move, endX + 80f - step * 12f)
            frame()
        }
        send(PointerEventType.Release, endX - 160f)
        repeat(120) { frame() }
        val range = current()
        assertTrue(range.endInclusive < 1f, "drag should keep working, range $range")
        assertTrue(range.start <= range.endInclusive, "range must not invert: $range")
    }

    /** 手柄中心停在轨道 [dp] 处时的进度：100dp 的轨道，两头各让出半个 4dp 手柄。 */
    private fun progressAt(dp: Float): Float = (dp - 2f) / 96f

    private class Handle(val left: Int, val right: Int) {
        val width get() = right - left + 1
        val center get() = (left + right) / 2f
    }

    /** 手柄在轨道中线上的横向范围：红色域（含运动模糊拖尾），阈值放宽容忍横向模糊。 */
    private fun PixelMap.handle(): Handle {
        fun red(x: Int) = this[x, RowY].let { it.red > 0.5f && it.red - it.green > 0.08f }
        val left = (0 until width).firstOrNull(::red) ?: 0
        val right = (0 until width).lastOrNull(::red) ?: 0
        return Handle(left, right)
    }

    /** 轨道中线上 [from, to] 之内红色域的宽度（像素），没有红色时为 0。 */
    private fun PixelMap.redRun(from: Float, to: Float): Int {
        val xs = (ceil(from).toInt().coerceAtLeast(0) until ceil(to).toInt().coerceAtMost(width)).filter { isRed(it) }
        return if (xs.isEmpty()) 0 else xs.last() - xs.first() + 1
    }

    /** 轨道中线上最靠右的红色像素横坐标，没有红色时为 -1。 */
    private fun PixelMap.redRight(): Int = (0 until width).lastOrNull { isRed(it) } ?: -1

    private fun PixelMap.isRed(x: Int): Boolean = this[x, RowY].let { it.red > 0.5f && it.red - it.green > 0.08f }

    private fun assertHalfSizedDot(pixels: PixelMap, center: Float) {
        val left = pixels.greenRun(center - 3f * Scale, center)
        val right = pixels.greenRun(center, center + 3f * Scale)
        assertTrue(left + right in (1.5f * Scale).toInt()..(2.5f * Scale).toInt(), "the dot should be half its size, was $left + $right px")
        assertTrue(abs(left - right) <= 1, "the dot should stay round, was $left + $right px")
    }

    /** 轨道中线上 [from, to] 之内绿色停点的像素数。 */
    private fun PixelMap.greenRun(from: Float, to: Float): Int =
        (ceil(from).toInt().coerceAtLeast(0) until ceil(to).toInt().coerceAtMost(width)).count { isGreen(it) }

    private fun PixelMap.isGreen(x: Int): Boolean =
        this[x, RowY].let { it.green > 0.5f && it.green - it.red > 0.08f && it.green - it.blue > 0.08f }

    /** 轨道在中线上占的横向范围：背景是白色，红色手柄不算作轨道。 */
    private fun PixelMap.track(): IntRange {
        fun inside(x: Int) = this[x, RowY].let { it.green < 0.7f && it.red - it.green <= 0.08f }
        return (0 until width).first(::inside)..(0 until width).last(::inside)
    }

    private fun withScene(block: (frame: () -> PixelMap, scene: ImageComposeScene) -> Unit) {
        val scene = ImageComposeScene(width = 512, height = 336, density = Density(Scale)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3Slider(
                                value,
                                { value = it },
                                Modifier.width(100.dp),
                                steps = steps,
                                colors = M3SliderDefaults.colors(
                                    handle = Color.Red,
                                    activeTrack = Color(0xFF406080),
                                    inactiveTrack = Color(0xFF406080),
                                    activeStopIndicator = Color.Green,
                                    inactiveStopIndicator = Color.Green,
                                ),
                            )
                        }
                    }
                }
            }
        }
        var time = 0L
        scene.use {
            block(
                {
                    Snapshot.sendApplyNotifications()
                    time += 16_666_667L
                    val image = scene.render(time)
                    image.toComposeImageBitmap().toPixelMap().also { image.close() }
                },
                scene,
            )
        }
    }

    private fun withRangeScene(
        initial: ClosedFloatingPointRange<Float> = 0.3f..0.7f,
        steps: Int = 0,
        block: (
            frame: () -> PixelMap,
            scene: ImageComposeScene,
            current: () -> ClosedFloatingPointRange<Float>,
            update: (ClosedFloatingPointRange<Float>) -> Unit,
        ) -> Unit,
    ) {
        var range by mutableStateOf(initial)
        val scene = ImageComposeScene(width = 512, height = 336, density = Density(Scale)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3RangeSlider(
                                range,
                                { range = it },
                                Modifier.width(100.dp),
                                steps = steps,
                                colors = M3SliderDefaults.colors(
                                    handle = Color.Red,
                                    activeTrack = Color(0xFF406080),
                                    inactiveTrack = Color(0xFF406080),
                                    activeStopIndicator = Color.Green,
                                    inactiveStopIndicator = Color.Green,
                                ),
                            )
                        }
                    }
                }
            }
        }
        var time = 0L
        scene.use {
            block(
                {
                    Snapshot.sendApplyNotifications()
                    time += 16_666_667L
                    val image = scene.render(time)
                    image.toComposeImageBitmap().toPixelMap().also { image.close() }
                },
                scene,
                { range },
                { range = it },
            )
        }
    }

    private companion object {
        const val Scale = 4f

        /** 桌面场景的触摸阈值固定为 18px，不随密度换算；从手柄起拖时手指先走完这段，手柄才跟着动。 */
        const val TouchSlop = 18f

        /** 100dp 轨道在 512px 场景居中：左缘与宽度（像素）。 */
        const val TrackLeft = (512f - 100 * Scale) / 2f
        const val TrackWidth = 100 * Scale

        /** 轨道中线（像素）：84dp 总高的底部 44dp 手柄区里，轨道中心 = 40 + 22 = 62dp。 */
        const val RowY = 62 * 4
    }
}
