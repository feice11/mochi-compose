// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas as SkCanvas
import org.jetbrains.skia.Color as SkColor
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect as SkRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.EDIT_MENU_LENS_AGSL
import ui.feice.mochi.basic.HIGH_FIELD_AGSL
import ui.feice.mochi.basic.menu.DISPLACEMENT_AGSL
import ui.feice.mochi.effect.content.REVEAL_HOLE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FACE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FINISH_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_SOLID_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_STRIP_AGSL
import ui.feice.mochi.effect.glass.engine.mipStripX
import ui.feice.mochi.effect.metaball.MOCHI_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_BODY_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_FILL_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_SINGLE_PASS_AGSL
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballRenderer
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.shadow.DUAL_ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.effect.shadow.ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.saturatedBlur

class SkiaEffectsTest {
    @Test
    fun sharedProgramsCompileOnSkia() {
        for (source in listOf(
            LIQUID_DOWN_AGSL,
            LIQUID_STRIP_AGSL,
            LIQUID_FACE_AGSL,
            LIQUID_FINISH_AGSL,
            LIQUID_COMBINED_AGSL,
            LIQUID_SOLID_AGSL,
            MOCHI_AGSL,
            MOCHI_BODY_AGSL,
            MOCHI_FILL_AGSL,
            MOCHI_SINGLE_PASS_AGSL,
            EDIT_MENU_LENS_AGSL,
            DISPLACEMENT_AGSL,
            HIGH_FIELD_AGSL,
            ROUND_RECT_SHADOW_AGSL,
            DUAL_ROUND_RECT_SHADOW_AGSL,
            REVEAL_HOLE_AGSL,
        )) {
            val program = MochiRuntimeShader(source)
            if ("uniform shader content;" in source) {
                program.renderEffect("content")
            }
        }
        saturatedBlur(3f, 4f, 1.28f)
    }

    @Test
    fun glassDownsampleReadsAdjacentPixels() {
        val program = MochiRuntimeShader(LIQUID_DOWN_AGSL)
        program.setFloatUniform("uValid", 23.5f, 23.5f)
        val image = ImageBitmap(24, 24)
        val blur = program.renderEffect("content")
        SkCanvas(image.asSkiaBitmap()).use { canvas ->
            Paint().use { paint ->
                paint.color = SkColor.RED
                paint.imageFilter = blur.skiaImageFilter
                canvas.drawRect(SkRect.makeXYWH(5f, 5f, 12f, 12f), paint)
            }
        }
        val pixels = image.toPixelMap()
        assertTrue(pixels[10, 10].alpha > 0.99f)
        assertTrue(pixels[5, 10].alpha in 0.5f..0.95f)
        assertTrue(pixels[0, 0].alpha == 0f)
    }

    /** 横排逐级计算和每级单独计算，得到的模糊画面一致 */
    @Test
    fun stripMatchesSeparateLevels() {
        val bw = 64
        val bh = 32
        val base = Surface.makeRasterN32Premul(bw, bh).use { surface ->
            Paint().use { paint ->
                for (y in 0 until bh) {
                    for (x in 0 until bw) {
                        paint.color = if ((x / 5 + y / 3) % 2 == 0) 0xFFF0A020.toInt() else 0xFF103060.toInt()
                        surface.canvas.drawRect(SkRect.makeXYWH(x.toFloat(), y.toFloat(), 1f, 1f), paint)
                    }
                }
            }
            surface.makeImageSnapshot()
        }
        var level = base
        var strip: Image? = null
        for (i in 1..3) {
            val lw = bw shr i
            val lh = bh shr i
            val previous = level
            level =
                filtered(lw, lh, effect(LIQUID_DOWN_AGSL) { setFloatUniform("uValid", lw - 0.5f, lh - 0.5f) }) { halve(previous, lw, lh) }
            val at = mipStripX(bw, i)
            val effect = effect(LIQUID_STRIP_AGSL) {
                setFloatUniform("uValid", lw - 0.5f, lh - 0.5f)
                setFloatUniform("uAt", at.toFloat(), lw.toFloat(), lh.toFloat())
                setFloatUniform("uFrom", if (i == 1) 0f else mipStripX(bw, i - 1).toFloat(), if (i == 1) 1f else 2f)
            }
            val before = strip
            strip = filtered(at + lw, bh / 2, effect) { if (before == null) halve(base, lw, lh) else drawImage(before, 0f, 0f) }
            val expected = Bitmap.makeFromImage(level)
            val actual = Bitmap.makeFromImage(strip)
            for (y in 0 until lh) {
                for (x in 0 until lw) {
                    val a = expected.getColor(x, y)
                    val b = actual.getColor(at + x, y)
                    for (shift in 0..24 step 8) assertTrue("$i $x $y", abs((a ushr shift and 255) - (b ushr shift and 255)) <= 2)
                }
            }
        }
    }

