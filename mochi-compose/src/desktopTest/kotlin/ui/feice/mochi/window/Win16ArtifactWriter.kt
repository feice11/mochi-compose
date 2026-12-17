// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Test
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.dynamicMochiColorScheme

internal object Win16ArtifactWriter {
    fun resolveOutDir(): File? {
        val cwd = File(System.getProperty("user.dir") ?: return null)
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return null
        return File(repoRoot, "artifacts/win16").takeIf { it.isDirectory }
    }

    @OptIn(InternalComposeUiApi::class)
    fun renderJpegIfConfigured(
        fileName: String,
        widthPx: Int = 1440,
        heightPx: Int = 960,
        density: Float = 2f,
        frames: Int = 16,
        content: @Composable () -> Unit,
    ) {
        val outDir = resolveOutDir() ?: return
        val scene = ImageComposeScene(width = widthPx, height = heightPx, density = Density(density), content = content)
        try {
            var nowNs = 0L
            repeat(frames - 1) {
                nowNs += 16_000_000L
                scene.render(nowNs).close()
            }
            nowNs += 16_000_000L
            val pngBytes = scene.render(nowNs).use { img ->
                checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
            }
            val src = ImageIO.read(ByteArrayInputStream(pngBytes))
            val rgb = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_RGB)
            val g = rgb.createGraphics()
            g.drawImage(src, 0, 0, java.awt.Color.WHITE, null)
            g.dispose()

            val outFile = File(outDir, fileName)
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
        } finally {
            scene.close()
        }
    }
}

class MochiDesktopWindowShellVisualTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun rendersWindowShellStatesWhenArtifactDirExists() {
        val stdPalette = MochiControlPalette(
            thumb = Color.White,
            sliderThumb = Color.White,
            inactiveTrack = Color(0xFFE5E5EA),
            switchTrack = Color(0xFF34C759),
            fill = Color(0x1F767680),
            tabSelected = Color(0xFF007AFF),
            listDivider = Color(0xFFE5E5EA),
            listChevron = Color(0xFFC7C7CC),
        )
        Win16ArtifactWriter.renderJpegIfConfigured(
            fileName = "01-window-shell-lib.jpg",
            widthPx = 1440,
            heightPx = 980,
            density = 2f,
        ) {
            MochiTheme(colors = dynamicMochiColorScheme(false), systemBarAppearance = false) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFFE9ECEF))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 1. Mochi 莫奈红绿灯（关闭在最外侧）+ 返回键浮现
                    MochiSurface(
                        modifier = Modifier.fillMaxWidth().height(126.dp),
                        shape = MochiRoundedRectangle(16.dp),
                        color = MochiDefaults.groupedBackground(),
                    ) {
                        MochiWindowScaffold(
                            title = "Mochi 桌面窗口外壳 · 莫奈红绿灯（右贴边外侧关闭）与返回联动",
                            onMinimize = {},
                            onToggleMaximize = {},
                            onClose = {},
                        ) {
                            BackHandler(enabled = true) {}
                            Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
                                Text("WS_OVERLAPPEDWINDOW + DWM 原生动画 · Aero Snap · 顶边防越出工作区 · 鼠标侧键 / Alt+← 返回")
                            }
                        }
                    }

                    // 2. 标准红黄绿配色（iOS / Nothing 主题）+ Windows 胶囊组对比
                    CompositionLocalProvider(LocalMochiControlPalette provides stdPalette) {
                        MochiSurface(
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            shape = MochiRoundedRectangle(16.dp),
                            color = MochiDefaults.groupedBackground(),
                        ) {
                            MochiWindowTitleBar(
                                title = "标准红黄绿红绿灯（iOS / Nothing 主题自动切换）",
                                onMinimize = {},
                                onToggleMaximize = {},
                                onClose = {},
                                canNavigateBack = true,
                                onNavigateBack = {},
                            )
                        }
                    }

                    // 3. 模态遮罩同步压暗（标题栏与正文同一遮罩层压暗，右上角红绿灯保持可悬停点击）
                    MochiSurface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = MochiRoundedRectangle(16.dp),
                        color = MochiDefaults.groupedBackground(),
                    ) {
                        MochiWindowScaffold(
                            title = "模态遮罩整窗同步压暗（标题栏与正文无色差，右上红绿灯保持可用）",
                            onMinimize = {},
                            onToggleMaximize = {},
                            onClose = {},
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                MochiDialog(
                                    visible = true,
                                    onDismissRequest = {},
                                    title = "窗口级遮罩同步压暗",
                                    message = "弹出对话框或底部面板时，顶栏与正文由同一遮罩同步压暗，右上角窗口控制按钮仍可悬停点亮符号并点击。",
                                    actions = persistentListOf(MochiDialogAction("确定", MochiDialogActionRole.Primary)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
