// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.OffscreenSurfaces

/** iOS 不烘焙离屏快照，玻璃直接套用图层滤镜。两种取样方式画出的菜单应当一致。 */
@OptIn(ExperimentalComposeUiApi::class)
class LiveGlassDesktopTest {
    @After
    fun restore() {
        OffscreenSurfaces.enabled = true
    }

    @Test
    fun glassMenuLooksTheSameWithoutOffscreenSnapshots() {
        val baked = openMenu(offscreen = true)
        val live = openMenu(offscreen = false)
        var sum = 0f
        for (y in 0 until baked.height step 2) {
            for (x in 0 until baked.width step 2) {
                val a = baked[x, y]
                val b = live[x, y]
                sum += (abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)) / 3f
            }
        }
        val mean = sum / (baked.width / 2 * (baked.height / 2))
        assertTrue("两种取样方式的画面相差 $mean", mean < 0.01f)
    }

    private fun openMenu(offscreen: Boolean): PixelMap {
        OffscreenSurfaces.enabled = offscreen
        var expanded by mutableStateOf(false)
        val items = persistentListOf(MochiItem("最近编辑"), MochiItem("创建时间"), MochiItem("文件大小"))
        val scene = ImageComposeScene(width = 600, height = 800, density = Density(2f)) {
            val materials = mochiGlassMaterials()
            MochiTheme(colors = lightColorScheme(), materials = materials, systemBarAppearance = false) {
                MochiMaterialsScope(materials) {
                    MochiPageMenuHost(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color.Yellow, Color.Cyan)))) {
                            Box(Modifier.padding(30.dp)) {
                                MochiDropdown(expanded, { expanded = it }, items, {}, selectedIndex = 0) { Text("排序") }
                            }
                        }
                    }
                }
            }
        }
        try {
            var now = 0L
            fun advance(frames: Int) = repeat(frames) {
                now += 16_000_000L
                Snapshot.sendApplyNotifications()
                scene.render(now).close()
            }
            advance(10)
            expanded = true
            advance(80)
            return scene.render(now).use { image ->
                File("build/outputs/roborazzi").apply { mkdirs() }
                    .resolve("live-glass-${if (offscreen) "baked" else "live"}.png")
                    .writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
                image.toComposeImageBitmap().toPixelMap()
            }
        } finally {
            scene.close()
        }
    }
}
