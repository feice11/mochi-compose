// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.screenshot

import android.graphics.Bitmap
import android.graphics.Color as Pixel
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiSwitchDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.theme.LocalMochiLiquidThumbs
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class SliderThumbRenderingTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private val value = mutableIntStateOf(0)
    private val direction = mutableStateOf(LayoutDirection.Ltr)
    private val slider
        get() = ui.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true)

    private var changes = 0
    private var finishes = 0
    private var scrolled = 0f
    private var touchSlop = 0f

    private fun show(max: Int, dark: Boolean = true, scrollParent: Boolean = false) {
        value.intValue = max / 2
        ui.setContent {
            val scheme = if (dark) darkColorScheme() else lightColorScheme()
            MochiTheme(colors = scheme.copy(primary = Color.Blue), materials = mochiGlassMaterials(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiLiquidThumbs provides true, LocalLayoutDirection provides direction.value) {
                    touchSlop = LocalViewConfiguration.current.touchSlop
                    val area = Modifier.width(304.dp)
                    val container = if (scrollParent) {
                        area.scrollable(
                            rememberScrollableState { delta ->
                                scrolled += delta
                                delta
                            },
                            Orientation.Vertical,
                        )
                    } else {
                        area
                    }
                    MochiListSection(container) {
                        MochiListSliderRow(
                            value = value.intValue.toFloat(),
                            onValueChange = {
                                changes++
                                value.intValue = it.roundToInt()
                            },
                            onValueChangeFinished = { finishes++ },
                            valueRange = 0f..max.toFloat(),
                            title = "Refraction",
                            valueText = "${value.intValue} dp",
                        )
                        // The Haptic Strength row also has a following row inside the same card.
                        MochiListRow(title = "Sync Offset")
                    }
                }
            }
        }
        ui.mainClock.autoAdvance = false
        settle()
    }

    private fun settle() {
        ui.mainClock.advanceTimeBy(800)
        ui.waitForIdle()
    }

    // Crop the native window to the rail's viewport. A cut-off thumb loses pixels from
    // its outer silhouette; its semantics and value would still report the correct endpoint.
    private fun pixels(node: SemanticsNodeInteraction): Bitmap {
        val bounds = node.fetchSemanticsNode().boundsInWindow
        val region = Rect(bounds.left.roundToInt(), bounds.top.roundToInt(), bounds.right.roundToInt(), bounds.bottom.roundToInt())
        val bitmap = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
        ui.runOnIdle {
            PixelCopy.request(ui.activity.window, region, bitmap, { assertEquals(PixelCopy.SUCCESS, it) }, Handler(Looper.getMainLooper()))
        }
        return bitmap
    }

    private fun thumbSpan(): IntRange {
        val bitmap = pixels(slider)
        val skipRail = with(ui.density) { 5.dp.roundToPx() }
        val background = bitmap.getPixel(bitmap.width / 2, 0)
        var left = bitmap.width
        var right = -1
        for (y in 0 until bitmap.height) {
            if (abs(y - bitmap.height / 2) <= skipRail) continue
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                // The clear cap can darken the card at the minimum, where there is no blue rail.
                // Measure either rim polarity, above the contrast of the soft outer shadow.
                val contrast = maxOf(
                    abs(Pixel.red(pixel) - Pixel.red(background)),
                    abs(Pixel.green(pixel) - Pixel.green(background)),
                    abs(Pixel.blue(pixel) - Pixel.blue(background)),
                )
                if (contrast > 10) {
                    left = minOf(left, x)
                    right = maxOf(right, x)
                }
            }
        }
        bitmap.recycle()
        assertTrue("The native frame should contain a thumb or glass rim", left <= right)
        return left..right
    }

    @Test
    fun roundedCapsRemainVisibleAtAndNearBothRailEnds() {
        show(24)

        fun widthsAt(setting: Int): Pair<Int, Int> {
            ui.runOnIdle { value.intValue = setting }
            settle()
            val rest = thumbSpan()
            slider.performTouchInput { down(Offset((rest.first + rest.last) / 2f, centerY)) }
            settle()
            val held = thumbSpan()
            slider.performTouchInput { up() }
            settle()
            return Pair(rest.last - rest.first, held.last - held.first)
        }

        val (restWidth, heldWidth) = widthsAt(12)
        assertTrue("Holding the glass thumb must enlarge its silhouette ($restWidth → $heldWidth)", heldWidth > restWidth * 1.1f)
        val tolerance = with(ui.density) { 2.dp.roundToPx() }
        for (setting in listOf(0, 1, 23, 24)) {
            val (rest, held) = widthsAt(setting)
            assertEquals("Resting cap at $setting/24", restWidth.toDouble(), rest.toDouble(), tolerance.toDouble())
            assertEquals("Pressed cap at $setting/24", heldWidth.toDouble(), held.toDouble(), tolerance.toDouble())
        }
    }

    @Test
    fun blueRailEndsInsideTheHeldLensInBothDirections() {
        show(100)
        val density = ui.density.density
        for (layout in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            ui.runOnIdle { direction.value = layout }
            for (setting in listOf(0, 50, 92, 100)) {
                ui.runOnIdle { value.intValue = setting }
                settle()
                val rest = thumbSpan()
                slider.performTouchInput { down(Offset((rest.first + rest.last) / 2f, centerY)) }
                settle()
                val lens = thumbSpan()
                val frame = pixels(slider)
                val blue = (0 until frame.width).filter { logicalX ->
                    val x = if (layout == LayoutDirection.Ltr) logicalX else frame.width - 1 - logicalX
                    val pixel = frame.getPixel(x, frame.height / 2)
                    Pixel.blue(pixel) - maxOf(Pixel.red(pixel), Pixel.green(pixel)) > 70
                }
                if (setting == 0) {
                    assertTrue("No active rail at the minimum ($layout)", blue.isEmpty())
                } else {
                    assertTrue("Active rail missing at $setting% ($layout)", blue.isNotEmpty())
                    val cap = if (layout == LayoutDirection.Ltr) lens.last else frame.width - 1 - lens.first
                    val clearGlass = (cap - blue.last()) / density
                    // In the interior the rail ends at the center of a 60 dp held thumb.
                    // At 100% the 40 dp base thumb clamps a quarter-width inward from the rail end.
                    val expected = if (setting == 100) 20f else 30f
                    assertEquals("Glass beyond the blue rail at $setting% ($layout), dp", expected, clearGlass, 3f)
                }
                frame.recycle()
                slider.performTouchInput { up() }
                settle()
            }
        }
    }

    @Test
    fun tappingTheRailUsesItsPaintedWidthAndHoldingTheThumbKeepsItsValue() {
        show(100)
        val width = slider.fetchSemanticsNode().boundsInWindow.width
        val gutter = with(ui.density) { 20.dp.toPx() }
        for (layout in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            ui.runOnIdle {
                direction.value = layout
                value.intValue = 50
            }
            settle()
            fun tap(x: Float) {
                slider.performTouchInput { click(Offset(if (layout == LayoutDirection.Ltr) x else width - x, centerY)) }
                settle()
            }
            val quarter = gutter + (width - 2 * gutter) * 0.25f
            tap(quarter)
            assertEquals(25, value.intValue)
            val callbacks = changes
            tap(quarter + with(ui.density) { 8.dp.toPx() })
            assertEquals("Touching the thumb must preserve the value", callbacks, changes)
            tap(width - 1f)
            assertEquals(100, value.intValue)
            tap(1f)
            assertEquals(0, value.intValue)
        }
    }

    @Test
    fun roundedCallerDoesNotQuantizeHeldMotion() {
        show(4)
        val width = slider.fetchSemanticsNode().boundsInWindow.width
        slider.performTouchInput { down(center) }
        settle()
        val start = thumbSpan().first

        fun move(fraction: Float): Int {
            slider.performTouchInput { moveTo(Offset(width * fraction, centerY), delayMillis = 32) }
            settle()
            assertEquals("The displayed whole-number value stays at two", 2, value.intValue)
            return thumbSpan().first
        }

        val first = move(0.55f)
        val second = move(0.60f)
        val minTravel = width * 0.02f
        assertTrue(
            "The held lens must move twice within a single integer: $start, $first, $second",
            first - start >= minTravel && second - first >= minTravel,
        )
        slider.performTouchInput { up() }
        settle()
        val rest = thumbSpan()
        assertEquals("Release settles to the caller's integer", width / 2f, (rest.first + rest.last) / 2f, 2f)
    }

    @Test
    fun tinyDragMovesOnlyTheLensAndYieldsToParentScroll() {
        show(100, scrollParent = true)
        slider.performTouchInput { down(center) }
        settle()
        val initial = thumbSpan().first
        slider.performTouchInput { moveTo(Offset(centerX + touchSlop * 0.75f, centerY)) }
        settle()
        assertTrue("The held lens should move before crossing touch slop", thumbSpan().first > initial + 1)
        assertEquals(0, changes)
        slider.performTouchInput {
            moveTo(Offset(centerX + touchSlop * 0.75f, centerY - touchSlop * 2f))
            moveTo(Offset(centerX + touchSlop * 0.75f, centerY - touchSlop * 3f))
            up()
        }
        settle()
        assertTrue("The outer scrollable should receive the vertical gesture", abs(scrolled) > 0f)
        assertEquals(0, changes)
        assertEquals(0, finishes)
        assertEquals(50, value.intValue)
    }

    @Test
    fun heldLensFlaresTheBlueRailAndKeepsTheOppositeRimNeutral() {
        show(24, dark = false)
        slider.performTouchInput { down(center) }
        settle()
        val held = pixels(slider)
        slider.performTouchInput { up() }

        fun blueHeight(x: Int): Int = (0 until held.height).count { y ->
            val pixel = held.getPixel(x, y)
            Pixel.blue(pixel) - maxOf(Pixel.red(pixel), Pixel.green(pixel)) > 70
        }

        val exposedHeight = blueHeight(held.width / 4)
        val leftEdge = held.width / 2 - with(ui.density) { 32.dp.roundToPx() }
        val inner = held.width / 2 - with(ui.density) { 9.dp.roundToPx() }
        val flared = (leftEdge..inner).count { blueHeight(it) > exposedHeight * 1.5f }
        assertTrue(
            "A visible band of the blue rail must refract at the rim",
            exposedHeight > 0 && flared >= with(ui.density) { 2.dp.roundToPx() },
        )
        assertNeutralRim(held, held.width / 2 until held.width)
        held.recycle()
    }

    @Test
    fun pressedSwitchShowsOneGreenTrackAndANeutralRim() {
        val checked = mutableStateOf(true)
        ui.setContent {
            MochiTheme(colors = lightColorScheme(), materials = mochiGlassMaterials(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiLiquidThumbs provides true) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        MochiSwitch(
                            checked = checked.value,
                            onCheckedChange = {},
                            modifier = Modifier.testTag("switch"),
                            colors = MochiSwitchDefaults.colors(checkedTrack = Color.Green, uncheckedTrack = Color.LightGray),
                        )
                    }
                }
            }
        }
        ui.mainClock.autoAdvance = false
        val control = ui.onNodeWithTag("switch")
        for (on in listOf(true, false)) {
            ui.runOnIdle { checked.value = on }
            settle()
            control.performTouchInput { down(Offset(width * if (on) 0.68f else 0.32f, centerY)) }
            settle()
            val frame = pixels(control)
            control.performTouchInput { up() }
            settle()
            assertNeutralRim(frame, 0 until frame.width)
            fun green(x: Int, y: Int): Int {
                val pixel = frame.getPixel(x, y)
                return Pixel.green(pixel) - (Pixel.red(pixel) + Pixel.blue(pixel)) / 2
            }
            val strength = green(frame.width / 2, frame.height / 2)
            if (on) {
                assertTrue("Green should remain visible through the held switch", strength > 90)
                val heights = (frame.width * 46 / 100 until frame.width * 69 / 100).map { x ->
                    (0 until frame.height).count { y -> green(x, y).toFloat() / strength in 0.24f..0.82f }
                }.sorted()
                assertTrue("A second green contour appeared in the lens", heights[heights.size / 2] < frame.height * 0.12f)
            } else {
                assertTrue("The off track should remain neutral", abs(strength) < 32)
            }
            frame.recycle()
        }
    }

    private fun assertNeutralRim(bitmap: Bitmap, columns: IntRange) {
        // The source is neutral here. A few single-pixel fringes are allowed, a saturated red or
        // orange stripe several dp long is the rainbow artifact seen on the Galaxy.
        val pixelTolerance = with(ui.density) { 2.dp.roundToPx() }
        var saturatedWarmPixels = 0
        for (x in columns) {
            for (y in 0 until bitmap.height) {
                val pixel = bitmap.getPixel(x, y)
                if (Pixel.red(pixel) - Pixel.green(pixel) > 72 && Pixel.red(pixel) - Pixel.blue(pixel) > 96) saturatedWarmPixels++
            }
        }
        assertTrue("Unexpected saturated rim: $saturatedWarmPixels pixels", saturatedWarmPixels <= pixelTolerance * pixelTolerance)
    }
}
