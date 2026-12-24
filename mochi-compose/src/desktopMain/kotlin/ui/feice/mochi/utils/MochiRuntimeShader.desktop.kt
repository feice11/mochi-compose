// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.skiaImageFilter
import androidx.compose.ui.graphics.skiaShader
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import ui.feice.mochi.effect.content.blurSigma
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL

internal actual fun Modifier.systemGestureExclusion(): Modifier = this

internal actual fun DrawScope.canDrawRuntimeShader(): Boolean = true

internal actual class MochiRuntimeShader actual constructor(source: String) {
    private val builder = RuntimeEffect.makeForShader(source).use { RuntimeShaderBuilder(it) }
    private val atlas = if (source == LIQUID_COMBINED_AGSL) LiquidAtlasBounds() else null
    private var snapshot: Shader? = null

    actual val shader: Shader
        get() = snapshot ?: builder.makeShader().asComposeShader().also { snapshot = it }

    actual fun setFloatUniform(name: String, v0: Float) {
        builder.uniform(name, v0)
        atlas?.update1(name, v0)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float) {
        builder.uniform(name, v0, v1)
        atlas?.update2(name, v0, v1)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float) {
        builder.uniform(name, v0, v1, v2)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float, v3: Float) {
        builder.uniform(name, v0, v1, v2, v3)
        snapshot = null
    }

    actual fun setFloatUniform(name: String, vararg values: Float) {
        builder.uniform(name, values)
        atlas?.update(name, values)
        snapshot = null
    }

    actual fun setIntUniform(name: String, value: Int) {
        builder.uniform(name, value)
        snapshot = null
    }

    actual fun setColorUniform(name: String, color: Int) {
        builder.uniform(
            name,
            ((color ushr 16) and 255) / 255f,
            ((color ushr 8) and 255) / 255f,
            (color and 255) / 255f,
            (color ushr 24) / 255f,
        )
        snapshot = null
    }

    actual fun glShader(scope: DrawScope, left: Float, top: Float, right: Float, bottom: Float): Shader? = shader

    actual fun setInputShader(name: String, input: Shader) {
        builder.child(name, input.skiaShader)
        snapshot = null
    }

    actual fun renderEffect(child: String): RenderEffect =
        ImageFilter.makeRuntimeShader(builder, child, atlas?.input()).asComposeRenderEffect()
}

// 面板从底边滑入时，Skia 会按可见输出裁掉输入图集的第二行，玻璃就采到了透明黑。
// 平铺滤镜会请求完整的源矩形。第一块覆盖图集和全部输出，着色器只读这一块；尺寸未变时直接复用同一原生滤镜避免每帧分配。
internal class LiquidAtlasBounds {
    private var width = 0
    private var height = 0
    private var maxLod = 0
    private var finishWidth = 0f
    private var finishHeight = 0f
    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedFilter: ImageFilter? = null

    fun update1(name: String, v0: Float) {
        when (name) {
            "uMaxLod" -> maxLod = v0.toInt()
            "uFinishW" -> finishWidth = v0
            "uFinishH" -> finishHeight = v0
        }
    }

    fun update2(name: String, v0: Float, v1: Float) {
        if (name == "uBackSize") {
            width = v0.toInt()
            height = v1.toInt()
        }
    }

    fun update(name: String, values: FloatArray) {
        when (name) {
            "uBackSize" -> update2(name, values[0], values[1])
            "uMaxLod", "uFinishW", "uFinishH" -> update1(name, values[0])
        }
    }

    fun input(): ImageFilter {
        // 与 LiquidNode.packPyramidAtOrigin 对齐，第二行各级之间留 2px。
        val rowWidth = width - (width shr maxLod) + 2 * (maxLod - 1)
        val w = maxOf(finishWidth, maxOf(width, rowWidth).toFloat())
        val h = maxOf(finishHeight, (height + 2 + (height shr 1)).toFloat())
        val existing = cachedFilter
        if (existing != null && w == cachedW && h == cachedH) {
            return existing
        }
        existing?.close()
        return ImageFilter.makeTile(0f, 0f, w, h, 0f, 0f, w + 1f, h + 1f, null).also {
            cachedW = w
            cachedH = h
            cachedFilter = it
        }
    }
}

