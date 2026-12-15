// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlCaptureTest {
    @get:Rule val rule = createComposeRule()

    private fun withLayer(check: (GraphicsLayer) -> Unit) {
        lateinit var context: GraphicsContext
        rule.setContent { context = LocalGraphicsContext.current }
        rule.runOnIdle {
            val layer = context.createGraphicsLayer()
            try {
                check(layer)
            } finally {
                GlRenderer.release()
                context.releaseGraphicsLayer(layer)
            }
        }
    }

    @Test
    fun samplesCurrentFrameAcrossResizeAndRelease() {
        withLayer { layer ->
            assertTrue(GlRenderer.supported())
            val sizes = listOf(32, 64, 24, 24, 24, 48)
            for ((index, size) in sizes.withIndex()) {
                if (index == 4) {
                    GlRenderer.release()
                    GlRenderer.release()
                }
                val color = if (index % 2 == 0) Color.Red else Color.Blue
                layer.record(Density(1f), LayoutDirection.Ltr, IntSize(size, size)) {
                    drawRect(color, size = Size(size * 0.5f, size * 0.5f))
                }
                val result = checkNotNull(renderGlBlur(layer, 1f, 1f, 1f, TileMode.Clamp))
                try {
                    assertEquals("frame $index", color.toArgb(), result.getPixel(4, 4))
                    assertEquals(0, result.getPixel(size - 4, 4))
                    assertEquals(0, result.getPixel(4, size - 4))
                } finally {
                    result.recycle()
                }
            }
        }
    }

    @Test
    fun compareHardwareBitmapOnSoftwareAndHardwareCanvas() {
        assumeTrue(Build.VERSION.SDK_INT >= 26)
        withLayer { layer ->
            val ref = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            ref.eraseColor(Color.Green.toArgb())
            val bitmap = checkNotNull(ref.copy(Bitmap.Config.HARDWARE, false))
            ref.recycle()
            try {
                layer.record(Density(1f), LayoutDirection.Ltr, IntSize(32, 32)) {
                    drawImage(bitmap.asImageBitmap())
                }
                val software = runCatching { layer.softwareCopy() }
                val failure = software.exceptionOrNull()
                if (failure != null) {
                    Log.i("MochiGL", "SDK ${Build.VERSION.SDK_INT}, software canvas: $failure")
                    assertTrue(failure is RuntimeException && failure.message.orEmpty().contains("hardware", ignoreCase = true))
                } else {
                    val copy = software.getOrThrow()
                    val pixel = copy.getPixel(16, 16)
                    copy.recycle()
                    Log.i("MochiGL", "SDK ${Build.VERSION.SDK_INT}, software canvas: 0x${pixel.toUInt().toString(16)}")
                    assertEquals(Color.Green.toArgb(), pixel)
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    val result = checkNotNull(renderGlBlur(layer, 1f, 1f, 1f, TileMode.Clamp))
                    try {
                        assertEquals(Color.Green.toArgb(), result.getPixel(16, 16))
                    } finally {
                        result.recycle()
                    }
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}
