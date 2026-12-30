// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.material3.MochiMaterialTheme

/** 要量的部件画成纯红、容器画成深蓝，按像素量它们的位置。 */
@OptIn(ExperimentalComposeUiApi::class)
class M3TextFieldMotionTest {
    private var value by mutableStateOf("")
    private var error by mutableStateOf(false)
    private var masked by mutableStateOf(false)

    @Test
    fun indicatorGrowsOutFromTheTouchPoint() = withScene(
        colors = {
            M3TextFieldDefaults.colors(
                focusedContainer = ContainerColor,
                unfocusedContainer = ContainerColor,
                errorContainer = ContainerColor,
                focusedIndicator = Color.Red,
            )
        },
    ) { frame, scene ->
        repeat(5) { frame() }
        val row = frame().indicatorRow()
        scene.sendPointerEvent(PointerEventType.Press, Offset(TouchX, 120f), timeMillis = 10, type = PointerType.Touch)
        scene.sendPointerEvent(PointerEventType.Release, Offset(TouchX, 120f), timeMillis = 80, type = PointerType.Touch)
        // 生长中段：线段还没铺满，中心应该在触点附近
        val growing = (1..20).asSequence().map { frame().focusedSpan(row) }.first { it != null }!!
        assertTrue(growing.last - growing.first < Width - 60, "line should still be growing, span $growing")
        // 收尾：铺满整个容器宽
        val settled = List(30) { frame().focusedSpan(row) }.last()
        assertTrue(settled != null && settled.first <= 20 && settled.last >= Width - 20, "line should cover the container, span $settled")
        // 生长公式：left = ox*(1-p)、right = ox + (C-ox)*p（C 为容器宽、ox 为容器内原点），按实测反推原点应落在触点
        val containerLeft = settled.first.toFloat()
        val containerWidth = (settled.last - settled.first).toFloat()
        val p = (growing.last - growing.first).toFloat() / containerWidth
        val origin = (growing.first - containerLeft) / (1f - p) + containerLeft
        assertTrue(abs(origin - TouchX) <= 24, "line should grow from the touch point, origin $origin vs $TouchX")
    }

    @Test
    fun labelFloatsUpAndSettlesWithoutOvershoot() = withScene(
        colors = { M3TextFieldDefaults.colors(focusedLabel = Color.Red, unfocusedLabel = Color.Red) },
    ) { frame, scene ->
        repeat(5) { frame() }
        val startTop = frame().labelTop()
        scene.sendPointerEvent(PointerEventType.Press, Offset(Width / 2f, 120f), timeMillis = 10, type = PointerType.Touch)
        scene.sendPointerEvent(PointerEventType.Release, Offset(Width / 2f, 120f), timeMillis = 80, type = PointerType.Touch)
        val tops = List(30) { frame().labelTop() }
        // 167ms 约 10 帧内到顶，停住后不继续上冲
        val settled = tops.takeLast(10)
        assertTrue(settled.max() - settled.min() <= 1, "label must settle, tops $tops")
        val finalTop = tops.last()
        assertTrue(startTop - finalTop > 8 * Scale.toInt(), "label should float up visibly, $startTop -> $finalTop")
        assertTrue(tops.zipWithNext().all { (a, b) -> b <= a + 1 }, "label should move monotonically upward, tops $tops")
    }

    @Test
    fun errorShakesTheFieldOnce() = withScene(
        colors = {
            M3TextFieldDefaults.colors(
                focusedContainer = ContainerColor,
                unfocusedContainer = ContainerColor,
                errorContainer = ContainerColor,
            )
        },
    ) { frame, _ ->
        repeat(5) { frame() }
        val rest = frame().containerLeft()
        error = true
        val lefts = List(90) { frame().containerLeft() }
        val deviation = lefts.maxOf { abs(it - rest) }
        assertTrue(deviation in 2..24, "error should shake the field, deviation $deviation px")
        assertEquals(rest, lefts.last(), "field must return to rest after the shake")
    }

    @Test
    fun togglingThePasswordKeepsFilledTextInPlace() = assertTextStaysInPlace(outlined = false)

