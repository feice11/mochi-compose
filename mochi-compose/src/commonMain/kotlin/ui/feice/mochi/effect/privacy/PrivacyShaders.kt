// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.shape.drawG2RoundRect
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.RuntimeBrush
import ui.feice.mochi.utils.canDrawRuntimeShader
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesDirectGl
import ui.feice.mochi.utils.usesGlsl

// 跨平台 AGSL / SkSL / GLSL ES 3.00 共享着色器（仅用单行注释与向量运算以兼容 GlslFragment 转换器）。
internal const val PRIVACY_MASK_AGSL: String = """
uniform shader uPalette;
uniform float2 uSize;
uniform float2 uGrid;
uniform float4 uWave;
uniform float4 uParams;
uniform float4 uSurface;
uniform float4 uAccentA;
uniform float4 uAccentB;
uniform float4 uAccentC;
uniform int uStyle;
uniform int uDark;

float4 privacyHash42(float2 p) {
    float4 p4 = fract(float4(p.xyxy) * float4(0.1031, 0.1030, 0.0973, 0.1099));
    p4 += dot(p4, p4.wzxy + 33.33);
    return fract((p4.xxyz + p4.yzzw) * p4.zywx);
}

float2 privacyRot(float2 v, float c, float s) {
    return float2(v.x * c - v.y * s, v.x * s + v.y * c);
}

float3 samplePaletteSmooth(float2 uv) {
    float2 clamped = clamp(uv, float2(0.0), float2(1.0));
    float2 maxCoord = max(uGrid - float2(0.5), float2(0.5));
    float2 coord = clamp(clamped * uGrid, float2(0.5), maxCoord);
    return float4(uPalette.eval(coord)).rgb;
}

float4 evalParticleLayer(
    float2 p,
    float cell,
    float minRadius,
    float maxRadius,
    float cutoff,
    float timeSec,
    float mask,
    float media,
    float darkFlag
) {
    float2 cellCoord = p / cell;
    float2 id = floor(cellCoord);
    float2 local = fract(cellCoord) - float2(0.5);
    float4 h = privacyHash42(id);
    if (h.w > cutoff) {
        return float4(0.0);
    }
    float2 jitter = (h.xy - float2(0.5)) * 0.64;
    float dist = length(local - jitter) * cell;
    float phase = h.z * 6.2831853 + h.x * 3.1415926;
    float speed = 1.65 + fract(h.w * 7.13) * 2.35;
    float twinkle = 0.5 + 0.5 * sin(timeSec * speed + phase);
    float radius = mix(minRadius, maxRadius, fract(h.x * 3.71 + h.y * 5.17));
    radius *= (0.76 + 0.24 * twinkle) * (0.38 + 0.62 * mask);
    float aa = 0.72;
    float cov = smoothstep(radius + aa, max(radius - aa, 0.0), dist);
    if (cov <= 0.002) {
        return float4(0.0);
    }
    // 粒子颜色按自身晶格中心取样调色板，使整颗圆点色泽纯净，同时在三组谐波强调色之间做柔和多彩分布
    float2 samplePos = (id + float2(0.5) + jitter) * cell;
    float2 sampleUv = samplePos / max(uSize, float2(1.0));
    float2 jitteredUv = sampleUv + (h.yz - float2(0.5)) * (float2(0.45) / max(uGrid, float2(1.0)));
    float3 pal = samplePaletteSmooth(jitteredUv);
    float3 accent12 = mix(uAccentA.rgb, uAccentB.rgb, smoothstep(0.0, 0.62, h.z));
    float3 accent = mix(accent12, uAccentC.rgb, smoothstep(0.48, 1.0, h.z));
    float3 rgb;
    if (media > 0.35) {
        // 照片/深底媒体之上以通透微光亮尘为主（72%），辅以饱和原色亮粒（28%），在浅色与深色主题下都保持明亮干净而不出黑斑
        float3 baseMedia = mix(pal, accent, 0.14);
        float luma = dot(baseMedia, float3(0.2126, 0.7152, 0.0722));
        float sparkSelect = step(0.28, fract(h.x * 5.3 + h.z * 2.9));
        float3 luminous = mix(baseMedia, float3(1.0), 0.56 + 0.24 * twinkle);
        float3 vibrant = clamp(baseMedia * mix(1.12, 0.80, smoothstep(0.68, 0.92, luma)), float3(0.0), float3(1.0));
        rgb = mix(vibrant, luminous, sparkSelect);
    } else {
        // 文字与行内控件：融合低清墨迹色与三组谐波强调色，深浅色下对比清晰且富有柔和色彩层次
        rgb = mix(pal, accent, 0.36 * (0.4 + 0.6 * fract(h.w * 11.3)));
        float shift = (fract(h.x * 9.17) - 0.5) * 0.16 + (darkFlag * 0.06);
        rgb = clamp(rgb + float3(shift), float3(0.0), float3(1.0));
    }
    float alpha = cov * mix(0.38 + 0.58 * twinkle, 0.34 + 0.60 * twinkle, media);
    return float4(rgb * alpha, alpha);
}

half4 main(float2 fragCoord) {
    float mask = 1.0;
    float2 wavePush = float2(0.0);
    if (uWave.z >= 0.0) {
        float2 rel = fragCoord - uWave.xy;
        float dist = length(rel);
        float feather = max(uWave.w, 1.0);
        mask = smoothstep(uWave.z - feather * 0.65, uWave.z + feather * 0.35, dist);
        if (mask <= 0.001) {
            return half4(0.0);
        }
        float pushAmt = (1.0 - mask) * feather * 0.48;
        wavePush = (rel / max(dist, 1.0)) * pushAmt;
    }

    float timeSec = uParams.x;
    float dp = max(uParams.y, 1.0);
    float media = clamp(uParams.z, 0.0, 1.0);
    float cellScale = max(uParams.w, 1.0);
    float darkFlag = uDark != 0 ? 1.0 : 0.0;
    float2 safeSize = max(uSize, float2(1.0));
    float2 uv = clamp(fragCoord / safeSize, float2(0.0), float2(1.0));

    if (uStyle == 1) {
        // 毛玻璃模糊：对低清调色板施加柔和余弦域偏移消除线性格边，再叠合表面柔光与微抖动防色带
        float2 warp = float2(
            sin(uv.y * 5.2 + 0.7),
            cos(uv.x * 5.2 + 1.3)
        ) * (float2(0.18) / max(uGrid, float2(1.0)));
        float3 pal = samplePaletteSmooth(uv + warp);
        float3 frostedText = mix(uSurface.rgb, pal, mix(0.46, 0.54, darkFlag));
        float3 frostedMedia = mix(pal, uSurface.rgb, mix(0.14, 0.18, darkFlag));
        float3 rgb = mix(frostedText, frostedMedia, media);
        float sheen = (1.0 - uv.y * 0.6 - uv.x * 0.4) * mix(0.045, 0.03, darkFlag);
        float dither = (fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715)))) - 0.5) * (1.5 / 255.0);
        rgb = clamp(rgb + float3(sheen + dither), float3(0.0), float3(1.0));
        float a = mix(0.88, 0.98, media) * mask;
        return half4(float4(rgb * a, a));
    }

    if (uStyle == 2) {
        // 马赛克像素化：按近似正方形宏观网格分块，颜色仅取自 <= 8x8 防还原调色板
        float tileTarget = max(13.0 * dp, 8.0);
        float2 mosaicCount = max(floor(safeSize / tileTarget + float2(0.5)), float2(2.0, 1.0));
        float2 tileIdx = floor(clamp(uv * mosaicCount, float2(0.0), mosaicCount - float2(0.001)));
        float2 tileCenterUv = (tileIdx + float2(0.5)) / mosaicCount;
        float3 pal = samplePaletteSmooth(tileCenterUv);
        float4 th = privacyHash42(tileIdx + float2(17.0, 29.0));
        float3 baseTile = mix(
            mix(uSurface.rgb, pal, mix(0.48, 0.56, darkFlag)),
            mix(pal, uSurface.rgb, 0.10),
            media
        );
        float toneDelta = (th.x - 0.5) * 0.07;
        float3 rgb = clamp(baseTile + float3(toneDelta), float3(0.0), float3(1.0));
        // 方格边缘做 0.6px 微柔化避免锯齿刺眼，不透出底层任何信息
        float2 tileLocal = abs(fract(uv * mosaicCount) - float2(0.5)) * (safeSize / mosaicCount);
        float2 halfTile = 0.5 * (safeSize / mosaicCount);
        float edgeDist = min(halfTile.x - tileLocal.x, halfTile.y - tileLocal.y);
        float seam = mix(0.94, 1.0, smoothstep(0.0, max(1.1 * dp, 1.0), edgeDist));
        rgb = mix(uSurface.rgb, rgb, seam);
        float a = mix(0.90, 0.99, media) * mask;
        return half4(float4(rgb * a, a));
    }

    // uStyle == 0: Telegram 风格多彩漂移闪烁点云
    float3 basePal = samplePaletteSmooth(uv);
    float3 washRgb = mix(
        mix(uSurface.rgb, basePal, mix(0.20, 0.26, darkFlag)),
        mix(basePal, uSurface.rgb, mix(0.10, 0.15, darkFlag)),
        media
    );
    // 透明底文本与行内控件仅保留极淡柔雾（不出现灰底方块），照片等不透明媒体铺满柔和调和色底
    float washAlpha = mix(mix(0.04, 0.06, darkFlag), 0.96, media);
    float4 acc = float4(washRgb * washAlpha, washAlpha);

    // 轻微低频旋度场与波纹外推偏移，消除直线机械平移感
    float2 q = fragCoord - wavePush;
    float curlFreq = 0.038 / dp;
    float2 curl = float2(
        sin(q.y * curlFreq + timeSec * 0.82),
        cos(q.x * curlFreq - timeSec * 0.74)
    ) * (1.65 * dp);
    float2 p0 = q + curl + float2(-5.4, -7.1) * (dp * timeSec);
    float4 d0 = evalParticleLayer(p0, 4.1 * dp * cellScale, 0.56 * dp, 0.88 * dp, 0.84, timeSec, mask, media, darkFlag);
    acc = d0 + acc * (1.0 - d0.a);

    float2 p1 = privacyRot(q - curl * 0.8, 0.8290376, 0.5591929) + float2(6.1, -4.6) * (dp * timeSec);
    float4 d1 = evalParticleLayer(p1, 5.6 * dp * cellScale, 0.70 * dp, 1.06 * dp, 0.78, timeSec + 11.7, mask, media, darkFlag);
    acc = d1 + acc * (1.0 - d1.a);

    float2 p2 = privacyRot(q + curl * 0.6, 0.3746066, 0.9271839) + float2(-3.3, 5.4) * (dp * timeSec);
    float4 d2 = evalParticleLayer(p2, 8.2 * dp * cellScale, 0.84 * dp, 1.24 * dp, 0.62, timeSec + 27.3, mask, media, darkFlag);
    acc = d2 + acc * (1.0 - d2.a);

    return half4(acc * mask);
}
"""

