// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.LocalMochiControlStyle
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiCheckboxColors
import ui.feice.mochi.basic.MochiControlStyle
import ui.feice.mochi.basic.MochiIntField
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.basic.MochiSliderColors
import ui.feice.mochi.basic.MochiSwitchColors
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldColors
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.basic.MochiTextFieldStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiLook
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.utils.MochiHapticProfile

/** 单选按钮、进度、加载图标和输入框跟随 [M3ControlStyle]，占位、语义和正在输入的内容保持不变。 */
@OptIn(InternalComposeUiApi::class, ExperimentalComposeUiApi::class)
class M3ControlStyleFieldsTest {
    private var style by mutableStateOf<MochiControlStyle?>(null)

    /** 只实现了开关、勾选框和滑块的旧外观，画面与不提供外观时逐像素相同。 */
    @Test
    fun styleWithoutTheNewMembersLooksLikeMochi() {
        style = null
        val plain = samples()
        style = LegacyStyle
        assertSamePixels(plain, samples())
        style = M3ControlStyle
        assertTrue(plain.differsFrom(samples()), "M3ControlStyle should draw its own controls")
    }

    @Test
    fun everyNewControlTakesTheMaterialLook() {
        val controls: List<Pair<String, @Composable () -> Unit>> = listOf(
            "radio" to { MochiRadioButton(true, null) },
            "bar" to { MochiProgressBar(0.6f) },
            "waiting bar" to { MochiProgressBar() },
            "ring" to { MochiProgressRing(0.6f) },
            "waiting ring" to { MochiProgressRing(null) },
            "indicator" to { MochiActivityIndicator() },
        )
        for ((name, content) in controls) {
            style = null
            val plain = picture(content)
            style = M3ControlStyle
            assertTrue(plain.differsFrom(picture(content)), "$name should change with the style")
        }
    }

    /** 输入框外形差别太大，不跟着一次换掉。 */
    @Test
    fun textFieldKeepsTheMochiLook() {
        val content: @Composable () -> Unit = { MochiTextField("Mochi", {}, supportingText = "说明") }
        style = null
        val plain = picture(content)
        style = M3ControlStyle
        assertSamePixels(plain, picture(content))
    }

    /** 用 `by` 接过一套外观时，只有改写的那项不同，其余仍是 Material 3。 */
    @Test
    fun delegatedStyleChangesOnlyWhatItOverrides() {
        style = M3ControlStyle
        val radio = picture { MochiRadioButton(true, null) }
        val field = picture { MochiTextField("Mochi", {}) }
        style = SquareFields
        assertSamePixels(radio, picture { MochiRadioButton(true, null) })
        assertTrue(field.differsFrom(picture { MochiTextField("Mochi", {}) }), "the field should take the new shape")
    }

    /** 数值不动时进度条是平的，动起来才有波浪，停住一阵后变平。 */
    @Test
    fun barWavesOnlyWhileTheValueMoves() {
        style = M3ControlStyle
        var progress by mutableStateOf(0.6f)
        scene { Column(Modifier.padding(20.dp)) { MochiProgressBar(progress, color = Color.Red) } }.use { scene ->
            fun waveHeight(): Int {
                scene.settle(1)
                val pixels = scene.render(clock * 1_000_000L).toComposeImageBitmap().toPixelMap()
                return (0 until pixels.height).count { y -> (0 until pixels.width).any { pixels[it, y] == Color.Red } }
            }
            scene.settle(60)
            val flat = waveHeight()
            assertTrue(flat <= 4, "a resting bar should be flat, was $flat px tall")
            repeat(20) {
                progress += 0.005f
                scene.settle(6)
            }
            val waving = waveHeight()
            assertTrue(waving >= flat + 3, "a moving bar should wave, was $waving px tall")
            // 停住 2 秒才变平，这段计时走的是真实时间
            Thread.sleep(2_300)
            scene.settle(90)
            assertEquals(flat, waveHeight(), "the wave should flatten after the value stops")
        }
    }

