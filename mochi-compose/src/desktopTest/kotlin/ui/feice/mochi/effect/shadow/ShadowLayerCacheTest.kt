// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.shadow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class)
class ShadowLayerCacheTest {
    @Test
    fun cachedShadowLooksTheSameAsDrawnDirectly() {
        val direct = render(still = false)
        val cached = render(still = true)
        var worst = 0f
        var darkest = 1f
        for (y in 0 until Height) {
            for (x in 0 until Width) {
                worst = maxOf(worst, abs(direct[x, y].red - cached[x, y].red))
                darkest = minOf(darkest, cached[x, y].red)
            }
        }
        assertTrue("阴影应当画出来了，最暗处 $darkest", darkest < 0.98f)
        assertTrue("存成图后颜色不能变，最大差 $worst", worst <= 2.01f / 255f)
    }

    private fun render(still: Boolean) = ImageComposeScene(Width, Height, Density(2f)).use { scene ->
        scene.setContent {
            MochiTheme {
                val layer = rememberGraphicsLayer()
                val cache = remember(layer) { ShadowLayerCache(layer) }
                val shadow = MochiTheme.shadows.raised.resolve(Density(2f), dark = false)
                Box(
                    Modifier.fillMaxSize().background(Color.White).drawBehind {
                        with(cache) {
                            draw(Rect(80.5f, 80f, 319.5f, 200f), 60f, shadow, Color.Black, opaqueInterior = false, still = still)
                        }
                    },
                )
            }
        }
        repeat(3) { scene.render(it * 16_000_000L) }
        scene.render(64_000_000L).toComposeImageBitmap().toPixelMap()
    }

    private companion object {
        const val Width = 400
        const val Height = 300
    }
}
