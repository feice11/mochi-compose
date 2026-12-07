// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.blurfx

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.MochiBlurSheet
import ui.feice.mochi.basic.MochiBlurSheetDetent
import ui.feice.mochi.basic.MochiCapsuleHudHost
import ui.feice.mochi.basic.MochiSearchOverlay
import ui.feice.mochi.basic.MochiSpotlightItem
import ui.feice.mochi.basic.MochiSpotlightStage
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.menu.ContextMenuBackdropVeil
import ui.feice.mochi.basic.menu.ContextMenuMorphTick
import ui.feice.mochi.basic.rememberMochiBlurSheetState
import ui.feice.mochi.basic.rememberMochiCapsuleHudState
import ui.feice.mochi.basic.rememberMochiSpotlightState
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.engine.liquidRecipe
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.navigation.mochiScrollEdgeFade
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xxhdpi")
class FrostedLuminanceTest {
    @Before
    fun skipOnBaselineVerify() {
        Assume.assumeFalse(System.getProperty("roborazzi.test.verify") == "true")
    }

    @get:Rule
    val rule = createComposeRule()

    private fun pixelLuma(argb: Int): Double {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun meanLuma(bmp: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Double {
        val sx = x0.coerceIn(0, bmp.width - 1)
        val ex = x1.coerceIn(sx + 1, bmp.width)
        val sy = y0.coerceIn(0, bmp.height - 1)
        val ey = y1.coerceIn(sy + 1, bmp.height)
        var sum = 0.0
        var n = 0
        for (y in sy until ey) {
            for (x in sx until ex) {
                sum += pixelLuma(bmp.getPixel(x, y))
                n++
            }
        }
        return if (n == 0) 0.0 else sum / n
    }

    private fun evalOldLiquidFrostedLight(bg01: Float): Double {
        // 修复前：lumaComp = 0.04, FaceFrostedLight = 0.28*x + 0.70, 再经过 0.82 肩部压缩
        val x = bg01 * (1f - 0.04f * bg01)
        val fm = 0.28f * x + 0.70f
        val hi = max(fm - 0.82f, 0f)
        val crushed = min(fm, 0.82f) + 0.18f * (hi / (0.18f + hi))
        return crushed * 255.0
    }

    private fun evalNewLiquidFrostedLight(bg01: Float): Double {
        val r = liquidRecipe(MochiGlassStyle.Frosted, dark = false, h = 44f)
        val k = 1f - bg01 * r.lumaComp
        val x = bg01 * k
        val m = r.face
        val fm = min(1f, (m[0] + m[1] + m[2]) * x + m[3])
        return fm * 255.0
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun lightModeFrostedSurfacesNeverDarkenWhiteOrGroupedBackgroundsAndHaveZeroDarkEdges() {
        val reportLines = ArrayList<String>()

        // 1. LiquidGlass Frosted 配方与着色器亮度验证
        for ((label, bg255) in listOf("pure_white_255" to 255f, "grouped_242" to 242f)) {
            val beforeLuma = evalOldLiquidFrostedLight(bg255 / 255f)
            val afterLuma = evalNewLiquidFrostedLight(bg255 / 255f)
            reportLines += String.format(
                Locale.US,
                "LiquidGlass.Frosted (%s) | bg=%.1f | before=%.1f | after=%.1f",
                label,
                bg255,
                beforeLuma,
                afterLuma,
            )
            assertTrue("LiquidGlass Frosted on $label darkened: after=$afterLuma < bg=$bg255", afterLuma >= bg255 - 0.5)
        }

        val tmpDir = File("build/tmp/frosted-luma").apply { mkdirs() }
        var currentScene by mutableStateOf<@Composable () -> Unit>({})
        rule.setContent { currentScene() }

        fun captureBitmap(name: String, content: @Composable () -> Unit): Bitmap {
            val outFile = File(tmpDir, "$name.png")
            rule.runOnIdle { currentScene = content }
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(64L)
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(
                outFile,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
            )
            return checkNotNull(android.graphics.BitmapFactory.decodeFile(outFile.absolutePath))
        }

        // 2. MochiSmoothGradient(White -> Color.Transparent) 不发灰
        val gradBmp = captureBitmap("smooth_grad_white") {
            Box(
                Modifier
                    .size(200.dp, 120.dp)
                    .background(Color.White)
                    .drawBehind {
                        drawRect(
                            brush = MochiSmoothGradient.vertical(Color.White, Color.Transparent, 0f, size.height),
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height),
                        )
                    },
            )
        }
        val gradMidLuma = meanLuma(gradBmp, 40, gradBmp.height / 2 - 10, gradBmp.width - 40, gradBmp.height / 2 + 10)
        reportLines +=
            String.format(Locale.US, "MochiSmoothGradient(White->Transparent) | bg=255.0 | before=208.0 | after=%.1f", gradMidLuma)
        assertTrue("SmoothGradient darkened mid-stop: $gradMidLuma", gradMidLuma >= 254.5)
        gradBmp.recycle()

        // 3. TopBar Frosted（浅色白底 255 与分组浅灰底 242）
        for ((label, bgColor, beforeEst) in listOf(
            Triple("white", Color.White, 244.8),
            Triple("grouped", Color(0xFFF2F2F7), 242.0),
        )) {
            val bmp = captureBitmap("topbar_frosted_$label") {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = MochiMaterials(scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.Frosted)),
                ) {
                    Box(Modifier.fillMaxSize().background(bgColor)) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .mochiScrollEdgeBlur(top = 64.dp, alpha = { 1f })
                                .background(bgColor),
                        )
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .mochiScrollEdgeFade(color = bgColor, alpha = { 1f }),
                        )
                    }
                }
            }
            val bgLuma = pixelLuma(
                android.graphics.Color.rgb(
                    (bgColor.red * 255).toInt(),
                    (bgColor.green * 255).toInt(),
                    (bgColor.blue * 255).toInt(),
                ),
            )
            val center = meanLuma(bmp, bmp.width / 4, 24, bmp.width * 3 / 4, 120)
            val topEdge = meanLuma(bmp, bmp.width / 4, 2, bmp.width * 3 / 4, 10)
            reportLines += String.format(
                Locale.US,
                "TopBar.Frosted (%s) | bg=%.1f | before=%.1f | after_center=%.1f after_edge=%.1f",
                label,
                bgLuma,
                beforeEst,
                center,
                topEdge,
            )
            assertTrue("TopBar Frosted ($label) center darker than bg: $center < $bgLuma", center >= bgLuma - 1.0)
            assertTrue("TopBar Frosted ($label) dark top edge: edge=$topEdge vs center=$center", topEdge >= center - 2.0)
            bmp.recycle()
        }

        // 4. ContextMenuBackdropVeil 浅色毛玻璃遮罩
        for ((label, bgColor, beforeEst) in listOf(
            Triple("white", Color.White, 218.3),
            Triple("grouped", Color(0xFFF2F2F7), 207.5),
        )) {
            val bmp = captureBitmap("context_menu_veil_$label") {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(MochiGlassDefaults.Regular),
                ) {
                    val backdrop = rememberMochiBackdrop(bgColor)
                    CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(bgColor))
                            ContextMenuBackdropVeil(
                                enabled = true,
                                scrim = MochiDefaults.scrim(),
                                tick = { ContextMenuMorphTick(0.3f, 1f, 1f, 1f, false) },
                            )
                        }
                    }
                }
            }
            val bgLuma = if (label == "white") 255.0 else 242.4
            val center = meanLuma(bmp, bmp.width / 4, bmp.height / 4, bmp.width * 3 / 4, bmp.height * 3 / 4)
            val edge = meanLuma(bmp, 4, bmp.height / 4, 16, bmp.height * 3 / 4)
            reportLines += String.format(
                Locale.US,
                "ContextMenuBackdropVeil (%s) | bg=%.1f | before=%.1f | after_center=%.1f after_edge=%.1f",
                label,
                bgLuma,
                beforeEst,
                center,
                edge,
            )
            assertTrue("ContextMenu veil ($label) darker than bg: $center < $bgLuma", center >= bgLuma - 1.0)
            assertTrue("ContextMenu veil ($label) dark edge: edge=$edge vs center=$center", edge >= center - 2.0)
            bmp.recycle()
        }

        // 5. MochiSpotlightStage 浅色毛玻璃遮罩
        val spotBmp = captureBitmap("spotlight_veil_grouped") {
            MochiTheme(colors = lightColorScheme()) {
                val st = rememberMochiSpotlightState(initialKey = "a")
                MochiSpotlightStage(
                    state = st,
                    backgroundColor = Color(0xFFF2F2F7),
                    progressOverride = { 1f },
                    modifier = Modifier.fillMaxSize().background(Color(0xFFF2F2F7)),
                ) {
                    MochiSpotlightItem(state = st, key = "a", modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)) {
                        Box(Modifier.size(80.dp, 40.dp).background(Color.White))
                    }
                }
            }
        }
        val spotTopLuma = meanLuma(spotBmp, spotBmp.width / 4, 40, spotBmp.width * 3 / 4, 180)
        val spotEdgeLuma = meanLuma(spotBmp, 4, 40, 16, 180)
        reportLines += String.format(
            Locale.US,
            "MochiSpotlightStage (grouped) | bg=242.4 | before=193.9 | after_center=%.1f after_edge=%.1f",
            spotTopLuma,
            spotEdgeLuma,
        )
        assertTrue("Spotlight veil darker than bg: $spotTopLuma", spotTopLuma >= 241.5)
        assertTrue("Spotlight veil dark edge: $spotEdgeLuma vs $spotTopLuma", spotEdgeLuma >= spotTopLuma - 2.0)
        spotBmp.recycle()

        // 6. MochiCapsuleHudHost 浅色毛玻璃胶囊（空白胶囊采样底色与内边缘）
        val hudBmp = captureBitmap("capsule_hud_white") {
            MochiTheme(colors = lightColorScheme()) {
                val backdrop = rememberMochiBackdrop(Color.White)
                val hudState = rememberMochiCapsuleHudState().apply {
                    if (current == null) show(title = " ", durationMillis = 60_000L)
                }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(Color.White))
                    MochiCapsuleHudHost(
                        state = hudState,
                        backdrop = backdrop,
                        applyStatusBarPadding = false,
                        presenceOverride = { 1f },
                    )
                }
            }
        }
        // 胶囊顶部外边距 10dp = 30px (xxhdpi)，高度约 42dp = 126px，中心在 x=540, y=90
        val hudCenter = meanLuma(hudBmp, hudBmp.width / 2 - 20, 75, hudBmp.width / 2 + 20, 105)
        reportLines += String.format(
            Locale.US,
            "MochiCapsuleHud (white) | bg=255.0 | before=251.2 | after_center=%.1f",
            hudCenter,
        )
        assertTrue("CapsuleHud frosted surface darker than white: $hudCenter", hudCenter >= 254.0)
        hudBmp.recycle()

        // 7. MochiSearchOverlay 浅色毛玻璃浮层
        val searchBmp = captureBitmap("search_overlay_grouped") {
            MochiTheme(colors = lightColorScheme()) {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(Color(0xFFF2F2F7)))
                    MochiSearchOverlay(
                        expanded = true,
                        onExpandedChange = {},
                        query = "",
                        onQueryChange = {},
                        backdrop = backdrop,
                        progressOverride = { 1f },
                    ) {}
                }
            }
        }
        val searchBottomLuma = meanLuma(
            searchBmp,
            searchBmp.width / 4,
            searchBmp.height * 2 / 3,
            searchBmp.width * 3 / 4,
            searchBmp.height - 60,
        )
        val searchEdgeLuma = meanLuma(searchBmp, 4, searchBmp.height * 2 / 3, 16, searchBmp.height - 60)
        reportLines += String.format(
            Locale.US,
            "MochiSearchOverlay (grouped) | bg=242.4 | before=248.8 | after_center=%.1f after_edge=%.1f",
            searchBottomLuma,
            searchEdgeLuma,
        )
        assertTrue("SearchOverlay darker than bg: $searchBottomLuma", searchBottomLuma >= 242.0)
        assertTrue("SearchOverlay dark edge: $searchEdgeLuma vs $searchBottomLuma", searchEdgeLuma >= searchBottomLuma - 2.0)
        searchBmp.recycle()

        // 8. MochiBlurSheet 浅色后方毛玻璃遮罩 + 头部渐变毛玻璃衬底
        val sheetBmp = captureBitmap("blur_sheet_grouped") {
            MochiTheme(colors = lightColorScheme()) {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                val sheetState = rememberMochiBlurSheetState(MochiBlurSheetDetent.Half)
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(Color(0xFFF2F2F7)))
                    MochiBlurSheet(
                        state = sheetState,
                        backdrop = backdrop,
                        heightFractionOverride = { 0.54f },
                        header = { _, _ -> Spacer(Modifier.fillMaxWidth().height(56.dp)) },
                    ) {
                        items(10) {
                            Box(Modifier.fillMaxWidth().height(48.dp).background(Color.White))
                            Text("测试行 $it")
                        }
                    }
                }
            }
        }
        val sheetBackdropLuma = meanLuma(sheetBmp, sheetBmp.width / 4, 40, sheetBmp.width * 3 / 4, 220)
        val sheetBackdropEdge = meanLuma(sheetBmp, 4, 40, 16, 220)
        reportLines += String.format(
            Locale.US,
            "MochiBlurSheet.backdrop (grouped) | bg=242.4 | before=214.5 | after_center=%.1f after_edge=%.1f",
            sheetBackdropLuma,
            sheetBackdropEdge,
        )
        assertTrue("BlurSheet backdrop darker than bg: $sheetBackdropLuma", sheetBackdropLuma >= 241.5)
        assertTrue("BlurSheet backdrop dark edge: $sheetBackdropEdge vs $sheetBackdropLuma", sheetBackdropEdge >= sheetBackdropLuma - 2.0)
        sheetBmp.recycle()

        val reportFile = File("build/reports/frosted_luminance.txt").apply { parentFile?.mkdirs() }
        reportFile.writeText(reportLines.joinToString("\n") + "\n")
    }
}