    /** 带开口的圆环没有 Material 3 对应，保持原样。 */
    @Test
    fun openRingStaysTheSame() {
        style = null
        val plain = picture { MochiProgressRing(0.6f, sweep = 270f) }
        style = M3ControlStyle
        assertSamePixels(plain, picture { MochiProgressRing(0.6f, sweep = 270f) })
    }

    @Test
    fun switchingTheLookKeepsTextSelectionAndFocus() {
        var text by mutableStateOf("")
        val focusChanges = mutableListOf<Boolean>()
        style = null
        scene { MochiTextField(text, { text = it }, onFocusChange = { focusChanges += it }) }.use { scene ->
            scene.tap(Offset(60f, 24f))
            scene.setText("抹茶大福")
            assertNotNull(scene.field().config[SemanticsActions.SetSelection].action).invoke(1, 3, false)
            for (next in listOf(M3ControlStyle, null, M3ControlStyle)) {
                style = next
                scene.settle()
                val config = scene.field().config
                assertEquals("抹茶大福", config[SemanticsProperties.EditableText].text)
                assertEquals(TextRange(1, 3), config[SemanticsProperties.TextSelectionRange])
                assertEquals(true, config[SemanticsProperties.Focused])
            }
            // 场景关闭时会正常失去焦点，所以在关闭之前核对
            assertEquals(listOf(true), focusChanges)
        }
    }

    @Test
    fun switchingTheWholeLookKeepsTheFieldFocused() {
        var look by mutableStateOf<MochiLook>(MochiLooks.Mochi)
        var text by mutableStateOf("")
        ImageComposeScene(width = Width, height = 160, density = Density(1f)) {
            MochiTheme(look = look, isDark = false) { MochiTextField(text, { text = it }) }
        }.use { scene ->
            scene.tap(Offset(60f, 24f))
            scene.setText("mochi")
            look = MochiLooks.Material
            scene.settle(frames = 60)
            assertEquals("mochi", scene.field().config[SemanticsProperties.EditableText].text)
            assertEquals(true, scene.field().config[SemanticsProperties.Focused])
        }
    }

    /** 还没被接受的数字也留着。 */
    @Test
    fun switchingTheLookKeepsAnUnfinishedNumber() {
        var value by mutableIntStateOf(80)
        style = null
        scene { MochiIntField(value, { value = it }, valueRange = 1..100) }.use { scene ->
            scene.tap(Offset(60f, 24f))
            scene.setText("8000")
            style = M3ControlStyle
            scene.settle()
            assertEquals("8000", scene.field().config[SemanticsProperties.EditableText].text)
        }
        assertEquals(80, value)
    }

