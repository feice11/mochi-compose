// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.screenshot

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBlurSheet
import ui.feice.mochi.basic.MochiBlurSheetDetent
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCapsuleHudHost
import ui.feice.mochi.basic.MochiDepthStack
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiSearchOverlay
import ui.feice.mochi.basic.MochiSpotlightItem
import ui.feice.mochi.basic.MochiSpotlightStage
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.menu.computeContextMenuMorphTick
import ui.feice.mochi.basic.menu.morphReopenProgress
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiBlurSheetState
import ui.feice.mochi.basic.rememberMochiCapsuleHudState
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.basic.rememberMochiSpotlightState
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiMotionTicker
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

/**
 * 12 个模糊整合组件的动态多时间点（0% / 25% / 50% / 75% / 100% 及手势半程）、明暗双主题与 API 28 降级截图测试。
 * 输出至 `../artifacts/blur-fx/roborazzi/<组件>/` 供逐帧视觉审查；常规 CI `verifyRoborazziDebug` 自动跳过。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class BlurFxMotionTest {
    @Before
    fun skipDuringBaselineVerify() {
        org.junit.Assume.assumeFalse(System.getProperty("roborazzi.test.verify") == "true")
    }

    @get:Rule
    val rule = createComposeRule()

    private fun outFile(component: String, name: String): File =
        File("../artifacts/blur-fx/roborazzi/$component/$name.png").apply { parentFile?.mkdirs() }

    private fun saveRoot(component: String, name: String) {
        rule.onRoot().captureRoboImage(outFile(component, name))
    }

    @Composable
    private fun RichBackdropPattern() {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MochiDefaults.groupedBackground())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("背景层次参考标题", style = ts.headlineSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
            val colors = listOf(
                Color(0xFFE53935) to Color(0xFFFFB300),
                Color(0xFF1E88E5) to Color(0xFF26C6DA),
                Color(0xFF43A047) to Color(0xFF9CCC65),
                Color(0xFF8E24AA) to Color(0xFFEC407A),
            )
            repeat(4) { i ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MochiRoundedRectangle(18.dp))
                        .background(cs.surfaceContainerLow)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(MochiRoundedRectangle(12.dp))
                            .background(Brush.linearGradient(listOf(colors[i].first, colors[i].second))),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("高频对比条纹卡 #${i + 1}", style = ts.body.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                        Text("检验边缘接缝与模糊散景柔和度 0123456789", style = ts.footnote, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }

    private fun createSyntheticPhoto(seed: Int): ImageBitmap {
        val w = 240
        val h = 160
        val img = ImageBitmap(w, h)
        val c = ComposeCanvas(img)
        val p = Paint()
        val bg = if (seed % 2 == 0) Color(0xFF1A2980) else Color(0xFF134E5E)
        p.color = bg
        c.drawRect(Rect(0f, 0f, w.toFloat(), h.toFloat()), p)
        p.color = if (seed % 2 == 0) Color(0xFF26D0CE) else Color(0xFF71B280)
        c.drawCircle(Offset(w * 0.35f, h * 0.45f), 54f, p)
        p.color = Color(0xFFFF6B6B)
        c.drawCircle(Offset(w * 0.72f, h * 0.58f), 40f, p)
        p.color = Color.White
        for (i in 0..5) {
            val x = 24f + i * 34f
            c.drawRect(Rect(x, 24f, x + 10f, h - 24f), p)
        }
        return img
    }

    /** 1. 聚光检视舞台：0% / 25% / 50% / 75% / 100%（明暗主题） */
    @Test
    fun spotlightKeyframes() {
        var dark by mutableStateOf(false)
        var prog by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val state = rememberMochiSpotlightState(initialKey = "card-0")
                    MochiSpotlightStage(
                        state = state,
                        modifier = Modifier.fillMaxSize(),
                        progressOverride = { prog },
                        detail = {
                            Box(
                                Modifier
                                    .clip(MochiRoundedRectangle(14.dp))
                                    .background(MochiTheme.colorScheme.surfaceContainerHighest)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("聚光附属说明面板", color = MochiTheme.colorScheme.onSurface)
                            }
                        },
                    ) {
                        RichBackdropPattern()
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            MochiSpotlightItem(state = state, key = "card-0", cornerRadius = 20.dp) {
                                Box(
                                    Modifier
                                        .size(220.dp, 110.dp)
                                        .background(MochiTheme.colorScheme.primaryContainer)
                                        .padding(16.dp),
                                ) {
                                    Text(
                                        "聚焦核心指标 98.4%",
                                        style = MochiTheme.textStyles.titleMedium,
                                        color = MochiTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            rule.waitForIdle()
            for (step in listOf(0, 25, 50, 75, 100)) {
                prog = step / 100f
                rule.waitForIdle()
                saveRoot("01_spotlight", "${mode}_p$step")
            }
        }
    }

    /** 2. 速度感应运动模糊：从静止死区到峰值速度的 5 档速度帧（明暗主题） */
    @Test
    fun velocityBlurKeyframes() {
        var dark by mutableStateOf(false)
        var speedDpPerSec by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                val density = LocalDensity.current.density
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .mochiVelocityBlur(velocityPxPerSec = { Offset(0f, speedDpPerSec * density) }, maxBlur = 8.dp),
                    ) {
                        RichBackdropPattern()
                    }
                }
            }
        }
        val speeds = listOf(0 to 0f, 25 to 1400f, 50 to 2200f, 75 to 3000f, 100 to 4000f)
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for ((pct, v) in speeds) {
                speedDpPerSec = v
                rule.waitForIdle()
                saveRoot("02_velocity_blur", "${mode}_p$pct")
            }
        }
    }

    /** 3. 景深卡片切换堆叠：静止态 + 手势拖到 25% / 50% / 75% / 100%（明暗主题） */
    @Test
    fun depthStackKeyframes() {
        val items = persistentListOf("极光观测卡", "松林海拔卡", "沙丘风速卡")
        var dark by mutableStateOf(false)
        var dragFrac by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiDepthStack(
                            items = items,
                            activeIndex = 0,
                            onActiveIndexChange = {},
                            blurStep = 5.dp,
                            dragProgressOverride = { dragFrac },
                        ) { title, _ ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MochiTheme.colorScheme.primary),
                                )
                                Column {
                                    Text(title, style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Text("景深模糊随拖拽连续前移", style = MochiTheme.textStyles.footnote)
                                }
                            }
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for (step in listOf(0, 25, 50, 75, 100)) {
                dragFrac = -(step / 100f)
                rule.waitForIdle()
                saveRoot("03_depth_stack", "${mode}_p$step")
            }
        }
    }

    /** 4. 门户模糊转场：手动时钟推进截取过渡 0%..100%（明暗主题） */
    @Test
    fun blurPortalKeyframes() {
        var dark by mutableStateOf(false)
        var state by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = true
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurPortal(
                            targetState = state,
                            forward = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(MochiRoundedRectangle(24.dp))
                                .background(MochiTheme.colorScheme.surfaceContainerLow),
                        ) { s ->
                            val fg = if (s == 0) {
                                MochiTheme.colorScheme.onPrimaryContainer
                            } else {
                                MochiTheme.colorScheme.onTertiaryContainer
                            }
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        if (s ==
                                            0
                                        ) {
                                            MochiTheme.colorScheme.primaryContainer
                                        } else {
                                            MochiTheme.colorScheme.tertiaryContainer
                                        },
                                    )
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (s == 0) "旧页面：概览指标" else "新页面：频谱分析",
                                    style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = fg,
                                )
                                Text("检查旧层退后散焦与新层聚拢无硬边裁切", color = fg)
                            }
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            rule.mainClock.autoAdvance = true
            dark = isDark
            state = 0
            rule.waitForIdle()
            val mode = if (isDark) "dark" else "light"
            rule.mainClock.autoAdvance = false
            saveRoot("04_blur_portal", "${mode}_p0")
            state = 1
            val steps = listOf(25 to 96L, 50 to 96L, 75 to 112L, 100 to 260L)
            for ((pct, deltaMs) in steps) {
                rule.mainClock.advanceTimeBy(deltaMs)
                saveRoot("04_blur_portal", "${mode}_p$pct")
            }
        }
        rule.mainClock.autoAdvance = true
    }

    /** 5. 跟手展开模糊搜索覆盖层：0% / 25% / 50% / 75% / 100%（明暗主题） */
    @Test
    fun searchOverlayKeyframes() {
        var dark by mutableStateOf(false)
        var prog by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val backdrop = rememberMochiBackdrop()
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                            RichBackdropPattern()
                        }
                        MochiSearchOverlay(
                            expanded = true,
                            onExpandedChange = {},
                            query = "散景",
                            onQueryChange = {},
                            backdrop = backdrop,
                            progressOverride = { prog },
                        ) {
                            MochiListSection(header = "搜索建议") {
                                MochiListRow("光学景深卡片", onClick = {})
                                MochiListRow("渐进缩略图显影", onClick = {})
                            }
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            rule.waitForIdle()
            for (step in listOf(0, 25, 50, 75, 100)) {
                prog = step / 100f
                rule.waitForIdle()
                saveRoot("05_search_overlay", "${mode}_p$step")
            }
        }
    }

    /** 6. 图片查看器：全开态（0% 拖拽）至拖拽关闭过程 25% / 50% / 75% / 85%（明暗主题） */
    @Test
    fun lightboxDragKeyframes() {
        val photo = createSyntheticPhoto(0)
        var dark by mutableStateOf(false)
        var dragProg by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val backdrop = rememberMochiBackdrop()
                    val lbState = rememberMochiLightboxState()
                    LaunchedEffect(Unit) { lbState.open("pic") }
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                            RichBackdropPattern()
                            Box(
                                Modifier
                                    .padding(top = 420.dp, start = 24.dp)
                                    .size(96.dp)
                                    .mochiLightboxSource(lbState, "pic", cornerRadius = 16.dp),
                            )
                        }
                        MochiLightbox(
                            state = lbState,
                            backdrop = backdrop,
                            dragProgressOverride = { dragProg },
                            caption = { Text("拖拽关闭背景毛玻璃实时消退", color = Color.White) },
                        ) {
                            Image(
                                bitmap = photo,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            rule.waitForIdle()
            for ((label, d) in listOf(0 to 0f, 25 to 0.22f, 50 to 0.45f, 75 to 0.68f, 100 to 0.85f)) {
                dragProg = d
                rule.waitForIdle()
                saveRoot("06_lightbox", "${mode}_drag$label")
            }
        }
    }

    /** 7. 多态毛玻璃胶囊 HUD：紧凑弹出与形变展开 0% / 25% / 50% / 75% / 100%（明暗主题） */
    @Test
    fun capsuleHudMorphKeyframes() {
        var dark by mutableStateOf(false)
        var expandP by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val backdrop = rememberMochiBackdrop()
                    val hud = rememberMochiCapsuleHudState()
                    LaunchedEffect(Unit) {
                        hud.show(
                            title = "空间音频已就绪",
                            subtitle = "头部追踪已校准",
                            trailingText = "开启",
                            expanded = true,
                            expandedContent = {
                                MochiButton(onClick = {}, Modifier.fillMaxWidth(), style = MochiButtonStyle.Tonal, minHeight = 36.dp) {
                                    Text("切换立体声")
                                }
                            },
                        )
                    }
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                            RichBackdropPattern()
                        }
                        MochiCapsuleHudHost(
                            state = hud,
                            backdrop = backdrop,
                            applyStatusBarPadding = false,
                            presenceOverride = { 1f },
                            expandOverride = { expandP },
                        )
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            rule.waitForIdle()
            for (step in listOf(0, 25, 50, 75, 100)) {
                expandP = step / 100f
                rule.waitForIdle()
                saveRoot("07_capsule_hud", "${mode}_morph$step")
            }
        }
    }

    /** 8. 模糊揭示文字：按字揭示 0% / 25% / 50% / 75% / 100%（明暗主题） */
    @Test
    fun blurRevealTextKeyframes() {
        var dark by mutableStateOf(false)
        var prog by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurRevealText(
                            text = "标题按字由散焦迷雾逐一凝结为清晰锐利排版",
                            progress = { prog },
                            unit = MochiBlurRevealUnit.Character,
                            style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for (step in listOf(0, 25, 50, 75, 100)) {
                prog = step / 100f
                rule.waitForIdle()
                saveRoot("08_blur_reveal_text", "${mode}_p$step")
            }
        }
    }

    /** 9. 滚动与拖拽双联动毛玻璃面板：不同面板展开高度与列表滚动偏移组合帧（明暗主题） */
    @Test
    fun blurSheetDualLinkKeyframes() {
        var dark by mutableStateOf(false)
        var heightFrac by mutableFloatStateOf(0.25f)
        var scrollIdx by mutableIntStateOf(0)
        var scrollOff by mutableIntStateOf(0)
        rule.setContent {
            key(dark) {
                val listState = rememberLazyListState(scrollIdx, scrollOff)
                LaunchedEffect(scrollIdx, scrollOff) {
                    listState.scrollToItem(scrollIdx, scrollOff)
                }
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val backdrop = rememberMochiBackdrop()
                    val sheetState = rememberMochiBlurSheetState(MochiBlurSheetDetent.Half)
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                            RichBackdropPattern()
                        }
                        MochiBlurSheet(
                            state = sheetState,
                            listState = listState,
                            backdrop = backdrop,
                            heightFractionOverride = { heightFrac },
                            header = { exp, scr ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("双联动渐变头部", style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Text("${(exp * 100).toInt()}% / ${(scr * 100).toInt()}%", style = MochiTheme.textStyles.footnote)
                                }
                            },
                        ) {
                            items(15, key = { it }) { idx ->
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                        .clip(MochiRoundedRectangle(14.dp))
                                        .background(MochiTheme.colorScheme.surfaceContainerHigh)
                                        .padding(14.dp),
                                ) {
                                    Text("队列条目 #${idx + 1} 用于检验头部渐进散景无接缝")
                                }
                            }
                        }
                    }
                }
            }
        }
        val states = listOf(
            0 to Triple(0.25f, 0, 0),
            25 to Triple(0.54f, 0, 0),
            50 to Triple(0.54f, 0, 48),
            75 to Triple(0.74f, 1, 20),
            100 to Triple(0.92f, 2, 0),
        )
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            rule.waitForIdle()
            for ((pct, cfg) in states) {
                heightFrac = cfg.first
                scrollIdx = cfg.second
                scrollOff = cfg.third
                rule.waitForIdle()
                saveRoot("09_blur_sheet", "${mode}_p$pct")
            }
        }
    }

    /** 10. 轴向运动模糊里程表：高速翻滚过程的中间时间点与静止落定态（明暗主题） */
    @Test
    fun motionTickerKeyframes() {
        var dark by mutableStateOf(false)
        var value by mutableLongStateOf(12_345L)
        rule.mainClock.autoAdvance = true
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground()),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiMotionTicker(
                            value = value,
                            style = MochiTheme.textStyles.displayLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            rule.mainClock.autoAdvance = true
            dark = isDark
            value = 12_345L
            rule.waitForIdle()
            val mode = if (isDark) "dark" else "light"
            rule.mainClock.autoAdvance = false
            saveRoot("10_motion_ticker", "${mode}_p0")
            value = 98_760L
            for ((pct, dt) in listOf(25 to 64L, 50 to 80L, 75 to 96L, 100 to 400L)) {
                rule.mainClock.advanceTimeBy(dt)
                saveRoot("10_motion_ticker", "${mode}_p$pct")
            }
        }
        rule.mainClock.autoAdvance = true
    }

    /** 11. 图片缩略图模糊渐显：0%（仅模糊缩略图）至 100%（高清锐利）5 个阶段（明暗主题） */
    @Test
    fun progressiveImageKeyframes() {
        val full = createSyntheticPhoto(0)
        val thumb = full.createMochiBlurThumbnail(maxDimension = 24)
        var dark by mutableStateOf(false)
        var rev by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiProgressiveImage(
                            image = full,
                            thumbnail = thumb,
                            revealOverride = { rev },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for (step in listOf(0, 25, 50, 75, 100)) {
                rev = step / 100f
                rule.waitForIdle()
                saveRoot("11_progressive_image", "${mode}_p$step")
            }
        }
    }

    /** 12. 光学散焦放大镜与焦点镜头：弹出过程与移焦半程（明暗主题） */
    @Test
    fun focusLensKeyframes() {
        var dark by mutableStateOf(false)
        var prog by mutableFloatStateOf(0f)
        var cx by mutableFloatStateOf(360f)
        var cy by mutableFloatStateOf(520f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val lensState = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(cx, cy))
                    LaunchedEffect(cx, cy) { lensState.center = Offset(cx, cy) }
                    MochiFocusLens(
                        state = lensState,
                        lensSize = DpSize(148.dp, 148.dp),
                        cornerRadius = 74.dp,
                        progressOverride = { prog },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        RichBackdropPattern()
                    }
                }
            }
        }
        val configs = listOf(
            0 to Triple(0f, 360f, 520f),
            25 to Triple(0.25f, 360f, 520f),
            50 to Triple(0.50f, 360f, 520f),
            75 to Triple(1.0f, 240f, 380f),
            100 to Triple(1.0f, 460f, 680f),
        )
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for ((pct, cfg) in configs) {
                prog = cfg.first
                cx = cfg.second
                cy = cfg.third
                rule.waitForIdle()
                saveRoot("12_focus_lens", "${mode}_p$pct")
            }
        }
    }

    /** Android 9 (API 28 < 31) 降级渲染与减弱动画对照截图 */
    @Test
    @Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
    fun api28FallbackAndReduceMotionShots() {
        val full = createSyntheticPhoto(1)
        val thumb = full.createMochiBlurThumbnail(maxDimension = 24)
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val lensState = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(360f, 300f))
                    Column(Modifier.fillMaxSize()) {
                        MochiFocusLens(
                            state = lensState,
                            progressOverride = { 1f },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) {
                            RichBackdropPattern()
                        }
                        MochiProgressiveImage(
                            image = null,
                            thumbnail = thumb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .padding(16.dp),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        saveRoot("fallback_api28", "lens_and_thumb_api28_light")
    }

    private fun meanAbsPixelDiff(a: Bitmap, b: Bitmap): Double {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        val pa = IntArray(w * h)
        val pb = IntArray(w * h)
        a.getPixels(pa, 0, w, 0, 0, w, h)
        b.getPixels(pb, 0, w, 0, 0, w, h)
        var sum = 0L
        for (i in pa.indices) {
            val ca = pa[i]
            val cb = pb[i]
            val dr = abs(((ca ushr 16) and 0xFF) - ((cb ushr 16) and 0xFF))
            val dg = abs(((ca ushr 8) and 0xFF) - ((cb ushr 8) and 0xFF))
            val db = abs((ca and 0xFF) - (cb and 0xFF))
            sum += (dr + dg + db)
        }
        return sum.toDouble() / (pa.size * 3.0).coerceAtLeast(1.0)
    }

    /** 连续打断：动画推进至约 30% 时立即反向折返，截取折返瞬间与后续连续帧并断言零单帧像素突变 */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun reverseAt30PercentKeyframes() {
        val photo = createSyntheticPhoto(0)
        var currentScene by mutableStateOf<@Composable () -> Unit>({})
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    currentScene()
                }
            }
        }

        fun snapBmp(name: String): Bitmap {
            val f = outFile("reverse_30pct", name)
            captureScreenRoboImage(
                f,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
            )
            return checkNotNull(BitmapFactory.decodeFile(f.absolutePath))
        }

        fun verifyReversal(
            tag: String,
            advanceBeforeReverseMs: Long,
            mount: @Composable () -> Unit,
            startForward: () -> Unit,
            reverseBack: () -> Unit,
            maxReversalFrameDiff: Double = 9.0,
        ) {
            rule.runOnIdle { currentScene = mount }
            rule.mainClock.advanceTimeBy(64L)
            rule.waitForIdle()

            rule.runOnIdle { startForward() }
            var elapsed = 0L
            while (elapsed < advanceBeforeReverseMs) {
                rule.mainClock.advanceTimeBy(16L)
                elapsed += 16L
            }
            val beforeRev = snapBmp("${tag}_t0_before_rev")

            // 在 ~30% 进度处立即反向切换
            rule.runOnIdle { reverseBack() }
            rule.mainClock.advanceTimeBy(16L)
            val atRevPlus16 = snapBmp("${tag}_t1_rev_16ms")
            val revStepDiff = meanAbsPixelDiff(beforeRev, atRevPlus16)
            assertTrue(
                "$tag had 1-frame jump on 30% reversal: meanChannelDiff=$revStepDiff > $maxReversalFrameDiff",
                revStepDiff <= maxReversalFrameDiff,
            )

            rule.mainClock.advanceTimeBy(32L)
            val atRevPlus48 = snapBmp("${tag}_t2_rev_48ms")
            rule.mainClock.advanceTimeBy(64L)
            val atRevPlus112 = snapBmp("${tag}_t3_rev_112ms")
            rule.mainClock.advanceTimeBy(480L)
            val settled = snapBmp("${tag}_t4_settled")

            beforeRev.recycle()
            atRevPlus16.recycle()
            atRevPlus48.recycle()
            atRevPlus112.recycle()
            settled.recycle()
        }

        // 1. MochiBlurPortal：0 -> 1 推进至 30% 立即折返 1 -> 0
        var portalPage by mutableIntStateOf(0)
        verifyReversal(
            tag = "04_blur_portal",
            advanceBeforeReverseMs = 96L,
            mount = {
                MochiBlurPortal(
                    targetState = portalPage,
                    forward = portalPage > 0,
                    modifier = Modifier.fillMaxSize(),
                ) { p ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(if (p == 0) Color(0xFFF2F2F7) else Color(0xFFE8EEF7))
                            .padding(24.dp),
                    ) {
                        Text(if (p == 0) "首页概览" else "详情视图", style = MochiTheme.textStyles.headlineSmall)
                    }
                }
            },
            startForward = { portalPage = 1 },
            reverseBack = { portalPage = 0 },
        )

        // 2. MochiSearchOverlay：展开至 30% 立即收起
        var searchExpanded by mutableStateOf(false)
        verifyReversal(
            tag = "05_search_overlay",
            advanceBeforeReverseMs = 96L,
            mount = {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { RichBackdropPattern() }
                    MochiSearchOverlay(
                        expanded = searchExpanded,
                        onExpandedChange = { searchExpanded = it },
                        query = "",
                        onQueryChange = {},
                        backdrop = backdrop,
                    ) {
                        Text("最近搜索")
                    }
                }
            },
            startForward = { searchExpanded = true },
            reverseBack = { searchExpanded = false },
        )

        // 3. MochiLightbox：收起至 30% 时重新打开同一张图（检验无 snapTo(0) 跳变）
        var lightboxReq by mutableStateOf<String?>("img-0")
        verifyReversal(
            tag = "06_lightbox_reopen",
            advanceBeforeReverseMs = 96L,
            mount = {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                val lbState = rememberMochiLightboxState()
                LaunchedEffect(lightboxReq) {
                    if (lightboxReq != null) lbState.open(lightboxReq!!) else lbState.dismiss()
                }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        RichBackdropPattern()
                        Box(
                            Modifier
                                .padding(24.dp)
                                .size(96.dp, 72.dp)
                                .mochiLightboxSource(lbState, "img-0"),
                        ) {
                            Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    MochiLightbox(state = lbState, backdrop = backdrop) {
                        Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            },
            startForward = { lightboxReq = null },
            reverseBack = { lightboxReq = "img-0" },
        )

        // 4. MochiSpotlightStage：聚焦至 30% 立即取消
        var spotOpen by mutableStateOf(false)
        verifyReversal(
            tag = "01_spotlight",
            advanceBeforeReverseMs = 96L,
            mount = {
                val spotState = rememberMochiSpotlightState()
                LaunchedEffect(spotOpen) {
                    if (spotOpen) spotState.focus("s0") else spotState.dismiss()
                }
                MochiSpotlightStage(
                    state = spotState,
                    modifier = Modifier.fillMaxSize(),
                    detail = { Text("快捷操作") },
                ) {
                    RichBackdropPattern()
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MochiSpotlightItem(state = spotState, key = "s0") {
                            Box(Modifier.size(180.dp, 96.dp).background(Color.White).padding(16.dp)) {
                                Text("日程卡片")
                            }
                        }
                    }
                }
            },
            startForward = { spotOpen = true },
            reverseBack = { spotOpen = false },
        )

        // 5. MochiCapsuleHudHost：展开至 30% 立即收起
        var hudExp by mutableStateOf(false)
        verifyReversal(
            tag = "07_capsule_hud",
            advanceBeforeReverseMs = 96L,
            mount = {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                val hudState = rememberMochiCapsuleHudState().apply {
                    if (current == null) {
                        show(
                            title = "耳机已连接",
                            subtitle = "电量 92%",
                            durationMillis = 60_000L,
                            expandedContent = { Text("降噪模式已开启") },
                        )
                    }
                }
                LaunchedEffect(hudExp) { hudState.expanded = hudExp }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { RichBackdropPattern() }
                    MochiCapsuleHudHost(state = hudState, backdrop = backdrop, applyStatusBarPadding = false)
                }
            },
            startForward = { hudExp = true },
            reverseBack = { hudExp = false },
        )

        // 6. MochiBlurRevealText：揭示至 30% 立即反向隐藏
        var revealVis by mutableStateOf(false)
        verifyReversal(
            tag = "08_blur_reveal_text",
            advanceBeforeReverseMs = 112L,
            mount = {
                Box(Modifier.fillMaxSize().background(Color.White).padding(24.dp), contentAlignment = Alignment.Center) {
                    MochiBlurRevealText(
                        text = "清晨微光穿过薄雾落在桌面",
                        visible = revealVis,
                        style = MochiTheme.textStyles.headlineSmall,
                        unit = MochiBlurRevealUnit.Character,
                    )
                }
            },
            startForward = { revealVis = true },
            reverseBack = { revealVis = false },
        )

        // 7. MochiFocusLens：激活弹出至 30% 立即收起
        var lensPinned by mutableStateOf(false)
        verifyReversal(
            tag = "12_focus_lens",
            advanceBeforeReverseMs = 96L,
            mount = {
                val lensState = rememberMochiFocusLensState(pinned = false, initialCenter = Offset(360f, 480f))
                LaunchedEffect(lensPinned) { lensState.pinned = lensPinned }
                MochiFocusLens(state = lensState, modifier = Modifier.fillMaxSize()) {
                    RichBackdropPattern()
                }
            },
            startForward = { lensPinned = true },
            reverseBack = { lensPinned = false },
        )

        // 8. MochiBlurCrossfade（连续向前 0 -> 1 -> 2 打断，检验无反向瞬移）
        var stepIdx by mutableIntStateOf(0)
        verifyReversal(
            tag = "existing_blur_crossfade",
            advanceBeforeReverseMs = 80L,
            mount = {
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    MochiBlurCrossfade(
                        targetState = stepIdx,
                        transition = MochiBlurTransitions.Counter,
                        direction = 1,
                    ) { n ->
                        Text("计数 $n", style = MochiTheme.textStyles.headlineSmall)
                    }
                }
            },
            startForward = { stepIdx = 1 },
            reverseBack = { stepIdx = 2 },
        )

        // 9. MochiDropdown + ContextMenu 开合引擎：收起至 ~30% 时重新打开（检验无曲线失配跳变）
        for (midCloseV in listOf(0.85f, 0.72f, 0.55f, 0.35f)) {
            val beforeReopen = computeContextMenuMorphTick(progressValue = midCloseV, closeFrom = 1f, reduceMotion = false)
            val reopenedProgress = morphReopenProgress(closeFrom = 1f, value = midCloseV)
            val afterReopen = computeContextMenuMorphTick(progressValue = reopenedProgress, closeFrom = null, reduceMotion = false)
            assertTrue(
                "ContextMenu reopen settled jump at v=$midCloseV: before=${beforeReopen.settled} after=${afterReopen.settled}",
                abs(beforeReopen.settled - afterReopen.settled) <= 0.002f,
            )
        }
        var dropExpanded by mutableStateOf(true)
        verifyReversal(
            tag = "existing_dropdown_reopen",
            advanceBeforeReverseMs = 112L,
            mount = {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { RichBackdropPattern() }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MochiDropdown(
                            expanded = dropExpanded,
                            onExpandedChange = { dropExpanded = it },
                            items = persistentListOf(
                                MochiItem("收藏"),
                                MochiItem("分享"),
                            ),
                            onItemClick = {},
                        ) {
                            Text("操作菜单")
                        }
                    }
                }
            },
            startForward = { dropExpanded = false },
            reverseBack = { dropExpanded = true },
        )
    }
}