/**
 * 着色器渲染封装：缓存 [MochiRuntimeShader] 与 `<= 8×8` 调色板纹理，每帧仅更新浮点 uniform。
 */
internal class PrivacyShaderRenderer {
    private val shader: MochiRuntimeShader? = if (supportsShaders) {
        runCatching { MochiRuntimeShader(PRIVACY_MASK_AGSL) }.getOrNull()
    } else {
        null
    }
    private val paletteTexture = PlatformPaletteTexture()
    private var runtimeBrush: RuntimeBrush? = null
    private var boundGeneration = -1

    fun canUse(scope: DrawScope): Boolean = shader != null &&
        MochiGraphics.shaders &&
        (usesGlsl || (!usesDirectGl && scope.canDrawRuntimeShader()))

    fun draw(
        scope: DrawScope,
        outline: Outline,
        style: MochiPrivacyStyle,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        timeSeconds: Float,
        dpPx: Float,
        cellScale: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
    ): Boolean {
        val program = shader ?: return false
        if (!canUse(scope)) return false

        if (boundGeneration != palette.generation || runtimeBrush == null) {
            if (!paletteTexture.bind(program, palette.cells, palette.cols, palette.rows)) {
                return false
            }
            boundGeneration = palette.generation
            if (runtimeBrush == null) {
                runtimeBrush = RuntimeBrush(program)
            }
        }

        val w = scope.size.width
        val h = scope.size.height
        val styleCode = when (style) {
            MochiPrivacyStyle.Particles -> 0
            MochiPrivacyStyle.Frosted -> 1
            MochiPrivacyStyle.Mosaic -> 2
            MochiPrivacyStyle.Redacted -> return false
        }
        program.setFloatUniform("uSize", w, h)
        program.setFloatUniform("uGrid", palette.cols.toFloat(), palette.rows.toFloat())
        program.setFloatUniform("uWave", waveCenter.x, waveCenter.y, waveRadius, waveFeather)
        program.setFloatUniform("uParams", timeSeconds, dpPx, palette.mediaRatio, cellScale)
        program.setColorFloats("uSurface", theme.surface)
        program.setColorFloats("uAccentA", theme.primary)
        program.setColorFloats("uAccentB", theme.tertiary)
        program.setColorFloats("uAccentC", theme.harmonicAccent)
        program.setIntUniform("uStyle", styleCode)
        program.setIntUniform("uDark", if (theme.isDark) 1 else 0)

        val brush = runtimeBrush?.forBounds(scope, 0f, 0f, w, h) ?: return false
        scope.drawOutline(outline, brush = brush)
        return true
    }

