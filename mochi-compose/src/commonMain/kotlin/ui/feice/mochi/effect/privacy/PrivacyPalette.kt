// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.theme.MochiColorScheme

/**
 * 从 [MochiColorScheme] 提取的隐私调色快照，用于调和低清采样色块并在主题切换时触发重算。
 */
@Immutable
internal data class PrivacyThemeColors(
    val isDark: Boolean,
    val surface: Color,
    val onSurface: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val harmonicAccent: Color,
    val redacted: Color,
) {
    companion object {
        fun from(cs: MochiColorScheme): PrivacyThemeColors {
            val redactedTint = cs.secondaryContainer.copy(alpha = if (cs.isDark) 0.42f else 0.55f)
            // 由 primary 与 tertiary 旋转色相通道派生第三谐波强调色，使单色文字在任意主题下都能呈现柔和协调的多彩点云
            val rotated = Color(
                red = (cs.primary.blue * 0.58f + cs.tertiary.red * 0.42f).coerceIn(0f, 1f),
                green = (cs.primary.red * 0.52f + cs.tertiary.green * 0.48f).coerceIn(0f, 1f),
                blue = (cs.primary.green * 0.58f + cs.tertiary.blue * 0.42f).coerceIn(0f, 1f),
                alpha = 1f,
            )
            val targetBase = if (cs.isDark) Color(0xFFE8DEF8) else Color(0xFF5B5F97)
            val harmonic = Color(
                red = rotated.red * 0.55f + targetBase.red * 0.45f,
                green = rotated.green * 0.55f + targetBase.green * 0.45f,
                blue = rotated.blue * 0.55f + targetBase.blue * 0.45f,
                alpha = 1f,
            )
            return PrivacyThemeColors(
                isDark = cs.isDark,
                surface = cs.surfaceContainerHighest,
                onSurface = cs.onSurface,
                primary = cs.primary,
                secondary = cs.secondary,
                tertiary = cs.tertiary,
                harmonicAccent = harmonic,
                redacted = redactedTint.compositeOver(cs.surfaceContainerHighest),
            )
        }
    }
}

/**
 * 最高 `8×8` 的防还原调和调色板。
 *
 * 采样管线将离屏缩略图聚合为不小于 `MinSampleCellSize` 的宏观网格，分离整体不透明覆盖率与前景墨迹均色，
 * 再做一次跨格邻域平滑并与主题强调色调和，彻底抹除字形轮廓、行长空隙与高频边缘。
 */
internal class PrivacyPalette {
    var cols: Int = 1
        private set
    var rows: Int = 1
        private set

    /** 0 = 透明底文字/行内控件，1 = 照片或铺满底色的媒体块（由整块平均覆盖率平滑映射，不暴露逐格字长）。 */
    var mediaRatio: Float = 0f
        private set

    /** 长度至少为 `cols * rows` 的不透明 ARGB 调和色块（alpha 固定 0xFF 以便着色器双线性插值）。 */
    val cells: IntArray = IntArray(MochiPrivacyDefaults.MaxSampleGrid * MochiPrivacyDefaults.MaxSampleGrid)

    /** 供 Canvas 批量回退路径直接读取的 6 档代表色（不透明 ARGB）。 */
    val bucketColors: IntArray = IntArray(BucketCount)

    var generation: Int = 0
        private set

    private val rawR = FloatArray(MaxCells)
    private val rawG = FloatArray(MaxCells)
    private val rawB = FloatArray(MaxCells)
    private val rawCov = FloatArray(MaxCells)
    private val smoothR = FloatArray(MaxCells)
    private val smoothG = FloatArray(MaxCells)
    private val smoothB = FloatArray(MaxCells)

    fun computeGridSize(widthPx: Float, heightPx: Float, minCellPx: Float): Pair<Int, Int> {
        val safeCell = minCellPx.coerceAtLeast(8f)
        val c = (widthPx / safeCell).toInt().coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        val r = (heightPx / safeCell).toInt().coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        return c to r
    }

