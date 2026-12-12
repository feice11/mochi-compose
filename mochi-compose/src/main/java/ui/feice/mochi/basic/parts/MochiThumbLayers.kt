// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.parts

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.abs
import kotlin.math.roundToInt
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.barGlassSource
import ui.feice.mochi.effect.glass.glassFor
import ui.feice.mochi.effect.glass.mochiLayerBackdrop
import ui.feice.mochi.effect.glass.rememberMochiCombinedBackdrop
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalMochiLiquidThumbs
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp

internal enum class ThumbLens(val trackScale: Float, val refractionHeight: Dp, val refractionAmount: Dp) {
    Toggle(0.75f, 5.dp, 10.dp),
    Slider(1f, 10.dp, 14.dp),
}

private val LightThumbHighlight = Highlight.Ambient.copy(
    width = Highlight.Ambient.width / 1.5f,
    blurRadius = Highlight.Ambient.blurRadius / 1.5f,
)

private val DarkThumbHighlight = Highlight(
    width = 0.9.dp,
    blurRadius = 0.25.dp,
    style = HighlightStyle.Default(color = Color.White.copy(alpha = 0.85f), blendMode = BlendMode.SrcOver, falloff = 0.65f),
)

@Composable
internal fun BoxScope.MochiThumbLayers(
    liquid: Boolean,
    press: () -> Float,
    optics: ThumbLens,
    bounds: Density.(Size) -> Rect,
    lensBounds: Density.(Size, ScaleFactor) -> Rect,
    modifier: Modifier = Modifier,
    lensScale: (() -> ScaleFactor)? = null,
    drawThumb: DrawScope.(Rect) -> Unit,
) {
    fun scaleFactor(): ScaleFactor {
        lensScale?.let { return it() }
        val zoom = lerp(1f, 1.5f, press().coerceIn(0f, 1f))
        return ScaleFactor(zoom, zoom)
    }
    val opticalBounds: Density.(Size) -> Rect = { size -> lensBounds(size, scaleFactor()) }
    val showLens = if (liquid) {
        val currentPress by rememberUpdatedState(press)
        val currentScale by rememberUpdatedState(lensScale)
        val pressed by remember {
            derivedStateOf {
                currentPress() > 0.001f ||
                    currentScale?.invoke()?.let { abs(it.scaleX - 1f) > 0.001f || abs(it.scaleY - 1f) > 0.001f } == true
            }
        }
        pressed
    } else {
        false
    }
    val thumb = Modifier.drawBehind {
        if (showLens) {
            val rect = opticalBounds(size)
            if (rect.width > 0f && rect.height > 0f) {
                val factor = scaleFactor()
                scale(factor.scaleX, factor.scaleY, rect.center) { drawThumb(rect) }
            }
        } else {
            val rect = bounds(size)
            if (rect.width > 0f && rect.height > 0f) drawThumb(rect)
        }
    }
    if (!showLens) {
        Spacer(Modifier.matchParentSize().then(modifier).then(thumb))
    } else {
        val track = rememberLayerBackdrop()
        Spacer(Modifier.matchParentSize().recordThumbSource(track, opticalBounds, ::scaleFactor).then(modifier))
        val sampledTrack = rememberBackdrop(track) { drawTrack ->
            val progress = press().coerceIn(0f, 1f)
            scale(lerp(2f / 3f, optics.trackScale, progress), optics.trackScale * progress) { drawTrack() }
        }
        ThumbLensOverlay(
            sampledTrack,
            press,
            opticalBounds,
            ::scaleFactor,
            optics.refractionHeight,
            optics.refractionAmount,
            8.dp,
            useControlSurface = true,
        )
        Spacer(
            Modifier.matchParentSize()
                .graphicsLayer {
                    // Keep the expanding thumb visible outside the track during the fade.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = 1f - press().coerceIn(0f, 1f)
                }
                .then(thumb),
        )
    }
}

