// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.mask

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.effect.content.blurDownsampleFor
import ui.feice.mochi.effect.content.drawBlurGrain
import ui.feice.mochi.effect.content.grainLevels
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.theme.LocalMochiMaterials
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle

/** 缩小计算的模糊要和原分辨率直接模糊看起来一样，噪点不能改变整体明暗。 */
@OptIn(ExperimentalComposeUiApi::class)
class BlurQualityDesktopTest {
    @Test
    fun downsampledBlurKeepsEnoughPixels() {
        for (i in 0..800) {
            val sigma = i / 10f
            val k = blurDownsampleFor(sigma)
            assertTrue("sigma=$sigma 缩得太小，会露出格子", k == 1 || sigma / k >= 2f)
        }
    }

    @Test
    fun largeContentBlurMatchesFullResolution() {
        val expected = shot("content-full") {
            Tiles(Modifier.fillMaxSize().graphicsLayer { renderEffect = BlurEffect(24f, 24f, TileMode.Decal) })
        }
        val actual = shot("content") { Tiles(Modifier.fillMaxSize().mochiBlur(continuous = true) { 12.dp }) }
        assertEquals("平均色差", 0.0, difference(expected, actual), 3.0)
    }

    @Test
    fun grainIsBalancedAndFaint() {
        val levels = grainLevels()
        assertEquals("明暗要各半", 0.0, levels.average(), 0.02)
        assertTrue(levels.max() <= 3 && levels.min() >= -3)
        val gray = shot("grain") {
            Box(Modifier.fillMaxSize().background(Color(0xFF808080)).drawBehind { drawBlurGrain() })
        }
        var sum = 0L
        val seen = HashSet<Int>()
        for (y in 0 until gray.height) {
            for (x in 0 until gray.width) {
                val g = (gray.getRGB(x, y) shr 8) and 255
                sum += g
                seen += g
            }
        }
        assertEquals(128.0, sum.toDouble() / (gray.width * gray.height), 0.6)
        assertTrue("没有画出噪点: $seen", seen.size >= 3)
        assertTrue("噪点太明显: $seen", seen.max() - seen.min() <= 6)
    }

    @Test
    fun topBarsRender() {
        shot("frosted") { Stage(MochiTopBarStyle.Frosted) }
        shot("gradient") { Stage(MochiTopBarStyle.GradientBlur) }
    }

    @Composable
    private fun Stage(style: MochiTopBarStyle) {
        CompositionLocalProvider(
            LocalMochiMaterials provides MochiMaterials(scrollEdge = MochiScrollEdge.of(style)),
        ) {
            Tiles(Modifier.fillMaxSize().mochiScrollEdgeBlur(100.dp))
        }
    }

    @Composable
    private fun Tiles(modifier: Modifier = Modifier) {
        Box(modifier.background(Color.White)) {
            val colors = listOf(Color(0xFF2E7D32), Color(0xFFD84315), Color(0xFF1565C0), Color(0xFF212121))
            for (y in 0 until 10) {
                for (x in 0 until 8) {
                    Box(
                        Modifier
                            .offset((x * 45 + 6).dp, (y * 40 + 6).dp)
                            .size(((x * 7 + y * 5) % 26 + 10).dp, 22.dp)
                            .background(colors[(x + y) % 4]),
                    )
                }
            }
        }
    }

    private fun difference(a: BufferedImage, b: BufferedImage): Double {
        var sum = 0L
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                val p = a.getRGB(x, y)
                val q = b.getRGB(x, y)
                for (shift in intArrayOf(0, 8, 16)) sum += abs(((p shr shift) and 255) - ((q shr shift) and 255))
            }
        }
        return sum / (a.width * a.height * 3.0)
    }

    private fun shot(name: String, content: @Composable () -> Unit): BufferedImage {
        val scene = ImageComposeScene(720, 700, Density(2f)) { MochiTheme(systemBarAppearance = false) { content() } }
        try {
            scene.render(0).close()
            val image = scene.render(16_000_000).use {
                ImageIO.read(ByteArrayInputStream(checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes))
            }
            File("build/blur-quality").mkdirs()
            ImageIO.write(image, "png", File("build/blur-quality/$name.png"))
            return image
        } finally {
            scene.close()
        }
    }
}
