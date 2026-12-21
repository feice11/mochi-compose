// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.effect.content.layerBlurEffect
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.chainRenderEffect
import ui.feice.mochi.utils.supportsBlur
import ui.feice.mochi.utils.supportsShaders

/**
 * iOS 玻璃菜单开合时的透镜（AnimationKit LiquidMorphAnimation，iOS 26.0 24A435 逆向）。
 *
 * 开合一开始，形变里的内容经过一层透镜：
 * - 透镜强度 [lens]：0 秒起以 dampingRatio 1、response 0.2 升到 1，展开 0.12 秒 / 收起 0.1 秒后
 *   以 dampingRatio 1、response 0.6（展开）/ 0.4（收起）落回 0（时间线上的「Lens on」「Lens off」）。
 * - 透镜的 SDF 位移：高 75pt × 强度 × min(短边 / 250pt, 1)，位移量同值（effect.height、displacementMap.inputAmount）。
 * - 内容的模糊和放大 [blur]：0 秒起以 blurInSpring（1.0 / 0.3）走到模糊 4、放大 s，延迟同上之后以 blurOutSpring（0.8 / 0.45）
 *   回到不模糊、不放大。s 按展开后的高度 h 在 blurOutMaxScale 1.65（h ≤ 215pt）到 blurOutMinScale 1.2（h ≥ 520pt）之间线性取。
 * - kick [kick]：弹出的那块（菜单）竖着平移 −80pt × f × (2u − 1)，0 秒起以 dampingRatio 1、response 0.2 踢出去，0.1 秒后回位。
 *   u = clamp((按钮中心 y − 菜单顶) / 菜单高, 0, 1)，f = clamp((菜单高 − 60pt) / 140pt, 0.5, 1)：按钮在菜单上方时菜单先往下沉再收回。
 *   来源 [source] 反方向踢 40pt × f × (2u − 1)，0.15 秒后回位。来源是菜单脱出来的那个按钮组（[MochiBarGroupDropdownItem]），
 *   单独的按钮本身就变成了菜单，没有留下的来源。
 * - 两块玻璃的融合 [smooth]：0 秒起以 dampingRatio 1、response 0.1 把玻璃组的光滑并集半径升到 20pt（Smooth on），
 *   0.1 秒后以 dampingRatio 1、response 0.6 落回 0（Smooth off）：菜单从按钮组里拉出来时两块连成一片，随后断开。
 */
internal class MenuLens {
    val lens = Animatable(0f)
    val blur = Animatable(0f)
    val kick = Animatable(0f)
    val source = Animatable(0f)
    val smooth = Animatable(0f)

    private var lastBlurRadius = -1f
    private var cachedBlurEffect: RenderEffect? = null
    private var lastCombinedBlurSigma = Float.NaN
    private var lastPanelLeft = Float.NaN
    private var lastPanelTop = Float.NaN
    private var lastPanelRight = Float.NaN
    private var lastPanelBottom = Float.NaN
    private var lastRadius = Float.NaN
    private var lastHeight = Float.NaN
    private var cachedCombinedEffect: RenderEffect? = null

    /**
     * 按开合走一遍时间线；再开 / 再关时打断上一遍，从当前值接着走。
     * [speed] 是 LiquidMorphAnimation settings 里的 speed：所有弹簧的 response 和延迟都除以它，各阶段比例和曲线形状不变
     */
    suspend fun run(open: Boolean, distortContent: Boolean, speed: Float = LensTimelineSpeed) = coroutineScope {
        fun spring(s: LensSpring) = MochiMotions.responseSpring(s.response / speed, s.damping)
        fun wait(ms: Long) = (ms / speed).toLong()
        if (distortContent) {
            launch { lens.animateTo(1f, spring(LensOn)) }
            launch { blur.animateTo(1f, spring(BlurInSpring)) }
        } else {
            lens.snapTo(0f)
            blur.snapTo(0f)
        }
        launch { kick.animateTo(1f, spring(KickOn)) }
        launch { source.animateTo(1f, spring(KickOn)) }
        launch { smooth.animateTo(1f, spring(SmoothOn)) }
        launch {
            delay(wait(150L))
            source.animateTo(0f, spring(KickOff))
        }
        delay(wait(100L))
        launch { kick.animateTo(0f, spring(KickOff)) }
        launch { smooth.animateTo(0f, spring(SmoothOff)) }
        if (!distortContent) return@coroutineScope
        if (open) delay(wait(20L))
        launch { lens.animateTo(0f, spring(if (open) LensOffGrow else LensOffShrink)) }
        launch { blur.animateTo(0f, spring(BlurOutSpring)) }
    }

    /** kick 的竖向平移（px）；[button] 是来源按钮，[target] 是展开后的面板 */
    fun kickOffset(density: Density, button: Rect, target: Rect): Float {
        val k = kick.value
        if (k == 0f || target.height <= 0f) return 0f
        val dens = density.density
        val u = ((button.center.y - target.top) / target.height).coerceIn(0f, 1f)
        val f = ((target.height / dens - 60f) / 140f).coerceIn(0.5f, 1f)
        return (-80f * dens) * f * (2f * u - 1f) * k
    }

    /** 来源（按钮组）的竖向平移（px），和 [kickOffset] 反方向、幅度一半 */
    fun sourceOffset(density: Density, button: Rect, target: Rect): Float {
        val k = source.value
        if (k == 0f || target.height <= 0f) return 0f
        val dens = density.density
        val u = ((button.center.y - target.top) / target.height).coerceIn(0f, 1f)
        val f = ((target.height / dens - 60f) / 140f).coerceIn(0.5f, 1f)
        return (40f * dens) * f * (2f * u - 1f) * k
    }

