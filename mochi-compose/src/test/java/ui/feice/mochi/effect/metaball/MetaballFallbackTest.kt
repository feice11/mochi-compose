// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.metaball

import android.graphics.Bitmap
import android.graphics.Color.alpha
import android.graphics.Color.blue
import android.graphics.Color.red
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.effect.glass.engine.GlassMergeBuffer
import ui.feice.mochi.effect.glass.engine.fallbackOutline
import ui.feice.mochi.navigation.BarPathCache
import ui.feice.mochi.navigation.MorphShape
import ui.feice.mochi.navigation.SharedBarFrame
import ui.feice.mochi.navigation.drawSharedBarFrame

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 32])
class MetaballFallbackTest {
    private val a = MochiBlob(Rect(8f, 16f, 124f, 112f), 48f)
    private val b = MochiBlob(Rect(132f, 16f, 248f, 112f), 48f)

    private fun pixels(draw: DrawScope.() -> Unit): Bitmap {
        val image = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image.asImageBitmap()), Size(256f, 256f), draw)
        return image
    }

    @Test
    fun neckBridgesOnlyTheGapAndDoesNotDoubleOpacity() {
        val renderer = MochiMetaballRenderer()
        val tint = Color.White.copy(alpha = 0.5f)
        val colors = MochiMetaballColors(tint, tint, Color.Transparent)
        fun render(k: Float) = pixels { drawMochiMetaball(renderer, MochiMetaballFrame(a, b, k), colors) }
        val separate = render(0f)
        val joined = render(40f)
        assertEquals(0, alpha(separate.getPixel(128, 64)))
        for (x in 64..192) assertTrue("gap or darker seam at $x", alpha(joined.getPixel(x, 64)) in 126..129)
        assertEquals(0, alpha(joined.getPixel(128, 20)))
        for (x in listOf(0, 192)) {
            for (i in x until x + 64) {
                for (j in 0 until 128) {
                    assertEquals("outer edge at $i,$j", separate.getPixel(i, j), joined.getPixel(i, j))
                }
            }
        }
        assertTrue(separate.sameAs(render(0f)))
    }

    @Test
    fun twoToneNeckBlendsAcrossFacingEdgesAndBreaksWhenTooFarApart() {
        val renderer = MochiMetaballRenderer()
        val colors = MochiMetaballColors(Color.Red, Color.Blue, Color.Transparent)
        fun render(k: Float) = pixels { drawMochiMetaball(renderer, MochiMetaballFrame(a, b, k), colors) }
        assertEquals(0, alpha(render(15f).getPixel(128, 64)))
        val joined = render(40f)
        assertEquals(Color.Red.toArgb(), joined.getPixel(92, 64))
        assertEquals(Color.Blue.toArgb(), joined.getPixel(156, 64))
        for (x in 124..131) {
            val pixel = joined.getPixel(x, 64)
            assertEquals(255, alpha(pixel))
            assertTrue(red(pixel) < red(joined.getPixel(x - 1, 64)))
            assertTrue(blue(pixel) > blue(joined.getPixel(x - 1, 64)))
        }
    }

    @Test
    fun sharedBarConnectsOnlyDuringTheTransitionWithoutShaders() {
        val paths = BarPathCache()
        val shapes = listOf(a, b).map {
            MorphShape(it.rect, it.rect, it.cornerRadius, Color.White, 1f, leading = true, neckRadiusDp = 40f, neckReachDp = 40f)
        }
        fun render(progress: Float) = pixels { drawSharedBarFrame(SharedBarFrame(shapes, emptyList(), progress), paths) }
        assertEquals(0, alpha(render(0f).getPixel(128, 64)))
        assertEquals(255, alpha(render(1f).getPixel(128, 64)))
        assertEquals(0, alpha(render(0f).getPixel(128, 64)))
    }

    @Test
    fun diagonalGlassPartnersMergeWithEachOtherAndSeparateAgain() {
        val glass = GlassMergeBuffer()
        fun render(k: Float) = pixels {
            glass.setMain(8f, 8f, 88f, 88f, 40f)
            glass.addPartner(70f, 70f, 150f, 150f, 40f, k)
            glass.addPartner(70f, 158f, 150f, 238f, 40f, k)
            drawPath((glass.fallbackOutline(1f, 1f) as Outline.Generic).path, Color.White)
        }
        val off = render(0f)
        val on = render(40f)
        assertEquals(0, alpha(off.getPixel(79, 79)))
        assertEquals(0, alpha(off.getPixel(110, 154)))
        assertEquals(255, alpha(on.getPixel(79, 79)))
        assertEquals(255, alpha(on.getPixel(110, 154)))
        assertEquals(0, alpha(on.getPixel(110, 35)))
        assertTrue(off.sameAs(render(0f)))
    }

    @Test
    fun detachedGlassDoesNotPaintOverTheAnchor() {
        val glass = GlassMergeBuffer()
        glass.setMain(16f, 108f, 240f, 240f, 44f)
        glass.addPartner(32f, 24f, 176f, 100f, 38f, 40f)
        val result = pixels {
            drawPath((glass.fallbackOutline(1f, 1f, neckOnly = true) as Outline.Generic).path, Color.White)
        }
        assertEquals(0, alpha(result.getPixel(104, 80)))
        assertEquals(255, alpha(result.getPixel(104, 104)))
        assertEquals(255, alpha(result.getPixel(104, 160)))
        assertEquals(0, alpha(result.getPixel(230, 104)))
    }
}