private const val SaturatedBlurCacheLimit = 64

private val saturatedBlurCache = object : LinkedHashMap<Long, RenderEffect>(SaturatedBlurCacheLimit, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, RenderEffect>?): Boolean = size > SaturatedBlurCacheLimit
}

internal actual fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float, mirror: Boolean): RenderEffect {
    val qx = (radiusX.coerceAtLeast(0f) * 20f).roundToInt().coerceIn(0, 0xFFFFF)
    val qy = (radiusY.coerceAtLeast(0f) * 20f).roundToInt().coerceIn(0, 0xFFFFF)
    val qs = (saturation.coerceAtLeast(0f) * 100f).roundToInt().coerceIn(0, 0x7FFF)
    val key = (qx.toLong() shl 36) or (qy.toLong() shl 16) or (if (mirror) 0x8000L else 0L) or qs.toLong()
    synchronized(saturatedBlurCache) {
        saturatedBlurCache[key]?.let { return it }
    }
    val rx = qx / 20f
    val ry = qy / 20f
    val sat = qs / 100f
    val blur = ImageFilter.makeBlur(blurSigma(rx), blurSigma(ry), if (mirror) FilterTileMode.MIRROR else FilterTileMode.CLAMP)
    val effect = if (qs == 100) {
        blur.use { it.asComposeRenderEffect() }
    } else {
        val colors = androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(sat) }
        blur.use {
            ColorFilter.makeMatrix(ColorMatrix(colors.values)).use { filter ->
                ImageFilter.makeColorFilter(filter, it, null).asComposeRenderEffect()
            }
        }
    }
    synchronized(saturatedBlurCache) {
        saturatedBlurCache[key] = effect
    }
    return effect
}

internal actual fun chainRenderEffect(outer: RenderEffect, inner: RenderEffect): RenderEffect =
    ImageFilter.makeCompose(outer.skiaImageFilter, inner.skiaImageFilter).asComposeRenderEffect()

internal actual val legacyFrostedGlass: Boolean = false
internal actual val glFrostedBlur: Boolean = false
internal actual val usesGlsl: Boolean = false
internal actual val usesDirectGl: Boolean = false
internal actual val needsGlBlur: Boolean = false
internal actual val bakesOffscreenSnapshots: Boolean = true
internal actual fun glBlurEffect(radiusX: Float, radiusY: Float, tileMode: TileMode, saturation: Float): RenderEffect =
    error("Desktop uses Skia filters")

internal actual fun DrawScope.snapshotBlurSource(layer: GraphicsLayer, radius: Float, generation: Int): ImageBitmap? = null

internal actual fun DrawScope.drawFilteredLayer(layer: GraphicsLayer, effect: RenderEffect?) {
    layer.renderEffect = effect
    drawLayer(layer)
}

internal actual fun DrawScope.drawGlGlass(
    layer: GraphicsLayer,
    shader: MochiRuntimeShader,
    width: Int,
    height: Int,
    generation: Int,
    blurRadius: Float,
): Boolean = error("Desktop uses Skia filters")