    /** 两块玻璃光滑并集的半径（px） */
    fun smoothRadius(density: Density): Float = 20f * density.density * smooth.value.coerceAtLeast(0f)

    /** 内容的放大倍数；[targetHeight] 是展开后面板的高度（px） */
    fun scale(density: Density, targetHeight: Float): Float {
        val b = blur.value.coerceAtLeast(0f)
        if (b == 0f) return 1f
        val h = targetHeight / density.density
        val t = ((h - 215f) / 305f).coerceIn(0f, 1f)
        val s = 1.65f + (1.2f - 1.65f) * t
        return 1f + (s - 1f) * b
    }

    /**
     * 内容图层的 RenderEffect：先位移、再模糊。[panel] 是图层坐标里的当前面板（已经按 [scale] 换算回放大前），
     * [radius] 是它的圆角；位移按 1 / [scale] 缩小，放大后屏幕上还是原生的量
     */
    fun effect(density: Density, panel: Rect, radius: Float, scale: Float): RenderEffect? {
        val l = lens.value.coerceAtLeast(0f)
        val b = blur.value.coerceAtLeast(0f)
        val dens = density.density
        val blurSigmaPx = BlurSigma.value * b * dens
        val blurEff = obtainBlurEffect(blurSigmaPx)
        if (!supportsShaders) return blurEff
        val k = min(min(panel.width, panel.height) * scale / (250f * dens), 1f)
        val height = (75f * dens) * l * k / scale
        if (height < 0.5f) return blurEff
        val clampedRadius = (radius / scale).coerceAtMost(min(panel.width, panel.height) / 2f)
        val prev = cachedCombinedEffect
        if (
            prev != null &&
            blurSigmaPx == lastCombinedBlurSigma &&
            panel.left == lastPanelLeft &&
            panel.top == lastPanelTop &&
            panel.right == lastPanelRight &&
            panel.bottom == lastPanelBottom &&
            clampedRadius == lastRadius &&
            height == lastHeight
        ) {
            return prev
        }
        val lensEffect = displacement(panel, clampedRadius, height)
        val combined = if (blurEff == null) lensEffect else chain(blurEff, lensEffect)
        lastCombinedBlurSigma = blurSigmaPx
        lastPanelLeft = panel.left
        lastPanelTop = panel.top
        lastPanelRight = panel.right
        lastPanelBottom = panel.bottom
        lastRadius = clampedRadius
        lastHeight = height
        cachedCombinedEffect = combined
        return combined
    }

    private fun obtainBlurEffect(sigma: Float): RenderEffect? {
        if (sigma <= 0.5f || !supportsBlur) return null
        val r = (sigma - 0.5f) / 0.57735f
        val prev = cachedBlurEffect
        if (prev != null && r == lastBlurRadius) return prev
        lastBlurRadius = r
        return layerBlurEffect(r, r, TileMode.Decal).also { cachedBlurEffect = it }
    }

    private fun displacement(panel: Rect, clampedRadius: Float, height: Float): RenderEffect {
        val s = SharedMenuLensShader.get() ?: MochiRuntimeShader(DISPLACEMENT_AGSL).also { SharedMenuLensShader.set(it) }
        s.setFloatUniform("rect", panel.left, panel.top, panel.right, panel.bottom)
        s.setFloatUniform("radius", clampedRadius)
        s.setFloatUniform("height", height)
        return s.renderEffect("content")
    }
}

/** 线程局部复用透镜 SDF 位移着色器，避免每次打开玻璃透镜菜单都重新编译 SkSL / AGSL */
private object SharedMenuLensShader : ThreadLocal<MochiRuntimeShader?>()

/** response / dampingRatio，按 speed 换算后才变成弹簧（见 [MenuLens.run]） */
private class LensSpring(val response: Float, val damping: Float)

/**
 * 透镜时间线整体加速倍数：下面的原生 response 和延迟都除以它。原生值（1）实机偏长，
 * 按用户要求整体缩到 0.8 倍（1.25），不改单个阶段，免得比例和曲线走样。
 */
private const val LensTimelineSpeed = 1.25f

private val LensOn = LensSpring(0.2f, 1f)
private val LensOffGrow = LensSpring(0.6f, 1f)
private val LensOffShrink = LensSpring(0.4f, 1f)
private val BlurInSpring = LensSpring(0.3f, 1f)
private val BlurOutSpring = LensSpring(0.45f, 0.8f)
private val BlurSigma = 4.dp
private val KickOn = LensSpring(0.2f, 1f)
private val KickOff = LensSpring(0.35f, 0.8f)
private val SmoothOn = LensSpring(0.1f, 1f)
private val SmoothOff = LensSpring(0.6f, 1f)

private fun chain(outer: RenderEffect, inner: RenderEffect): RenderEffect = chainRenderEffect(outer, inner)

/** 圆角矩形 SDF 的位移：离边 height 以内往里取样，边上偏移 height，按 1 - sqrt(t(2 - t)) 变小 */
internal const val DISPLACEMENT_AGSL = """
uniform shader content;
uniform float4 rect;
uniform float radius;
uniform float height;

float sdf(float2 p) {
    float2 c = (rect.xy + rect.zw) * 0.5;
    float2 h = (rect.zw - rect.xy) * 0.5;
    float2 q = abs(p - c) - h + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 p) {
    float depth = -sdf(p);
    if (depth <= 0.0 || depth >= height) return content.eval(p);
    float2 g = float2(sdf(p + float2(0.5, 0.0)) - sdf(p - float2(0.5, 0.0)), sdf(p + float2(0.0, 0.5)) - sdf(p - float2(0.0, 0.5)));
    float n = length(g);
    if (n < 1e-4) return content.eval(p);
    float t = depth / height;
    float off = height * (1.0 - sqrt(t * (2.0 - t)));
    return content.eval(p - g / n * off);
}
"""