    /** 无离屏像素可读时（例如首帧硬件位图异步回读前），用主题色构建和谐的多彩调色板。 */
    fun buildThemeFallback(targetCols: Int, targetRows: Int, theme: PrivacyThemeColors) {
        cols = targetCols.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        rows = targetRows.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        mediaRatio = 0f
        val count = cols * rows
        for (y in 0 until rows) {
            val yf = if (rows > 1) y.toFloat() / (rows - 1) else 0.5f
            for (x in 0 until cols) {
                val xf = if (cols > 1) x.toFloat() / (cols - 1) else 0.5f
                val idx = y * cols + x
                val baseR = theme.onSurface.red
                val baseG = theme.onSurface.green
                val baseB = theme.onSurface.blue
                cells[idx] = harmonizeCell(baseR, baseG, baseB, xf, yf, 0f, theme)
            }
        }
        if (count > 0) rebuildBuckets(count)
        generation++
    }

    /**
     * 从 `sampleW × sampleH`（`<= 32×32`）离屏缩略图像素聚合出 `targetCols × targetRows`（`<= 8×8`）调和色块。
     */
    fun updateFromSample(pixels: IntArray, sampleW: Int, sampleH: Int, targetCols: Int, targetRows: Int, theme: PrivacyThemeColors) {
        if (sampleW <= 0 || sampleH <= 0) {
            buildThemeFallback(targetCols, targetRows, theme)
            return
        }
        val c = targetCols.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        val r = targetRows.coerceIn(1, MochiPrivacyDefaults.MaxSampleGrid)
        cols = c
        rows = r

        var totalAlphaSum = 0f
        var totalWeightR = 0f
        var totalWeightG = 0f
        var totalWeightB = 0f
        val totalSamplePixels = (sampleW * sampleH).coerceAtLeast(1)

        for (gy in 0 until r) {
            val y0 = (gy * sampleH) / r
            val y1 = max(y0 + 1, ((gy + 1) * sampleH) / r).coerceAtMost(sampleH)
            for (gx in 0 until c) {
                val x0 = (gx * sampleW) / c
                val x1 = max(x0 + 1, ((gx + 1) * sampleW) / c).coerceAtMost(sampleW)
                var sumA = 0f
                var sumR = 0f
                var sumG = 0f
                var sumB = 0f
                var cellPixels = 0
                for (sy in y0 until y1) {
                    val rowOff = sy * sampleW
                    for (sx in x0 until x1) {
                        val argb = pixels[rowOff + sx]
                        val a = ((argb ushr 24) and 0xFF) / 255f
                        val pr = ((argb ushr 16) and 0xFF) / 255f
                        val pg = ((argb ushr 8) and 0xFF) / 255f
                        val pb = (argb and 0xFF) / 255f
                        // readPixels / getPixels 返回非预乘 ARGB，按 alpha 加权提取真实前景墨迹色
                        sumA += a
                        sumR += pr * a
                        sumG += pg * a
                        sumB += pb * a
                        cellPixels++
                    }
                }
                val idx = gy * c + gx
                val cov = if (cellPixels > 0) (sumA / cellPixels).coerceIn(0f, 1f) else 0f
                rawCov[idx] = cov
                if (sumA > 0.02f) {
                    rawR[idx] = (sumR / sumA).coerceIn(0f, 1f)
                    rawG[idx] = (sumG / sumA).coerceIn(0f, 1f)
                    rawB[idx] = (sumB / sumA).coerceIn(0f, 1f)
                } else {
                    rawR[idx] = -1f
                }
                totalAlphaSum += sumA
                totalWeightR += sumR
                totalWeightG += sumG
                totalWeightB += sumB
            }
        }

        val meanCov = (totalAlphaSum / totalSamplePixels).coerceIn(0f, 1f)
        // 整块高覆盖率（如照片、海报）平滑切换为媒体底色洗染模式；普通文本与行内控件保持轻盈无重底框
        mediaRatio = smoothstep01((meanCov - 0.44f) / 0.28f)

        val fallbackR = if (totalAlphaSum > 0.05f) (totalWeightR / totalAlphaSum).coerceIn(0f, 1f) else theme.onSurface.red
        val fallbackG = if (totalAlphaSum > 0.05f) (totalWeightG / totalAlphaSum).coerceIn(0f, 1f) else theme.onSurface.green
        val fallbackB = if (totalAlphaSum > 0.05f) (totalWeightB / totalAlphaSum).coerceIn(0f, 1f) else theme.onSurface.blue

        for (i in 0 until c * r) {
            if (rawR[i] < 0f) {
                // 空白格（如短文本尾端空白）填充整块平均前景色，避免粒子颜色断层暴露字长
                rawR[i] = fallbackR
                rawG[i] = fallbackG
                rawB[i] = fallbackB
            }
        }

        // 3×3 邻域平滑消除单格跳变，使跨区过渡柔和自然
        for (gy in 0 until r) {
            for (gx in 0 until c) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var sw = 0f
                for (dy in -1..1) {
                    val ny = (gy + dy).coerceIn(0, r - 1)
                    for (dx in -1..1) {
                        val nx = (gx + dx).coerceIn(0, c - 1)
                        val w = if (dx == 0 && dy == 0) {
                            4f
                        } else if (dx == 0 || dy == 0) {
                            2f
                        } else {
                            1f
                        }
                        val nIdx = ny * c + nx
                        sr += rawR[nIdx] * w
                        sg += rawG[nIdx] * w
                        sb += rawB[nIdx] * w
                        sw += w
                    }
                }
                val idx = gy * c + gx
                smoothR[idx] = sr / sw
                smoothG[idx] = sg / sw
                smoothB[idx] = sb / sw
            }
        }

