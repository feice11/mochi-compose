// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.kyant.backdrop.Backdrop
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.effect.glass.resolveSharedBackdrop
import ui.feice.mochi.effect.mask.MultiOctaveBlurBand
import ui.feice.mochi.effect.mask.OctaveGradientMaskCache
import ui.feice.mochi.effect.mask.progressiveBlurReachPx
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.RuntimeBrush
import ui.feice.mochi.utils.saturatedBlur
import ui.feice.mochi.utils.supportsBlur
import ui.feice.mochi.utils.supportsShaders

/** 容器内顶部通知的动态渐进模糊纱幕（Android 12+ 四阶原生高斯混合）。 */
internal fun Modifier.notificationBlurVeil(
    bottomPx: () -> Float,
    progress: () -> Float,
    maxSigma: Dp = MochiNotificationDefaults.VeilBlurSigma,
    softness: Dp = MochiNotificationDefaults.VeilSoftness,
): Modifier = this then NotificationBlurVeilElement(bottomPx, progress, maxSigma, softness, backdrop = null, sourceTick = null)

/** 窗口级浮层中的顶部动态渐进模糊纱幕。 */
@Composable
internal fun WindowNotificationBlurVeil(
    backdrop: Backdrop?,
    bottomPx: () -> Float,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    maxSigma: Dp = MochiNotificationDefaults.VeilBlurSigma,
    softness: Dp = MochiNotificationDefaults.VeilSoftness,
) {
    if (backdrop == null || !supportsBlur || MochiGraphics.level < MochiGraphicsLevel.High) {
        return
    }
    val shared = backdrop.resolveSharedBackdrop()
    val redrawEpoch = remember { mutableIntStateOf(0) }
    DisposableEffect(shared) {
        if (shared == null) return@DisposableEffect onDispose {}
        val listener: () -> Unit = { redrawEpoch.intValue++ }
        shared.registerRedrawListener(listener)
        onDispose { shared.unregisterRedrawListener(listener) }
    }
    Spacer(
        modifier
            .fillMaxSize()
            .then(
                NotificationBlurVeilElement(
                    bottomPx = bottomPx,
                    progress = progress,
                    maxSigma = maxSigma,
                    softness = softness,
                    backdrop = backdrop,
                    sourceTick = { redrawEpoch.intValue },
                ),
            )
            .drawWithContent { drawContent() },
    )
}

private data class NotificationBlurVeilElement(
    val bottomPx: () -> Float,
    val progress: () -> Float,
    val maxSigma: Dp,
    val softness: Dp,
    val backdrop: Backdrop?,
    val sourceTick: (() -> Int)?,
) : ModifierNodeElement<NotificationBlurVeilNode>() {
    override fun create(): NotificationBlurVeilNode = NotificationBlurVeilNode(bottomPx, progress, maxSigma, softness, backdrop, sourceTick)

    override fun update(node: NotificationBlurVeilNode) {
        val changed = node.bottomPx !== bottomPx ||
            node.progress !== progress ||
            node.maxSigma != maxSigma ||
            node.softness != softness ||
            node.backdrop !== backdrop ||
            node.sourceTick !== sourceTick
        node.bottomPx = bottomPx
        node.progress = progress
        node.maxSigma = maxSigma
        node.softness = softness
        node.backdrop = backdrop
        node.sourceTick = sourceTick
        if (changed) node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "notificationBlurVeil"
    }
}

private class NotificationBlurVeilNode(
    var bottomPx: () -> Float,
    var progress: () -> Float,
    var maxSigma: Dp,
    var softness: Dp,
    var backdrop: Backdrop?,
    var sourceTick: (() -> Int)?,
) : Modifier.Node(),
    DrawModifierNode,
    LayoutAwareModifierNode,
    GlobalPositionAwareModifierNode {
    private var rawCapLayer: GraphicsLayer? = null
    private var band: MultiOctaveBlurBand? = null
    private val maskCache = OctaveGradientMaskCache()
    private var coordinates: LayoutCoordinates? = null

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override fun onDetach() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        band?.release(ctx)
        band = null
        rawCapLayer?.let { ctx?.releaseGraphicsLayer(it) }
        rawCapLayer = null
        coordinates = null
    }

    override fun ContentDrawScope.draw() {
        sourceTick?.invoke()
        val srcBackdrop = backdrop
        val canBlur = supportsBlur && size.width >= 1f && size.height >= 1f
        val a = if (canBlur) progress().coerceIn(0f, 1f) else 0f
        val bot = if (canBlur) bottomPx() else 0f
        if (!canBlur || a <= 0.002f || bot <= 1f) {
            if (srcBackdrop == null) drawContent()
            return
        }
        drawVeil(srcBackdrop, bot, a)
    }

    private fun ContentDrawScope.drawVeil(srcBackdrop: Backdrop?, bot: Float, a: Float) {
        val maxSigmaPx = maxSigma.toPx()
        val qSigma = if (a >= 0.999f) maxSigmaPx else ((maxSigmaPx * a) * 4f).roundToInt() / 4f
        if (qSigma < 0.3f) {
            if (srcBackdrop == null) drawContent()
            return
        }
        val w = ceil(size.width).toInt()
        val h = ceil(size.height).toInt()
        val softPx = softness.toPx().coerceAtLeast(1f)
        val mid = bot + 16f * density
        val bandBottom = min(h, ceil(mid + softPx * 0.85f).toInt() + 1)
        if (bandBottom <= 1) {
            if (srcBackdrop == null) drawContent()
            return
        }
        val reachPx = progressiveBlurReachPx(maxSigmaPx)
        val capH = min(h, bandBottom + reachPx)
        val ctx = requireGraphicsContext()
        val hostCoords = coordinates?.takeIf { it.isAttached } ?: requireLayoutCoordinates()
        val raw = rawCapLayer ?: ctx.createGraphicsLayer().also {
            it.clip = true
            rawCapLayer = it
        }
        raw.record(IntSize(w, capH)) {
            if (srcBackdrop != null) {
                with(srcBackdrop) { drawBackdrop(this@record, hostCoords, null) }
            } else {
                clipRect(0f, 0f, w.toFloat(), capH.toFloat()) {
                    this@drawVeil.drawContent()
                }
            }
        }
        if (srcBackdrop == null && bandBottom < h) {
            clipRect(0f, bandBottom.toFloat(), w.toFloat(), h.toFloat()) {
                this@drawVeil.drawContent()
            }
        }
        val masks = maskCache.get(mid, softPx, bandBottom)
        val blurBand = band ?: MultiOctaveBlurBand(boostSaturation = false).also { band = it }
        blurBand.renderAndDraw(
            scope = this,
            ctx = ctx,
            visLeft = 0,
            visTop = 0,
            visRight = w,
            visBottom = bandBottom,
            extLeft = 0,
            extTop = 0,
            extRight = w,
            extBottom = capH,
            sigmaPx = qSigma,
            masks = masks,
            includeSharp = srcBackdrop == null,
        ) {
            drawLayer(raw)
        }
    }
}