    @Test
    fun passwordStaysRevealedAndErrorsAreAnnounced() {
        style = null
        scene { MochiTextField("secret", {}, secure = true, error = "密码不对") }.use { scene ->
            scene.settle()
            val eye = scene.nodes().first { SemanticsActions.OnClick in it.config && SemanticsProperties.ContentDescription in it.config }
            val hidden = eye.config[SemanticsProperties.ContentDescription]
            checkNotNull(eye.config[SemanticsActions.OnClick].action).invoke()
            scene.settle()
            style = M3ControlStyle
            scene.settle()
            val labels = scene.nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription) }
            assertTrue(labels.isNotEmpty() && hidden !in labels, "the password should stay revealed, labels $labels")
            assertEquals("密码不对", scene.field().config[SemanticsProperties.Error])
        }
    }

    @Test
    fun disabledFieldIgnoresTapsAndKeepsItsSemantics() {
        style = M3ControlStyle
        scene { MochiTextField("abc", {}, enabled = false) }.use { scene ->
            scene.tap(Offset(60f, 24f))
            assertTrue(SemanticsProperties.Disabled in scene.field().config)
            assertNotEquals(true, scene.field().config.getOrNull(SemanticsProperties.Focused))
        }
    }

    @Test
    fun callerColorsAreKept() {
        style = M3ControlStyle
        val field = picture { MochiTextField("", {}, colors = MochiTextFieldDefaults.colors(container = Color.Red)) }
        assertEquals(Color.Red, field[Width / 2, 20])
        val ring = picture { MochiProgressRing(1f, size = 60.dp, strokeWidth = 8.dp, color = Color.Blue) }
        assertTrue(ring.count(Color.Blue) > 200, "ring should use the caller color")
        val dot = picture { MochiActivityIndicator(size = 40.dp, color = Color.Green) }
        assertTrue(dot.count(Color.Green) > 200, "indicator should use the caller color")
    }

    @Test
    fun layoutSizesStayTheSame() {
        val sizes = List(2) { round ->
            style = if (round == 0) null else M3ControlStyle
            val found = mutableListOf<IntSize>()
            val measure = { size: IntSize -> found += size }
            scene {
                MochiRadioButton(true, null, Modifier.onSizeChanged(measure))
                MochiRadioButton(true, {}, Modifier.onSizeChanged(measure))
                MochiProgressBar(0.5f, Modifier.onSizeChanged(measure))
                MochiProgressBar(0.5f, Modifier.onSizeChanged(measure), height = 12.dp)
                MochiProgressBar(Modifier.onSizeChanged(measure))
                MochiProgressRing(0.5f, Modifier.onSizeChanged(measure))
                MochiActivityIndicator(Modifier.onSizeChanged(measure))
            }.use { it.settle() }
            found.toList()
        }
        assertEquals(7, sizes[0].size)
        assertEquals(sizes[0], sizes[1])
    }

    @Test
    fun listRowsKeepTheirHeight() {
        val heights = List(2) { round ->
            style = if (round == 0) null else M3ControlStyle
            val found = mutableListOf<Int>()
            val measure = { size: IntSize -> found += size.height }
            scene {
                MochiListSection {
                    MochiListRow("单选", Modifier.onSizeChanged(measure), trailing = { MochiRadioButton(true, null) })
                    MochiListRow("加载", Modifier.onSizeChanged(measure), loading = true)
                    MochiListRow("进度", Modifier.onSizeChanged(measure), trailing = { MochiProgressRing(0.4f) })
                    MochiListRow("下载", Modifier.onSizeChanged(measure), trailing = { MochiProgressBar(0.4f, Modifier.size(60.dp, 6.dp)) })
                    MochiTextField("备注", {}, Modifier.onSizeChanged(measure))
                }
            }.use { it.settle() }
            found.toList()
        }
        assertEquals(5, heights[0].size)
        assertEquals(heights[0], heights[1])
    }

    @Test
    fun radioButtonReportsTapAndSelection() {
        style = M3ControlStyle
        var taps = 0
        scene { MochiRadioButton(taps > 0, { taps++ }) }.use { scene ->
            scene.tap(Offset(22f, 22f))
            assertEquals(1, taps)
            val node = scene.nodes().single { it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton }
            assertEquals(SemanticsActions.OnClick in node.config, true)
        }
        scene { MochiRadioButton(false, { taps++ }, enabled = false) }.use { it.tap(Offset(22f, 22f)) }
        assertEquals(1, taps)
    }

    @Test
    fun progressIsAnnouncedTheSameWay() {
        for (next in listOf(null, M3ControlStyle)) {
            style = next
            scene {
                MochiProgressBar(0.4f)
                MochiProgressRing(null)
                MochiActivityIndicator(reveal = { 0.5f })
            }.use { scene ->
                scene.settle()
                val spoken = scene.nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) }
                assertEquals(
                    listOf(ProgressBarRangeInfo(0.4f, 0f..1f), ProgressBarRangeInfo.Indeterminate, ProgressBarRangeInfo.Indeterminate),
                    spoken,
                )
            }
        }
    }

    private fun samples(): PixelMap = picture {
        MochiRadioButton(true, {})
        MochiRadioButton(false, null)
        MochiProgressBar(0.6f)
        MochiProgressBar(0.6f, color = Color.Red, height = 10.dp)
        MochiProgressBar()
        MochiProgressRing(0.6f)
        MochiProgressRing(null, size = 40.dp)
        MochiActivityIndicator()
        MochiTextField("Mochi", {}, supportingText = "说明", error = "出错了")
    }

    /** 关掉动画再画，两次的画面才能逐像素对比。 */
    private fun picture(content: @Composable () -> Unit): PixelMap =
        scene { CompositionLocalProvider(LocalMochiReduceMotion provides true, content = content) }.use {
            it.settle(frames = 20)
            it.render(400_000_000L).toComposeImageBitmap().toPixelMap()
        }

    private fun scene(content: @Composable () -> Unit) = ImageComposeScene(width = Width, height = 420, density = Density(1f)) {
        MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
            CompositionLocalProvider(LocalMochiControlStyle provides style) { Column(Modifier.fillMaxSize().padding(0.dp)) { content() } }
        }
    }

    private var clock = 0L

    private fun ImageComposeScene.settle(frames: Int = 12) = repeat(frames) {
        clock += 16L
        render(clock * 1_000_000L).close()
    }

    private fun ImageComposeScene.tap(position: Offset) {
        settle()
        sendPointerEvent(PointerEventType.Press, position, timeMillis = clock)
        settle(2)
        sendPointerEvent(PointerEventType.Release, position, timeMillis = clock)
        settle()
    }

    private fun ImageComposeScene.nodes(): List<SemanticsNode> = buildList {
        val queue = ArrayDeque(semanticsOwners.map { it.unmergedRootSemanticsNode })
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            add(node)
            queue.addAll(node.children)
        }
    }

    private fun ImageComposeScene.field(): SemanticsNode = nodes().single {
        SemanticsActions.SetText in it.config ||
            SemanticsProperties.EditableText in it.config
    }

    private fun ImageComposeScene.setText(text: String) {
        checkNotNull(field().config[SemanticsActions.SetText].action).invoke(AnnotatedString(text))
        settle()
    }

    private fun PixelMap.differsFrom(other: PixelMap): Boolean = (0 until height).any { y ->
        (0 until width).any { x ->
            this[x, y] !=
                other[x, y]
        }
    }

    private fun assertSamePixels(expected: PixelMap, actual: PixelMap) =
        assertTrue(!expected.differsFrom(actual), "the pictures should be identical")

    private fun PixelMap.count(color: Color): Int = (0 until height).sumOf { y -> (0 until width).count { x -> this[x, y] == color } }

    /** 只实现必需成员的外观，相当于新增成员之前写好的实现。 */
    private object LegacyStyle : MochiControlStyle {
        @Composable
        override fun Switch(
            checked: Boolean,
            onCheckedChange: ((Boolean) -> Unit)?,
            modifier: Modifier,
            enabled: Boolean,
            colors: MochiSwitchColors?,
            hapticProfile: MochiHapticProfile,
        ) = Unit

        @Composable
        override fun Checkbox(
            state: androidx.compose.ui.state.ToggleableState,
            onClick: (() -> Unit)?,
            modifier: Modifier,
            enabled: Boolean,
            colors: MochiCheckboxColors?,
        ) = Unit

        @Composable
        override fun Slider(
            value: Float,
            onValueChange: (Float) -> Unit,
            modifier: Modifier,
            enabled: Boolean,
            valueRange: ClosedFloatingPointRange<Float>,
            steps: Int,
            origin: Float?,
            detents: List<Float>,
            onValueChangeFinished: (() -> Unit)?,
            colors: MochiSliderColors?,
            hapticProfile: MochiHapticProfile,
        ) = Unit
    }

    private object SquareFields : MochiControlStyle by M3ControlStyle {
        @Composable
        override fun textFieldStyle(
            enabled: Boolean,
            focused: Boolean,
            isError: Boolean,
            colors: MochiTextFieldColors?,
            shape: Shape?,
        ) = MochiTextFieldStyle(colors ?: MochiTextFieldDefaults.colors(), shape = shape ?: RectangleShape, minHeight = 56.dp)
    }

    private companion object {
        const val Width = 320
    }
}