        for (gy in 0 until r) {
            val yf = if (r > 1) gy.toFloat() / (r - 1) else 0.5f
            for (gx in 0 until c) {
                val xf = if (c > 1) gx.toFloat() / (c - 1) else 0.5f
                val idx = gy * c + gx
                cells[idx] = harmonizeCell(smoothR[idx], smoothG[idx], smoothB[idx], xf, yf, mediaRatio, theme)
            }
        }
        rebuildBuckets(c * r)
        generation++
    }

    private fun harmonizeCell(rIn: Float, gIn: Float, bIn: Float, xf: Float, yf: Float, media: Float, theme: PrivacyThemeColors): Int {
        var r = rIn
        var g = gIn
        var b = bIn

        // 按空间位置平滑混入主题主/次/第三色：纯黑白文字自动获得和谐多彩的微色调，高饱和图片则保留自身主色相
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val sat = (maxC - minC).coerceIn(0f, 1f)

        val wPrimary = (1f - xf) * 0.72f + (1f - yf) * 0.28f
        val wTertiary = xf * 0.72f + (1f - yf) * 0.28f
        val wHarmonic = 0.25f + yf * 0.55f
        val wSum = wPrimary + wTertiary + wHarmonic
        val accentR = (theme.primary.red * wPrimary + theme.tertiary.red * wTertiary + theme.harmonicAccent.red * wHarmonic) / wSum
        val accentG = (theme.primary.green * wPrimary + theme.tertiary.green * wTertiary + theme.harmonicAccent.green * wHarmonic) / wSum
        val accentB = (theme.primary.blue * wPrimary + theme.tertiary.blue * wTertiary + theme.harmonicAccent.blue * wHarmonic) / wSum

        // 低饱和度内容（普通深灰/白字）注入约 52% 主题多色调和，高饱和度照片仅轻混 12% 保留原图丰富色彩
        val themeBlend = lerpF(0.52f, 0.12f, smoothstep01(sat / 0.42f)) * lerpF(1f, 0.65f, media)
        r = lerpF(r, accentR, themeBlend)
        g = lerpF(g, accentG, themeBlend)
        b = lerpF(b, accentB, themeBlend)

        // 控制深浅色模式下的亮度区间，保证浅色底清晰不发黑、深色底通透不过曝
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val minLuma: Float
        val maxLuma: Float
        if (theme.isDark) {
            minLuma = lerpF(0.50f, 0.20f, media)
            maxLuma = lerpF(0.82f, 0.84f, media)
        } else {
            minLuma = lerpF(0.34f, 0.18f, media)
            maxLuma = lerpF(0.66f, 0.84f, media)
        }
        if (luma < minLuma) {
            val lift = ((minLuma - luma) / (1f - luma).coerceAtLeast(0.05f)).coerceIn(0f, 0.78f)
            val targetR = lerpF(accentR, 1f, if (theme.isDark) 0.45f else 0.25f)
            val targetG = lerpF(accentG, 1f, if (theme.isDark) 0.45f else 0.25f)
            val targetB = lerpF(accentB, 1f, if (theme.isDark) 0.45f else 0.25f)
            r = lerpF(r, targetR, lift)
            g = lerpF(g, targetG, lift)
            b = lerpF(b, targetB, lift)
        } else if (luma > maxLuma) {
            val scale = (maxLuma / luma.coerceAtLeast(0.01f)).coerceIn(0.35f, 1f)
            r *= scale
            g *= scale
            b *= scale
        }

        // 颜色量化到 32 级色阶进一步切断微弱像素差分信道
        val qr = ((r.coerceIn(0f, 1f) * 31f).roundToInt() * 255) / 31
        val qg = ((g.coerceIn(0f, 1f) * 31f).roundToInt() * 255) / 31
        val qb = ((b.coerceIn(0f, 1f) * 31f).roundToInt() * 255) / 31
        return (0xFF shl 24) or (qr shl 16) or (qg shl 8) or qb
    }

    private fun rebuildBuckets(cellCount: Int) {
        if (cellCount <= 0) return
        for (b in 0 until BucketCount) {
            val cellIdx = ((b * cellCount) / BucketCount).coerceIn(0, cellCount - 1)
            bucketColors[b] = cells[cellIdx]
        }
    }

    fun sampleBilinearColor(u: Float, v: Float): Color {
        val c = cols
        val r = rows
        val gx = (u.coerceIn(0f, 1f) * c - 0.5f).coerceIn(0f, (c - 1).toFloat())
        val gy = (v.coerceIn(0f, 1f) * r - 0.5f).coerceIn(0f, (r - 1).toFloat())
        val x0 = gx.toInt().coerceIn(0, c - 1)
        val y0 = gy.toInt().coerceIn(0, r - 1)
        val x1 = (x0 + 1).coerceAtMost(c - 1)
        val y1 = (y0 + 1).coerceAtMost(r - 1)
        val tx = gx - x0
        val ty = gy - y0

        val c00 = cells[y0 * c + x0]
        val c10 = cells[y0 * c + x1]
        val c01 = cells[y1 * c + x0]
        val c11 = cells[y1 * c + x1]

        val topR = lerpF(((c00 ushr 16) and 0xFF) / 255f, ((c10 ushr 16) and 0xFF) / 255f, tx)
        val topG = lerpF(((c00 ushr 8) and 0xFF) / 255f, ((c10 ushr 8) and 0xFF) / 255f, tx)
        val topB = lerpF((c00 and 0xFF) / 255f, (c10 and 0xFF) / 255f, tx)

        val botR = lerpF(((c01 ushr 16) and 0xFF) / 255f, ((c11 ushr 16) and 0xFF) / 255f, tx)
        val botG = lerpF(((c01 ushr 8) and 0xFF) / 255f, ((c11 ushr 8) and 0xFF) / 255f, tx)
        val botB = lerpF((c01 and 0xFF) / 255f, (c11 and 0xFF) / 255f, tx)

        return Color(lerpF(topR, botR, ty), lerpF(topG, botG, ty), lerpF(topB, botB, ty), 1f)
    }

    fun redactedArgb(theme: PrivacyThemeColors): Int = theme.redacted.toArgb()

    companion object {
        const val SampleMaxDim: Int = 32
        const val BucketCount: Int = 6
        private const val MaxCells: Int = MochiPrivacyDefaults.MaxSampleGrid * MochiPrivacyDefaults.MaxSampleGrid
    }
}

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun smoothstep01(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
