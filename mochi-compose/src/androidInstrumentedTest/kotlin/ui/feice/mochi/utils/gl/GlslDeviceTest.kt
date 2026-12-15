// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.basic.EDIT_MENU_LENS_AGSL
import ui.feice.mochi.basic.HIGH_FIELD_AGSL
import ui.feice.mochi.basic.menu.DISPLACEMENT_AGSL
import ui.feice.mochi.effect.content.REVEAL_HOLE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FACE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FINISH_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_SOLID_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_BODY_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_FILL_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_SINGLE_PASS_AGSL
import ui.feice.mochi.effect.shadow.DUAL_ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.effect.shadow.ROUND_RECT_SHADOW_AGSL

@RunWith(AndroidJUnit4::class)
class GlslDeviceTest {
    @After
    fun releaseGl() {
        GlRenderer.release()
    }

    @Test
    fun recompilesAfterRepeatedRelease() {
        GlRenderer.compile(LIQUID_DOWN_AGSL)
        GlRenderer.release()
        GlRenderer.release()
        GlRenderer.compile(LIQUID_DOWN_AGSL)
    }

    @Test
    fun compileAndLinkProgramsOnDriver() {
        listOf(
            EDIT_MENU_LENS_AGSL,
            HIGH_FIELD_AGSL,
            DISPLACEMENT_AGSL,
            REVEAL_HOLE_AGSL,
            LIQUID_COMBINED_AGSL,
            LIQUID_DOWN_AGSL,
            LIQUID_FACE_AGSL,
            LIQUID_FINISH_AGSL,
            LIQUID_SOLID_AGSL,
            MOCHI_AGSL,
            MOCHI_BODY_AGSL,
            MOCHI_FILL_AGSL,
            MOCHI_SINGLE_PASS_AGSL,
            DUAL_ROUND_RECT_SHADOW_AGSL,
            ROUND_RECT_SHADOW_AGSL,
            GAUSSIAN_BLUR_SOURCE,
        ).forEach { GlRenderer.compile(it) }
    }

    @Test
    fun blurReadsCurrentInputAndPreservesTopLeft() {
        val bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        for (color in listOf(Color.RED, Color.BLUE)) {
            bitmap.eraseColor(Color.TRANSPARENT)
            for (x in 0..11) {
                for (y in 0..11) bitmap.setPixel(x, y, color)
            }
            val result = checkNotNull(
                GlRenderer.render(
                    GAUSSIAN_BLUR_SOURCE,
                    blurUniforms(2f, horizontal = true, saturation = 1f),
                    mapOf("uEdge" to 0),
                    24,
                    24,
                    0f,
                    0f,
                    input = bitmap,
                    secondFloats = blurUniforms(2f, horizontal = false, saturation = 1f),
                ),
            )
            assertEquals(color, result.getPixel(0, 0))
            assertTrue(Color.alpha(result.getPixel(12, 5)) in 50..120)
            assertTrue(Color.alpha(result.getPixel(5, 12)) in 50..120)
            assertEquals(Color.TRANSPARENT, result.getPixel(0, 23))
            result.recycle()
        }
        bitmap.recycle()
    }
}