    /** 只画出最右边一级时，左边的上一级在画面外，也必须取得到。 */
    @Test
    fun clippedStripStillSamplesPreviousLevel() {
        val bw = 64
        val at = mipStripX(bw, 3)
        val strip = effect(LIQUID_STRIP_AGSL) {
            setFloatUniform("uValid", 7.5f, 3.5f)
            setFloatUniform("uAt", at.toFloat(), 8f, 4f)
            setFloatUniform("uFrom", mipStripX(bw, 2).toFloat(), 2f)
        }
        val image = Surface.makeRasterN32Premul(8, 4).use { surface ->
            Paint().use { paint ->
                surface.canvas.translate(-at.toFloat(), 0f)
                paint.imageFilter = strip
                surface.canvas.saveLayer(null, paint)
                paint.imageFilter = null
                paint.color = 0xFFFF0000.toInt()
                surface.canvas.drawRect(SkRect.makeWH(at.toFloat(), 16f), paint)
                surface.canvas.restore()
            }
            surface.makeImageSnapshot()
        }
        assertEquals(0xFFFF0000.toInt(), Bitmap.makeFromImage(image).getColor(4, 2))
    }

    private fun effect(source: String, uniforms: MochiRuntimeShader.() -> Unit): ImageFilter =
        MochiRuntimeShader(source).apply(uniforms).renderEffect("content").skiaImageFilter

    private fun filtered(width: Int, height: Int, filter: ImageFilter, content: SkCanvas.() -> Unit): Image =
        Surface.makeRasterN32Premul(width, height).use { surface ->
            Paint().use { paint ->
                paint.imageFilter = filter
                surface.canvas.saveLayer(null, paint)
                surface.canvas.content()
                surface.canvas.restore()
            }
            surface.makeImageSnapshot()
        }

    private fun SkCanvas.halve(image: Image, width: Int, height: Int) {
        drawImageRect(
            image,
            SkRect.makeWH(width * 2f, height * 2f),
            SkRect.makeWH(width.toFloat(), height.toFloat()),
            SamplingMode.LINEAR,
            null,
            true,
        )
    }

    @Test
    fun metaballJoinsAndUpdatesColorBetweenFrames() {
        assertTrue(MochiGraphics.shaders)
        val renderer = MochiMetaballRenderer()
        val frame = MochiMetaballFrame(
            MochiBlob(Rect(4f, 4f, 44f, 44f), 20f),
            MochiBlob(Rect(48f, 4f, 88f, 44f), 20f),
            fuse = 24f,
        )
        for (color in listOf(Color.Red, Color.Blue)) {
            val image = ImageBitmap(92, 48)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(92f, 48f)) {
                drawMochiMetaball(renderer, frame, MochiMetaballColors(color, color, Color.Transparent))
            }
            val pixels = image.toPixelMap()
            assertTrue(pixels[0, 0].alpha < 0.01f)
            assertTrue(pixels[46, 24].alpha > 0.8f)
            assertTrue(pixels[24, 24] == color)
        }
    }
}
