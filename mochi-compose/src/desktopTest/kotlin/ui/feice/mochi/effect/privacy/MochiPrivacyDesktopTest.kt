// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.utils.MochiRuntimeShader

@OptIn(ExperimentalComposeUiApi::class)
class MochiPrivacyDesktopTest {

    private fun repoRoot(): File = if (File(".handoff").isDirectory) File(".") else File("..")

    private fun artifactsDir(): File = File(repoRoot(), "artifacts/privacy").apply { mkdirs() }

    private fun loadDemoLorikeetPhoto(): ImageBitmap? {
        val candidate = File(repoRoot(), "example/src/commonMain/composeResources/files/drawable-nodpi/photo_lorikeet.webp")
        if (!candidate.isFile) return null
        return runCatching {
            SkiaImage.makeFromEncoded(candidate.readBytes()).use { it.toComposeImageBitmap() }
        }.getOrNull()
    }

    @Test
    fun privacyShaderCompilesOnSkia() {
        val shader = MochiRuntimeShader(PRIVACY_MASK_AGSL)
        shader.setFloatUniform("uSize", 200f, 80f)
        shader.setFloatUniform("uGrid", 4f, 2f)
    }

    @Test
    fun hiddenStateNeverLeaksSharpOriginalPixelsAcrossShaderAndFallback() {
        val previousLevel = MochiGraphics.level
        try {
            for (level in listOf(MochiGraphicsLevel.High, MochiGraphicsLevel.Mid)) {
                MochiGraphics.level = level
                for (style in MochiPrivacyStyle.entries) {
                    val scene = ImageComposeScene(width = 240, height = 80, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                        CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                                    Box(
                                        Modifier
                                            .size(100.dp, 32.dp)
                                            .mochiPrivacy(hidden = true, style = style, shape = MochiRoundedRectangle(8.dp)),
                                    ) {
                                        Canvas(Modifier.fillMaxSize()) {
                                            var x = 0f
                                            var toggle = false
                                            while (x < size.width) {
                                                drawRect(
                                                    color = if (toggle) Color(0xFFFF0000) else Color(0xFF00FFFF),
                                                    topLeft = Offset(x, 0f),
                                                    size = Size(2f, size.height),
                                                )
                                                x += 2f
                                                toggle = !toggle
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    try {
                        scene.render(0L).close()
                        scene.render(32_000_000L).use { img ->
                            val pm = img.toComposeImageBitmap().toPixelMap()
                            var leakedPureStripe = 0
                            for (y in 24 until 56) {
                                for (x in 40 until 200) {
                                    val c = pm[x, y]
                                    val pureRed = c.red > 0.94f && c.green < 0.06f && c.blue < 0.06f
                                    val pureCyan = c.red < 0.06f && c.green > 0.94f && c.blue > 0.94f
                                    if (pureRed || pureCyan) leakedPureStripe++
                                }
                            }
                            assertEquals("档位 $level 样式 $style 隐藏态不应泄露任何原图高频纯色像素", 0, leakedPureStripe)
                        }
                    } finally {
                        scene.close()
                    }
                }
            }
        } finally {
            MochiGraphics.level = previousLevel
        }

        // Redacted 实色涂抹样式对完全不同的机密内容输出完全一致的像素（零颜色侧信道）
        val pixelsA = renderSingleSecret("000000", MochiPrivacyStyle.Redacted, Color(0xFFD32F2F))
        val pixelsB = renderSingleSecret("999999", MochiPrivacyStyle.Redacted, Color(0xFF1976D2))
        assertTrue("Redacted 样式应对不同原文输出完全相同的像素", pixelsA.contentEquals(pixelsB))

        // 开启减弱动态效果时，点云保持静止不漂移；未开启时帧间正常漂移闪烁
        val movingDiff = measureParticleFrameDelta(reduceMotion = false)
        val reducedDiff = measureParticleFrameDelta(reduceMotion = true)
        assertTrue("正常模式下点云粒子应随帧时间漂移闪烁 (diff=$movingDiff)", movingDiff > 50)
        assertEquals("减弱动态效果开启时点云粒子应保持静止", 0, reducedDiff)
    }

    @Test
    fun backgroundPrivacyScreenMasksImmediatelyOnWindowBlurAndRevealsOnFocus() {
        val photo = loadDemoLorikeetPhoto()
        val windowState = MutableWindowInfo(focused = true, containerSize = IntSize(560, 380))
        var callbackMasked = false
        val scene = ImageComposeScene(width = 560, height = 380, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(
                LocalWindowInfo provides windowState,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPrivacyScreen(
                        enabled = true,
                        onBackgroundPrivacyChange = { callbackMasked = it },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        PrivacySampleCardContent(photo)
                    }
                }
            }
        }
        try {
            val fgImg = scene.render(0L)
            scene.render(16_000_000L).close()
            assertFalse("窗口聚焦时不应触发后台打码", callbackMasked)

            // 模拟窗口失焦切到后台：下一帧应同步立即遮盖（不等弹簧）
            windowState.focused = false
            Snapshot.sendApplyNotifications()
            val bgImg = scene.render(32_000_000L)
            assertTrue("窗口失焦后应立即进入后台打码态", callbackMasked)

            // 模拟重新切回前台：触发波纹揭开过渡
            windowState.focused = true
            Snapshot.sendApplyNotifications()
            scene.render(48_000_000L).close()
            val revealingImg = scene.render(176_000_000L)
            assertFalse("窗口重获焦点后后台打码标志应解除", callbackMasked)

            val outDir = artifactsDir()
            writeLabeledRowPng(
                file = File(outDir, "background-screen-masked.png"),
                title = "MochiPrivacyScreen: Foreground -> Window Unfocused (Instant Mask) -> Returning Wave",
                cells = listOf(
                    "Foreground" to fgImg,
                    "Background (Masked)" to bgImg,
                    "Resume Wave (128ms)" to revealingImg,
                ),
                dark = false,
            )
            fgImg.close()
            bgImg.close()
            revealingImg.close()
        } finally {
            scene.close()
        }
    }

    @Test
    fun exportPrivacyVisualArtifacts() {
        val outDir = artifactsDir()
        val photo = loadDemoLorikeetPhoto()

        // 1. 点云浅色与深色完整页面场景截图（820x1380 px @ 2x = 410x690 dp，完整呈现照片、备忘卡片与三条列表行及底部留白）
        for (dark in listOf(false, true)) {
            val scene = ImageComposeScene(width = 820, height = 1380, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                        PrivacyShowcaseScene(photo = photo, style = MochiPrivacyStyle.Particles, allHidden = true)
                    }
                }
            }
            try {
                scene.render(0L).close()
                scene.render(180_000_000L).use { img ->
                    val mode = if (dark) "dark" else "light"
                    savePng(img, File(outDir, "particles-$mode.png"))
                }
            } finally {
                scene.close()
            }
        }

        // 2. 四种样式（点云 / 毛玻璃模糊 / 马赛克 / 涂抹）浅色与深色同屏并排对照
        for (dark in listOf(false, true)) {
            val shots = MochiPrivacyStyle.entries.map { style ->
                val scene = ImageComposeScene(width = 520, height = 380, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                    CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                        MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                            StyleComparisonTile(photo = photo, style = style)
                        }
                    }
                }
                try {
                    scene.render(0L).close()
                    style.name to scene.render(160_000_000L)
                } finally {
                    scene.close()
                }
            }
            val mode = if (dark) "dark" else "light"
            writeGridPng(
                file = File(outDir, "styles-comparison-$mode.png"),
                title = "MochiPrivacyStyle Comparison ($mode): Particles / Frosted / Mosaic / Redacted",
                cells = shots,
                columns = 2,
                dark = dark,
            )
            shots.forEach { it.second.close() }
        }

