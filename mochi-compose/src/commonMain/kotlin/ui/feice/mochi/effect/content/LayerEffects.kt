// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.glBlurEffect
import ui.feice.mochi.utils.needsGlBlur

/** 模糊前把画面缩小几倍。缩小后的 sigma 不低于 2，放大回来不露格子，细微的色带由 [drawBlurGrain] 打散。 */
internal fun blurDownsampleFor(sigma: Float): Int = when {
    sigma >= 8.5f -> 4
    sigma >= 4.25f -> 2
    else -> 1
}

/** 动画里的模糊半径档位：每翻一倍分 4 档，从 0.5px 到 64px，相邻两档看不出跳动 */
private const val StepsPerOctave = 4
private const val MinStepRadius = 0.5f
private const val MaxStep = 28
private val DecalBlurCache = arrayOfNulls<RenderEffect>(MaxStep + 1)

private fun blurStep(radius: Float): Int =
    (log2(radius.coerceAtLeast(MinStepRadius) / MinStepRadius) * StepsPerOctave).roundToInt().coerceIn(0, MaxStep)

private fun stepRadius(step: Int): Float = MinStepRadius * 2f.pow(step.toFloat() / StepsPerOctave)

/** 把半径落到最近的档位，半径连续变化时不必每帧重画。 */
internal fun steppedBlurRadius(radius: Float): Float = if (radius > 0f) stepRadius(blurStep(radius)) else 0f

/** 透明边缘的模糊，按档位全局共用同一批滤镜，动画途中不再每帧新建。 */
internal fun decalBlurEffect(radius: Float): RenderEffect {
    val step = blurStep(radius)
    val r = stepRadius(step)
    if (needsGlBlur) return layerBlurEffect(r, r, TileMode.Decal)
    return DecalBlurCache[step] ?: layerBlurEffect(r, r, TileMode.Decal).also { DecalBlurCache[step] = it }
}

internal fun layerBlurEffect(x: Float, y: Float, tileMode: TileMode): RenderEffect =
    if (needsGlBlur) glBlurEffect(x, y, tileMode) else BlurEffect(x, y, tileMode)

// GL 输出与输入等大，需把 Decal 模糊向外延伸的部分也录进去。
internal fun glBlurPadding(radius: Float): Int = if (needsGlBlur) ceil(3f * blurSigma(radius)).toInt() else 0

/** 先在内容自己的坐标内取样。外层 graphicsLayer 只负责缩放、平移和裁剪。 */
internal fun Modifier.glContentEffect(effect: DrawScope.() -> RenderEffect?): Modifier = this then ContentEffectElement(effect)

private data class ContentEffectElement(val effect: DrawScope.() -> RenderEffect?) : ModifierNodeElement<ContentEffectNode>() {
    override fun create(): ContentEffectNode = ContentEffectNode(effect)

    override fun update(node: ContentEffectNode) {
        node.effect = effect
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "glContentEffect"
    }
}

private class ContentEffectNode(var effect: DrawScope.() -> RenderEffect?) :
    Modifier.Node(),
    DrawModifierNode {
    private var input: GraphicsLayer? = null

    override fun ContentDrawScope.draw() {
        val filter = if (size.width >= 1f && size.height >= 1f) effect() else null
        if (filter == null) {
            release()
            drawContent()
            return
        }
        val layer = input ?: requireGraphicsContext().createGraphicsLayer().also { input = it }
        layer.record { this@draw.drawContent() }
        drawFilteredLayer(layer, filter)
    }

    private fun release() {
        val layer = input ?: return
        requireGraphicsContext().releaseGraphicsLayer(layer)
        input = null
    }

    override fun onDetach() {
        release()
    }
}
