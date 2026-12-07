// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.mask

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.MochiLayerBackdrop
import ui.feice.mochi.effect.glass.ScrollEdgeBlurHost
import ui.feice.mochi.effect.glass.ScrollEdgeBlurHostKey
import ui.feice.mochi.effect.glass.engine.SharedLiquidShaders
import ui.feice.mochi.navigation.LocalMochiFloatingTopBarControls
import ui.feice.mochi.theme.LocalMochiMaterials
import ui.feice.mochi.theme.MochiTopBarStyle

/**
 * 顶栏下方的滚动边缘模糊，加在滚动容器上：
 * - 均匀毛玻璃（[MochiTopBarStyle.Frosted]）在 Android 12+ 使用降采样 [RenderEffect]（[Shader.TileMode.CLAMP]）与恒定半径平滑淡入；
 * - 渐变模糊（[MochiTopBarStyle.GradientBlur]）在 Android 13+ 走 [ProgressivePyramid]，Android 12 走平滑渐变遮罩混合；
 * - 主题为 `null` 或 Android 12 以下时原样绘制。
 */
public fun Modifier.mochiScrollEdgeBlur(top: Dp, alpha: () -> Float = { 1f }): Modifier =
    this then ScrollEdgeBlurElement(top, null, alpha, backdrop = null)

/** 绘制阶段读取像素高度的滚动边缘模糊。 */
internal fun Modifier.mochiScrollEdgeBlur(linePx: () -> Float, progress: () -> Float = { 1f }): Modifier =
    this then ScrollEdgeBlurElement(Dp.Unspecified, linePx, progress, backdrop = null)

/** 融合滚动边缘模糊与玻璃背景来源：单次顶带录制同时供给边缘模糊与 [MochiLayerBackdrop]。 */
internal fun Modifier.mochiScrollEdgeBlurSource(top: Dp, alpha: () -> Float = { 1f }, backdrop: MochiBackdrop? = null): Modifier =
    (if (backdrop == null) this else this.graphicsLayer()) then
        ScrollEdgeBlurElement(top, null, alpha, backdrop)

/** 像素高度版的融合滚动边缘模糊与玻璃背景来源。 */
internal fun Modifier.mochiScrollEdgeBlurSource(
    linePx: () -> Float,
    progress: () -> Float = { 1f },
    backdrop: MochiBackdrop? = null,
): Modifier = (if (backdrop == null) this else this.graphicsLayer()) then
    ScrollEdgeBlurElement(Dp.Unspecified, linePx, progress, backdrop)

