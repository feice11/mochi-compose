// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 渐进缩略图模糊显影默认参数。 */
public object MochiProgressiveImageDefaults {
    /** 原图刚到达时的最大初始模糊半径。 */
    public val MaxBlur: Dp = 18.dp

    /** 默认显影动画时长（毫秒）。 */
    public const val DurationMillis: Int = 420
}

/**
 * 渐进式图片模糊显影容器：加载期间展示一次性预模糊的极小缩略图（零逐帧 GPU 模糊开销，兼容 API 23+），
 * 高清图就绪后从散焦微放大平滑收敛至清晰原图，稳态自动释放全部离屏图层。
 *
 * @param image 高清目标位图；为 `null` 时处于加载等待态
 * @param modifier 外层修饰符
 * @param thumbnail 极小尺寸缩略图占位；非空时自动烘焙柔和模糊底图
 * @param contentDescription 无障碍描述
 * @param contentScale 图片缩放裁剪方式
 * @param shape 容器 G2 连续圆角裁剪轮廓
 * @param maxBlur 原图显影起点的模糊半径
 * @param skipIfCached 若组件首次挂载时 [image] 已非空，是否跳过动画直接展示清晰原图
 * @param placeholderColor 无缩略图时的兜底占位底色
 * @param revealOverride 可选外部显影进度覆盖（`0f..1f`），用于手势检视或帧采样测试
 */
@Composable
public fun MochiProgressiveImage(
    image: ImageBitmap?,
    modifier: Modifier = Modifier,
    thumbnail: ImageBitmap? = null,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    shape: Shape = MochiRoundedRectangle(20.dp),
    maxBlur: Dp = MochiProgressiveImageDefaults.MaxBlur,
    skipIfCached: Boolean = true,
    placeholderColor: Color = MochiTheme.colorScheme.surfaceContainerHighest,
    revealOverride: (() -> Float)? = null,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val initiallyReady = remember { image != null && skipIfCached }
    var hasSeenNullOrChange by remember { mutableStateOf(!initiallyReady) }
    var previousImage by remember { mutableStateOf(image) }
    var retainedImage by remember { mutableStateOf(image) }
    var switchedFromAnotherBitmap by remember { mutableStateOf(false) }
    if (image !== previousImage) {
        hasSeenNullOrChange = true
        if (image != null && previousImage != null) {
            switchedFromAnotherBitmap = true
        }
        if (image != null) {
            retainedImage = image
        }
        previousImage = image
    }

    val revealAnim = remember { Animatable(if (initiallyReady) 1f else 0f) }
    val blurredThumb = remember(thumbnail) { thumbnail?.let { bakeTinyBlurredThumbnail(it) } }

    LaunchedEffect(image, reduceMotion, revealOverride != null) {
        if (revealOverride != null) return@LaunchedEffect
        if (image == null) {
            hasSeenNullOrChange = true
            if (reduceMotion) {
                revealAnim.snapTo(0f)
            } else if (revealAnim.value > 0.001f) {
                revealAnim.animateTo(0f, tween(200))
            }
            retainedImage = null
            return@LaunchedEffect
        }
        retainedImage = image
        if (!hasSeenNullOrChange || reduceMotion) {
            switchedFromAnotherBitmap = false
            revealAnim.snapTo(1f)
            return@LaunchedEffect
        }
        if (switchedFromAnotherBitmap && revealAnim.value >= 0.95f) {
            switchedFromAnotherBitmap = false
            revealAnim.snapTo(0f)
        } else {
            switchedFromAnotherBitmap = false
        }
        revealAnim.animateTo(1f, ProgressiveRevealSpec)
    }

    fun currentReveal(): Float = (revealOverride?.invoke() ?: revealAnim.value).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(placeholderColor, shape),
    ) {
        val r = currentReveal()
        val activeBitmap = image ?: retainedImage
        if (blurredThumb != null && (activeBitmap == null || r < 0.68f)) {
            Image(
                bitmap = blurredThumb,
                contentDescription = if (activeBitmap == null) contentDescription else null,
                contentScale = contentScale,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (activeBitmap != null) {
            fun activeBlur(): Dp {
                val cur = currentReveal()
                return if (cur >= 0.995f) 0.dp else maxBlur * (1f - cur)
            }
            Image(
                bitmap = activeBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val cur = currentReveal()
                        val a = smoothstep(0f, 0.58f, cur)
                        mochiBlurAlpha(a, activeBlur(), continuous = true)
                        val sc = lerp(1.035f, 1f, cur)
                        scaleX = sc
                        scaleY = sc
                    }
                    .mochiBlur(continuous = true, radius = ::activeBlur),
            )
        }
    }
}