    fun release() {
        runtimeBrush = null
        boundGeneration = -1
        paletteTexture.release()
    }
}

private fun MochiRuntimeShader.setColorFloats(name: String, c: Color) {
    setFloatUniform(name, c.red, c.green, c.blue, c.alpha)
}

/**
 * 无着色器（Android 6–9、图形档位 `Mid`、软件画布或 Robolectric 测试）下的零逐帧对象分配回退绘制器，
 * 同时负责过渡期间（`0 < revealProgress < 1`）对已揭开区域的羽化圆洞裁剪。
 */
internal class PrivacyFallbackPainter {
    private val clipOutlinePath = Path()
    private val tileScratchPath = Path()
    private val layerPaint = Paint()

    // 6 个色相桶 × 2 档明暗闪烁层 = 最多 12 次底层 drawPoints 调用，预分配原生坐标数组实现 0 GC
    private val brightBuckets = Array(PrivacyPalette.BucketCount) { FloatArray(MochiPrivacyDefaults.MaxFallbackParticles * 2) }
    private val brightCounts = IntArray(PrivacyPalette.BucketCount)
    private val softBuckets = Array(PrivacyPalette.BucketCount) { FloatArray(MochiPrivacyDefaults.MaxFallbackParticles * 2) }
    private val softCounts = IntArray(PrivacyPalette.BucketCount)