    @Test
    fun togglingThePasswordKeepsOutlinedTextInPlace() = assertTextStaysInPlace(outlined = true)

    @Test
    fun placeholderWaitsForTheLabelThenFadesIn() = withScene(
        placeholder = true,
        colors = { M3TextFieldDefaults.colors(focusedPlaceholder = Color.Red, unfocusedPlaceholder = Color.Red) },
    ) { frame, scene ->
        repeat(5) { frame() }
        assertEquals(0, frame().placeholderPixels(), "placeholder should start hidden")
        scene.sendPointerEvent(PointerEventType.Press, Offset(Width / 2f, 120f), timeMillis = 10, type = PointerType.Touch)
        scene.sendPointerEvent(PointerEventType.Release, Offset(Width / 2f, 120f), timeMillis = 80, type = PointerType.Touch)
        // 延迟 67ms 约 4 帧：头几帧还不能有占位文字
        val early = List(3) { frame().placeholderPixels() }
        assertTrue(early.all { it == 0 }, "placeholder must wait out the delay, counts $early")
        val later = List(20) { frame().placeholderPixels() }
        assertTrue(later.last() > 10, "placeholder should fade in after the delay, counts $later")
    }

    @Test
    fun transformationChangeBlursTheTextButNotTheCursor() = withScene(
        password = true,
        colors = {
            M3TextFieldDefaults.colors(
                focusedContainer = ContainerColor,
                unfocusedContainer = ContainerColor,
                errorContainer = ContainerColor,
                cursor = CursorColor,
            )
        },
    ) { frame, scene ->
        value = "abcdef"
        // 点按聚焦让光标出现
        scene.sendPointerEvent(PointerEventType.Press, Offset(Width / 2f, 120f), timeMillis = 10, type = PointerType.Touch)
        scene.sendPointerEvent(PointerEventType.Release, Offset(Width / 2f, 120f), timeMillis = 80, type = PointerType.Touch)
        repeat(10) { frame() }
        val sharpBefore = frame().textPixels()
        val cursorBefore = frame().cursorPixels()
        assertTrue(sharpBefore > 20 && cursorBefore > 0, "setup: sharp text and a visible cursor, $sharpBefore/$cursorBefore")
        masked = true
        val sharp = List(30) { frame().textPixels() }
        val cursor = List(30) { frame().cursorPixels() }
        assertTrue(sharp.min() < sharpBefore * 0.6f, "text should blur on the transformation change, counts $sharp")
        assertTrue(cursor.take(10).all { it == cursorBefore }, "cursor must stay crisp through the blur, counts $cursor")
        assertTrue(sharp.last() > sharpBefore * 0.5f, "text should settle sharp again, counts $sharp")
    }

    @Test
    fun notchBlursOpenWithTheLabel() = assertNotchFade(rtl = false)

    @Test
    fun notchBlursOpenWithTheLabelRtl() = assertNotchFade(rtl = true)

    @Test
    fun settledNotchHasNoBorderFringe() {
        for (scale in listOf(1f, 1.5f, 2f, 2.5f, 3f, 3.5f)) {
            withScene(
                outlined = true,
                densityScale = scale,
                colors = { M3OutlinedTextFieldDefaults.colors(focusedIndicator = Color.Red, unfocusedIndicator = Color.Red) },
            ) { frame, scene ->
                value = "Ada"
                repeat(40) { frame() }
                assertEquals(0, frame().notchCorePixels(scale), "unfocused border must be completely cut out at ${scale}x")

                scene.sendPointerEvent(PointerEventType.Press, Offset(Width / 2f, 120f), timeMillis = 10, type = PointerType.Touch)
                scene.sendPointerEvent(PointerEventType.Release, Offset(Width / 2f, 120f), timeMillis = 80, type = PointerType.Touch)
                val focused = List(40) { frame().notchCorePixels(scale) }
                assertEquals(0, focused.takeLast(5).max(), "focused border must not flash at ${scale}x, counts $focused")
            }
        }
    }

