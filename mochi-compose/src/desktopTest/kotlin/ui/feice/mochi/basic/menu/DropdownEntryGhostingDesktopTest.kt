// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.crossfadeOrChange
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.metaball.render46584e4cMetaballForTest
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class DropdownEntryGhostingDesktopTest {
    private val topBarLabels = persistentListOf("毛玻璃", "渐变模糊", "实色渐隐", "半透明渐隐")
    private val topBarStyles = listOf(
        MochiTopBarStyle.Frosted,
        MochiTopBarStyle.GradientBlur,
        MochiTopBarStyle.SolidFade,
        MochiTopBarStyle.TranslucentFade,
    )

    private enum class RenderVariant {
        Baseline46584e4c,
        BeforeBug53b67c5,
        AfterFixed,
    }

    private enum class PickerAction {
        Static,
        OpenThenClose,
        SelectSolidFadeFromShort,
        SelectSolidFadeFromLong,
    }

    /**
     * 回归测试 1：复现并守护 TopBarStyleRow（MochiListPickerRow 行尾胶囊「实色渐隐 ⌃⌄」）在关闭回收及选新项后关闭全过程无折射重影，
     * 与 46584e4c^ 基准同时间点一致，且静止、打开后关闭、选新项后关闭三种静止帧逐像素一致（<= 2/255）。
     */
    @Test
    fun topBarStylePickerRowMatchesBaselineWithoutChipTextGhosting() {
        for (glass in listOf(false, true)) {
            for (usePageHost in listOf(true, false)) {
                val baseStatic = capturePickerSequence(glass, usePageHost, RenderVariant.Baseline46584e4c, PickerAction.Static).last()
                val fixedStatic = capturePickerSequence(glass, usePageHost, RenderVariant.AfterFixed, PickerAction.Static).last()
                val baseClose = capturePickerSequence(glass, usePageHost, RenderVariant.Baseline46584e4c, PickerAction.OpenThenClose)
                val fixedClose = capturePickerSequence(glass, usePageHost, RenderVariant.AfterFixed, PickerAction.OpenThenClose)
                val fixedFromShort = capturePickerSequence(
                    glass,
                    usePageHost,
                    RenderVariant.AfterFixed,
                    PickerAction.SelectSolidFadeFromShort,
                )
                val fixedFromLong = capturePickerSequence(
                    glass,
                    usePageHost,
                    RenderVariant.AfterFixed,
                    PickerAction.SelectSolidFadeFromLong,
                )
                try {
                    val hostTag = "glass=$glass,pageHost=$usePageHost"
                    assertTrue(
                        "TopBarStyleRow ($hostTag) 静止帧与 46584e4c^ 基准差异超过 2/255",
                        maxChannelDiff255(baseStatic, fixedStatic, cropYRange = 70..230) <= 2,
                    )
                    // 同时间点逐帧比对关闭回收序列（0ms..512ms 及最终静止帧）
                    for (idx in baseClose.indices) {
                        if (glass || idx == 0 || idx == baseClose.lastIndex) {
                            val diffVsBase = maxChannelDiff255(baseClose[idx], fixedClose[idx], cropYRange = 70..230)
                            assertTrue(
                                "TopBarStyleRow ($hostTag) 关闭回收采样帧 #$idx 与 46584e4c^ 基准不一致: diff=$diffVsBase",
                                diffVsBase <= 2,
                            )
                        } else {
                            // 纯色模式收起融合期（f.fuse > 0.5f）：304af3d0 要求不透明胶囊使用 G2 超椭圆 SDF/路径（46584e4c^ 切普通圆弧单遍 SDF），
                            // 仅存在 #E6E6EA 与 #FFFFFF 之间 <= 16/255 的圆角/融色距离场差异
                            val rowDiff = maxChannelDiff255(baseClose[idx], fixedClose[idx], cropYRange = 70..195)
                            assertTrue(
                                "TopBarStyleRow ($hostTag) 关闭回收采样帧 #$idx 行区域与基准偏差过大: diff=$rowDiff",
                                rowDiff <= 16,
                            )
                        }
                    }
                    // 关闭回收后半程（288..512ms，对应 idx 4..8，种子进入胶囊「实」字区域期间）胶囊像素须已与静止帧逐像素一致，零透镜折射重影
                    if (glass) {
                        for (idx in 4 until fixedClose.size) {
                            val chipDiff = maxChannelDiff255(fixedStatic, fixedClose[idx], cropXRange = 540..800, cropYRange = 115..195)
                            assertTrue(
                                "TopBarStyleRow ($hostTag) 关闭回收后半程帧 #$idx 行尾胶囊文字出现重影偏移: diff=$chipDiff",
                                chipDiff <= 2,
                            )
                        }
                    }
                    assertTrue(
                        "TopBarStyleRow ($hostTag) 打开后关闭静止帧与打开前差异超过 2/255",
                        maxChannelDiff255(fixedStatic, fixedClose.last(), cropYRange = 70..230) <= 2,
                    )
                    assertTrue(
                        "TopBarStyleRow ($hostTag) 从「毛玻璃」选「实色渐隐」关闭后静止帧与基准差异超过 2/255",
                        maxChannelDiff255(fixedStatic, fixedFromShort.last(), cropYRange = 70..230) <= 2,
                    )
                    assertTrue(
                        "TopBarStyleRow ($hostTag) 从「半透明渐隐」选「实色渐隐」关闭后静止帧与基准差异超过 2/255",
                        maxChannelDiff255(fixedStatic, fixedFromLong.last(), cropYRange = 70..230) <= 2,
                    )
                } finally {
                    baseStatic.close()
                    fixedStatic.close()
                    baseClose.forEach { it.close() }
                    fixedClose.forEach { it.close() }
                    fixedFromShort.forEach { it.close() }
                    fixedFromLong.forEach { it.close() }
                }
            }
        }
    }

    /**
     * 回归测试 2：检查全部三类 MochiDropdown 入口（独立按钮、工具栏按钮组、列表行尾胶囊）在关闭回收后静止帧与打开前逐像素一致（<= 2/255）。
     */
    @Test
    fun allDropdownEntriesRestoreExactRestingPixelsAfterClose() {
        for (glass in listOf(false, true)) {
            for (usePageHost in listOf(false, true)) {
                val pair = captureStandaloneBeforeAfterClose(glass = glass, usePageHost = usePageHost)
                try {
                    val diff = maxChannelDiff255(pair.first, pair.second)
                    assertTrue("独立 MochiDropdown (glass=$glass, pageHost=$usePageHost) 回收后静止帧像素不一致: diff=$diff", diff <= 2)
                } finally {
                    pair.first.close()
                    pair.second.close()
                }
            }
            val barPair = captureBarGroupBeforeAfterClose(glass = glass)
            try {
                val diff = maxChannelDiff255(barPair.first, barPair.second)
                assertTrue("工具栏按钮组 MochiBarGroupDropdownItem (glass=$glass) 回收后静止帧像素不一致: diff=$diff", diff <= 2)
            } finally {
                barPair.first.close()
                barPair.second.close()
            }
        }
    }

    /**
     * 按需导出 BRIEF20 基准 (46584e4c^) / 修复前 (0.1.425) / 修复后 对照拼图至 artifacts/dropdown20/。
     */
    @Test
    fun exportBrief20ComparisonSheetsIfRequested() {
        val repoRoot = if (File(".handoff").isDirectory) File(".") else File("..")
        val triggerFile = File(repoRoot, ".handoff/export-dropdown20.trigger")
        val enabled = System.getProperty("mochi.exportDropdown20")?.isNotBlank() == true || triggerFile.isFile
        if (!enabled) return
        val outDir = File(repoRoot, "artifacts/dropdown20").apply { mkdirs() }

        // 1) 关闭回收同时间点逐帧对照：46584e4c^ 基准 vs 修复前(重影复现) vs 修复后
        val closeSampleLabels = listOf("0ms", "96ms", "192ms", "240ms", "288ms", "336ms", "384ms", "448ms", "512ms", "Rest")
        val baseGlassClose = capturePickerSequence(true, true, RenderVariant.Baseline46584e4c, PickerAction.OpenThenClose)
        val beforeGlassClose = capturePickerSequence(true, true, RenderVariant.BeforeBug53b67c5, PickerAction.OpenThenClose)
        val afterGlassClose = capturePickerSequence(true, true, RenderVariant.AfterFixed, PickerAction.OpenThenClose)
        try {
            writeGridContactSheet(
                file = File(outDir, "compare-topbar-close-ghost-fix.jpg"),
                title = "TopBarStyleRow (实色渐隐) Close Retraction: 46584e4c^ Baseline vs Before (Ghost on '实') vs After Fixed",
                colLabels = closeSampleLabels,
                rows = listOf(
                    "46584e4c^ Base" to baseGlassClose,
                    "Before (0.1.425)" to beforeGlassClose,
                    "After (Fixed)" to afterGlassClose,
                ),
                cropX = 500,
                cropY = 96,
                cropW = 316,
                cropH = 120,
            )
        } finally {
            baseGlassClose.forEach { it.close() }
            beforeGlassClose.forEach { it.close() }
            afterGlassClose.forEach { it.close() }
        }

        // 2) 选新项（毛玻璃 -> 实色渐隐）并关闭同时间点对照：46584e4c^ 基准 vs 修复前 vs 修复后
        val selectSampleLabels = listOf("Open", "Click+48ms", "Close96ms", "Close192ms", "Close288ms", "Close384ms", "Rest")
        val baseSelect = capturePickerSequence(true, true, RenderVariant.Baseline46584e4c, PickerAction.SelectSolidFadeFromShort)
        val beforeSelect = capturePickerSequence(true, true, RenderVariant.BeforeBug53b67c5, PickerAction.SelectSolidFadeFromShort)
        val afterSelect = capturePickerSequence(true, true, RenderVariant.AfterFixed, PickerAction.SelectSolidFadeFromShort)
        try {
            writeGridContactSheet(
                file = File(outDir, "compare-topbar-select-close.jpg"),
                title = "TopBarStyleRow Select '毛玻璃 -> 实色渐隐' & Close: 46584e4c^ Baseline vs Before vs After Fixed",
                colLabels = selectSampleLabels,
                rows = listOf(
                    "46584e4c^ Base" to baseSelect,
                    "Before (0.1.425)" to beforeSelect,
                    "After (Fixed)" to afterSelect,
                ),
                cropX = 500,
                cropY = 96,
                cropW = 316,
                cropH = 120,
            )
        } finally {
            baseSelect.forEach { it.close() }
            beforeSelect.forEach { it.close() }
            afterSelect.forEach { it.close() }
        }

        // 3) 静止、打开后关闭、选新项后关闭 三种情况静止帧对照（纯色 + 玻璃 × 基准 / 修复前 / 修复后）
        exportRestingThreeCasesSheet(outDir, glass = false, fileName = "compare-resting-solid.jpg")
        exportRestingThreeCasesSheet(outDir, glass = true, fileName = "compare-resting-glass.jpg")

        // 4) 全部三类入口（独立按钮、工具栏按钮组、列表行尾胶囊）打开前 vs 关闭回收后静止帧对照
        exportAllEntriesRestingParitySheet(outDir)
    }

    private fun exportRestingThreeCasesSheet(outDir: File, glass: Boolean, fileName: String) {
        val cols = listOf("1-Static", "2-OpenClose-Rest", "3A-From毛玻璃-Rest", "3B-From半透明-Rest")
        fun collectRow(variant: RenderVariant): List<SkiaImage> {
            val s1 = capturePickerSequence(glass, true, variant, PickerAction.Static)
            val s2 = capturePickerSequence(glass, true, variant, PickerAction.OpenThenClose)
            val s3 = capturePickerSequence(glass, true, variant, PickerAction.SelectSolidFadeFromShort)
            val s4 = capturePickerSequence(glass, true, variant, PickerAction.SelectSolidFadeFromLong)
            s1.dropLast(1).forEach { it.close() }
            s2.dropLast(1).forEach { it.close() }
            s3.dropLast(1).forEach { it.close() }
            s4.dropLast(1).forEach { it.close() }
            return listOf(s1.last(), s2.last(), s3.last(), s4.last())
        }
        val baseRow = collectRow(RenderVariant.Baseline46584e4c)
        val beforeRow = collectRow(RenderVariant.BeforeBug53b67c5)
        val afterRow = collectRow(RenderVariant.AfterFixed)
        try {
            val modeName = if (glass) "LiquidGlass" else "Solid"
            writeGridContactSheet(
                file = File(outDir, fileName),
                title = "TopBarStyleRow ($modeName) Resting Frames: Static / OpenClose / SelectNew - Base vs Before vs After",
                colLabels = cols,
                rows = listOf(
                    "46584e4c^ Base" to baseRow,
                    "Before (0.1.425)" to beforeRow,
                    "After (Fixed)" to afterRow,
                ),
                cropX = 480,
                cropY = 96,
                cropW = 336,
                cropH = 120,
            )
        } finally {
            baseRow.forEach { it.close() }
            beforeRow.forEach { it.close() }
            afterRow.forEach { it.close() }
        }
    }

    private fun exportAllEntriesRestingParitySheet(outDir: File) {
        val standSolid = captureStandaloneBeforeAfterClose(glass = false, usePageHost = true)
        val standGlass = captureStandaloneBeforeAfterClose(glass = true, usePageHost = true)
        val barSolid = captureBarGroupBeforeAfterClose(glass = false)
        val barGlass = captureBarGroupBeforeAfterClose(glass = true)
        try {
            writeGridContactSheet(
                file = File(outDir, "compare-all-entries-resting-parity.jpg"),
                title = "All MochiDropdown Entries (Standalone & BarGroup, Solid & Glass): Pre-Open vs Post-Close Resting",
                colLabels = listOf("Standalone-Solid", "Standalone-Glass", "BarGroup-Solid", "BarGroup-Glass"),
                rows = listOf(
                    "Pre-Open Rest" to listOf(standSolid.first, standGlass.first, barSolid.first, barGlass.first),
                    "Post-Close Rest" to listOf(standSolid.second, standGlass.second, barSolid.second, barGlass.second),
                ),
                cropX = 16,
                cropY = 16,
                cropW = 320,
                cropH = 140,
            )
        } finally {
            standSolid.first.close()
            standSolid.second.close()
            standGlass.first.close()
            standGlass.second.close()
            barSolid.first.close()
            barSolid.second.close()
            barGlass.first.close()
            barGlass.second.close()
        }
    }

    private fun capturePickerSequence(
        glass: Boolean,
        usePageHost: Boolean,
        variant: RenderVariant,
        action: PickerAction,
    ): List<SkiaImage> {
        val prevBase = render46584e4cBaselineForTest
        val prevMeta = render46584e4cMetaballForTest
        val prevLag = simulate53b67c5SeparatedGlassLagForTest
        render46584e4cBaselineForTest = variant == RenderVariant.Baseline46584e4c
        render46584e4cMetaballForTest = variant == RenderVariant.Baseline46584e4c
        simulate53b67c5SeparatedGlassLagForTest = variant == RenderVariant.BeforeBug53b67c5

        val initialIndex = when (action) {
            PickerAction.Static, PickerAction.OpenThenClose -> 2
            PickerAction.SelectSolidFadeFromShort -> 0
            PickerAction.SelectSolidFadeFromLong -> 3
        }
        var selectedIdx by mutableIntStateOf(initialIndex)
        val scene = ImageComposeScene(width = 840, height = 760, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val reveal = rememberMochiThemeRevealState()
                MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
                    val edge = MochiScrollEdge.of(topBarStyles[selectedIdx])
                    val mats = if (glass) mochiGlassMaterials(scrollEdge = edge) else MochiMaterials(scrollEdge = edge)
                    MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                        val barBackdrop = rememberMochiBarBackdrop()
                        val listBody: @Composable () -> Unit = {
                            LazyColumn(
                                Modifier
                                    .fillMaxSize()
                                    .mochiBackdropSource(barBackdrop),
                                contentPadding = PaddingValues(16.dp),
                            ) {
                                item {
                                    MochiListSection(header = "材质") {
                                        CompositionLocalProvider(LocalMochiBackdrop provides barBackdrop) {
                                            MochiListPickerRow(
                                                title = "顶栏样式",
                                                options = topBarLabels,
                                                selectedIndex = selectedIdx,
                                                onSelect = { next ->
                                                    reveal.crossfadeOrChange { selectedIdx = next }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (usePageHost) {
                            MochiPageMenuHost(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                                listBody()
                            }
                        } else {
                            Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                                listBody()
                            }
                        }
                    }
                }
            }
        }

        val captured = ArrayList<SkiaImage>()
        try {
            var nowNs = 0L
            fun stepFrame(keep: Boolean = false) {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                if (keep) captured += img else img.close()
                nowNs += 16_000_000L
            }

            repeat(4) { stepFrame() }
            if (action == PickerAction.Static) {
                stepFrame(keep = true)
                return captured
            }

            val chipCenter = Offset(690f, 156f)
            scene.sendPointerEvent(PointerEventType.Press, chipCenter, timeMillis = nowNs / 1_000_000L)
            stepFrame()
            scene.sendPointerEvent(PointerEventType.Release, chipCenter, timeMillis = nowNs / 1_000_000L)
            repeat(45) { stepFrame() }

            if (action == PickerAction.OpenThenClose) {
                stepFrame(keep = true) // 0ms (关闭前展开态)
                val outside = Offset(80f, 500f)
                scene.sendPointerEvent(PointerEventType.Press, outside, timeMillis = nowNs / 1_000_000L)
                stepFrame()
                scene.sendPointerEvent(PointerEventType.Release, outside, timeMillis = nowNs / 1_000_000L)
                // 采样 96ms(6), 192ms(12), 240ms(15), 288ms(18), 336ms(21), 384ms(24), 448ms(28), 512ms(32), Rest(90)
                val wanted = setOf(6, 12, 15, 18, 21, 24, 28, 32, 90)
                for (f in 1..90) {
                    stepFrame(keep = f in wanted)
                }
            } else {
                stepFrame(keep = true) // Open
                val item2Center = Offset(660f, if (glass) 436f else 482f)
                scene.sendPointerEvent(PointerEventType.Press, item2Center, timeMillis = nowNs / 1_000_000L)
                stepFrame()
                scene.sendPointerEvent(PointerEventType.Release, item2Center, timeMillis = nowNs / 1_000_000L)
                // dismissDelay = 150ms (~9帧)：采样 Click+48ms(3), Close96ms(15), Close192ms(21), Close288ms(27), Close384ms(33), Rest(120)
                val wanted = setOf(3, 15, 21, 27, 33, 120)
                for (f in 1..120) {
                    stepFrame(keep = f in wanted)
                }
            }
            return captured
        } finally {
            scene.close()
            render46584e4cBaselineForTest = prevBase
            render46584e4cMetaballForTest = prevMeta
            simulate53b67c5SeparatedGlassLagForTest = prevLag
        }
    }

    private fun captureStandaloneBeforeAfterClose(glass: Boolean, usePageHost: Boolean): Pair<SkiaImage, SkiaImage> {
        var expanded by mutableStateOf(false)
        val items = persistentListOf(MochiItem("实色渐隐"), MochiItem("毛玻璃"))
        val scene = ImageComposeScene(width = 360, height = 360, density = Density(2f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val mats = if (glass) mochiGlassMaterials() else MochiMaterials()
                MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                    MochiMaterialsScope(mats) {
                        val body: @Composable () -> Unit = {
                            Row(Modifier.fillMaxSize().background(Color(0xFFF2F4F8)).padding(20.dp)) {
                                MochiDropdown(
                                    expanded = expanded,
                                    onExpandedChange = { expanded = it },
                                    items = items,
                                    onItemClick = {},
                                    selectedIndex = 0,
                                ) {
                                    Text("实色渐隐")
                                }
                            }
                        }
                        if (usePageHost) {
                            MochiPageMenuHost { body() }
                        } else {
                            val winBackdrop = rememberMochiBackdrop(Color.Transparent)
                            CompositionLocalProvider(LocalMochiBackdrop provides winBackdrop) {
                                Box(Modifier.fillMaxSize().mochiBackdropSource(winBackdrop)) { body() }
                            }
                        }
                    }
                }
            }
        }
        try {
            var nowNs = 0L
            fun pump(keep: Boolean = false): SkiaImage? {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return if (keep) {
                    img
                } else {
                    img.close()
                    null
                }
            }
            repeat(3) { pump() }
            val before = checkNotNull(pump(keep = true))
            expanded = true
            repeat(46) { pump() }
            expanded = false
            repeat(46) { pump() }
            val after = checkNotNull(pump(keep = true))
            return before to after
        } finally {
            scene.close()
        }
    }

    private fun captureBarGroupBeforeAfterClose(glass: Boolean): Pair<SkiaImage, SkiaImage> {
        var expanded by mutableStateOf(false)
        val items = persistentListOf(MochiItem("实色渐隐"), MochiItem("毛玻璃"))
        val scene = ImageComposeScene(width = 360, height = 360, density = Density(2f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val mats = if (glass) mochiGlassMaterials() else MochiMaterials()
                MochiTheme(colors = lightColorScheme(), materials = mats, systemBarAppearance = false) {
                    MochiMaterialsScope(mats) {
                        MochiPageMenuHost(Modifier.fillMaxSize().background(Color(0xFFF2F4F8))) {
                            Box(Modifier.padding(20.dp)) {
                                MochiBarGroup(colors = MochiButtonDefaults.barColors()) {
                                    MochiBarGroupItem(onClick = {}) {
                                        Box(Modifier.size(16.dp).background(Color(0xFF222222)))
                                    }
                                    MochiBarGroupDropdownItem(
                                        expanded = expanded,
                                        onExpandedChange = { expanded = it },
                                        items = items,
                                        onItemClick = {},
                                    ) {
                                        Text("实色")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            var nowNs = 0L
            fun pump(keep: Boolean = false): SkiaImage? {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return if (keep) {
                    img
                } else {
                    img.close()
                    null
                }
            }
            repeat(3) { pump() }
            val before = checkNotNull(pump(keep = true))
            expanded = true
            repeat(48) { pump() }
            expanded = false
            repeat(48) { pump() }
            val after = checkNotNull(pump(keep = true))
            return before to after
        } finally {
            scene.close()
        }
    }

    private fun maxChannelDiff255(a: SkiaImage, b: SkiaImage, cropXRange: IntRange? = null, cropYRange: IntRange? = null): Int {
        val pmA = a.toComposeImageBitmap().toPixelMap()
        val pmB = b.toComposeImageBitmap().toPixelMap()
        val xs = cropXRange ?: (0 until pmA.width)
        val ys = cropYRange ?: (0 until pmA.height)
        var maxDiff = 0
        for (y in ys) {
            for (x in xs) {
                val ca = pmA[x, y]
                val cb = pmB[x, y]
                val dr = (abs(ca.red - cb.red) * 255f).toInt()
                val dg = (abs(ca.green - cb.green) * 255f).toInt()
                val db = (abs(ca.blue - cb.blue) * 255f).toInt()
                val da = (abs(ca.alpha - cb.alpha) * 255f).toInt()
                maxDiff = max(maxDiff, maxOf(dr, dg, db, da))
            }
        }
        return maxDiff
    }

    private fun writeGridContactSheet(
        file: File,
        title: String,
        colLabels: List<String>,
        rows: List<Pair<String, List<SkiaImage>>>,
        cropX: Int,
        cropY: Int,
        cropW: Int,
        cropH: Int,
    ) {
        file.parentFile?.mkdirs()
        val cols = colLabels.size
        val labelW = 138
        val headerH = 54
        val gap = 6
        val pad = 12
        val sheetW = pad * 2 + labelW + cols * cropW + (cols - 1) * gap
        val sheetH = pad * 2 + headerH + rows.size * cropH + (rows.size - 1) * gap

        val typeface = FontMgr.default.matchFamilyStyle("Microsoft YaHei", FontStyle.BOLD)
            ?: FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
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
                c.drawString(title, pad.toFloat(), (pad + 18).toFloat(), titleFont, p)
                p.color = subColor
                colLabels.forEachIndexed { col, colLabel ->
                    val x = pad + labelW + col * (cropW + gap)
                    c.drawString(colLabel, (x + 4).toFloat(), (pad + 42).toFloat(), labelFont, p)
                }
                rows.forEachIndexed { rowIdx, (rowLabel, imgs) ->
                    val y = pad + headerH + rowIdx * (cropH + gap)
                    p.color = textColor
                    c.drawString(rowLabel, pad.toFloat(), (y + cropH / 2 + 5).toFloat(), labelFont, p)
                    imgs.forEachIndexed { col, img ->
                        val x = pad + labelW + col * (cropW + gap)
                        c.drawImageRect(
                            img,
                            SkiaRect.makeXYWH(cropX.toFloat(), cropY.toFloat(), cropW.toFloat(), cropH.toFloat()),
                            SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cropW.toFloat(), cropH.toFloat()),
                        )
                        p.color = borderColor
                        p.setStroke(true)
                        p.strokeWidth = 1f
                        c.drawRect(SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cropW.toFloat(), cropH.toFloat()), p)
                        p.setStroke(false)
                    }
                }
            }
            surface.makeImageSnapshot().use { snap ->
                val encoded = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 92))
                file.writeBytes(encoded.bytes)
            }
        } finally {
            titleFont.close()
            labelFont.close()
            surface.close()
        }
    }
}
