// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import ui.feice.mochi.effect.mask.Api31MaskedBlurBand
import ui.feice.mochi.effect.mask.GradientEdgeMaskCache
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.mask.ProgressivePyramid
import ui.feice.mochi.effect.mask.progressiveBlurReachPx
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.lerp

internal data class SheetHeaderEdgeBlurElement(
    val headerHeightPx: () -> Float,
    val expandFraction: () -> Float,
    val scrollFraction: () -> Float,
    val maxSigma: Dp,
    val fallbackColor: Color,
) : ModifierNodeElement<SheetHeaderEdgeBlurNode>() {
    override fun create(): SheetHeaderEdgeBlurNode = SheetHeaderEdgeBlurNode(
        headerHeightPx,
        expandFraction,
        scrollFraction,
        maxSigma,
        fallbackColor,
    )

    override fun update(node: SheetHeaderEdgeBlurNode) {
        val changed = node.headerHeightPx !== headerHeightPx ||
            node.expandFraction !== expandFraction ||
            node.scrollFraction !== scrollFraction ||
            node.maxSigma != maxSigma ||
            node.fallbackColor != fallbackColor
        node.headerHeightPx = headerHeightPx
        node.expandFraction = expandFraction
        node.scrollFraction = scrollFraction
        node.maxSigma = maxSigma
        node.fallbackColor = fallbackColor
        if (changed) node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "sheetHeaderEdgeBlur"
    }
}

internal class SheetHeaderEdgeBlurNode(
    var headerHeightPx: () -> Float,
    var expandFraction: () -> Float,
    var scrollFraction: () -> Float,
    var maxSigma: Dp,
    var fallbackColor: Color,
) : Modifier.Node(),
    DrawModifierNode {
    private var listLayer: GraphicsLayer? = null
    private var bandLayer: GraphicsLayer? = null
    private var pyramid: ProgressivePyramid? = null
    private var api31Band: Api31MaskedBlurBand? = null
    private val maskCache = GradientEdgeMaskCache()

    private fun releaseLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        pyramid?.release(ctx)
        pyramid = null
        api31Band?.release(ctx)
        api31Band = null
        bandLayer?.let { ctx?.releaseGraphicsLayer(it) }
        bandLayer = null
        listLayer?.let { ctx?.releaseGraphicsLayer(it) }
        listLayer = null
    }

    override fun onDetach() {
        releaseLayers()
    }

    override fun ContentDrawScope.draw() {
        val sFrac = scrollFraction().coerceIn(0f, 1f)
        if (sFrac <= 0.005f || size.width < 2f || size.height < 2f) {
            if (pyramid != null || api31Band != null || bandLayer != null || listLayer != null) {
                releaseLayers()
            }
            drawContent()
            return
        }
        val expFrac = expandFraction().coerceIn(0f, 1f)
        val combinedFactor = sFrac * (0.82f + 0.18f * expFrac)
        val headH = headerHeightPx().coerceAtLeast(24f)
        val softPx = lerp(22.dp.toPx(), 32.dp.toPx(), expFrac)
        // 将渐变 50% 线放在头部下沿以下，保证整个头部（含副标题）处于满强度模糊区，不与滚动列表叠字
        val mid = headH + softPx * 1.2f

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !MochiGraphics.blur || maxSigma <= 0.dp) {
            drawContent()
            val solidColor = fallbackColor.copy(alpha = 0.96f * combinedFactor)
            val solidH = headH.coerceAtMost(size.height)
            drawRect(color = solidColor, size = Size(size.width, solidH), blendMode = BlendMode.SrcOver)
            val tailH = (headH + softPx * 1.2f).coerceAtMost(size.height)
            if (tailH > solidH + 1f) {
                drawRect(
                    brush = MochiSmoothGradient.vertical(
                        solidColor,
                        fallbackColor.copy(alpha = 0f),
                        startY = solidH,
                        endY = tailH,
                    ),
                    topLeft = Offset(0f, solidH),
                    size = Size(size.width, tailH - solidH),
                    blendMode = BlendMode.SrcOver,
                )
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawApi33HeaderBand(mid, softPx, combinedFactor)
        } else {
            drawApi31HeaderBand(mid, softPx, combinedFactor)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun ContentDrawScope.drawApi33HeaderBand(mid: Float, softPx: Float, factor: Float) {
        val maxSigmaPx = maxSigma.toPx() * MochiGraphics.blurScale * 1.6f
        val sigma = maxSigmaPx * factor
        if (sigma < 0.3f) {
            releaseLayers()
            drawContent()
            return
        }
        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val bandBottom = min(h, ceil(mid + softPx * 1.05f).toInt() + 1)
        if (bandBottom <= 1) {
            drawContent()
            return
        }
        val reach = progressiveBlurReachPx(maxSigmaPx)
        val eb = min(h, bandBottom + reach)
        val ew = w.toFloat()

        val ctx = requireGraphicsContext()
        val content = listLayer ?: ctx.createGraphicsLayer().also { listLayer = it }
        content.record(IntSize(w, h)) {
            this@drawApi33HeaderBand.drawContent()
        }

        val out = bandLayer ?: ctx.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Auto
            bandLayer = it
        }
        val pyr = pyramid ?: ProgressivePyramid().also { pyramid = it }
        val qSigma = (sigma * 4f).roundToInt() / 4f

        pyr.render(
            ctx = ctx,
            density = this,
            layoutDirection = layoutDirection,
            outLayer = out,
            rawW = w,
            rawH = eb,
            outMinX = 0f,
            outMinY = 0f,
            outMaxX = ew,
            outMaxY = bandBottom.toFloat(),
            maxSigma = maxSigmaPx,
            activeSigma = qSigma.coerceAtLeast(0.3f),
            fullW = ew,
            fullH = h.toFloat(),
            frameX = 0f,
            frameY = 0f,
            mode = 0f,
            mid = round(mid),
            soft = softPx,
        ) {
            drawLayer(content)
        }

        if (bandBottom < h) {
            clipRect(0f, bandBottom.toFloat(), ew, h.toFloat()) {
                drawLayer(content)
            }
        }
        clipRect(0f, 0f, ew, bandBottom.toFloat()) {
            drawLayer(out)
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun ContentDrawScope.drawApi31HeaderBand(mid: Float, softPx: Float, factor: Float) {
        val qFactor = (factor * 16f).roundToInt() / 16f
        val sigmaPx = maxSigma.toPx() * MochiGraphics.blurScale * 1.6f * qFactor
        if (sigmaPx < 0.3f) {
            releaseLayers()
            drawContent()
            return
        }
        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val bandBottom = min(h, ceil(mid + softPx * 1.05f).toInt() + 1)
        if (bandBottom <= 1) {
            drawContent()
            return
        }
        val reachPx = ceil(sigmaPx * 2.5f).toInt() + 4
        val eb = min(h, bandBottom + reachPx)
        val ctx = requireGraphicsContext()
        val content = listLayer ?: ctx.createGraphicsLayer().also { listLayer = it }
        content.record(IntSize(w, h)) {
            this@drawApi31HeaderBand.drawContent()
        }
        if (bandBottom < h) {
            clipRect(0f, bandBottom.toFloat(), w.toFloat(), h.toFloat()) {
                drawLayer(content)
            }
        }
        val masks = maskCache.get(mid, softPx, bandBottom)
        val band = api31Band ?: Api31MaskedBlurBand().also { api31Band = it }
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
            sigmaPx = sigmaPx,
            blurMask = masks.first,
            sharpMask = masks.second,
        ) {
            drawLayer(content)
        }
    }
}