    /**
     * 过渡中间态（`0 < revealProgress < 1`）绘制底层原内容并按波纹羽化裁剪：
     * 波纹半径 `waveRadius` 之外的原内容被完全擦除为 0 alpha，确保未揭开区域不含任何原文像素。
     */
    fun drawRevealedContentPortion(scope: DrawScope, waveCenter: Offset, waveRadius: Float, waveFeather: Float, drawContent: () -> Unit) {
        if (waveRadius <= 0.5f) return
        val w = scope.size.width
        val h = scope.size.height
        val innerR = (waveRadius - waveFeather).coerceAtLeast(0f)
        val outerR = waveRadius.coerceAtLeast(1f)
        val stopInner = (innerR / outerR).coerceIn(0f, 0.99f)
        val maskBrush = Brush.radialGradient(
            0f to Color.Black,
            stopInner to Color.Black,
            1f to Color.Transparent,
            center = waveCenter,
            radius = outerR,
        )
        scope.drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
            drawContent()
            // 仅在圆外填 0、圆内保留：先用径向渐变加外围清空擦净圆外区域
            scope.drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
            canvas.restore()
        }
    }

    fun drawRedacted(scope: DrawScope, outline: Outline, color: Color, waveCenter: Offset, waveRadius: Float, waveFeather: Float) {
        if (waveRadius < 0f) {
            scope.drawOutline(outline, color = color)
            return
        }
        val w = scope.size.width
        val h = scope.size.height
        val outerR = (waveRadius + waveFeather * 0.35f).coerceAtLeast(1f)
        val innerR = (waveRadius - waveFeather * 0.65f).coerceAtLeast(0f)
        val stopInner = (innerR / outerR).coerceIn(0f, 0.99f)
        val punchBrush = Brush.radialGradient(
            0f to Color.Black,
            stopInner to Color.Black,
            1f to Color.Transparent,
            center = waveCenter,
            radius = outerR,
        )
        scope.drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
            scope.drawOutline(outline, color = color)
            scope.drawCircle(brush = punchBrush, radius = outerR, center = waveCenter, blendMode = BlendMode.DstOut)
            canvas.restore()
        }
    }

    fun drawFallbackMask(
        scope: DrawScope,
        outline: Outline,
        style: MochiPrivacyStyle,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        timeSeconds: Float,
        dpPx: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
    ) {
        if (style == MochiPrivacyStyle.Redacted) {
            drawRedacted(scope, outline, theme.redacted, waveCenter, waveRadius, waveFeather)
            return
        }
        clipOutlinePath.reset()
        clipOutlinePath.addOutline(outline)
        scope.clipPath(clipOutlinePath) {
            when (style) {
                MochiPrivacyStyle.Particles -> drawFallbackParticles(
                    this,
                    palette,
                    theme,
                    timeSeconds,
                    dpPx,
                    waveCenter,
                    waveRadius,
                    waveFeather,
                )

                MochiPrivacyStyle.Frosted -> drawFallbackFrosted(
                    this,
                    palette,
                    theme,
                    dpPx,
                    waveCenter,
                    waveRadius,
                    waveFeather,
                )

                MochiPrivacyStyle.Mosaic -> drawFallbackMosaic(
                    this,
                    palette,
                    theme,
                    dpPx,
                    waveCenter,
                    waveRadius,
                    waveFeather,
                )

                MochiPrivacyStyle.Redacted -> Unit
            }
        }
    }

    private fun waveMaskAt(x: Float, y: Float, waveCenter: Offset, waveRadius: Float, waveFeather: Float): Float {
        if (waveRadius < 0f) return 1f
        val dist = hypot(x - waveCenter.x, y - waveCenter.y)
        return smoothstep(waveRadius - waveFeather * 0.65f, waveRadius + waveFeather * 0.35f, dist)
    }

    private fun drawFallbackParticles(
        scope: DrawScope,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        timeSeconds: Float,
        dpPx: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        if (w < 1f || h < 1f) return
        val media = palette.mediaRatio

        // 底色柔雾层
        if (media > 0.08f) {
            val cols = palette.cols
            val rows = palette.rows
            val cw = w / cols
            val ch = h / rows
            for (gy in 0 until rows) {
                for (gx in 0 until cols) {
                    val cx = (gx + 0.5f) * cw
                    val cy = (gy + 0.5f) * ch
                    val m = waveMaskAt(cx, cy, waveCenter, waveRadius, waveFeather)
                    if (m <= 0.01f) continue
                    val cellColor = Color(palette.cells[gy * cols + gx])
                    val wash = lerpColor(cellColor, theme.surface, if (theme.isDark) 0.16f else 0.12f)
                    scope.drawRect(
                        color = wash.copy(alpha = (0.94f * media * m).coerceIn(0f, 1f)),
                        topLeft = Offset(gx * cw - 0.5f, gy * ch - 0.5f),
                        size = Size(cw + 1f, ch + 1f),
                    )
                }
            }
        } else {
            val veilAlpha = if (theme.isDark) 0.15f else 0.11f
            val baseCell = Color(palette.bucketColors[0])
            val veilColor = lerpColor(theme.surface, baseCell, if (theme.isDark) 0.28f else 0.22f).copy(alpha = veilAlpha)
            if (waveRadius < 0f) {
                scope.drawRect(color = veilColor)
            } else {
                drawRedacted(scope, Outline.Rectangle(Rect(0f, 0f, w, h)), veilColor, waveCenter, waveRadius, waveFeather)
            }
        }

        val areaDp2 = (w / dpPx) * (h / dpPx)
        val count = (areaDp2 / 22f).roundToInt().coerceIn(20, MochiPrivacyDefaults.MaxFallbackParticles)
        brightCounts.fill(0)
        softCounts.fill(0)

        val aspectCols = max(1, sqrt(count.toFloat() * (w / h.coerceAtLeast(1f))).roundToInt())
        val aspectRows = max(1, (count + aspectCols - 1) / aspectCols)
        val stepX = w / aspectCols
        val stepY = h / aspectRows

        var idx = 0
        for (ry in 0 until aspectRows) {
            for (rx in 0 until aspectCols) {
                if (idx >= count) break
                val seed = hashInt(idx * 747796405 + 2891336453.toInt())
                val h1 = ((seed ushr 8) and 0xFF) / 255f
                val h2 = ((seed ushr 16) and 0xFF) / 255f
                val h3 = ((seed ushr 24) and 0xFF) / 255f
                val vx = (h1 - 0.5f) * 11f * dpPx
                val vy = (h2 - 0.5f) * 11f * dpPx
                var px = wrapCoord((rx + 0.18f + h1 * 0.64f) * stepX + vx * timeSeconds, w)
                var py = wrapCoord((ry + 0.18f + h2 * 0.64f) * stepY + vy * timeSeconds, h)

                val m = waveMaskAt(px, py, waveCenter, waveRadius, waveFeather)
                if (m > 0.05f) {
                    if (waveRadius >= 0f && m < 0.99f) {
                        val dx = px - waveCenter.x
                        val dy = py - waveCenter.y
                        val d = hypot(dx, dy).coerceAtLeast(1f)
                        val push = (1f - m) * waveFeather * 0.4f
                        px += (dx / d) * push
                        py += (dy / d) * push
                    }
                    val twinkle = 0.5f + 0.5f * sin(timeSeconds * (1.7f + h3 * 2.2f) + h1 * 6.283185f)
                    val cellX = ((px / w).coerceIn(0f, 0.999f) * palette.cols).toInt()
                    val cellY = ((py / h).coerceIn(0f, 0.999f) * palette.rows).toInt()
                    val bucket =
                        ((cellY * palette.cols + cellX) * PrivacyPalette.BucketCount) / (palette.cols * palette.rows).coerceAtLeast(1)
                    val bIdx = bucket.coerceIn(0, PrivacyPalette.BucketCount - 1)
                    if (twinkle * m >= 0.55f) {
                        val c = brightCounts[bIdx]
                        brightBuckets[bIdx][c * 2] = px
                        brightBuckets[bIdx][c * 2 + 1] = py
                        brightCounts[bIdx] = c + 1
                    } else {
                        val c = softCounts[bIdx]
                        softBuckets[bIdx][c * 2] = px
                        softBuckets[bIdx][c * 2 + 1] = py
                        softCounts[bIdx] = c + 1
                    }
                }
                idx++
            }
        }

        val softDiameter = (1.55f * dpPx).coerceAtLeast(1.5f)
        val brightDiameter = (2.15f * dpPx).coerceAtLeast(2f)
        for (b in 0 until PrivacyPalette.BucketCount) {
            val baseRgb = palette.bucketColors[b] and 0x00FFFFFF
            val softCount = softCounts[b]
            if (softCount > 0) {
                val softArgb = (0x78 shl 24) or baseRgb
                scope.drawRawPointsBatch(softBuckets[b], softCount, softDiameter, softArgb)
            }
            val brightCount = brightCounts[b]
            if (brightCount > 0) {
                val brightColor = if (media > 0.4f) {
                    lerpColor(Color((0xFF shl 24) or baseRgb), Color.White, if (theme.isDark) 0.35f else 0.42f)
                        .copy(alpha = 0.92f)
                        .toArgb()
                } else {
                    (0xE6 shl 24) or baseRgb
                }
                scope.drawRawPointsBatch(brightBuckets[b], brightCount, brightDiameter, brightColor)
            }
        }
    }

    private fun drawFallbackFrosted(
        scope: DrawScope,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        dpPx: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        val subCols = (w / (10f * dpPx).coerceAtLeast(6f)).toInt().coerceIn(2, 16)
        val subRows = (h / (10f * dpPx).coerceAtLeast(6f)).toInt().coerceIn(1, 16)
        val cw = w / subCols
        val ch = h / subRows
        val media = palette.mediaRatio
        for (gy in 0 until subRows) {
            val v = (gy + 0.5f) / subRows
            for (gx in 0 until subCols) {
                val u = (gx + 0.5f) / subCols
                val m = waveMaskAt(u * w, v * h, waveCenter, waveRadius, waveFeather)
                if (m <= 0.01f) continue
                val pal = palette.sampleBilinearColor(u, v)
                val blended = if (media > 0.5f) {
                    lerpColor(pal, theme.surface, if (theme.isDark) 0.18f else 0.14f)
                } else {
                    lerpColor(theme.surface, pal, if (theme.isDark) 0.54f else 0.46f)
                }
                val a = lerpScalar(0.88f, 0.98f, media) * m
                scope.drawRect(
                    color = blended.copy(alpha = a),
                    topLeft = Offset(gx * cw - 0.5f, gy * ch - 0.5f),
                    size = Size(cw + 1f, ch + 1f),
                )
            }
        }
    }

    private fun drawFallbackMosaic(
        scope: DrawScope,
        palette: PrivacyPalette,
        theme: PrivacyThemeColors,
        dpPx: Float,
        waveCenter: Offset,
        waveRadius: Float,
        waveFeather: Float,
    ) {
        val w = scope.size.width
        val h = scope.size.height
        val target = (13f * dpPx).coerceAtLeast(8f)
        val cols = max(2, floor(w / target + 0.5f).toInt())
        val rows = max(1, floor(h / target + 0.5f).toInt())
        val cw = w / cols
        val ch = h / rows
        val media = palette.mediaRatio
        val gap = (0.45f * dpPx).coerceAtMost(min(cw, ch) * 0.12f)
        val corner = (2.2f * dpPx).coerceAtMost(min(cw, ch) * 0.28f)
        scope.drawRect(color = theme.surface.copy(alpha = if (waveRadius < 0f) 0.85f else 0.4f))
        for (gy in 0 until rows) {
            val v = (gy + 0.5f) / rows
            for (gx in 0 until cols) {
                val u = (gx + 0.5f) / cols
                val m = waveMaskAt(u * w, v * h, waveCenter, waveRadius, waveFeather)
                if (m <= 0.01f) continue
                val pal = palette.sampleBilinearColor(u, v)
                val base = if (media > 0.5f) {
                    lerpColor(pal, theme.surface, 0.10f)
                } else {
                    lerpColor(theme.surface, pal, if (theme.isDark) 0.56f else 0.48f)
                }
                val delta = (((hashInt(gy * 131 + gx * 37) ushr 8) and 0xFF) / 255f - 0.5f) * 0.06f
                val tileColor = Color(
                    (base.red + delta).coerceIn(0f, 1f),
                    (base.green + delta).coerceIn(0f, 1f),
                    (base.blue + delta).coerceIn(0f, 1f),
                    (lerpScalar(0.92f, 0.99f, media) * m).coerceIn(0f, 1f),
                )
                val left = gx * cw + gap * 0.5f
                val top = gy * ch + gap * 0.5f
                val tileW = (cw - gap).coerceAtLeast(1f)
                val tileH = (ch - gap).coerceAtLeast(1f)
                scope.drawG2RoundRect(
                    scratch = tileScratchPath,
                    rect = Rect(left, top, left + tileW, top + tileH),
                    radius = corner,
                    color = tileColor,
                )
            }
        }
    }
}

private fun lerpScalar(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

private fun wrapCoord(v: Float, span: Float): Float {
    if (span <= 1f) return 0f
    val m = v % span
    return if (m < 0f) m + span else m
}

private fun hashInt(x: Int): Int {
    var h = x
    h = h xor (h ushr 16)
    h *= -2048144789
    h = h xor (h ushr 13)
    h *= -1028477387
    h = h xor (h ushr 16)
    return h
}
