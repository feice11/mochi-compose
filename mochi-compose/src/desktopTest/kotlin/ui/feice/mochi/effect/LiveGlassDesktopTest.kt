// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.skia.EncodedImageFormat
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.OffscreenSurfaces

/** 拿不到显卡上下文的平台不烘焙离屏快照，玻璃直接套用图层滤镜。两种取样方式画出的底栏应当一致。 */
@OptIn(ExperimentalComposeUiApi::class)
class LiveGlassDesktopTest {
    @After
    fun restore() {
        OffscreenSurfaces.enabled = true
    }

    /** 不同宽度下玻璃和模糊图集的尺寸关系不同，各取一种。 */
    @Test
    fun liveTabBarMatchesOffscreenSnapshots() {
        for (width in listOf(1080, 1125, 1206, 1320)) {
            val baked = render(width, offscreen = true)
            val live = render(width, offscreen = false)
            var sum = 0f
            var count = 0
            for (y in HEIGHT - 170 until HEIGHT - 50 step 2) {
                for (x in width / 4 until width * 3 / 4 step 2) {
                    val a = baked[x, y]
                    val b = live[x, y]
                    sum += (abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue)) / 3f
                    count++
                }
            }
            assertTrue("宽 $width 时两种取样方式的底栏相差 ${sum / count}", sum / count < 0.02f)
        }
    }

    private fun render(width: Int, offscreen: Boolean): PixelMap {
        OffscreenSurfaces.enabled = offscreen
        val items = persistentListOf("首页", "搜索", "收藏", "设置").map { label -> MochiTabItem(label) { Box(Modifier.size(24.dp)) } }
        val scene = ImageComposeScene(width = width, height = HEIGHT, density = Density(3f)) {
            val materials = mochiGlassMaterials()
            MochiTheme(colors = lightColorScheme(), materials = materials, systemBarAppearance = false) {
                MochiMaterialsScope(materials) {
                    MochiTabScaffold(
                        items = items.toImmutableList(),
                        behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            repeat(20) {
                                Box(Modifier.fillMaxWidth().height(20.dp).background(if (it % 2 == 0) StripeA else StripeB))
                            }
                        }
                    }
                }
            }
        }
        try {
            var now = 0L
            repeat(30) {
                now += 16_000_000L
                Snapshot.sendApplyNotifications()
                scene.render(now).close()
            }
            return scene.render(now).use { image ->
                File("build/live-glass").apply { mkdirs() }
                    .resolve("bar-$width-${if (offscreen) "baked" else "live"}.png")
                    .writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
                image.toComposeImageBitmap().toPixelMap()
            }
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val HEIGHT = 900
        val StripeA = Color(0xFF4DA3FF)
        val StripeB = Color(0xFFFFD54D)
    }
}