/**
 * 从原图生成极小尺寸（默认长边 `36px`）的模糊缩略图，供 [MochiProgressiveImage] 的 `thumbnail` 参数使用。
 */
public fun ImageBitmap.createMochiBlurThumbnail(maxDimension: Int = 36): ImageBitmap = bakeTinyBlurredThumbnail(this, maxDimension)

/**
 * 将任意缩略图缩小至不超过 [maxDim] 像素并在 CPU 上执行三遍对称盒式模糊（等效高斯核），
 * 总像素不超过 1300，单次耗时 < 0.15ms，且在 Android 6.0+（API 23+）全版本呈现一致的彩色散景底图。
 */
internal fun bakeTinyBlurredThumbnail(source: ImageBitmap, maxDim: Int = 36): ImageBitmap {
    val srcBmp = source.asAndroidBitmap()
    val sw = srcBmp.width.coerceAtLeast(1)
    val sh = srcBmp.height.coerceAtLeast(1)
    val scale = min(1f, maxDim.coerceAtLeast(8).toFloat() / max(sw, sh).toFloat())
    val tw = (sw * scale).roundToInt().coerceAtLeast(4)
    val th = (sh * scale).roundToInt().coerceAtLeast(4)

    val softSrc = if (srcBmp.config == Bitmap.Config.HARDWARE) {
        srcBmp.copy(Bitmap.Config.ARGB_8888, false)
    } else {
        srcBmp
    }
    val scaled = Bitmap.createScaledBitmap(softSrc, tw, th, true)
    if (softSrc !== srcBmp) softSrc.recycle()

    val work = if (scaled.config != Bitmap.Config.ARGB_8888 || !scaled.isMutable) {
        scaled.copy(Bitmap.Config.ARGB_8888, true).also { if (it !== scaled) scaled.recycle() }
    } else {
        scaled
    }
    val pixels = IntArray(tw * th)
    val temp = IntArray(tw * th)
    work.getPixels(pixels, 0, tw, 0, 0, tw, th)
    val radius = max(2, min(tw, th) / 6)
    repeat(3) {
        boxBlurHorizontal(pixels, temp, tw, th, radius)
        boxBlurVertical(temp, pixels, tw, th, radius)
    }
    work.setPixels(pixels, 0, tw, 0, 0, tw, th)
    return work.asImageBitmap()
}

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val div = 2 * r + 1
    for (y in 0 until h) {
        val row = y * w
        var sumA = 0
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (k in -r..r) {
            val c = src[row + k.coerceIn(0, w - 1)]
            sumA += (c ushr 24) and 0xFF
            sumR += (c ushr 16) and 0xFF
            sumG += (c ushr 8) and 0xFF
            sumB += c and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = ((sumA / div) shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
            val removeIdx = (x - r).coerceIn(0, w - 1)
            val addIdx = (x + r + 1).coerceIn(0, w - 1)
            val cOut = src[row + removeIdx]
            val cIn = src[row + addIdx]
            sumA += ((cIn ushr 24) and 0xFF) - ((cOut ushr 24) and 0xFF)
            sumR += ((cIn ushr 16) and 0xFF) - ((cOut ushr 16) and 0xFF)
            sumG += ((cIn ushr 8) and 0xFF) - ((cOut ushr 8) and 0xFF)
            sumB += (cIn and 0xFF) - (cOut and 0xFF)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
    val div = 2 * r + 1
    for (x in 0 until w) {
        var sumA = 0
        var sumR = 0
        var sumG = 0
        var sumB = 0
        for (k in -r..r) {
            val c = src[k.coerceIn(0, h - 1) * w + x]
            sumA += (c ushr 24) and 0xFF
            sumR += (c ushr 16) and 0xFF
            sumG += (c ushr 8) and 0xFF
            sumB += c and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = ((sumA / div) shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
            val removeIdx = (y - r).coerceIn(0, h - 1)
            val addIdx = (y + r + 1).coerceIn(0, h - 1)
            val cOut = src[removeIdx * w + x]
            val cIn = src[addIdx * w + x]
            sumA += ((cIn ushr 24) and 0xFF) - ((cOut ushr 24) and 0xFF)
            sumR += ((cIn ushr 16) and 0xFF) - ((cOut ushr 16) and 0xFF)
            sumG += ((cIn ushr 8) and 0xFF) - ((cOut ushr 8) and 0xFF)
            sumB += (cIn and 0xFF) - (cOut and 0xFF)
        }
    }
}

private val ProgressiveRevealSpec = tween<Float>(
    durationMillis = MochiProgressiveImageDefaults.DurationMillis,
    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
)