private data class ScrollEdgeBlurElement(val top: Dp, val linePx: (() -> Float)?, val alpha: () -> Float, val backdrop: MochiBackdrop?) :
    ModifierNodeElement<ScrollEdgeBlurNode>() {
    override fun create(): ScrollEdgeBlurNode = ScrollEdgeBlurNode(top, linePx, alpha, backdrop)

    override fun update(node: ScrollEdgeBlurNode) {
        val backdropChanged = node.explicitBackdrop !== backdrop
        val paramsChanged = node.top != top || node.linePx != linePx || node.alpha != alpha
        if (backdropChanged) {
            node.detachExplicitBackdrop()
            node.explicitBackdrop = backdrop
        }
        node.top = top
        node.linePx = linePx
        node.alpha = alpha
        if (backdropChanged) {
            node.syncCoordinatesToBackdrop()
        }
        if (backdropChanged || paramsChanged) {
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = if (backdrop == null) "mochiScrollEdgeBlur" else "mochiScrollEdgeBlurSource"
    }
}

private class ScrollEdgeBlurNode(var top: Dp, var linePx: (() -> Float)?, var alpha: () -> Float, var explicitBackdrop: MochiBackdrop?) :
    Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode,
    ScrollEdgeBlurHost {
    override val traverseKey: Any get() = ScrollEdgeBlurHostKey

    private var rawStripLayer: GraphicsLayer? = null
    private var frostedMidLayer: GraphicsLayer? = null
    private var frostedBlurLayer: GraphicsLayer? = null
    private var fadeSharpLayer: GraphicsLayer? = null
    private var fadeBlurLayer: GraphicsLayer? = null
    private var fadeCompLayer: GraphicsLayer? = null
    private var frostedEffectCache: androidx.compose.ui.graphics.RenderEffect? = null
    private var lastFrostedRx: Float = Float.NaN
    private var lastFrostedRy: Float = Float.NaN

    private var gradPyramid: ProgressivePyramid? = null
    private var gradOutLayer: GraphicsLayer? = null
    private var api31GradBand: Api31MaskedBlurBand? = null
    private val api31MaskCache = GradientEdgeMaskCache()

    private var boundBackdrop: MochiLayerBackdrop? = null
    private var lastCoordinates: LayoutCoordinates? = null

    private fun currentTarget(): MochiLayerBackdrop? = (explicitBackdrop?.layer as? MochiLayerBackdrop) ?: boundBackdrop

    override fun bindBackdrop(target: MochiLayerBackdrop) {
        if (boundBackdrop === target) {
            syncCoordinatesToBackdrop()
            return
        }
        detachBoundBackdropOnly()
        boundBackdrop = target
        syncCoordinatesToBackdrop()
        if (isAttached) invalidateDraw()
    }

    override fun unbindBackdrop(target: MochiLayerBackdrop) {
        if (boundBackdrop !== target) return
        detachBoundBackdropOnly()
        boundBackdrop = null
        if (isAttached) invalidateDraw()
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        lastCoordinates = coordinates
        syncCoordinatesToBackdrop()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        lastCoordinates = coordinates
        syncCoordinatesToBackdrop()
    }

    fun syncCoordinatesToBackdrop() {
        val coords = lastCoordinates ?: return
        val target = currentTarget() ?: return
        if (coords.isAttached && target.layerCoordinates !== coords) {
            target.layerCoordinates = coords
        }
    }

    private fun releaseBlurLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        gradPyramid?.release(ctx)
        gradPyramid = null
        gradOutLayer?.let { ctx?.releaseGraphicsLayer(it) }
        gradOutLayer = null
        api31GradBand?.release(ctx)
        api31GradBand = null
        frostedMidLayer?.let { ctx?.releaseGraphicsLayer(it) }
        frostedMidLayer = null
        frostedBlurLayer?.let { ctx?.releaseGraphicsLayer(it) }
        frostedBlurLayer = null
        fadeSharpLayer?.let { ctx?.releaseGraphicsLayer(it) }
        fadeSharpLayer = null
        fadeBlurLayer?.let { ctx?.releaseGraphicsLayer(it) }
        fadeBlurLayer = null
        fadeCompLayer?.let { ctx?.releaseGraphicsLayer(it) }
        fadeCompLayer = null
        frostedEffectCache = null
        lastFrostedRx = Float.NaN
        lastFrostedRy = Float.NaN
    }

    private fun releaseAllLayers() {
        releaseBlurLayers()
        val ctx = if (isAttached) requireGraphicsContext() else null
        rawStripLayer?.let { ctx?.releaseGraphicsLayer(it) }
        rawStripLayer = null
    }

    private fun clearPublishedFrom(target: MochiLayerBackdrop?) {
        if (target == null) return
        val coords = lastCoordinates
        if (coords != null && target.layerCoordinates === coords) {
            target.layerCoordinates = null
        }
        val raw = rawStripLayer
        val ctx = if (isAttached) requireGraphicsContext() else null
        if (raw != null) {
            target.clearSourceLayer(raw, ctx)
        } else {
            target.clearTopBandOverlay()
        }
    }

    fun detachExplicitBackdrop() {
        clearPublishedFrom(explicitBackdrop?.layer as? MochiLayerBackdrop)
    }

    private fun detachBoundBackdropOnly() {
        clearPublishedFrom(boundBackdrop)
    }

    override fun onDetach() {
        clearPublishedFrom(currentTarget())
        releaseAllLayers()
        boundBackdrop = null
        lastCoordinates = null
    }

    private fun ContentDrawScope.recordRawTopStrip(ctx: GraphicsContext, w: Int, capH: Int): GraphicsLayer {
        val raw = rawStripLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            rawStripLayer = it
        }
        raw.record(IntSize(w, capH)) {
            clipRect(0f, 0f, w.toFloat(), capH.toFloat()) {
                this@recordRawTopStrip.drawContent()
            }
        }
        return raw
    }

    override fun ContentDrawScope.draw() {
        val target = currentTarget()
        val floating = linePx == null && currentValueOf(LocalMochiFloatingTopBarControls)
        val edge = if (floating) null else currentValueOf(LocalMochiMaterials).scrollEdge
        val a = alpha().coerceIn(0f, 1f)
        val styleBlurs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            edge != null &&
            edge.style.blurs &&
            edge.blur.value > 0f
        val canBlur = styleBlurs && a > 0.001f

        if (size.width < 1f || size.height < 1f) {
            target?.clearTopBandOverlay()
            drawContent()
            return
        }
        if (!canBlur && target == null) {
            if (!styleBlurs) releaseAllLayers()
            drawContent()
            return
        }

        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val rawLine = linePx?.invoke() ?: top.toPx()
        val line = min(size.height, max(0f, rawLine))
        val lineInt = min(h, ceil(line).toInt().coerceAtLeast(1))
        val barMargin = ceil(48.dp.toPx()).toInt()
        val ctx = requireGraphicsContext()

        if (!canBlur) {
            if (!styleBlurs) releaseBlurLayers()
            val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
            drawContent()
            if (target != null) {
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(
                    rawLayer = raw,
                    topBand = null,
                    bandBottom = 0,
                    el = 0f,
                    et = 0f,
                    invSx = 1f,
                    invSy = 1f,
                    density = this,
                    layoutDirection = layoutDirection,
                    srcW = size.width,
                    srcH = capH.toFloat(),
                    offsetY = 0f,
                )
            }
            return
        }

        val isGrad = edge.style == MochiTopBarStyle.GradientBlur
        if (isGrad && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawApi33GradientTopBar(ctx, target, edge, a, line, lineInt, barMargin, w, h)
            return
        }
        if (isGrad) {
            drawApi31GradientTopBar(ctx, target, edge, a, line, lineInt, barMargin, w, h)
            return
        }
        drawApi31FrostedTopBar(ctx, target, edge.blur.toPx(), a, lineInt, barMargin, w, h)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun ContentDrawScope.drawApi33GradientTopBar(
        ctx: GraphicsContext,
        target: MochiLayerBackdrop?,
        edge: ui.feice.mochi.theme.MochiScrollEdge,
        a: Float,
        line: Float,
        lineInt: Int,
        barMargin: Int,
        w: Int,
        h: Int,
    ) {
        val effMaxSigma = edge.blur.toPx() * GradientBlurSigmaScale
        val rawSigma = effMaxSigma * a
        val sigma = if (a >= 0.999f) effMaxSigma else (rawSigma * 4f).roundToInt() / 4f
        val mid = line - edge.inset.toPx()
        val soft = edge.softness.toPx().coerceAtLeast(0.5f)
        val bandBottom = min(h, ceil(mid + soft * 0.85f).toInt() + 1)
        if (sigma < MinSigma || bandBottom <= 1) {
            drawContent()
            if (target != null) {
                val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(raw, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, size.width, capH.toFloat(), 0f)
            }
            return
        }

        val reach = progressiveBlurReachPx(effMaxSigma)
        val eb = min(h, bandBottom + reach)
        val capH = min(h, max(eb, lineInt + barMargin)).coerceAtLeast(bandBottom)
        val ew = w.toFloat()
        val outLayer = gradOutLayer ?: ctx.createGraphicsLayer().also { gradOutLayer = it }
        val wantStrategy = if (target != null) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        if (outLayer.compositingStrategy != wantStrategy) {
            outLayer.compositingStrategy = wantStrategy
        }
        if (outLayer.alpha != 1f) outLayer.alpha = 1f

        val rawRecorded = if (target != null) recordRawTopStrip(ctx, w, capH) else null
        val pyr = gradPyramid ?: ProgressivePyramid().also { gradPyramid = it }
        pyr.render(
            ctx = ctx,
            density = this,
            layoutDirection = layoutDirection,
            outLayer = outLayer,
            rawW = w,
            rawH = eb,
            outMinX = 0f,
            outMinY = 0f,
            outMaxX = ew,
            outMaxY = bandBottom.toFloat(),
            maxSigma = effMaxSigma,
            activeSigma = sigma,
            fullW = ew,
            fullH = h.toFloat(),
            frameX = 0f,
            frameY = 0f,
            mode = 0f,
            mid = mid,
            soft = soft,
        ) {
            if (rawRecorded != null) {
                drawLayer(rawRecorded)
            } else {
                this@drawApi33GradientTopBar.drawContent()
            }
        }

        if (bandBottom < h) {
            clipRect(0f, bandBottom.toFloat(), ew, h.toFloat()) {
                this@drawApi33GradientTopBar.drawContent()
            }
        }
        clipRect(0f, 0f, ew, bandBottom.toFloat()) {
            drawLayer(outLayer)
        }
        if (target != null && rawRecorded != null) {
            target.publishSource(
                rawLayer = rawRecorded,
                topBand = outLayer,
                bandBottom = bandBottom,
                el = 0f,
                et = 0f,
                invSx = 1f,
                invSy = 1f,
                density = this,
                layoutDirection = layoutDirection,
                srcW = size.width,
                srcH = capH.toFloat(),
                offsetY = 0f,
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawApi31GradientTopBar(
        ctx: GraphicsContext,
        target: MochiLayerBackdrop?,
        edge: ui.feice.mochi.theme.MochiScrollEdge,
        a: Float,
        line: Float,
        lineInt: Int,
        barMargin: Int,
        w: Int,
        h: Int,
    ) {
        val effMaxSigma = edge.blur.toPx() * GradientBlurSigmaScale
        val qFactor = if (a >= 0.999f) 1f else (a * 16f).roundToInt() / 16f
        val sigma = effMaxSigma * qFactor
        val mid = line - edge.inset.toPx()
        val soft = edge.softness.toPx().coerceAtLeast(0.5f)
        val bandBottom = min(h, ceil(mid + soft * 0.85f).toInt() + 1)
        if (sigma < MinSigma || bandBottom <= 1) {
            drawContent()
            if (target != null) {
                val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(raw, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, size.width, capH.toFloat(), 0f)
            }
            return
        }
        val reach = ceil(sigma * 2.5f).toInt() + 4
        val eb = min(h, bandBottom + reach)
        val capH = min(h, max(eb, lineInt + barMargin)).coerceAtLeast(bandBottom)
        val raw = recordRawTopStrip(ctx, w, capH)
        if (bandBottom < h) {
            clipRect(0f, bandBottom.toFloat(), w.toFloat(), h.toFloat()) {
                this@drawApi31GradientTopBar.drawContent()
            }
        }
        val masks = api31MaskCache.get(mid, soft, bandBottom)
        val band = api31GradBand ?: Api31MaskedBlurBand().also { api31GradBand = it }
        band.renderAndDraw(
            scope = this,
            ctx = ctx,
            visLeft = 0,
            visTop = 0,
            visRight = w,
            visBottom = bandBottom,
            extLeft = 0,
            extTop = 0,
            extRight = w,
            extBottom = eb,
            sigmaPx = sigma,
            blurMask = masks.first,
            sharpMask = masks.second,
        ) {
            drawLayer(raw)
        }
        if (target != null) {
            target.publishSource(raw, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, size.width, capH.toFloat(), 0f)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawApi31FrostedTopBar(
        ctx: GraphicsContext,
        target: MochiLayerBackdrop?,
        maxSigma: Float,
        a: Float,
        lineInt: Int,
        barMargin: Int,
        w: Int,
        h: Int,
    ) {
        if (maxSigma < MinSigma || lineInt <= 1) {
            drawContent()
            if (target != null) {
                val capH = min(h, lineInt + barMargin).coerceAtLeast(1)
                val raw = recordRawTopStrip(ctx, w, capH)
                target.publishSource(raw, null, 0, 0f, 0f, 1f, 1f, this, layoutDirection, size.width, capH.toFloat(), 0f)
            }
            return
        }
        val reach = ceil(maxSigma * 2.5f).toInt() + 4
        val eb = min(h, lineInt + reach)
        val capH = min(h, max(eb, lineInt + barMargin)).coerceAtLeast(lineInt)
        val ew = w.toFloat()
        val eh = eb.toFloat()
        val downsample = uniformDownsample(maxSigma)
        val lw = ceil(ew / downsample).toInt().coerceAtLeast(1)
        val lh = ceil(eh / downsample).toInt().coerceAtLeast(1)
        val sx = lw.toFloat() / ew
        val sy = lh.toFloat() / eh
        val invSx = ew / lw.toFloat()
        val invSy = eh / lh.toFloat()

        val interpX = if (downsample == 1) 0f else invSx / 2.45f
        val interpY = if (downsample == 1) 0f else invSy / 2.45f
        val lowSigmaX = sqrt((maxSigma * maxSigma - interpX * interpX).coerceAtLeast(0f)) * sx
        val lowSigmaY = sqrt((maxSigma * maxSigma - interpY * interpY).coerceAtLeast(0f)) * sy
        val rx = (((lowSigmaX - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f
        val ry = (((lowSigmaY - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f

        val blurLayer = frostedBlurLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            it.compositingStrategy = CompositingStrategy.Offscreen
            frostedBlurLayer = it
        }
        if (frostedEffectCache == null || rx != lastFrostedRx || ry != lastFrostedRy) {
            val blurEff = RenderEffect.createBlurEffect(rx, ry, Shader.TileMode.CLAMP)
            val satMatrix = ColorMatrix().apply { setSaturation(1.28f) }
            val chained = RenderEffect.createChainEffect(
                RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(satMatrix)),
                blurEff,
            )
            frostedEffectCache = chained.asComposeRenderEffect()
            blurLayer.renderEffect = frostedEffectCache
            lastFrostedRx = rx
            lastFrostedRy = ry
        }

        val isFading = a < 0.999f
        val raw = if (target != null || isFading) recordRawTopStrip(ctx, w, capH) else null

        if (downsample >= 4) {
            val midW = ceil(ew * 0.5f).toInt().coerceAtLeast(1)
            val midH = ceil(eh * 0.5f).toInt().coerceAtLeast(1)
            val mid = frostedMidLayer ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                frostedMidLayer = it
            }
            mid.record(IntSize(midW, midH)) {
                scale(midW.toFloat() / ew, midH.toFloat() / eh, Offset.Zero) {
                    clipRect(0f, 0f, ew, eh) {
                        if (raw != null) drawLayer(raw) else this@drawApi31FrostedTopBar.drawContent()
                    }
                }
            }
            blurLayer.record(IntSize(lw, lh)) {
                scale(lw.toFloat() / midW.toFloat(), lh.toFloat() / midH.toFloat(), Offset.Zero) {
                    drawLayer(mid)
                }
            }
        } else {
            blurLayer.record(IntSize(lw, lh)) {
                if (downsample == 1) {
                    clipRect(0f, 0f, ew, eh) {
                        if (raw != null) drawLayer(raw) else this@drawApi31FrostedTopBar.drawContent()
                    }
                } else {
                    scale(sx, sy, Offset.Zero) {
                        clipRect(0f, 0f, ew, eh) {
                            if (raw != null) drawLayer(raw) else this@drawApi31FrostedTopBar.drawContent()
                        }
                    }
                }
            }
        }

        if (lineInt < h) {
            clipRect(0f, lineInt.toFloat(), w.toFloat(), h.toFloat()) {
                this@drawApi31FrostedTopBar.drawContent()
            }
        }
        if (isFading && raw != null) {
            // 预乘空间精确线性插值 (1 - a)*raw + a*blur，消除半透明卡片间隙在 50% 过渡时的 alpha 凹陷
            val sharpPart = fadeSharpLayer ?: ctx.createGraphicsLayer().also {
                it.compositingStrategy = CompositingStrategy.Offscreen
                fadeSharpLayer = it
            }
            sharpPart.alpha = 1f - a
            sharpPart.record(IntSize(w, lineInt)) {
                clipRect(0f, 0f, ew, lineInt.toFloat()) { drawLayer(raw) }
            }
            val blurPart = fadeBlurLayer ?: ctx.createGraphicsLayer().also {
                it.compositingStrategy = CompositingStrategy.Offscreen
                it.blendMode = BlendMode.Plus
                fadeBlurLayer = it
            }
            blurPart.alpha = a
            blurPart.record(IntSize(w, lineInt)) {
                clipRect(0f, 0f, ew, lineInt.toFloat()) {
                    if (downsample == 1) drawLayer(blurLayer) else scale(invSx, invSy, Offset.Zero) { drawLayer(blurLayer) }
                }
            }
            val comp = fadeCompLayer ?: ctx.createGraphicsLayer().also {
                it.compositingStrategy = CompositingStrategy.Offscreen
                fadeCompLayer = it
            }
            comp.record(IntSize(w, lineInt)) {
                drawLayer(sharpPart)
                drawLayer(blurPart)
            }
            clipRect(0f, 0f, ew, lineInt.toFloat()) {
                drawLayer(comp)
            }
        } else {
            clipRect(0f, 0f, ew, lineInt.toFloat()) {
                if (downsample == 1) {
                    drawLayer(blurLayer)
                } else {
                    scale(invSx, invSy, Offset.Zero) { drawLayer(blurLayer) }
                }
            }
        }

        if (target != null && raw != null) {
            target.publishSource(
                rawLayer = raw,
                topBand = if (isFading) null else blurLayer,
                bandBottom = if (isFading) 0 else lineInt,
                el = 0f,
                et = 0f,
                invSx = if (downsample == 1) 1f else invSx,
                invSy = if (downsample == 1) 1f else invSy,
                density = this,
                layoutDirection = layoutDirection,
                srcW = size.width,
                srcH = capH.toFloat(),
                offsetY = 0f,
            )
        }
    }
}

/**
 * 渐进模糊：越靠边越模糊，边长与深浅同 [mochiFadeMask]。
 * Android 13+ 采用多级二维高斯金字塔；Android 12 采用 [Shader.TileMode.CLAMP] 模糊与平滑遮罩混合；更早系统原样绘制。
 */
public fun Modifier.mochiProgressiveBlur(
    edges: MochiFadeEdges,
    blur: Dp = MochiProgressiveBlurDefaults.Blur,
    amount: MochiFadeAmount = MochiFadeAmount { 1f },
): Modifier = this then ProgressiveBlurElement(edges, amount, blur)

public object MochiProgressiveBlurDefaults {
    /** 最靠边处的模糊 sigma。 */
    public val Blur: Dp = 12.dp
}

private data class ProgressiveBlurElement(val edges: MochiFadeEdges, val amount: MochiFadeAmount, val blur: Dp) :
    ModifierNodeElement<ProgressiveBlurNode>() {
    override fun create(): ProgressiveBlurNode = ProgressiveBlurNode(edges, amount, blur)

    override fun update(node: ProgressiveBlurNode) {
        if (node.edges != edges || node.amount != amount || node.blur != blur) {
            node.edges = edges
            node.amount = amount
            node.blur = blur
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiProgressiveBlur"
    }
}

private class ProgressiveBlurNode(var edges: MochiFadeEdges, var amount: MochiFadeAmount, var blur: Dp) :
    Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private val bands = Bands()
    private var contentLayer: GraphicsLayer? = null
    private val outLayers = arrayOfNulls<GraphicsLayer>(4)
    private val pyramids = arrayOfNulls<ProgressivePyramid>(4)

    // Android 12 (API 31-32) 平滑遮罩混合状态
    private val api31Bands = arrayOfNulls<Api31MaskedBlurBand>(4)
    private val api31Masks = Array(4) { EdgeRampMaskCache(axisVertical = it < 2, fadeFromStart = it % 2 == 0) }

    private fun pyramidAt(i: Int): ProgressivePyramid = pyramids[i] ?: ProgressivePyramid().also { pyramids[i] = it }

    private fun api31BandAt(i: Int): Api31MaskedBlurBand = api31Bands[i] ?: Api31MaskedBlurBand().also { api31Bands[i] = it }

    private fun releaseLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        for (i in 0 until 4) {
            pyramids[i]?.release(ctx)
            pyramids[i] = null
            api31Bands[i]?.release(ctx)
            api31Bands[i] = null
            outLayers[i]?.let { ctx?.releaseGraphicsLayer(it) }
            outLayers[i] = null
        }
        contentLayer?.let { ctx?.releaseGraphicsLayer(it) }
        contentLayer = null
    }

    override fun onDetach() {
        releaseLayers()
    }

    override fun ContentDrawScope.draw() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || size.width < 1f || size.height < 1f) {
            drawContent()
            return
        }
        val sigma = blur.toPx()
        if (sigma < MinSigma) {
            drawContent()
            return
        }
        (amount as? ScrollFadeAmount)?.density = density
        val rtl = currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl
        val startEdge = if (rtl) MochiFadeEdge.End else MochiFadeEdge.Start
        val endEdge = if (rtl) MochiFadeEdge.Start else MochiFadeEdge.End
        val leftDp = if (rtl) edges.end else edges.start
        val rightDp = if (rtl) edges.start else edges.end

        fun quantizeAmt(rawAmt: Float): Float {
            val clamped = rawAmt.coerceIn(0f, 1f)
            if (clamped >= 0.999f) return 1f
            if (clamped <= 0.001f) return 0f
            return ((clamped * sigma * 4f).roundToInt() / 4f) / sigma
        }

        val topLen = edges.top.toPx()
        val botLen = edges.bottom.toPx()
        val leftLen = leftDp.toPx()
        val rightLen = rightDp.toPx()

        val topAmt = if (topLen > 0f) quantizeAmt(amount.amount(MochiFadeEdge.Top)) else 0f
        val botAmt = if (botLen > 0f) quantizeAmt(amount.amount(MochiFadeEdge.Bottom)) else 0f
        val leftAmt = if (leftLen > 0f) quantizeAmt(amount.amount(startEdge)) else 0f
        val rightAmt = if (rightLen > 0f) quantizeAmt(amount.amount(endEdge)) else 0f

        val visT = if (topLen > 0f && topAmt > 0.001f) min(ceil(size.height).toInt(), ceil(topLen).toInt()) else 0
        val visB = if (botLen > 0f && botAmt > 0.001f) min(ceil(size.height).toInt() - visT, ceil(botLen).toInt()) else 0
        val visL = if (leftLen > 0f && leftAmt > 0.001f) min(ceil(size.width).toInt(), ceil(leftLen).toInt()) else 0
        val visR = if (rightLen > 0f && rightAmt > 0.001f) min(ceil(size.width).toInt() - visL, ceil(rightLen).toInt()) else 0

        if (visT <= 0 && visB <= 0 && visL <= 0 && visR <= 0) {
            drawContent()
            return
        }

        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawApi33Progressive(w, h, sigma, visT, visB, visL, visR, topLen, botLen, leftLen, rightLen, topAmt, botAmt, leftAmt, rightAmt)
            return
        }
        drawApi31Progressive(w, h, sigma, visT, visB, visL, visR, topLen, botLen, leftLen, rightLen, topAmt, botAmt, leftAmt, rightAmt)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawApi31Progressive(
        w: Int,
        h: Int,
        sigma: Float,
        visT: Int,
        visB: Int,
        visL: Int,
        visR: Int,
        topLen: Float,
        botLen: Float,
        leftLen: Float,
        rightLen: Float,
        topAmt: Float,
        botAmt: Float,
        leftAmt: Float,
        rightAmt: Float,
    ) {
        val ctx = requireGraphicsContext()
        val c = contentLayer ?: ctx.createGraphicsLayer().also { contentLayer = it }
        c.record(IntSize(w, h)) { this@drawApi31Progressive.drawContent() }

        val clearL = visL
        val clearT = visT
        val clearR = w - visR
        val clearB = h - visB
        if (clearR > clearL && clearB > clearT) {
            clipRect(clearL.toFloat(), clearT.toFloat(), clearR.toFloat(), clearB.toFloat()) {
                drawLayer(c)
            }
        }
        val pad = ceil(sigma * 2.5f).toInt() + 4

        fun drawSlot(slot: Int, vl: Int, vt: Int, vr: Int, vb: Int, el: Int, et: Int, er: Int, eb: Int, rampPx: Float, amt: Float) {
            if (vr <= vl || vb <= vt || amt <= 0f) return
            val span = if (slot < 2) (vb - vt).toFloat() else (vr - vl).toFloat()
            val masks = api31Masks[slot].get(span, rampPx)
            api31BandAt(slot).renderAndDraw(
                scope = this,
                ctx = ctx,
                visLeft = vl,
                visTop = vt,
                visRight = vr,
                visBottom = vb,
                extLeft = el,
                extTop = et,
                extRight = er,
                extBottom = eb,
                sigmaPx = sigma * amt,
                blurMask = masks.first,
                sharpMask = masks.second,
            ) {
                drawLayer(c)
            }
        }

        if (visT > 0) drawSlot(0, 0, 0, w, visT, 0, 0, w, min(h, visT + pad), topLen, topAmt)
        if (visB > 0) drawSlot(1, 0, h - visB, w, h, 0, max(0, h - visB - pad), w, h, botLen, botAmt)
        if (visL > 0 && clearB > clearT) {
            drawSlot(2, 0, visT, visL, h - visB, 0, max(0, visT - pad), min(w, visL + pad), min(h, h - visB + pad), leftLen, leftAmt)
        }
        if (visR > 0 && clearB > clearT) {
            drawSlot(
                3, w - visR, visT, w, h - visB,
                max(
                    0,
                    w - visR - pad,
                ),
                max(0, visT - pad), w, min(h, h - visB + pad), rightLen, rightAmt,
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun ContentDrawScope.drawApi33Progressive(
        w: Int,
        h: Int,
        sigma: Float,
        visT: Int,
        visB: Int,
        visL: Int,
        visR: Int,
        len0: Float,
        len1: Float,
        len2: Float,
        len3: Float,
        amt0: Float,
        amt1: Float,
        amt2: Float,
        amt3: Float,
    ) {
        val ctx = requireGraphicsContext()
        val c = contentLayer ?: ctx.createGraphicsLayer().also { contentLayer = it }
        c.record(IntSize(w, h)) { this@drawApi33Progressive.drawContent() }

        bands.clear()
        bands.add(0, 0, w, visT)
        bands.add(0, h - visB, w, h)
        bands.add(0, visT, visL, h - visB)
        bands.add(w - visR, visT, w, h - visB)
        bands.mergeFullBoxIfCompact(w, h)

        val clearL = visL
        val clearT = visT
        val clearR = w - visR
        val clearB = h - visB
        val whole = bands.count == 1 &&
            bands.left[0] == 0 &&
            bands.top[0] == 0 &&
            bands.right[0] >= w &&
            bands.bottom[0] >= h
        if (!whole && clearR > clearL && clearB > clearT) {
            clipRect(clearL.toFloat(), clearT.toFloat(), clearR.toFloat(), clearB.toFloat()) {
                drawLayer(c)
            }
        }

        val reach = progressiveBlurReachPx(sigma)
        for (i in 0 until bands.count) {
            val bl = bands.left[i]
            val bt = bands.top[i]
            val br = bands.right[i]
            val bb = bands.bottom[i]
            val el = max(0, bl - reach)
            val et = max(0, bt - reach)
            val er = min(w, br + reach)
            val eb = min(h, bb + reach)
            val elF = el.toFloat()
            val etF = et.toFloat()
            val rawW = (er - el).coerceAtLeast(1)
            val rawH = (eb - et).coerceAtLeast(1)
            val layer = outLayers[i] ?: ctx.createGraphicsLayer().also { outLayers[i] = it }
            if (layer.compositingStrategy != CompositingStrategy.Auto) {
                layer.compositingStrategy = CompositingStrategy.Auto
            }
            if (layer.alpha != 1f) layer.alpha = 1f
            pyramidAt(i).render(
                ctx = ctx,
                density = this,
                layoutDirection = layoutDirection,
                outLayer = layer,
                rawW = rawW,
                rawH = rawH,
                outMinX = (bl - el).toFloat(),
                outMinY = (bt - et).toFloat(),
                outMaxX = (br - el).toFloat(),
                outMaxY = (bb - et).toFloat(),
                maxSigma = sigma,
                activeSigma = sigma,
                fullW = w.toFloat(),
                fullH = h.toFloat(),
                frameX = elF,
                frameY = etF,
                mode = 1f,
                mid = 0f,
                soft = 0f,
                len0 = len0,
                len1 = len1,
                len2 = len2,
                len3 = len3,
                amt0 = amt0,
                amt1 = amt1,
                amt2 = amt2,
                amt3 = amt3,
            ) {
                translate(-elF, -etF) {
                    drawLayer(c)
                }
            }
            clipRect(bl.toFloat(), bt.toFloat(), br.toFloat(), bb.toFloat()) {
                translate(elF, etF) {
                    drawLayer(layer)
                }
            }
        }
    }
}

private class Bands {
    val left = IntArray(4)
    val top = IntArray(4)
    val right = IntArray(4)
    val bottom = IntArray(4)
    var count = 0
        private set

    fun clear() {
        count = 0
    }

    fun add(l: Int, t: Int, r: Int, b: Int) {
        if (r <= l || b <= t || count == 4) return
        left[count] = l
        top[count] = t
        right[count] = r
        bottom[count] = b
        count++
    }

    fun mergeFullBoxIfCompact(w: Int, h: Int) {
        if (count <= 1) return
        var minL = left[0]
        var minT = top[0]
        var maxR = right[0]
        var maxB = bottom[0]
        var sumArea = 0L
        for (i in 0 until count) {
            minL = min(minL, left[i])
            minT = min(minT, top[i])
            maxR = max(maxR, right[i])
            maxB = max(maxB, bottom[i])
            sumArea += (right[i] - left[i]).toLong() * (bottom[i] - top[i]).toLong()
        }
        val mergedArea = (maxR - minL).toLong() * (maxB - minT).toLong()
        if (minL == 0 && minT == 0 && maxR >= w && maxB >= h && mergedArea <= sumArea * 1.35f) {
            left[0] = 0
            top[0] = 0
            right[0] = w
            bottom[0] = h
            count = 1
        }
    }
}

private fun uniformDownsample(sigma: Float): Int = when {
    sigma >= 16f -> 4
    sigma >= 6f -> 2
    else -> 1
}

/**
 * Android 12 (API 31–32) 渐进模糊条带渲染器：使用 [Shader.TileMode.CLAMP] 降采样高斯模糊，
 * 并在预乘空间按 `(1 - mask) * sharp + mask * blurred` 精确合成。
 */
internal class Api31MaskedBlurBand {
    private var midLayer: GraphicsLayer? = null
    private var blurLayer: GraphicsLayer? = null
    private var sharpMaskLayer: GraphicsLayer? = null
    private var blurMaskLayer: GraphicsLayer? = null
    private var compLayer: GraphicsLayer? = null
    private var cachedBlurEffect: androidx.compose.ui.graphics.RenderEffect? = null
    private var lastRx: Float = Float.NaN
    private var lastRy: Float = Float.NaN

    @RequiresApi(Build.VERSION_CODES.S)
    fun renderAndDraw(
        scope: DrawScope,
        ctx: GraphicsContext,
        visLeft: Int,
        visTop: Int,
        visRight: Int,
        visBottom: Int,
        extLeft: Int,
        extTop: Int,
        extRight: Int,
        extBottom: Int,
        sigmaPx: Float,
        blurMask: Brush,
        sharpMask: Brush?,
        drawFullSource: DrawScope.() -> Unit,
    ) {
        val vw = visRight - visLeft
        val vh = visBottom - visTop
        val ew = (extRight - extLeft).coerceAtLeast(1).toFloat()
        val eh = (extBottom - extTop).coerceAtLeast(1).toFloat()
        if (vw <= 0 || vh <= 0 || sigmaPx < MinSigma) return

        val downsample = uniformDownsample(sigmaPx)
        val lw = ceil(ew / downsample).toInt().coerceAtLeast(1)
        val lh = ceil(eh / downsample).toInt().coerceAtLeast(1)
        val sx = lw.toFloat() / ew
        val sy = lh.toFloat() / eh
        val invSx = ew / lw.toFloat()
        val invSy = eh / lh.toFloat()

        val interpX = if (downsample == 1) 0f else invSx / 2.45f
        val interpY = if (downsample == 1) 0f else invSy / 2.45f
        val lowSigmaX = sqrt((sigmaPx * sigmaPx - interpX * interpX).coerceAtLeast(0f)) * sx
        val lowSigmaY = sqrt((sigmaPx * sigmaPx - interpY * interpY).coerceAtLeast(0f)) * sy
        val rx = (((lowSigmaX - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f
        val ry = (((lowSigmaY - 0.5f) / 0.57735f).coerceAtLeast(0.05f) * 8f).roundToInt() / 8f

        val bLayer = blurLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            it.compositingStrategy = CompositingStrategy.Offscreen
            blurLayer = it
        }
        if (cachedBlurEffect == null || rx != lastRx || ry != lastRy) {
            cachedBlurEffect = RenderEffect.createBlurEffect(rx, ry, Shader.TileMode.CLAMP).asComposeRenderEffect()
            bLayer.renderEffect = cachedBlurEffect
            lastRx = rx
            lastRy = ry
        }

        val safeDensity = Density(scope.density, scope.fontScale)
        val dir = scope.layoutDirection
        val elF = extLeft.toFloat()
        val etF = extTop.toFloat()
        if (downsample >= 4) {
            val midW = ceil(ew * 0.5f).toInt().coerceAtLeast(1)
            val midH = ceil(eh * 0.5f).toInt().coerceAtLeast(1)
            val mid = midLayer ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                midLayer = it
            }
            mid.record(safeDensity, dir, IntSize(midW, midH)) {
                scale(midW.toFloat() / ew, midH.toFloat() / eh, Offset.Zero) {
                    translate(-elF, -etF) { drawFullSource() }
                }
            }
            bLayer.record(safeDensity, dir, IntSize(lw, lh)) {
                scale(lw.toFloat() / midW.toFloat(), lh.toFloat() / midH.toFloat(), Offset.Zero) {
                    drawLayer(mid)
                }
            }
        } else {
            bLayer.record(safeDensity, dir, IntSize(lw, lh)) {
                if (downsample == 1) {
                    translate(-elF, -etF) { drawFullSource() }
                } else {
                    scale(sx, sy, Offset.Zero) {
                        translate(-elF, -etF) { drawFullSource() }
                    }
                }
            }
        }

        val bmLayer = blurMaskLayer ?: ctx.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            blurMaskLayer = it
        }
        val wantPlus = sharpMask != null
        bmLayer.blendMode = if (wantPlus) BlendMode.Plus else BlendMode.SrcOver
        bmLayer.record(safeDensity, dir, IntSize(vw, vh)) {
            translate((extLeft - visLeft).toFloat(), (extTop - visTop).toFloat()) {
                if (downsample == 1) {
                    drawLayer(bLayer)
                } else {
                    scale(invSx, invSy, Offset.Zero) { drawLayer(bLayer) }
                }
            }
            drawRect(brush = blurMask, size = Size(vw.toFloat(), vh.toFloat()), blendMode = BlendMode.DstIn)
        }

        if (sharpMask == null) {
            scope.clipRect(visLeft.toFloat(), visTop.toFloat(), visRight.toFloat(), visBottom.toFloat()) {
                translate(visLeft.toFloat(), visTop.toFloat()) {
                    drawLayer(bmLayer)
                }
            }
            return
        }

        val smLayer = sharpMaskLayer ?: ctx.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            sharpMaskLayer = it
        }
        smLayer.record(safeDensity, dir, IntSize(vw, vh)) {
            translate(-visLeft.toFloat(), -visTop.toFloat()) {
                drawFullSource()
            }
            drawRect(brush = sharpMask, size = Size(vw.toFloat(), vh.toFloat()), blendMode = BlendMode.DstIn)
        }

        val cLayer = compLayer ?: ctx.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            compLayer = it
        }
        cLayer.record(safeDensity, dir, IntSize(vw, vh)) {
            drawLayer(smLayer)
            drawLayer(bmLayer)
        }
        scope.clipRect(visLeft.toFloat(), visTop.toFloat(), visRight.toFloat(), visBottom.toFloat()) {
            translate(visLeft.toFloat(), visTop.toFloat()) {
                drawLayer(cLayer)
            }
        }
    }

    fun release(ctx: GraphicsContext?) {
        midLayer?.let { ctx?.releaseGraphicsLayer(it) }
        midLayer = null
        blurLayer?.let { ctx?.releaseGraphicsLayer(it) }
        blurLayer = null
        sharpMaskLayer?.let { ctx?.releaseGraphicsLayer(it) }
        sharpMaskLayer = null
        blurMaskLayer?.let { ctx?.releaseGraphicsLayer(it) }
        blurMaskLayer = null
        compLayer?.let { ctx?.releaseGraphicsLayer(it) }
        compLayer = null
        cachedBlurEffect = null
        lastRx = Float.NaN
        lastRy = Float.NaN
    }
}

/** Android 12 下的渐变边缘正/反遮罩缓存（供顶栏、通知与面板头部共用）。 */
internal class GradientEdgeMaskCache {
    private var lastMid: Float = Float.NaN
    private var lastSoft: Float = Float.NaN
    private var lastBottom: Int = -1
    private var cached: Pair<Brush, Brush>? = null

    fun get(mid: Float, soft: Float, bandBottom: Int): Pair<Brush, Brush> {
        val qMid = (mid * 2f).roundToInt() / 2f
        val qSoft = (soft * 2f).roundToInt() / 2f
        val prev = cached
        if (prev != null && qMid == lastMid && qSoft == lastSoft && bandBottom == lastBottom) {
            return prev
        }
        val h = bandBottom.coerceAtLeast(1).toFloat()
        val blurStops = Array(ProgressiveStops) { i ->
            val frac = i / (ProgressiveStops - 1f)
            val y = frac * h
            val z = (qMid - y) / qSoft.coerceAtLeast(0.5f)
            val m = (1.25f / (1f + exp(-1.702f * z)) - 0.25f).coerceIn(0f, 1f)
            val a = if (i == ProgressiveStops - 1) 0f else m.pow(1.15f).coerceIn(0f, 1f)
            frac to Color.Black.copy(alpha = a)
        }
        val sharpStops = Array(ProgressiveStops) { i ->
            val p = blurStops[i]
            p.first to Color.Black.copy(alpha = (1f - p.second.alpha).coerceIn(0f, 1f))
        }
        val pair = Brush.verticalGradient(colorStops = blurStops, startY = 0f, endY = h) to
            Brush.verticalGradient(colorStops = sharpStops, startY = 0f, endY = h)
        lastMid = qMid
        lastSoft = qSoft
        lastBottom = bandBottom
        cached = pair
        return pair
    }
}

private class EdgeRampMaskCache(private val axisVertical: Boolean, private val fadeFromStart: Boolean) {
    private var lastSpan: Float = Float.NaN
    private var lastRamp: Float = Float.NaN
    private var cached: Pair<Brush, Brush>? = null

    fun get(spanPx: Float, rampLenPx: Float): Pair<Brush, Brush> {
        val qSpan = spanPx.roundToInt().toFloat().coerceAtLeast(1f)
        val qRamp = rampLenPx.roundToInt().toFloat().coerceAtLeast(1f)
        val prev = cached
        if (prev != null && qSpan == lastSpan && qRamp == lastRamp) return prev
        val blurStops = Array(ProgressiveStops) { i ->
            val frac = i / (ProgressiveStops - 1f)
            val pos = frac * qSpan
            val distFromOuter = if (fadeFromStart) pos else (qSpan - pos)
            val t = (distFromOuter / qRamp).coerceIn(0f, 1f)
            val m = (1f - t * t * (3f - 2f * t)).coerceIn(0f, 1f)
            val a = if (t >= 1f) 0f else m.pow(1.15f).coerceIn(0f, 1f)
            frac to Color.Black.copy(alpha = a)
        }
        val sharpStops = Array(ProgressiveStops) { i ->
            val p = blurStops[i]
            p.first to Color.Black.copy(alpha = (1f - p.second.alpha).coerceIn(0f, 1f))
        }
        val pair = if (axisVertical) {
            Brush.verticalGradient(colorStops = blurStops, startY = 0f, endY = qSpan) to
                Brush.verticalGradient(colorStops = sharpStops, startY = 0f, endY = qSpan)
        } else {
            Brush.horizontalGradient(colorStops = blurStops, startX = 0f, endX = qSpan) to
                Brush.horizontalGradient(colorStops = sharpStops, startX = 0f, endX = qSpan)
        }
        lastSpan = qSpan
        lastRamp = qRamp
        cached = pair
        return pair
    }
}

internal fun progressiveBlurReachPx(sigma: Float): Int = if (sigma < MinSigma) 0 else ceil(sigma * 2.5f).toInt() + 4

private class EffectCache {
    private val stored = FloatArray(28)
    private var length = -1
    private var value: androidx.compose.ui.graphics.RenderEffect? = null

    fun get(k: FloatArray, len: Int, make: () -> androidx.compose.ui.graphics.RenderEffect): androidx.compose.ui.graphics.RenderEffect {
        val v = value
        if (v != null && len == length && matches(k, len)) return v
        return make().also {
            k.copyInto(stored, 0, 0, len)
            length = len
            value = it
        }
    }

    private fun matches(k: FloatArray, len: Int): Boolean {
        for (i in 0 until len) {
            if (stored[i] != k[i]) return false
        }
        return true
    }

    fun clear() {
        length = -1
        value = null
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private val progressiveBlurShaderPool = object : ThreadLocal<RuntimeShader>() {
    override fun initialValue(): RuntimeShader = RuntimeShader(PROGRESSIVE_BLUR_AGSL)
}

/**
 * 多级各向同性高斯金字塔渐进模糊引擎（Android 13+）：
 * L0 保持原生分辨率，L1..L6 采用 13 点二维高斯核 Offscreen 烘焙，单 Pass 双三次 B 样条三线性插值。
 */
internal class ProgressivePyramid {
    private val levels = arrayOfNulls<GraphicsLayer>(ProgressiveMaxLod + 1)
    private val downEffects = arrayOfNulls<androidx.compose.ui.graphics.RenderEffect>(ProgressiveMaxLod + 1)
    private val downValidX = FloatArray(ProgressiveMaxLod + 1) { Float.NaN }
    private val downValidY = FloatArray(ProgressiveMaxLod + 1) { Float.NaN }
    private val effectCache = EffectCache()
    private val keyScratch = FloatArray(28)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun render(
        ctx: GraphicsContext,
        density: Density,
        layoutDirection: LayoutDirection,
        outLayer: GraphicsLayer,
        rawW: Int,
        rawH: Int,
        outMinX: Float,
        outMinY: Float,
        outMaxX: Float,
        outMaxY: Float,
        maxSigma: Float,
        activeSigma: Float,
        fullW: Float,
        fullH: Float,
        frameX: Float,
        frameY: Float,
        mode: Float,
        mid: Float,
        soft: Float,
        len0: Float = 0f,
        len1: Float = 0f,
        len2: Float = 0f,
        len3: Float = 0f,
        amt0: Float = 0f,
        amt1: Float = 0f,
        amt2: Float = 0f,
        amt3: Float = 0f,
        recordL0: DrawScope.() -> Unit,
    ) {
        val maxLod = ceil(1f + log2(max(1f, maxSigma / ProgressiveSigma1))).toInt().coerceIn(1, ProgressiveMaxLod)
        val align = max(32, 1 shl maxLod)
        val bw = alignUp(rawW, align)
        val bh = alignUp(rawH, align)
        val validW = rawW.toFloat()
        val validH = rawH.toFloat()

        val l0 = levels[0] ?: ctx.createGraphicsLayer().also {
            it.clip = true
            it.compositingStrategy = CompositingStrategy.Offscreen
            levels[0] = it
        }
        l0.record(density, layoutDirection, IntSize(bw, bh)) {
            clipRect(0f, 0f, validW, validH) {
                recordL0()
            }
        }

        for (i in 1..maxLod) {
            val lw = bw shr i
            val lh = bh shr i
            val mip = levels[i] ?: ctx.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                levels[i] = it
            }
            val vx = if (i == 1 && validW < bw) max(0.5f, floor(validW * 0.5f) - 0.5f) else max(0.5f, lw - 0.5f)
            val vy = if (i == 1 && validH < bh) max(0.5f, floor(validH * 0.5f) - 0.5f) else max(0.5f, lh - 0.5f)
            if (downValidX[i] != vx || downValidY[i] != vy || downEffects[i] == null) {
                val sh = SharedLiquidShaders.down()
                sh.setFloatUniform("uValid", vx, vy)
                val eff = RenderEffect.createRuntimeShaderEffect(sh, "content").asComposeRenderEffect()
                downEffects[i] = eff
                mip.renderEffect = eff
                downValidX[i] = vx
                downValidY[i] = vy
            }
            val prev = levels[i - 1]!!
            mip.record(density, layoutDirection, IntSize(lw, lh)) {
                scale(0.5f, 0.5f, Offset.Zero) { drawLayer(prev) }
            }
        }
        for (i in maxLod + 1..ProgressiveMaxLod) {
            levels[i]?.let { ctx.releaseGraphicsLayer(it) }
            levels[i] = null
            downEffects[i] = null
            downValidX[i] = Float.NaN
            downValidY[i] = Float.NaN
        }

        val atlasW = max(bw, bw - (bw shr maxLod) + 2 * (maxLod - 1))
        val atlasH = bh + 2 + (bh shr 1)
        outLayer.record(density, layoutDirection, IntSize(atlasW, atlasH)) {
            drawLayer(l0)
            var x = 0
            val y = (bh + 2).toFloat()
            for (i in 1..maxLod) {
                val mip = levels[i] ?: continue
                val lw = bw shr i
                translate(x.toFloat(), y) {
                    drawLayer(mip)
                }
                x += lw + 2
            }
        }

        val k = keyScratch
        k[0] = activeSigma
        k[1] = fullW
        k[2] = fullH
        k[3] = frameX
        k[4] = frameY
        k[5] = validW
        k[6] = validH
        k[7] = outMinX
        k[8] = outMinY
        k[9] = outMaxX
        k[10] = outMaxY
        k[11] = bw.toFloat()
        k[12] = bh.toFloat()
        k[13] = maxLod.toFloat()
        k[14] = mode
        k[15] = mid
        k[16] = soft
        k[17] = len0
        k[18] = len1
        k[19] = len2
        k[20] = len3
        k[21] = amt0
        k[22] = amt1
        k[23] = amt2
        k[24] = amt3
        outLayer.renderEffect = effectCache.get(k, 25) {
            val sh = progressiveBlurShaderPool.get()!!
            sh.setFloatUniform("uSize", fullW, fullH)
            sh.setFloatUniform("uFrame", frameX, frameY, validW, validH)
            sh.setFloatUniform("uOutRect", outMinX, outMinY, outMaxX, outMaxY)
            sh.setFloatUniform("uBackSize", bw.toFloat(), bh.toFloat())
            sh.setFloatUniform("uRawValid", validW, validH)
            sh.setFloatUniform("uMaxLod", maxLod.toFloat())
            sh.setFloatUniform("uMode", mode, activeSigma, mid, soft)
            sh.setFloatUniform("uLen", len0, len1, len2, len3)
            sh.setFloatUniform("uAmt", amt0, amt1, amt2, amt3)
            sh.setFloatUniform("uSigma", activeSigma)
            RenderEffect.createRuntimeShaderEffect(sh, "content").asComposeRenderEffect()
        }
    }

    fun release(ctx: GraphicsContext?) {
        for (i in 0..ProgressiveMaxLod) {
            levels[i]?.let { ctx?.releaseGraphicsLayer(it) }
            levels[i] = null
            downEffects[i] = null
            downValidX[i] = Float.NaN
            downValidY[i] = Float.NaN
        }
        effectCache.clear()
    }

    private fun alignUp(v: Int, a: Int): Int = ((v.coerceAtLeast(a) + a - 1) / a) * a
}

internal const val PROGRESSIVE_BLUR_AGSL: String = """
const float SIGMA1 = 2.31;

uniform shader content;
uniform float2 uSize;
uniform float4 uFrame;
uniform float4 uOutRect;
uniform float2 uBackSize;
uniform float2 uRawValid;
uniform float uMaxLod;
uniform float4 uMode;
uniform float4 uLen;
uniform float4 uAmt;
uniform float uSigma;

float edgeFade(float d, float len, float amt) {
    if (len <= 0.0 || amt <= 0.0) return 0.0;
    float t = clamp(d / len, 0.0, 1.0);
    return amt * (1.0 - t * t * (3.0 - 2.0 * t));
}

float maskAt(float2 p) {
    if (uMode.x < 0.5) {
        float z = (uMode.z - p.y) / max(uMode.w, 0.5);
        return clamp(1.25 / (1.0 + exp(-1.702 * z)) - 0.25, 0.0, 1.0);
    }
    float my = max(edgeFade(p.y, uLen.x, uAmt.x), edgeFade(uSize.y - p.y, uLen.y, uAmt.y));
    float mx = max(edgeFade(p.x, uLen.z, uAmt.z), edgeFade(uSize.x - p.x, uLen.w, uAmt.w));
    return mx + my - mx * my;
}

float4 sampleMipBicubic(float2 t0, float L, float s) {
    float2 sz = uBackSize * s;
    float2 vMax = max(float2(0.5), min(ceil(uRawValid * s) - 0.5, sz - 0.5));
    float2 p = clamp(t0 * s, float2(0.5), vMax);
    float2 tc = floor(p - 0.5) + 0.5;
    float2 f = p - tc;
    float2 f2 = f * f;
    float2 f3 = f2 * f;
    float2 omf = 1.0 - f;
    float2 w0 = (omf * omf * omf) * (1.0 / 6.0);
    float2 w1 = (3.0 * f3 - 6.0 * f2 + 4.0) * (1.0 / 6.0);
    float2 w3 = f3 * (1.0 / 6.0);
    float2 g0 = w0 + w1;
    float2 g1 = 1.0 - g0;
    float2 h0 = clamp(tc - 1.0 + w1 / g0, float2(0.5), vMax);
    float2 h1 = clamp(tc + 1.0 + w3 / g1, float2(0.5), vMax);
    float2 base = float2(uBackSize.x * (1.0 - 2.0 * s) + 2.0 * (L - 1.0), uBackSize.y + 2.0);
    float4 s00 = float4(content.eval(base + float2(h0.x, h0.y)));
    float4 s10 = float4(content.eval(base + float2(h1.x, h0.y)));
    float4 s01 = float4(content.eval(base + float2(h0.x, h1.y)));
    float4 s11 = float4(content.eval(base + float2(h1.x, h1.y)));
    return mix(mix(s11, s01, g0.x), mix(s10, s00, g0.x), g0.y);
}

float4 sampleProgressive(float2 fc, float sigma, float2 vMax0) {
    if (sigma < SIGMA1) {
        float t01 = clamp(sigma / SIGMA1, 0.0, 1.0);
        float2 d0 = float2(0.67082039, 0.33541020) * t01;
        float4 m0 = 0.25 * (
            float4(content.eval(clamp(fc + d0, float2(0.5), vMax0))) +
            float4(content.eval(clamp(fc - d0, float2(0.5), vMax0))) +
            float4(content.eval(clamp(fc + float2(-d0.y, d0.x), float2(0.5), vMax0))) +
            float4(content.eval(clamp(fc + float2(d0.y, -d0.x), float2(0.5), vMax0)))
        );
        float4 m1 = sampleMipBicubic(fc, 1.0, 0.5);
        float w = t01 * t01 * (3.0 - 2.0 * t01);
        return mix(m0, m1, w);
    }
    float lod = clamp(1.0 + log2(sigma / SIGMA1), 1.0, uMaxLod);
    float lo = floor(lod);
    float f = lod - lo;
    float sLo = exp2(-lo);
    float4 a = sampleMipBicubic(fc, lo, sLo);
    if (f < 0.001 || lo >= uMaxLod - 0.001) return a;
    float4 b = sampleMipBicubic(fc, lo + 1.0, sLo * 0.5);
    return mix(a, b, f);
}

half4 main(float2 fc) {
    if (fc.x < uOutRect.x || fc.y < uOutRect.y || fc.x >= uOutRect.z || fc.y >= uOutRect.w) {
        return half4(0.0);
    }
    float2 vMax0 = max(float2(0.5), uRawValid - 0.5);
    float m = maskAt(fc + uFrame.xy);
    if (m <= 1e-4) {
        return content.eval(clamp(fc, float2(0.5), vMax0));
    }
    float sigma = uSigma * pow(m, 1.15);
    if (sigma <= 0.01) {
        return content.eval(clamp(fc, float2(0.5), vMax0));
    }
    float4 col = sampleProgressive(fc, sigma, vMax0);
    float a = col.a;
    if (a > 1e-4) {
        float3 straight = col.rgb / a;
        float satBoost = 0.18 * smoothstep(0.0, 0.7, m);
        float luma = dot(straight, float3(0.2126, 0.7152, 0.0722));
        straight = clamp(luma + (straight - luma) * (1.0 + satBoost), 0.0, 1.0);
        float midTone = min(min(luma, 1.0 - luma) * 8.0, 1.0);
        float ign = fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715)))) - 0.5;
        straight = clamp(straight + (ign / 255.0) * smoothstep(0.0, 0.08, m) * midTone, 0.0, 1.0);
        col.rgb = straight * a;
    }
    return half4(col);
}
"""

private const val GradientBlurSigmaScale: Float = 2.25f
private const val MinSigma: Float = 0.3f
private const val ProgressiveStops: Int = 24
private const val ProgressiveMaxLod: Int = 6
private const val ProgressiveSigma1: Float = 2.31f