internal actual class PlatformBackdropRaster actual constructor() {
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private val drawScope = CanvasDrawScope()
    private var snapshot: SkiaImage? = null

    actual fun record(scope: DrawScope, layer: GraphicsLayer, width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        val allocW = (width + 31) and 31.inv()
        val allocH = (height + 31) and 31.inv()
        var target = surface
        if (target == null || surfaceWidth < width || surfaceHeight < height || surfaceWidth > allocW + 64 || surfaceHeight > allocH + 64) {
            target?.close()
            target = OffscreenSurfaces.make(allocW, allocH)
            surface = target
            surfaceWidth = allocW
            surfaceHeight = allocH
        }
        val skiaCanvas = target.canvas
        skiaCanvas.save()
        skiaCanvas.clipRect(Rect.makeWH(width.toFloat(), height.toFloat()))
        skiaCanvas.clear(0)
        drawScope.draw(
            density = scope,
            layoutDirection = scope.layoutDirection,
            canvas = skiaCanvas.asComposeCanvas(),
            size = Size(width.toFloat(), height.toFloat()),
        ) {
            drawLayer(layer)
        }
        skiaCanvas.restore()
        val next = if (surfaceWidth == width && surfaceHeight == height) {
            target.makeImageSnapshot()
        } else {
            target.makeImageSnapshot(IRect.makeXYWH(0, 0, width, height)) ?: return false
        }
        snapshot?.close()
        snapshot = next
        return true
    }

    actual fun draw(scope: DrawScope, width: Float, height: Float): Boolean {
        val img = snapshot ?: return false
        scope.drawContext.canvas.skiaCanvas.drawImage(img, 0f, 0f)
        return true
    }

    actual fun release() {
        snapshot?.close()
        snapshot = null
        surface?.close()
        surface = null
        surfaceWidth = 0
        surfaceHeight = 0
    }
}

private val sharedDownRuntimeEffect: RuntimeEffect by lazy(LazyThreadSafetyMode.PUBLICATION) {
    RuntimeEffect.makeForShader(LIQUID_DOWN_AGSL)
}

