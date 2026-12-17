// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.window.MochiWindowScaffold

class DesktopWindowPageTest {
    companion object {
        @BeforeClass
        @JvmStatic
        fun setUp() {
            DemoLanguage.initialize("zh-CN")
            runBlocking { MochiLucide.preload() }
        }
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun desktopWindowCatalogEntryRendersAllSectionsAndExportsArtifactIfConfigured() {
        val entry = catalog.firstOrNull { it.id == "desktop-window" }
        assertNotNull("桌面目录应注册 desktop-window 条目", entry)

        val scene = ImageComposeScene(width = 2160, height = 2360, density = Density(2f)) {
            val appearance = rememberDemoAppearance()
            DemoTheme(appearance) {
                MochiWindowScaffold(
                    title = "Mochi",
                    onMinimize = {},
                    onToggleMaximize = {},
                    onClose = {},
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DemoApp(
                        controller = appearance.controller,
                        initialRoute = "desktop-window",
                        shortcutsEnabled = false,
                    )
                }
            }
        }

        fun collectTexts(): Set<String> {
            val texts = LinkedHashSet<String>()
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val n = queue.removeFirst()
                    n.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
                    queue.addAll(n.children)
                }
            }
            return texts
        }

        try {
            var nowNs = 0L
            repeat(18) {
                nowNs += 16_000_000L
                scene.render(nowNs).close()
            }
            val texts = collectTexts()
            assertTrue("应渲染桌面窗口页标题: $texts", texts.any { it.contains("桌面窗口") })
            assertTrue("应渲染一体式顶栏导航区: $texts", texts.any { it.contains("桌面一体式顶栏导航") })
            assertTrue("应渲染三种主题红绿灯对照区: $texts", texts.any { it.contains("Mochi 莫奈派生") })
            assertTrue("应渲染通用桌面悬浮提示区: $texts", texts.any { it.contains("通用桌面悬浮提示") })

            val cwd = File(System.getProperty("user.dir") ?: ".")
            val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
            val outDir = repoRoot?.let { File(it, "artifacts/win16") }?.takeIf { it.isDirectory }
            if (outDir != null) {
                nowNs += 16_000_000L
                val pngBytes = scene.render(nowNs).use { img ->
                    checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
                }
                val src = ImageIO.read(ByteArrayInputStream(pngBytes))
                val targetW = 1440
                val targetH = (src.height.toDouble() * targetW / src.width).toInt()
                val rgb = BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB)
                val g = rgb.createGraphics()
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                g.drawImage(src, 0, 0, targetW, targetH, java.awt.Color.WHITE, null)
                g.dispose()

                val outFile = File(outDir, "04-desktop-window-page.jpg")
                val writer = ImageIO.getImageWritersByFormatName("jpg").next()
                ImageIO.createImageOutputStream(outFile).use { ios ->
                    writer.output = ios
                    val param = writer.defaultWriteParam.apply {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = 0.91f
                    }
                    writer.write(null, IIOImage(rgb, null, null), param)
                }
                writer.dispose()
            }
        } finally {
            scene.close()
        }
    }
}