/** Record all source pixels for the lens; draw them directly only outside its outline. */
@Composable
internal fun Modifier.recordThumbSource(track: LayerBackdrop, lensBounds: Density.(Size) -> Rect, lensScale: () -> ScaleFactor): Modifier {
    val mask = remember { Path() }
    val matrix = remember { Matrix() }
    return this.drawWithContent {
        val rect = lensBounds(size)
        val factor = lensScale()
        val width = rect.width.roundToInt().toFloat()
        val height = rect.height.roundToInt().toFloat()
        if (width <= 0f || height <= 0f) {
            drawContent()
        } else {
            val topLeft = Offset(
                rect.left.roundToInt() + width * (1f - factor.scaleX) / 2f,
                rect.top.roundToInt() + height * (1f - factor.scaleY) / 2f,
            )
            mask.rewind()
            mask.addOutline(MochiCapsule.createOutline(Size(width, height), layoutDirection, this))
            matrix.reset()
            matrix.scale(factor.scaleX, factor.scaleY)
            mask.transform(matrix)
            mask.translate(topLeft)
            clipPath(mask, ClipOp.Difference) { this@drawWithContent.drawContent() }
        }
    }.mochiLayerBackdrop(track)
}

@Composable
internal fun BoxScope.ThumbLensOverlay(
    source: Backdrop,
    press: () -> Float,
    lensBounds: Density.(Size) -> Rect,
    lensScale: () -> ScaleFactor,
    refractionHeight: Dp,
    refractionAmount: Dp,
    restBlur: Dp,
    useControlSurface: Boolean = false,
) {
    val surface = barGlassSource()?.layer
    val fill = if (useControlSurface && surface == null) {
        val sources = LocalGlassSources.current
        val card = sources.controlSurface
        if (card.alpha > 0f && card.alpha < 1f) card.compositeOver(sources.sheetSurface?.invoke() ?: Color.Transparent) else card
    } else {
        Color.Transparent
    }
    val backdrop = if (surface != null) {
        rememberMochiCombinedBackdrop(surface, source)
    } else if (fill.alpha == 1f) {
        val painted = rememberCanvasBackdrop { drawRect(fill) }
        rememberMochiCombinedBackdrop(painted, source)
    } else {
        source
    }
    // Separate spectral samples of an isolated track also separate its alpha, producing false colors on a neutral surface.
    val disperse = !useControlSurface || surface != null || fill.alpha == 1f
    val highlight = if (MochiTheme.colorScheme.isDark && !useControlSurface) DarkThumbHighlight else LightThumbHighlight
    val currentBounds by rememberUpdatedState(lensBounds)
    val density = LocalDensity.current
    val lensLayout = remember(density) {
        var available = Size.Unspecified
        var pixelSize: State<IntSize>? = null
        Modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val outer = Size(width.toFloat(), height.toFloat())
            if (available != outer) {
                available = outer
                pixelSize = derivedStateOf {
                    val rect = currentBounds(density, outer)
                    IntSize(rect.width.roundToInt().coerceAtLeast(0), rect.height.roundToInt().coerceAtLeast(0))
                }
            }
            // Dragging normally changes only placement. Remeasure the backdrop only for a new pixel size.
            val size = checkNotNull(pixelSize).value
            val thumbLayer = measurable.measure(Constraints.fixed(size.width, size.height))
            layout(width, height) {
                val rect = currentBounds(density, outer)
                thumbLayer.place(rect.left.roundToInt(), rect.top.roundToInt())
            }
        }
    }
    Spacer(
        Modifier.matchParentSize().then(lensLayout)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { MochiCapsule },
                effects = {
                    val progress = press().coerceIn(0f, 1f)
                    blur(restBlur.toPx() * (1f - progress))
                    lens(
                        refractionHeight.toPx() * progress,
                        refractionAmount.toPx() * progress,
                        chromaticAberration = disperse,
                    )
                },
                highlight = {
                    highlight.copy(alpha = press().coerceIn(0f, 1f))
                },
                shadow = { Shadow(radius = 4.dp, color = Color.Black.copy(alpha = 0.05f * press().coerceIn(0f, 1f))) },
                layerBlock = {
                    val factor = lensScale()
                    scaleX = factor.scaleX
                    scaleY = factor.scaleY
                },
                innerShadow = {
                    val progress = press().coerceIn(0f, 1f)
                    InnerShadow(radius = 4.dp * progress, alpha = progress)
                },
            ),
    )
}

@Composable
internal fun usesLiquidThumb(): Boolean {
    if (!LocalMochiLiquidThumbs.current || !MochiGraphics.shaders) return false
    val material = MochiTheme.materials.glassFor(GlassRole.Control) ?: return false
    return material.style != MochiGlassStyle.Frosted
}
