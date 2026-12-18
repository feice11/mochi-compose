// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import java.awt.Color as AwtColor
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.window.MochiWindowScaffold

class PageTransitionsPageTest {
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
    fun pageTransitionsCatalogEntryRendersCleanRowsWithoutDoubleBackButtonAndExportsDemoArtifact() {
        val entry = catalog.firstOrNull { it.id == "page-transitions" }
        assertNotNull("目录应注册 page-transitions 条目", entry)
        assertEquals("page-transitions", StartPageResolver.resolveStartRoute(arrayOf("--page=PageTransitions")))

        val scene = ImageComposeScene(width = 1840, height = 1640, density = Density(2f)) {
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
                        initialRoute = "page-transitions",
                        shortcutsEnabled = false,
                    )
                }
            }
        }

        fun allNodes(): List<SemanticsNode> {
            val list = ArrayList<SemanticsNode>()
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.rootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val n = queue.removeFirst()
                    list += n
                    queue.addAll(n.children)
                }
            }
            return list
        }

        fun collectTexts(): Set<String> {
            val texts = LinkedHashSet<String>()
            for (n in allNodes()) {
                n.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
            }
            return texts
        }

        fun clickNodeContaining(substring: String) {
            val target = allNodes().firstOrNull { n ->
                n.config.getOrNull(SemanticsActions.OnClick) != null &&
                    n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(substring) } == true
            }
            checkNotNull(target) { "未找到包含 '$substring' 的可点击节点，当前可见文本: ${collectTexts()}" }
            val action = checkNotNull(target.config.getOrNull(SemanticsActions.OnClick)?.action)
            assertTrue(action.invoke())
        }

        fun countBackButtons(): Int = allNodes().count { n ->
            n.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
                n.config.getOrNull(SemanticsProperties.ContentDescription)?.any {
                    it.equals("返回", ignoreCase = true) || it.equals("Back", ignoreCase = true)
                } == true &&
                n.boundsInWindow.width > 4f &&
                n.boundsInWindow.height > 4f
        }

        var nowNs = 0L
        fun stepFrames(count: Int) {
            repeat(count) {
                Snapshot.sendApplyNotifications()
                nowNs += 16_000_000L
                scene.render(nowNs).close()
            }
        }

        fun captureImage(): BufferedImage {
            Snapshot.sendApplyNotifications()
            nowNs += 16_000_000L
            val pngBytes = scene.render(nowNs).use { img ->
                checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
            }
            return ImageIO.read(ByteArrayInputStream(pngBytes))
        }

        try {
            stepFrames(20)
            val initialTexts = collectTexts()
            assertTrue("应渲染页面切换主标题: $initialTexts", initialTexts.any { it.contains("页面切换") })
            assertTrue("应渲染放慢 3 倍开关: $initialTexts", initialTexts.any { it.contains("放慢 3 倍") })
            assertTrue("应渲染从卡片展开分组小标题: $initialTexts", initialTexts.any { it.contains("从卡片展开") })

            val expectedRowTitles = listOf(
                "纵向推入",
                "卡片抬升（Mochi Card Lift）",
                "卡片缩放（iOS Zoom）",
                "容器变换（Material Container）",
                "景深侧推",
                "底部上推",
                "柔焦交叉",
                "横向侧推",
                "底部模态面板",
                "全屏覆盖",
                "水平共享轴",
                "垂直共享轴",
                "纵深共享轴",
                "淡入穿透",
                "淡入淡出",
            )
            for (title in expectedRowTitles) {
                assertTrue("主列表应包含精简预设行 '$title': $initialTexts", initialTexts.any { it.contains(title) })
            }

            // 1. 打开「放慢 3 倍」开关
            clickNodeContaining("放慢 3 倍")
            stepFrames(24)
            val switchNode = allNodes().firstOrNull { n ->
                n.config.getOrNull(SemanticsProperties.ToggleableState) != null &&
                    n.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains("放慢 3 倍") } == true
            }
            assertEquals(ToggleableState.On, checkNotNull(switchNode).config.getOrNull(SemanticsProperties.ToggleableState))
            val mainListImage = captureImage()

            // 2. 点击「卡片缩放（iOS Zoom）」打开详情子页，校验桌面端仅窗口顶栏有唯一 1 个返回按钮（无页面内双返回键）
            clickNodeContaining("卡片缩放（iOS Zoom）")
            stepFrames(140)
            val detailTexts = collectTexts()
            assertTrue("应打开真实子页空间音频校准: $detailTexts", detailTexts.any { it.contains("空间音频校准") })
            assertTrue("子页应展示真实声学指标: $detailTexts", detailTexts.any { it.contains("48 kHz / 24-bit") })
            assertTrue("子页应反映 3.0x 慢放倍率: $detailTexts", detailTexts.any { it.contains("3.0x 慢放") })
            assertEquals("桌面窗口外壳内子页只应保留窗口顶栏唯一 1 个返回按钮，不得出现双返回键", 1, countBackButtons())
            val subpageImage = captureImage()

            // 3. 点击「返回上一页」回到主列表
            clickNodeContaining("返回上一页")
            stepFrames(140)
            val returnedTexts = collectTexts()
            assertTrue("返回后应回到页面切换主列表: $returnedTexts", returnedTexts.any { it.contains("放慢 3 倍") })

            val cwd = File(System.getProperty("user.dir") ?: ".")
            val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile
            val outDir = repoRoot?.let { File(it, "artifacts/trans18") }?.takeIf { it.isDirectory }
            if (outDir != null) {
                val paneW = 920
                val paneH = (mainListImage.height.toDouble() * paneW / mainListImage.width).toInt()
                val gap = 24
                val pad = 24
                val totalW = pad * 2 + paneW * 2 + gap
                val totalH = pad * 2 + paneH
                val combined = BufferedImage(totalW, totalH, BufferedImage.TYPE_INT_RGB)
                val g = combined.createGraphics()
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
                g.color = AwtColor(22, 24, 29)
                g.fillRect(0, 0, totalW, totalH)
                g.drawImage(mainListImage, pad, pad, paneW, paneH, null)
                g.drawImage(subpageImage, pad + paneW + gap, pad, paneW, paneH, null)
                g.dispose()

                val outFile = File(outDir, "06-page-transitions-demo.jpg")
                val writer = ImageIO.getImageWritersByFormatName("jpg").next()
                ImageIO.createImageOutputStream(outFile).use { ios ->
                    writer.output = ios
                    val param = writer.defaultWriteParam.apply {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = 0.90f
                    }
                    writer.write(null, IIOImage(combined, null, null), param)
                }
                writer.dispose()
            }
        } finally {
            scene.close()
        }
    }
}