    private fun assertNotchFade(rtl: Boolean) = withScene(
        outlined = true,
        rtl = rtl,
        colors = { M3OutlinedTextFieldDefaults.colors(focusedIndicator = Color.Red, unfocusedIndicator = Color.Red) },
    ) { frame, scene ->
        repeat(5) { frame() }
        val before = frame().notchPixels(rtl)
        assertTrue(before > 20, "border should cover the notch zone before the label floats, $before")
        scene.sendPointerEvent(PointerEventType.Press, Offset(Width / 2f, 120f), timeMillis = 10, type = PointerType.Touch)
        scene.sendPointerEvent(PointerEventType.Release, Offset(Width / 2f, 120f), timeMillis = 80, type = PointerType.Touch)
        val counts = List(25) { frame().notchPixels(rtl) }
        // 聚焦后描边加粗+缺口段模糊渗出，计数先涨；缺口打开后只剩缺口外的描边
        // 聚焦后描边加粗+缺口段模糊渗出，计数先涨；缺口打开后回落到缺口外描边的水平（≈before）
        val peak = counts.max()
        assertTrue(peak > before * 1.5f, "focus should thicken the border first, counts $counts")
        assertTrue(counts.takeLast(5).max() <= before * 1.1f, "notch should end up open, counts $counts")
        val peakAt = counts.indexOf(peak)
        val troughAt = peakAt + counts.subList(peakAt, counts.size).indexOfFirst { it <= before * 1.1f }
        assertTrue(troughAt - peakAt >= 2, "notch should fade over several frames, not cut instantly, counts $counts")
    }

    // 缺口左侧留白始终位于标签外；稳定后这里不应剩任何描边或抗锯齿边线
    private fun PixelMap.notchCorePixels(scale: Float): Int {
        val left = (20 * scale).toInt() + 1
        val right = (24 * scale).toInt() - 1
        val top = height / 2f - 28 * scale
        val radius = (2 * scale).toInt() + 1
        var count = 0
        for (y in (top - radius).toInt()..(top + radius).toInt()) {
            for (x in left..right) {
                if (isRed(this[x, y])) count++
            }
        }
        return count
    }

    // 缺口区（容器顶边一带、标签下方）的红色描边像素数；RTL 时标签贴右
    private fun PixelMap.notchPixels(rtl: Boolean): Int {
        val range = if (rtl) (width - 180) until (width - 36) else 36..180
        var count = 0
        for (y in height / 2 - 56..height / 2 - 40) {
            for (x in range) {
                if (isRed(this[x, y])) count++
            }
        }
        return count
    }