        // 3. 实拍彩色照片被打码专项对照（原图 vs 浅色点云 vs 深色点云 vs 毛玻璃 vs 马赛克 vs 涂抹）
        val imageCells = ArrayList<Pair<String, SkiaImage>>()
        for ((label, dark, pair) in listOf(
            Triple("Original Photo", false, false to MochiPrivacyStyle.Particles),
            Triple("Particles (Light)", false, true to MochiPrivacyStyle.Particles),
            Triple("Particles (Dark)", true, true to MochiPrivacyStyle.Particles),
            Triple("Frosted", false, true to MochiPrivacyStyle.Frosted),
            Triple("Mosaic", false, true to MochiPrivacyStyle.Mosaic),
            Triple("Redacted", false, true to MochiPrivacyStyle.Redacted),
        )) {
            val (isHidden, maskStyle) = pair
            val scene = ImageComposeScene(width = 520, height = 340, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(MochiDefaults.groupedBackground())
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val shape = MochiRoundedRectangle(24.dp)
                            MochiPrivacyBox(
                                hidden = isHidden,
                                style = maskStyle,
                                shape = shape,
                                modifier = Modifier.fillMaxSize().clip(shape),
                            ) {
                                DemoPhotoOrArtwork(photo, Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
            try {
                scene.render(0L).close()
                imageCells += label to scene.render(220_000_000L)
            } finally {
                scene.close()
            }
        }
        writeGridPng(
            file = File(outDir, "image-masked-comparison.png"),
            title = "Photo Redaction: Original vs Colorful Point Cloud (Light/Dark), Frosted, Mosaic & Redacted",
            cells = imageCells,
            columns = 3,
            dark = false,
        )
        imageCells.forEach { it.second.close() }

        // 4. 触点揭示波纹过渡中间帧序列（680x360 px @ 2x = 340x180 dp，无换行裁切）
        var hidden by mutableStateOf(true)
        val waveTimesMs = listOf(0, 64, 128, 208, 304, 464)
        val waveFrames = ArrayList<Pair<String, SkiaImage>>()
        val waveScene = ImageComposeScene(width = 680, height = 360, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(16.dp),
                    ) {
                        val shape = MochiRoundedRectangle(24.dp)
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(MochiDefaults.groupedContainer(), shape)
                                .padding(16.dp)
                                .mochiPrivacy(
                                    hidden = hidden,
                                    style = MochiPrivacyStyle.Particles,
                                    shape = MochiRoundedRectangle(12.dp),
                                    revealOrigin = Offset(132f, 196f),
                                ),
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DemoPhotoOrArtwork(
                                    photo,
                                    Modifier
                                        .size(104.dp)
                                        .clip(MochiRoundedRectangle(16.dp)),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "门禁与网络密钥",
                                        style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold),
                                        color = MochiTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        "密码 2408#，接入码 K9m4-Qp72",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        "¥ 128,450.00",
                                        style = MochiTheme.textStyles.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MochiTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            waveScene.render(0L).close()
            val baseNs = 64_000_000L
            waveFrames += "0ms (Hidden)" to waveScene.render(baseNs)
            hidden = false
            Snapshot.sendApplyNotifications()
            val startNs = baseNs + 16_000_000L
            waveScene.render(startNs).close()
            var elapsed = 16
            val wanted = waveTimesMs.drop(1).toHashSet()
            while (elapsed <= waveTimesMs.last()) {
                val frame = waveScene.render(startNs + elapsed * 1_000_000L)
                if (elapsed in wanted) {
                    waveFrames += "${elapsed}ms" to frame
                } else {
                    frame.close()
                }
                elapsed += 16
            }
            writeGridPng(
                file = File(outDir, "reveal-transition-strip.png"),
                title = "Radial Reveal Wave Intermediate Frames (Origin = Touch Point)",
                cells = waveFrames,
                columns = 3,
                dark = false,
            )
        } finally {
            waveFrames.forEach { it.second.close() }
            waveScene.close()
        }
    }

    private fun renderSingleSecret(secret: String, style: MochiPrivacyStyle, color: Color): IntArray {
        val scene = ImageComposeScene(width = 180, height = 64, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Text(
                            text = secret,
                            color = color,
                            style = MochiTheme.textStyles.headlineSmall,
                            modifier = Modifier
                                .size(72.dp, 24.dp)
                                .mochiPrivacy(hidden = true, style = style),
                        )
                    }
                }
            }
        }
        try {
            scene.render(0L).close()
            scene.render(16_000_000L).use { img ->
                return img.toComposeImageBitmap().toPixelMap().buffer
            }
        } finally {
            scene.close()
        }
    }

    private fun measureParticleFrameDelta(reduceMotion: Boolean): Int {
        val scene = ImageComposeScene(width = 200, height = 80, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Text(
                            text = "机密余额 ¥ 128,450.00",
                            color = MochiTheme.colorScheme.onSurface,
                            modifier = Modifier.mochiPrivacy(hidden = true, style = MochiPrivacyStyle.Particles),
                        )
                    }
                }
            }
        }
        try {
            scene.render(0L).close()
            val f1 = scene.render(32_000_000L)
            val f2 = scene.render(240_000_000L)
            try {
                val p1 = f1.toComposeImageBitmap().toPixelMap()
                val p2 = f2.toComposeImageBitmap().toPixelMap()
                var changed = 0
                for (y in 0 until p1.height) {
                    for (x in 0 until p1.width) {
                        val c1 = p1[x, y]
                        val c2 = p2[x, y]
                        if (abs(c1.red - c2.red) > 0.015f || abs(c1.green - c2.green) > 0.015f || abs(c1.blue - c2.blue) > 0.015f) {
                            changed++
                        }
                    }
                }
                return changed
            } finally {
                f1.close()
                f2.close()
            }
        } finally {
            scene.close()
        }
    }
}

