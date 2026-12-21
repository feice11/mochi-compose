// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.effect.content.layerBlurEffect
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.theme.MochiShadowLevel
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.supportsBlur

/** 和 DropdownMorph 里 0.3.0 的阻尼弹簧同一公式（回应条与上下文菜单舞台复用） */
internal fun menuDampedSpring(stiffness: Float, ratio: Float, t: Float): Float {
    if (t <= 0f) return 0f
    val w = sqrt(stiffness)
    if (ratio >= 0.9999f) {
        return 1f - exp(-w * t) * (1f + w * t)
    }
    val wd = w * sqrt(1f - ratio * ratio)
    return 1f - exp(-ratio * w * t) * (cos(wd * t) + ratio * w / wd * sin(wd * t))
}

/** 0.3.0 菜单打开弹簧（同 DropdownMorph.openSpring） */
internal fun menuOpenSpring(t: Float): Float = menuDampedSpring(400f, 0.754f, t)

/** 单槽高斯模糊缓存：按 0.5px 量化复用 */
internal class BlurEffectCache {
    private var lastRadius = -1f
    private var cached: RenderEffect? = null

    fun get(sigma: Float, visibleAlpha: Float = 1f, minSigma: Float = 0.6f): RenderEffect? {
        if (visibleAlpha <= 0.001f || sigma < minSigma || !supportsBlur) return null
        val r = (((sigma - 0.5f) / 0.57735f) * 2f).roundToInt() * 0.5f
        if (r < 0.5f) return null
        val prev = cached
        if (prev != null && r == lastRadius) return prev
        lastRadius = r
        return layerBlurEffect(r, r, TileMode.Decal).also { cached = it }
    }
}

/**
 * 精确半径单槽高斯模糊缓存（零量化误差，严格保持与 [morphBlur] 完全一致的半径）：
 * 当图层已不可见（`visibleAlpha <= 0.0005f`，8-bit 舍入恒为 0）时返回 null，避免为全透明帧创建和执行离屏模糊。
 */
internal class ExactBlurEffectCache {
    private var lastRadius = -1f
    private var cached: RenderEffect? = null

    fun get(sigma: Float, visibleAlpha: Float = 1f): RenderEffect? {
        if (visibleAlpha <= 0.0005f || sigma < 0.6f || !supportsBlur) return null
        val r = (sigma - 0.5f) / 0.57735f
        val prev = cached
        if (prev != null && r == lastRadius) return prev
        lastRadius = r
        return layerBlurEffect(r, r, TileMode.Decal).also { cached = it }
    }
}

/**
 * 预先将起止颜色转换到 Oklab 空间并缓存上一帧插值结果：
 * 与 [androidx.compose.ui.graphics.lerp] 浮点逐位等价，省去动画每帧重复将常量起止色做 sRGB→Oklab 幂运算，
 * 并在 `start == stop`、`t <= 0f`、`t >= 1f`（如弹簧越过 1 后的回弹段与稳态）直接零计算返回。
 */
internal class OklabColorLerpCache {
    private var cachedStart: Color = Color.Unspecified
    private var cachedStop: Color = Color.Unspecified
    private var startOklab: Color = Color.Unspecified
    private var stopOklab: Color = Color.Unspecified
    private var lastFraction: Float = Float.NaN
    private var lastResult: Color = Color.Unspecified

    fun lerp(start: Color, stop: Color, fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        if (start == stop || t <= 0f) return start
        if (t >= 1f) return stop
        if (start != cachedStart || stop != cachedStop) {
            cachedStart = start
            cachedStop = stop
            startOklab = start.convert(ColorSpaces.Oklab)
            stopOklab = stop.convert(ColorSpaces.Oklab)
            lastFraction = Float.NaN
        }
        if (t == lastFraction) return lastResult
        lastFraction = t
        val a = startOklab
        val b = stopOklab
        val mixed = Color(
            lerp(a.red, b.red, t),
            lerp(a.green, b.green, t),
            lerp(a.blue, b.blue, t),
            lerp(a.alpha, b.alpha, t),
            ColorSpaces.Oklab,
        ).convert(stop.colorSpace)
        lastResult = mixed
        return mixed
    }
}

/**
 * 菜单阴影插值与像素换算缓存：
 * - 消除每帧 `lerp(rest, floating, t).resolve(...)` 产生的中间 [MochiShadowLevel] 堆对象；
 * - `visibility <= 0f`（如液态玻璃模式）直接返回 [MochiMetaballShadow.None]；
 * - 稳态或弹簧过冲钳制段（`t == 1f`、`visibility == 1f`）直接命中缓存，零分配。
 */
internal class MenuShadowCache {
    private var lastStart: MochiShadowLevel? = null
    private var lastStop: MochiShadowLevel? = null
    private var lastFraction = Float.NaN
    private var lastDensity = Float.NaN
    private var lastDark = false
    private var lastVisibility = Float.NaN
    private var cached: MochiMetaballShadow = MochiMetaballShadow.None

    fun resolve(
        start: MochiShadowLevel,
        stop: MochiShadowLevel,
        fraction: Float,
        density: Density,
        dark: Boolean,
        visibility: Float,
    ): MochiMetaballShadow {
        if (visibility <= 0f) return MochiMetaballShadow.None
        val t = fraction.coerceIn(0f, 1f)
        val dens = density.density
        if (
            start == lastStart &&
            stop == lastStop &&
            t == lastFraction &&
            dens == lastDensity &&
            dark == lastDark &&
            visibility == lastVisibility
        ) {
            return cached
        }
        val resolved = with(density) {
            val aOff = Dp(start.ambientOffset.value + (stop.ambientOffset.value - start.ambientOffset.value) * t).toPx()
            val aBlur = Dp(start.ambientBlur.value + (stop.ambientBlur.value - start.ambientBlur.value) * t).toPx().coerceAtLeast(0.5f)
            val aInset = Dp(start.ambientInset.value + (stop.ambientInset.value - start.ambientInset.value) * t).toPx()
            val kOff = Dp(start.keyOffset.value + (stop.keyOffset.value - start.keyOffset.value) * t).toPx()
            val kBlur = Dp(start.keyBlur.value + (stop.keyBlur.value - start.keyBlur.value) * t).toPx().coerceAtLeast(0.5f)
            val aAlphaBase = if (dark) {
                start.ambientAlphaDark + (stop.ambientAlphaDark - start.ambientAlphaDark) * t
            } else {
                start.ambientAlpha + (stop.ambientAlpha - start.ambientAlpha) * t
            }
            val kAlphaBase = if (dark) {
                start.keyAlphaDark + (stop.keyAlphaDark - start.keyAlphaDark) * t
            } else {
                start.keyAlpha + (stop.keyAlpha - start.keyAlpha) * t
            }
            MochiMetaballShadow(
                ambientOffset = aOff,
                ambientSigma = aBlur,
                ambientAlpha = aAlphaBase * visibility,
                keyOffset = kOff,
                keySigma = kBlur,
                keyAlpha = kAlphaBase * visibility,
                ambientInset = aInset,
            )
        }
        lastStart = start
        lastStop = stop
        lastFraction = t
        lastDensity = dens
        lastDark = dark
        lastVisibility = visibility
        cached = resolved
        return resolved
    }

    fun resolveSingle(level: MochiShadowLevel, density: Density, dark: Boolean, visibility: Float): MochiMetaballShadow =
        resolve(level, level, 0f, density, dark, visibility)
}
