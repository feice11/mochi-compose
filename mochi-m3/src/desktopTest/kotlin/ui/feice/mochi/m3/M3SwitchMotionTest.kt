// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.material3.MochiMaterialTheme

/** 拇指画成红色，按像素量它的位置和大小。 */
@OptIn(ExperimentalComposeUiApi::class)
class M3SwitchMotionTest {
    private var checked by mutableStateOf(false)

    @Test
    fun thumbSpeedsUpPassesTheEndAndComesBack() = withScene { frame ->
        repeat(5) { frame() }
        val start = frame().thumb().center
        checked = true
        val centers = List(90) { frame().thumb().center }
        val end = centers.last()
        val steps = (listOf(start) + centers).zipWithNext { a, b -> b - a }
        assertTrue(steps[1] < steps.max() * 0.75f, "should start slow then speed up: $steps")
        val past = (centers.max() - end) / Scale
        assertTrue(past in 1.6f..3.5f, "should overshoot the end by about a tenth of the travel, was $past dp")
        assertTrue(centers.takeLast(20).all { abs(it - end) < 1f }, "must not wobble after settling")
    }

    @Test
    fun thumbStretchesOnlyWhileMoving() = withScene { frame ->
        repeat(5) { frame() }
        checked = true
        val thumbs = List(90) { frame().thumb() }
        val widest = thumbs.maxOf { it.width / it.height.toFloat() }
        assertTrue(widest in 1.08f..1.5f, "stretch should be visible but not exaggerated: $widest")
        assertTrue(thumbs.maxOf { it.height } <= 24 * Scale + 2, "must not bulge vertically")
        assertEquals(1f, thumbs.last().let { it.width / it.height.toFloat() }, 0.03f, "thumb must be a circle after settling")
    }

    @Test
    fun trackIsCarriedPastTheEndAndComesBack() = withScene { frame ->
        repeat(5) { frame() }
        val rest = frame().track()
        checked = true
        val tracks = List(90) { frame().track() }
        val pulled = (tracks.maxOf { it.last } - rest.last) / Scale
        assertTrue(pulled in 1f..3f, "overshoot should drag the track a little, was $pulled dp")
        assertEquals(rest, tracks.last(), "track must return to rest after bouncing back")
    }

    @Test
    fun draggingPastTheEndPullsTheWholeSwitch() = withScene { frame, scene ->
        checked = true
        repeat(60) { frame() }
        val rest = frame().track()
        var time = 0L
        fun send(type: PointerEventType, x: Float) =
            scene.sendPointerEvent(type, Offset(x, 100f), timeMillis = time, type = PointerType.Touch).also { time += 16 }
        send(PointerEventType.Press, 180f)
        for (step in 1..20) {
            send(PointerEventType.Move, 180f + step * 10f)
            frame()
        }
        val pulled = frame().track()
        val lead = (pulled.last - rest.last) / Scale
        val trail = (pulled.first - rest.first) / Scale
        assertTrue(lead in 4f..12f, "track should visibly follow the drag, was $lead dp")
        assertTrue(trail in 1f..lead - 1f, "track should stretch while shifting, trailing edge moved $trail dp")
        send(PointerEventType.Release, 380f)
        repeat(120) { frame() }
        assertEquals(rest, frame().track(), "must snap back after release")
        assertTrue(checked, "dragging out must not toggle")
    }

    @Test
    fun pressLightsTheTrackButNothingOutsideIt() = withScene { frame, scene ->
        repeat(5) { frame() }
        val rest = frame()
        scene.sendPointerEvent(PointerEventType.Press, Offset(rest.width / 2f, rest.height / 2f), type = PointerType.Touch)
        val pressed = List(40) { frame() }.last()
        val cy = rest.height / 2
        val trackLeft = rest.width / 2 - 26 * Scale.toInt()
        // 拇指右侧的轨道
        val x = rest.width / 2 + 8 * Scale.toInt()
        assertTrue(pressed[x, cy].green > rest[x, cy].green + 0.01f, "track should light up while pressed")
        for (outside in 1 until trackLeft - 2) assertEquals(rest[outside, cy], pressed[outside, cy], "glow must not leak outside the track")
    }

    private class Thumb(val left: Int, val right: Int, val height: Int) {
        val width get() = right - left + 1
        val center get() = (left + right) / 2f
    }

    private fun PixelMap.thumb(): Thumb {
        fun red(x: Int, y: Int) = this[x, y].let { it.red > 0.6f && it.green < 0.35f }
        val row = height / 2
        val left = (0 until width).first { red(it, row) }
        val right = (0 until width).last { red(it, row) }
        val middle = (left + right) / 2
        return Thumb(left, right, (0 until height).count { red(middle, it) })
    }

    /** 轨道在中线上占的横向范围，背景是白色。 */
    private fun PixelMap.track(): IntRange {
        fun inside(x: Int) = this[x, height / 2].let { it.green < 0.7f }
        return (0 until width).first(::inside)..(0 until width).last(::inside)
    }

    private fun withScene(block: (frame: () -> PixelMap) -> Unit) = withScene { frame, _ -> block(frame) }

    private fun withScene(block: (frame: () -> PixelMap, scene: ImageComposeScene) -> Unit) {
        val scene = ImageComposeScene(width = 288, height = 200, density = Density(Scale)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3Switch(
                                checked,
                                { checked = it },
                                colors = M3SwitchDefaults.colors(
                                    checkedThumb = Color.Red,
                                    uncheckedThumb = Color.Red,
                                    checkedTrack = Color(0xFF406080),
                                    uncheckedTrack = Color(0xFF406080),
                                    uncheckedBorder = Color.Transparent,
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

    private companion object {
        const val Scale = 4f
    }
}