private class MutableWindowInfo(focused: Boolean, override val containerSize: IntSize) : WindowInfo {
    var focused by mutableStateOf(focused)
    override val isWindowFocused: Boolean get() = focused
}

@Composable
private fun PrivacySampleCardContent(photo: ImageBitmap?) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("账户概览", style = ts.navTitle, color = cs.onSurface)
        Box(
            Modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(20.dp))
                .padding(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("可用余额", style = ts.subhead, color = cs.onSurfaceVariant)
                    Text(
                        "¥ 128,450.00",
                        style = ts.headlineSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = cs.primary,
                    )
                }
                DemoPhotoOrArtwork(photo, Modifier.size(56.dp).clip(CircleShape))
            }
        }
    }
}

@Composable
private fun PrivacyShowcaseScene(photo: ImageBitmap?, style: MochiPrivacyStyle, allHidden: Boolean) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val photoShape = MochiRoundedRectangle(26.dp)
    val cardShape = MochiRoundedRectangle(26.dp)

    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            "隐私保护",
            style = ts.largeTitle.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
        )

        MochiPrivacyBox(
            hidden = allHidden,
            style = style,
            shape = photoShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(photoShape),
        ) {
            DemoPhotoOrArtwork(photo, Modifier.fillMaxSize())
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("入户与网络备忘", style = ts.subhead.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                Text("仅自己可见", style = ts.footnote, color = cs.onSurfaceVariant)
            }
            MochiPrivacyBox(
                hidden = allHidden,
                style = style,
                shape = MochiRoundedRectangle(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "门禁密码 2408#，备用钥匙放在入户玄关第二格抽屉；无线网络 Mochi-5G 的接入密钥为 K9m4-Qp72-Vx81。",
                    style = ts.body,
                    color = cs.onSurface,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }

        MochiListSection(header = "账户与联系人") {
            MochiListRow(
                title = "可用余额",
                trailing = {
                    Text(
                        "¥ 128,450.00",
                        style = ts.body.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurface,
                        modifier = Modifier
                            .mochiPrivacy(hidden = allHidden, style = style, shape = MochiRoundedRectangle(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
            MochiListRow(
                title = "动态验证码",
                trailing = {
                    Text(
                        "492 817",
                        style = ts.body.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = cs.primary,
                        modifier = Modifier
                            .mochiPrivacy(hidden = allHidden, style = style, shape = MochiRoundedRectangle(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
            MochiListRow(
                title = "紧急联系人",
                trailing = {
                    Text(
                        "林知夏  138 0013 8420",
                        style = ts.subhead.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier
                            .mochiPrivacy(hidden = allHidden, style = style, shape = MochiRoundedRectangle(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun StyleComparisonTile(photo: ImageBitmap?, style: MochiPrivacyStyle) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MochiPrivacyBox(
            hidden = true,
            style = style,
            shape = MochiRoundedRectangle(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .clip(MochiRoundedRectangle(18.dp)),
        ) {
            DemoPhotoOrArtwork(photo, Modifier.fillMaxSize())
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("动态验证码", style = ts.body, color = cs.onSurface)
            Text(
                "492 817",
                style = ts.body.copy(fontWeight = FontWeight.Bold),
                color = cs.primary,
                modifier = Modifier
                    .mochiPrivacy(hidden = true, style = style, shape = MochiRoundedRectangle(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun DemoPhotoOrArtwork(photo: ImageBitmap?, modifier: Modifier = Modifier) {
    if (photo != null) {
        Image(
            bitmap = photo,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        ColorfulArtworkCanvas(modifier)
    }
}

@Composable
private fun ColorfulArtworkCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF1A56B8), Color(0xFF159A8C), Color(0xFFF27D3B)),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
        drawCircle(
            color = Color(0xFFFF5252),
            radius = size.minDimension * 0.34f,
            center = Offset(size.width * 0.28f, size.height * 0.42f),
        )
        drawCircle(
            color = Color(0xFFFFCA28),
            radius = size.minDimension * 0.26f,
            center = Offset(size.width * 0.68f, size.height * 0.35f),
        )
        drawCircle(
            color = Color(0xFF26C6DA),
            radius = size.minDimension * 0.30f,
            center = Offset(size.width * 0.54f, size.height * 0.74f),
        )
    }
}

private fun savePng(image: SkiaImage, file: File) {
    file.parentFile?.mkdirs()
    val encoded = checkNotNull(image.encodeToData(EncodedImageFormat.PNG, 100))
    file.writeBytes(encoded.bytes)
}

private fun writeLabeledRowPng(file: File, title: String, cells: List<Pair<String, SkiaImage>>, dark: Boolean) {
    writeGridPng(file, title, cells, columns = cells.size, dark = dark)
}

private fun writeGridPng(file: File, title: String, cells: List<Pair<String, SkiaImage>>, columns: Int, dark: Boolean) {
    file.parentFile?.mkdirs()
    val cellW = cells.first().second.width
    val cellH = cells.first().second.height
    val rows = (cells.size + columns - 1) / columns
    val pad = 18
    val gap = 14
    val titleH = 38
    val captionH = 26
    val totalW = pad * 2 + columns * cellW + (columns - 1) * gap
    val totalH = pad * 2 + titleH + rows * (cellH + captionH) + (rows - 1) * gap

    val typeface = FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
        ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
    val titleFont = Font(typeface, 17f)
    val labelFont = Font(typeface, 14f)

    val surface = Surface.makeRasterN32Premul(totalW, totalH)
    try {
        val c = surface.canvas
        c.clear(if (dark) Color(0xFF101014).toArgb() else Color(0xFFE7E8EE).toArgb())
        val textColor = if (dark) Color(0xFFEFEFF5).toArgb() else Color(0xFF1C1C22).toArgb()
        val subColor = if (dark) Color(0xFFA8A8B4).toArgb() else Color(0xFF52525C).toArgb()
        val borderColor = if (dark) Color(0xFF2E2E38).toArgb() else Color(0xFFCCCED8).toArgb()

        SkiaPaint().use { p ->
            p.isAntiAlias = true
            p.color = textColor
            c.drawString(title, pad.toFloat(), (pad + 20).toFloat(), titleFont, p)

            cells.forEachIndexed { idx, (label, img) ->
                val col = idx % columns
                val row = idx / columns
                val x = pad + col * (cellW + gap)
                val y = pad + titleH + row * (cellH + captionH + gap)
                p.color = subColor
                c.drawString(label, x.toFloat(), (y + 17).toFloat(), labelFont, p)
                val imgY = y + captionH
                c.drawImage(img, x.toFloat(), imgY.toFloat())
                p.color = borderColor
                p.setStroke(true)
                p.strokeWidth = 1f
                c.drawRect(SkiaRect.makeXYWH(x.toFloat(), imgY.toFloat(), cellW.toFloat(), cellH.toFloat()), p)
                p.setStroke(false)
            }
        }
        surface.makeImageSnapshot().use { snap ->
            savePng(snap, file)
        }
    } finally {
        titleFont.close()
        labelFont.close()
        surface.close()
    }
}
