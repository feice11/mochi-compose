// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.parts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.drawG2RoundRect
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiShadowLevel
import ui.feice.mochi.theme.MochiShadows
import ui.feice.mochi.theme.lerp

/** 开关 / 滑块的 G2 平滑度（和其他组件一样的连续曲率胶囊） */
internal const val ControlSmoothing = 1f

/** 控件零件（拇指、分段选中块）默认阴影色的浓度：22% 黑，乘上 [MochiShadows.contact] 的系数 */
internal const val ControlShadowAlpha = 0.22f

/** 用 G2 连续曲率画一个胶囊（rect 的短边就是直径） */
internal fun DrawScope.drawG2Capsule(cache: G2PathCache, rect: Rect, color: Color, alpha: Float = 1f) {
    if (rect.width <= 0f || rect.height <= 0f) return
    drawPath(cache.get(rect, minOf(rect.width, rect.height) / 2f, ControlSmoothing), color, alpha = alpha)
}

/** 相同尺寸只生成一次轮廓。平移画布，避免从浮点坐标相减得到的宽度误差使缓存失效。 */
internal fun DrawScope.drawG2Capsule(cache: G2PathCache, topLeft: Offset, size: Size, color: Color, alpha: Float = 1f) {
    if (size.width <= 0f || size.height <= 0f) return
    val path = cache.getLocal(size.width, size.height, size.minDimension / 2f, ControlSmoothing)
    translate(topLeft.x, topLeft.y) { drawPath(path, color, alpha = alpha) }
}

/**
 * 开关 / 滑块的胶囊拇指（iOS 26 的样子，不做玻璃）：白色胶囊 + 柔和投影，按下时投影更深更软，叠按压高光。
 * @param lift 0..1，按下的程度（投影在 [MochiShadows.contact] 和 [MochiShadows.contactPressed] 之间变）
 * @param glowOrigin 这个 DrawScope 原点在 glow 坐标系里的位置
 */
internal fun DrawScope.drawPillThumb(
    rect: Rect,
    color: Color,
    shadow: Color,
    lift: Float,
    shadows: MochiShadows,
    glow: MochiGlowState?,
    path: G2PathCache,
    glowOrigin: Offset = Offset.Zero,
) {
    val g2 = path.get(rect, minOf(rect.width, rect.height) / 2f, ControlSmoothing)
    if (MochiGraphics.softShadows && shadow.alpha > 0f) {
        // 阴影按圆角矩形画（拖动时拇指每帧变形，按路径画会每帧生成一张不回收的模糊遮罩），本体按连续曲率的胶囊画在上面。
        // 半径大、颜色淡（iOS 拇指那种散开的影子），不是紧贴边缘的一圈灰
        drawMochiShadow(
            rect,
            minOf(rect.width, rect.height) / 2f,
            ThumbShadowCacheLocal.getOrSet(::ThumbShadowCache).resolve(shadows, lift, this),
            shadow,
            opaqueInterior = color.alpha >= 1f,
        )
        drawPath(g2, color)
    } else {
        // API 28 以下硬件加速不支持形状的 setShadowLayer：用几圈往外扩、越来越淡的连续曲率胶囊叠出一层软投影
        if (shadow.alpha > 0f) {
            val scratch = FallbackShadowScratch.getOrSet(::Path)
            val blur = (2.5f + 5f * lift).dp.toPx()
            val dy = (1f + 2f * lift).dp.toPx()
            val a = shadow.alpha * (0.6f + 0.4f * lift)
            val shadowBase = shadow.copy(alpha = 1f)
            for (k in FallbackShadowRings downTo 1) {
                val grow = blur * k / FallbackShadowRings
                val r = rect.inflate(grow).translate(0f, dy)
                val radius = minOf(r.width, r.height) / 2f
                drawG2RoundRect(
                    scratch,
                    r,
                    radius,
                    shadowBase,
                    alpha = a / FallbackShadowRings * (1f - (k - 1f) / FallbackShadowRings),
                )
            }
        }
        drawPath(g2, color)
    }
    if (glow != null && lift > 0.01f && glow.intensity > 0.01f) {
        // 不画亮边，只在按住期间叠柔和按压光
        drawGlow(glow, Outline.Generic(g2), glow.center - glowOrigin, intensityScale = lift.coerceIn(0f, 1f), base = color)
    }
}

private class ThumbShadowCache {
    private var lastContact: MochiShadowLevel? = null
    private var lastPressed: MochiShadowLevel? = null
    private var lastDensity = Float.NaN
    private var restShadow: MochiMetaballShadow? = null
    private var pressedShadow: MochiMetaballShadow? = null

    fun resolve(shadows: MochiShadows, lift: Float, density: Density): MochiMetaballShadow {
        val d = density.density
        if (lastContact != shadows.contact || lastPressed != shadows.contactPressed || lastDensity != d) {
            lastContact = shadows.contact
            lastPressed = shadows.contactPressed
            lastDensity = d
            restShadow = shadows.contact.resolve(density, false)
            pressedShadow = shadows.contactPressed.resolve(density, false)
        }
        if (lift <= 0f) return restShadow!!
        if (lift >= 1f) return pressedShadow!!
        return lerp(shadows.contact, shadows.contactPressed, lift).resolve(density, false)
    }
}

private inline fun <T : Any> ThreadLocal<T>.getOrSet(factory: () -> T): T = get() ?: factory().also(::set)

private val FallbackShadowScratch = ThreadLocal<Path>()
private val ThumbShadowCacheLocal = ThreadLocal<ThumbShadowCache>()

/** 低版本软投影叠几圈 */
private const val FallbackShadowRings = 4