    // 文字（近黑）像素数：模糊时边缘化开、深色像素减少
    private fun PixelMap.textPixels(): Int {
        var count = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (this[x, y].let { it.red < 0.25f && it.green < 0.25f && it.blue < 0.25f }) count++
            }
        }
        return count
    }

    // 光标（专属品红）像素数
    private fun PixelMap.cursorPixels(): Int {
        var count = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (this[x, y].let { it.red > 0.8f && it.blue > 0.8f && it.green < 0.2f }) count++
            }
        }
        return count
    }

    // 容器最底一行：从底往上第一行非白（灰指示线或蓝容器都算）
    private fun PixelMap.indicatorRow(): Int {
        for (y in height - 1 downTo height / 2) {
            if ((0 until width).count { x -> this[x, y].let { it.red < 0.9f || it.green < 0.9f || it.blue < 0.9f } } > width / 2) return y
        }
        error("container not found")
    }

    // 聚焦指示线（纯红）在容器底部 2dp 一带占据的横向范围
    private fun PixelMap.focusedSpan(bottomRow: Int): IntRange? {
        val xs = mutableListOf<Int>()
        for (y in (bottomRow - 2 * Scale.toInt()).coerceAtLeast(0)..bottomRow) {
            xs += (0 until width).filter { x -> isRed(this[x, y]) }
        }
        return if (xs.isEmpty()) null else xs.min()..xs.max()
    }

    // 标签（红字）最顶上的像素行
    private fun PixelMap.labelTop(): Int {
        for (y in 0 until height) {
            if ((0 until width).any { x -> isRed(this[x, y]) }) return y
        }
        error("label not found")
    }

    // 容器（深蓝）左缘
    private fun PixelMap.containerLeft(): Int {
        val y = height / 2
        return (0 until width).first { x -> isContainer(this[x, y]) }
    }

    // 占位文字（红字）像素数
    private fun PixelMap.placeholderPixels(): Int {
        var count = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (isRed(this[x, y])) count++
            }
        }
        return count
    }

    // 颜色从灰到红要过弹簧，过渡中段是暗红：按「红通道明显最大」识别，不要求纯红
    private fun isRed(c: Color) = c.red > c.green + 0.03f && c.red > c.blue + 0.03f && c.red > 0.4f

    private fun isContainer(c: Color) = c.blue > 0.3f && c.red < 0.4f && c.green < 0.5f

    /** 密码在显示和隐藏之间切换后，文字必须留在原处，切换途中也不能跳到边框上。 */
    private fun assertTextStaysInPlace(outlined: Boolean) = withScene(
        password = true,
        outlined = outlined,
        baseline = true,
        colors = {
            if (outlined) {
                M3OutlinedTextFieldDefaults.colors(focusedText = Color.Red, unfocusedText = Color.Red)
            } else {
                M3TextFieldDefaults.colors(focusedText = Color.Red, unfocusedText = Color.Red)
            }
        },
    ) { frame, _ ->
        value = "32434243234"
        repeat(40) { frame() }
        val rest = frame().redBounds()
        repeat(2) {
            masked = !masked
            val moving = List(60) { frame().redBounds() }
            assertTrue(moving.all { it.left >= rest.left - 14 && it.top >= rest.top - 14 }, "text moved from $rest: $moving")
        }
        assertEquals(rest, frame().redBounds(), "text must return to where it was")
    }

    /** 红色文字占的范围（px）。 */
    private fun PixelMap.redBounds(): IntRect {
        var bounds = IntRect(width, height, 0, 0)
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (!isRed(this[x, y])) continue
                bounds = IntRect(minOf(bounds.left, x), minOf(bounds.top, y), maxOf(bounds.right, x), maxOf(bounds.bottom, y))
            }
        }
        return bounds
    }

    private fun withScene(
        placeholder: Boolean = false,
        password: Boolean = false,
        outlined: Boolean = false,
        rtl: Boolean = false,
        baseline: Boolean = false,
        densityScale: Float = Scale,
        colors: @Composable () -> M3TextFieldColors,
        block: (frame: () -> PixelMap, scene: ImageComposeScene) -> Unit,
    ) {
        val scene = ImageComposeScene(width = Width, height = Height, density = Density(densityScale)) {
            CompositionLocalProvider(
                LocalMochiReduceMotion provides false,
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme {
                    MochiMaterialTheme {
                        FieldHost(baseline) {
                            val fieldColors = colors()
                            val transformation = if (password && masked) PasswordVisualTransformation() else VisualTransformation.None
                            if (outlined) {
                                M3OutlinedTextField(
                                    value,
                                    { value = it },
                                    Modifier.fillMaxWidth(),
                                    label = { Text("Name") },
                                    visualTransformation = transformation,
                                    colors = fieldColors,
                                )
                            } else {
                                M3TextField(
                                    value,
                                    { value = it },
                                    Modifier.fillMaxWidth(),
                                    label = { Text("Name") },
                                    placeholder = if (placeholder) ({ Text("Your name") }) else null,
                                    isError = error,
                                    visualTransformation = transformation,
                                    colors = fieldColors,
                                )
                            }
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

    /** [readsBaseline] 为真时模拟宽屏页面里会读子内容基线的容器，图层增减最容易让内容丢掉位置。 */
    @Composable
    private fun FieldHost(readsBaseline: Boolean, content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(Color.White).padding(8.dp), contentAlignment = Alignment.Center) {
            if (!readsBaseline) return@Box content()
            LookaheadScope {
                Layout(content) { measurables, constraints ->
                    val field = measurables.single().measure(constraints.copy(minHeight = 0))
                    field[FirstBaseline]
                    layout(field.width, field.height) { field.place(0, 0) }
                }
            }
        }
    }

    private companion object {
        const val Scale = 2f
        const val Width = 560
        const val Height = 240
        const val TouchX = 140f
        val ContainerColor = Color(0xFF406080)
        val CursorColor = Color(0xFFFF00FF)
    }
}
