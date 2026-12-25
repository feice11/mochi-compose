// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 桥外减弱值只在本模块内部传递

package ui.feice.mochi.material3.parts

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.theme.MochiTheme

// M3 运动令牌：时长取 m3-sys-motion duration，缓动取 m3-sys-motion easing。
// 弹簧取 M3 Expressive 弹簧令牌；颜色过渡用 Mochi 的 Settle 档位弹簧（组件规范）。
// 开关的滑动弹簧在 M3Switch.kt。

/** 桥外的减弱动态值（应用设置或系统）。MochiMaterialTheme 默认在桥内强制减弱时，M3 控件按这里的值执行。 */
internal val LocalM3OuterReduceMotion: ProvidableCompositionLocal<Boolean?> = compositionLocalOf { null }

/** M3 控件读取减弱动态：优先桥外值，不在桥内时与 [mochiReduceMotion] 一致。 */
@Composable
internal fun m3ReduceMotion(): Boolean = LocalM3OuterReduceMotion.current ?: mochiReduceMotion()

/** M3 standard：对勾退出前回顶的缓动。 */
internal val M3StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** M3 emphasized accelerate：对勾退出时的缩小缓动。 */
internal val M3EmphasizedAccelerateEasing: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** M3 emphasized decelerate：对勾进入时的描画缓动。 */
internal val M3EmphasizedDecelerateEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Mochi Settle 档位的颜色弹簧：0.28s 响应、临界阻尼。 */
internal val M3ColorSpring: SpringSpec<Color> = spring(dampingRatio = 1f, stiffness = MochiMotions.stiffnessFor(0.28f))

/** 相同尺寸只生成一次 G2 连续圆角轮廓；动画期间尺寸每帧变化时才重建。 */
internal class G2OutlineCache {
    private var width = -1f
    private var height = -1f
    private var radius = -1f
    private var outline: Outline? = null

    fun get(width: Float, height: Float, radius: Float): Outline {
        val cached = outline
        if (cached != null && width == this.width && height == this.height && radius == this.radius) return cached
        val corner = radius.coerceIn(0f, minOf(width, height) / 2f)
        return MochiContinuity.createRoundedRectangleOutline(Size(width, height), corner, corner, corner, corner).also {
            this.width = width
            this.height = height
            this.radius = radius
            outline = it
        }
    }

    /** 短边一半为半径的胶囊（开关轨道与拇指）。 */
    fun capsule(width: Float, height: Float): Outline = get(width, height, minOf(width, height) / 2f)
}

/** 白色高光打底的外观：深色 0.32 / 浅色 0.5，比 mochi 默认令牌亮一档——最强区被不透明的控件本体盖住。 */
@Composable
internal fun m3GlowWhiteSpec(): MochiGlowSpec =
    MochiGlowDefaults.spec(Color.White.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.32f else 0.5f))

/** 光晕半径相对基准半径的放大系数：体积光衰减前快后慢，基准边缘只剩约 17%，放大后衰减区落在基准内。 */
internal const val M3GlowRadiusFactor: Float = 1.25f

/** 配色晕染层的最大亮度。 */
internal const val M3GlowTintAlpha: Float = 0.65f

/** 光晕裁剪形状：以控件中心为圆心、半径取尺寸长边的圆，体积光衰减到零时才到边，视觉上不被裁切。 */
internal val M3HaloShape: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = size.maxDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        return Outline.Rounded(RoundRect(cx - r, cy - r, cx + r, cy + r, CornerRadius(r)))
    }
}
