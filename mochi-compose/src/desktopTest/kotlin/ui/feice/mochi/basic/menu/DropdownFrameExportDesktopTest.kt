// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownBehavior
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.metaball.render46584e4cMetaballForTest
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class DropdownFrameExportDesktopTest {
    // 打开总长 650ms，采样 10 帧覆盖出芽、拉丝峰值、拉丝断开(192ms)、过冲、停稳
    private val openTimesMs = listOf(0, 32, 64, 96, 144, 192, 272, 368, 480, 656)

    // 关闭总长 500ms，采样 10 帧覆盖初收、重新拉丝(144..288ms)、缩回入口吸收(336..432ms)、卸载完成(512ms)
    private val closeTimesMs = listOf(0, 48, 96, 144, 192, 240, 288, 336, 400, 512)

    private val demoItems = persistentListOf(
        MochiItem("最近编辑"),
        MochiItem("创建时间"),
        MochiItem("文件标题"),
        MochiItem("文件大小"),
    )

    @Test
    fun exportDropdownAnimationContactSheets() {
        val repoRoot = if (File(".handoff").isDirectory) File(".") else File("..")
        val triggerFile = File(repoRoot, ".handoff/export-dropdown18.trigger")
        val rawPhase = System.getProperty("mochi.exportDropdown18")?.takeIf { it.isNotBlank() }
            ?: (if (triggerFile.isFile) triggerFile.readText() else null)
            ?: return
        val phase = rawPhase.trim().trim('\uFEFF').ifEmpty { "compare" }
        val outDir = File(repoRoot, "artifacts/dropdown18").apply { mkdirs() }

        // 1. 纯色分离模式 (Solid Detach) - 基准 46584e4c^ vs 恢复后（WindowPopup & PageHost）
        exportScenarioPair(
            outDir = outDir,
            prefix = "$phase-solid-detach",
            label = "MochiDropdown Solid Detach",
            glass = false,
            cover = false,
        )

        // 2. 纯色包裹模式 (Solid Cover) - 基准 46584e4c^ vs 恢复后（WindowPopup & PageHost）
        exportScenarioPair(
            outDir = outDir,
            prefix = "$phase-solid-cover",
            label = "MochiDropdown Solid Cover",
            glass = false,
            cover = true,
        )

        // 3. 液态玻璃分离模式 (Glass Detach) - 基准 46584e4c^ vs 恢复后（WindowPopup & PageHost）
        exportScenarioPair(
            outDir = outDir,
            prefix = "$phase-glass-detach",
            label = "MochiDropdown LiquidGlass Detach",
            glass = true,
            cover = false,
        )

        // 4. 液态玻璃包裹模式 (Glass Cover) - 基准 46584e4c^ vs 恢复后（WindowPopup & PageHost）
        exportScenarioPair(
            outDir = outDir,
            prefix = "$phase-glass-cover",
            label = "MochiDropdown LiquidGlass Cover",
            glass = true,
            cover = true,
        )

        // 5. 回收吸收期入口边缘镂空缺陷修复前后 10 帧对照拼图
        exportHollowBugBeforeAfterSheet(outDir)
    }

    private fun exportScenarioPair(outDir: File, prefix: String, label: String, glass: Boolean, cover: Boolean) {
        val baseWin = captureOpenAndClose(glass = glass, usePageHost = false, cover = cover, baseline46584e4c = true)
        val newWin = captureOpenAndClose(glass = glass, usePageHost = false, cover = cover, baseline46584e4c = false)
        val basePage = captureOpenAndClose(glass = glass, usePageHost = true, cover = cover, baseline46584e4c = true)
        val newPage = captureOpenAndClose(glass = glass, usePageHost = true, cover = cover, baseline46584e4c = false)
        try {
            writeContactSheet(
                file = File(outDir, "$prefix-open.jpg"),
                title = "$label OPEN (46584e4c^ Baseline vs Restored)",
                timesMs = openTimesMs,
                rows = listOf(
                    "Base-WinPopup" to baseWin.first,
                    "New-WinPopup" to newWin.first,
                    "Base-PageHost" to basePage.first,
                    "New-PageHost" to newPage.first,
                ),
            )
            writeContactSheet(
                file = File(outDir, "$prefix-close.jpg"),
                title = "$label CLOSE RETRACTION (46584e4c^ Baseline vs Restored)",
                timesMs = closeTimesMs,
                rows = listOf(
                    "Base-WinPopup" to baseWin.second,
                    "New-WinPopup" to newWin.second,
                    "Base-PageHost" to basePage.second,
                    "New-PageHost" to newPage.second,
                ),
            )
            logDiagnostics("$prefix-New-WinPopup-Close", closeTimesMs, newWin.second)
            logDiagnostics("$prefix-New-PageHost-Close", closeTimesMs, newPage.second)
        } finally {
            closePair(baseWin)
            closePair(newWin)
            closePair(basePage)
            closePair(newPage)
        }
    }

    private fun exportHollowBugBeforeAfterSheet(outDir: File) {
        val absorbSteps = listOf(0, 15, 30, 45, 60, 72, 82, 90, 96, 100)
        val beforeFrames = captureSeedAbsorptionSequence(simulateOldHollowMix = true, absorbPercents = absorbSteps)
        val afterFrames = captureSeedAbsorptionSequence(simulateOldHollowMix = false, absorbPercents = absorbSteps)
        try {
            writeContactSheet(
                file = File(outDir, "bugfix-retraction-hollow-before-after.jpg"),
                title = "Retraction Anchor Absorption (0%..100% absorbed) - BEFORE (hollow orange leak) vs AFTER (seamless opaque)",
                timesMs = absorbSteps,
                rows = listOf(
                    "BEFORE-Bug" to beforeFrames,
                    "AFTER-Fixed" to afterFrames,
                ),
            )
        } finally {
            beforeFrames.forEach { it.close() }
            afterFrames.forEach { it.close() }
        }
    }

    private fun captureSeedAbsorptionSequence(simulateOldHollowMix: Boolean, absorbPercents: List<Int>): List<SkiaImage> {
        var stepIdx by mutableIntStateOf(0)
        val backdropOrange = Color(0xFFFF5500)
        val anchorBlue = Color(0xFF2B5CE6)
        val scene = ImageComposeScene(width = 360, height = 240, density = Density(2f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val renderer = rememberMochiMetaballRenderer()
                Canvas(Modifier.fillMaxSize().background(backdropOrange)) {
                    val absorbed = absorbPercents[stepIdx] / 100f
                    val anchorRect = androidx.compose.ui.geometry.Rect(56f, 52f, 276f, 148f)
                    val cy = 172f - 48f * absorbed
                    val r = 34f - 10f * absorbed
                    val seedRect = androidx.compose.ui.geometry.Rect(140f - r, cy - r, 140f + r, cy + r)
                    val panelAlpha = (1f - absorbed).coerceIn(0f, 1f)
                    val effAnchor = if (simulateOldHollowMix && panelAlpha in 0.002f..0.998f) {
                        anchorBlue.copy(alpha = 0.996f)
                    } else {
                        anchorBlue
                    }
                    drawMochiMetaball(
                        renderer = renderer,
                        frame = MochiMetaballFrame(
                            a = MochiBlob(anchorRect, 48f),
                            b = MochiBlob(seedRect, r),
                            fuse = 18f * (1f - absorbed),
                            blend = 1f,
                            merge = 0f,
                        ),
                        colors = MochiMetaballColors(
                            a = effAnchor,
                            b = Color.White.copy(alpha = panelAlpha),
                            shadow = Color.Black,
                        ),
                        shadow = MochiMetaballShadow(6f, 14f, 0.08f * (1f - absorbed), 2f, 4f, 0.04f * (1f - absorbed)),
                    )
                }
            }
        }
        val out = ArrayList<SkiaImage>(absorbPercents.size)
        try {
            absorbPercents.indices.forEach { i ->
                stepIdx = i
                Snapshot.sendApplyNotifications()
                out += scene.render(i * 16_000_000L)
            }
            return out
        } finally {
            scene.close()
        }
    }

    private fun closePair(pair: Pair<List<SkiaImage>, List<SkiaImage>>) {
        pair.first.forEach { it.close() }
        pair.second.forEach { it.close() }
    }

    private fun logDiagnostics(tag: String, times: List<Int>, frames: List<SkiaImage>) {
        val sb = StringBuilder("=== DIAG $tag ===\n")
        frames.forEachIndexed { idx, img ->
            val pm = img.toComposeImageBitmap().toPixelMap()
            val btnBg = pm[46, 80]
            val btnMid = pm[110, 80]
            val panBg = pm[280, 210]
            val panMid = pm[200, 310]
            sb.append(
                String.format(
                    "  t=%3dms | btnBg=(%.2f,%.2f,%.2f) | btnMid=(%.2f,%.2f,%.2f) | panBg=(%.2f,%.2f,%.2f) | panMid=(%.2f,%.2f,%.2f)\n",
                    times[idx],
                    btnBg.red, btnBg.green, btnBg.blue,
                    btnMid.red, btnMid.green, btnMid.blue,
                    panBg.red, panBg.green, panBg.blue,
                    panMid.red, panMid.green, panMid.blue,
                ),
            )
        }
        println(sb.toString())
    }

    private fun captureOpenAndClose(
        glass: Boolean,
        usePageHost: Boolean,
        cover: Boolean,
        baseline46584e4c: Boolean = false,
    ): Pair<List<SkiaImage>, List<SkiaImage>> {
        val prevOverlayFlag = render46584e4cBaselineForTest
        val prevMetaballFlag = render46584e4cMetaballForTest
        render46584e4cBaselineForTest = baseline46584e4c
        render46584e4cMetaballForTest = baseline46584e4c
        var expanded by mutableStateOf(false)
        val width = 520
        val height = 640
        val scene = ImageComposeScene(width = width, height = height, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val mats = if (glass) mochiGlassMaterials() else MochiMaterials()
                    MochiMaterialsScope(mats) {
                        val body: @Composable () -> Unit = {
                            Box(Modifier.fillMaxSize().background(Color(0xFFE6ECF5))) {
                                BackdropStripes()
                                Row(
                                    Modifier.fillMaxSize().padding(16.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    val baseColors = if (baseline46584e4c) {
                                        MochiDropdownDefaults.dropdownColors(
                                            buttonColor = Color(0xFF2B5CE6),
                                            buttonContentColor = Color.White,
                                            panelColor = Color.White,
                                            selectedColor = MochiTheme.colorScheme.tertiaryContainer,
                                            selectedContentColor = MochiTheme.colorScheme.onTertiaryContainer,
                                        )
                                    } else {
                                        MochiDropdownDefaults.dropdownColors(
                                            buttonColor = Color(0xFF2B5CE6),
                                            buttonContentColor = Color.White,
                                            panelColor = Color.White,
                                        )
                                    }
                                    if (!cover) {
                                        MochiDropdown(
                                            expanded = expanded,
                                            onExpandedChange = { expanded = it },
                                            items = demoItems,
                                            onItemClick = {},
                                            selectedIndex = 0,
                                            colors = baseColors,
                                            behavior = MochiDropdownBehavior(
                                                openMode = MochiOpenMode.Detach,
                                                align = MochiAlign.Start,
                                                liquidCover = false,
                                            ),
                                            menuWidth = 210.dp,
                                        ) {
                                            Text("最近编辑", style = MochiTheme.textStyles.labelLarge)
                                            Spacer(Modifier.width(6.dp))
                                            Text("▾", style = MochiTheme.textStyles.labelLarge)
                                        }
                                    } else {
                                        MochiDropdown(
                                            expanded = expanded,
                                            onExpandedChange = { expanded = it },
                                            items = demoItems,
                                            onItemClick = {},
                                            selectedIndex = 0,
                                            colors = baseColors,
                                            behavior = MochiDropdownBehavior(
                                                openMode = MochiOpenMode.Cover,
                                                align = MochiAlign.Start,
                                                liquidCover = true,
                                            ),
                                            menuWidth = 210.dp,
                                        ) {
                                            Text("最近编辑", style = MochiTheme.textStyles.labelLarge)
                                            Spacer(Modifier.width(6.dp))
                                            Text("▾", style = MochiTheme.textStyles.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                        if (usePageHost) {
                            MochiPageMenuHost { body() }
                        } else {
                            // 模拟真实应用中 MochiWindowScaffold / MochiNavHost 提供的窗口背景录制源，使 WindowPopup 同样走真实 LiquidGlass
                            val winBackdrop = rememberMochiBackdrop(Color.Transparent)
                            CompositionLocalProvider(LocalMochiBackdrop provides winBackdrop) {
                                Box(Modifier.fillMaxSize().mochiBackdropSource(winBackdrop)) { body() }
                            }
                        }
                    }
                }
            }
        }

        val openCaptured = ArrayList<SkiaImage>(openTimesMs.size)
        val closeCaptured = ArrayList<SkiaImage>(closeTimesMs.size)
        try {
            scene.render(0L).close()
            var nowNs = 32_000_000L
            // Open t = 0ms（展开前静止帧）
            openCaptured += scene.render(nowNs)

            expanded = true
            Snapshot.sendApplyNotifications()
            nowNs += 16_000_000L
            scene.render(nowNs).close()
            val openStartNs = nowNs

            val openWanted = openTimesMs.drop(1).toHashSet()
            var elapsedMs = 16
            val maxOpenMs = openTimesMs.last()
            while (elapsedMs <= maxOpenMs) {
                nowNs = openStartNs + elapsedMs * 1_000_000L
                val img = scene.render(nowNs)
                if (elapsedMs in openWanted) {
                    openCaptured += img
                } else {
                    img.close()
                }
                elapsedMs += 16
            }

            // 额外停稳到 800ms，作为 Close t = 0ms 起始帧
            while (elapsedMs < 800) {
                elapsedMs += 16
                nowNs = openStartNs + elapsedMs * 1_000_000L
                scene.render(nowNs).close()
            }
            closeCaptured += scene.render(nowNs)

            expanded = false
            Snapshot.sendApplyNotifications()
            nowNs += 16_000_000L
            scene.render(nowNs).close()
            val closeStartNs = nowNs

            val closeWanted = closeTimesMs.drop(1).toHashSet()
            var closeElapsedMs = 16
            val maxCloseMs = closeTimesMs.last()
            while (closeElapsedMs <= maxCloseMs) {
                nowNs = closeStartNs + closeElapsedMs * 1_000_000L
                val img = scene.render(nowNs)
                if (closeElapsedMs in closeWanted) {
                    closeCaptured += img
                } else {
                    img.close()
                }
                closeElapsedMs += 16
            }
            return openCaptured to closeCaptured
        } finally {
            scene.close()
            render46584e4cBaselineForTest = prevOverlayFlag
            render46584e4cMetaballForTest = prevMetaballFlag
        }
    }

    @Composable
    private fun BackdropStripes() {
        Canvas(Modifier.fillMaxSize()) {
            val stripeH = 36.dp.toPx()
            var y = 0f
            var idx = 0
            while (y < size.height) {
                val c = if (idx % 2 == 0) Color(0xFFDCE6F7) else Color(0xFFF3E8DF)
                drawRect(c, Offset(0f, y), Size(size.width, stripeH))
                y += stripeH
                idx++
            }
            // 在入口按钮正下方画一条鲜明的珊瑚橙色参考横带，一旦入口按钮消失或被半透明镂空就会透出橙色
            drawRect(Color(0xFFFF6B35), Offset(20f, 64f), Size(260f, 32f))
        }
    }

    private fun writeContactSheet(file: File, title: String, timesMs: List<Int>, rows: List<Pair<String, List<SkiaImage>>>) {
        file.parentFile?.mkdirs()
        val srcW = rows.first().second.first().width
        val srcH = rows.first().second.first().height
        val cellW = srcW / 2
        val cellH = srcH / 2
        val cols = timesMs.size
        val labelW = 128
        val headerH = 56
        val gap = 6
        val pad = 12
        val sheetW = pad * 2 + labelW + cols * cellW + (cols - 1) * gap
        val sheetH = pad * 2 + headerH + rows.size * cellH + (rows.size - 1) * gap

        val typeface = FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 15f)
        val labelFont = Font(typeface, 13f)

        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear(MochiDefaults.let { Color(0xFF1E2028).toArgb() })
            val textColor = Color(0xFFF2F4FA).toArgb()
            val subColor = Color(0xFFB4BAC8).toArgb()
            val borderColor = Color(0xFF3E4352).toArgb()

            SkiaPaint().use { p ->
                p.color = textColor
                c.drawString(title, pad.toFloat(), (pad + 17).toFloat(), titleFont, p)
                p.color = subColor
                timesMs.forEachIndexed { col, ms ->
                    val x = pad + labelW + col * (cellW + gap)
                    c.drawString("${ms}ms", (x + 6).toFloat(), (pad + 44).toFloat(), labelFont, p)
                }
                rows.forEachIndexed { rowIdx, (rowLabel, frames) ->
                    val y = pad + headerH + rowIdx * (cellH + gap)
                    p.color = textColor
                    c.drawString(rowLabel, pad.toFloat(), (y + cellH / 2 + 5).toFloat(), labelFont, p)
                    frames.forEachIndexed { col, img ->
                        val x = pad + labelW + col * (cellW + gap)
                        c.drawImageRect(
                            img,
                            SkiaRect.makeWH(srcW.toFloat(), srcH.toFloat()),
                            SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cellW.toFloat(), cellH.toFloat()),
                        )
                        p.color = borderColor
                        p.setStroke(true)
                        p.strokeWidth = 1f
                        c.drawRect(SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cellW.toFloat(), cellH.toFloat()), p)
                        p.setStroke(false)
                    }
                }
            }

            surface.makeImageSnapshot().use { snap ->
                val encoded = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 88))
                file.writeBytes(encoded.bytes)
            }
        } finally {
            titleFont.close()
            labelFont.close()
            surface.close()
        }
    }
}