internal actual class PlatformPyramidBaker actual constructor() {
    private var atlasSurface: Surface? = null
    private var atlasSurfaceW = 0
    private var atlasSurfaceH = 0
    private var halfSurface: Surface? = null
    private var halfSurfaceW = 0
    private var halfSurfaceH = 0
    private val drawScope = CanvasDrawScope()
    private var downBuilder: RuntimeShaderBuilder? = null
    private var srcPaint: Paint? = null
    private var shaderPaint: Paint? = null
    private var atlasSnapshot: SkiaImage? = null

    actual fun bake(
        density: Density,
        layoutDirection: LayoutDirection,
        l0: GraphicsLayer,
        bw: Int,
        bh: Int,
        validW: Float,
        validH: Float,
        maxLod: Int,
        atlasW: Int,
        atlasH: Int,
    ): Boolean {
        if (bw <= 0 || bh <= 0 || atlasW <= 0 || atlasH <= 0) return false
        var atlas = atlasSurface
        if (atlas == null || atlasSurfaceW != atlasW || atlasSurfaceH != atlasH) {
            atlas?.close()
            atlas = OffscreenSurfaces.make(atlasW, atlasH)
            atlasSurface = atlas
            atlasSurfaceW = atlasW
            atlasSurfaceH = atlasH
        }
        val atlasCanvas = atlas.canvas
        atlasCanvas.clear(0)
        drawScope.draw(
            density = density,
            layoutDirection = layoutDirection,
            canvas = atlasCanvas.asComposeCanvas(),
            size = Size(bw.toFloat(), bh.toFloat()),
        ) {
            drawLayer(l0)
        }

        if (maxLod >= 1) {
            val reqHalfW = (bw shr 1).coerceAtLeast(1)
            val reqHalfH = (bh shr 1).coerceAtLeast(1)
            var half = halfSurface
            if (half == null || halfSurfaceW < reqHalfW || halfSurfaceH < reqHalfH) {
                half?.close()
                half = OffscreenSurfaces.make(reqHalfW, reqHalfH)
                halfSurface = half
                halfSurfaceW = reqHalfW
                halfSurfaceH = reqHalfH
            }
            val halfCanvas = half.canvas
            val builder = downBuilder ?: RuntimeShaderBuilder(sharedDownRuntimeEffect).also { downBuilder = it }
            val copyPaint = srcPaint ?: Paint().apply { blendMode = BlendMode.SRC }.also { srcPaint = it }
            val downPaint = shaderPaint ?: Paint().apply { blendMode = BlendMode.SRC }.also { shaderPaint = it }

            var prevImg = atlas.makeImageSnapshot(IRect.makeXYWH(0, 0, bw, bh))
            var x = 0
            val rowY = bh + 2
            for (i in 1..maxLod) {
                val curPrev = prevImg ?: break
                val lw = bw shr i
                val lh = bh shr i
                if (lw < 1 || lh < 1) break
                halfCanvas.drawImageRect(
                    curPrev,
                    Rect.makeWH(curPrev.width.toFloat(), curPrev.height.toFloat()),
                    Rect.makeWH(lw.toFloat(), lh.toFloat()),
                    SamplingMode.LINEAR,
                    copyPaint,
                    true,
                )
                curPrev.close()
                prevImg = null

                val halfSnap = half.makeImageSnapshot(IRect.makeXYWH(0, 0, lw, lh)) ?: break
                val childShader = halfSnap.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.DEFAULT, null)
                val vx = if (i == 1 && validW < bw) max(0.5f, floor(validW * 0.5f) - 0.5f) else max(0.5f, lw - 0.5f)
                val vy = if (i == 1 && validH < bh) max(0.5f, floor(validH * 0.5f) - 0.5f) else max(0.5f, lh - 0.5f)
                builder.child("content", childShader)
                builder.uniform("uValid", vx, vy)
                val downShader = builder.makeShader()
                downPaint.shader = downShader
                atlasCanvas.save()
                atlasCanvas.translate(x.toFloat(), rowY.toFloat())
                atlasCanvas.drawRect(Rect.makeWH(lw.toFloat(), lh.toFloat()), downPaint)
                atlasCanvas.restore()
                downPaint.shader = null
                downShader.close()
                childShader.close()
                halfSnap.close()

                prevImg = atlas.makeImageSnapshot(IRect.makeXYWH(x, rowY, lw, lh))
                x += lw + 2
            }
            prevImg?.close()
        }

        val next = atlas.makeImageSnapshot()
        atlasSnapshot?.close()
        atlasSnapshot = next
        return true
    }

    actual fun draw(scope: DrawScope): Boolean {
        val img = atlasSnapshot ?: return false
        scope.drawContext.canvas.skiaCanvas.drawImage(img, 0f, 0f)
        return true
    }

    actual fun drawCropped(scope: DrawScope, fullW: Int, fullH: Int, bw: Int, bh: Int, maxLod: Int, cropX0: Int, cropY0: Int): Boolean {
        val img = atlasSnapshot ?: return false
        val copyPaint = srcPaint ?: Paint().apply { blendMode = BlendMode.SRC }.also { srcPaint = it }
        val skiaCanvas = scope.drawContext.canvas.skiaCanvas
        skiaCanvas.drawImageRect(
            img,
            Rect.makeXYWH(cropX0.toFloat(), cropY0.toFloat(), bw.toFloat(), bh.toFloat()),
            Rect.makeXYWH(0f, 0f, bw.toFloat(), bh.toFloat()),
            SamplingMode.DEFAULT,
            copyPaint,
            true,
        )
        var srcX = 0
        var dstX = 0
        val srcRowY = fullH + 2
        val dstRowY = bh + 2
        for (i in 1..maxLod) {
            val fullLw = fullW shr i
            val lw = bw shr i
            val lh = bh shr i
            if (fullLw < 1 || lw < 1 || lh < 1) break
            skiaCanvas.drawImageRect(
                img,
                Rect.makeXYWH((srcX + (cropX0 shr i)).toFloat(), (srcRowY + (cropY0 shr i)).toFloat(), lw.toFloat(), lh.toFloat()),
                Rect.makeXYWH(dstX.toFloat(), dstRowY.toFloat(), lw.toFloat(), lh.toFloat()),
                SamplingMode.DEFAULT,
                copyPaint,
                true,
            )
            srcX += fullLw + 2
            dstX += lw + 2
        }
        return true
    }

    actual fun release() {
        atlasSnapshot?.close()
        atlasSnapshot = null
        shaderPaint?.shader = null
        shaderPaint?.close()
        shaderPaint = null
        srcPaint?.close()
        srcPaint = null
        downBuilder?.close()
        downBuilder = null
        halfSurface?.close()
        halfSurface = null
        halfSurfaceW = 0
        halfSurfaceH = 0
        atlasSurface?.close()
        atlasSurface = null
        atlasSurfaceW = 0
        atlasSurfaceH = 0
    }
}
