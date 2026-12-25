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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.shape.MochiContinuity

// M3 运动令牌：时长取 m3-sys-motion duration，缓动取 m3-sys-motion easing。
// 弹簧取 M3 Expressive 弹簧令牌；颜色过渡用 Mochi 的 Settle 档位弹簧（组件规范）。
// 开关的位移与拇指形变不在此列：分别用 Mochi 的 Control 与 Bounce 档位弹簧（MochiMotionTokens）。

/** 桥外的减弱动态值（应用设置或系统）。MochiMaterialTheme 默认在桥内强制减弱时，M3 控件按这里的值执行。 */
internal val LocalM3OuterReduceMotion: ProvidableCompositionLocal<Boolean?> = compositionLocalOf { null }

/** M3 控件读取减弱动态：优先桥外值，不在桥内时与 [mochiReduceMotion] 一致。 */
@Composable
internal fun m3ReduceMotion(): Boolean = LocalM3OuterReduceMotion.current ?: mochiReduceMotion()

/** 开关拇指形变的转折点：0 → 未选中圆，0.6 → 32×22 胶囊，1 → 选中圆。 */
internal const val M3ThumbMorphWaypoint = 0.6f

/** 按压 / 松开时拇指大小变化的时长。 */
internal const val M3ThumbPressMillis = 100

/** M3 emphasized：双段贝塞尔路径，先急起后缓收。用于松手回到未选中侧的按压过渡。 */
internal val M3EmphasizedEasing: Easing = M3PathEasing(
    CubicSegment(0f, 0f, 0.05f, 0f, 0.133333f, 0.06f, 0.166666f, 0.4f),
    CubicSegment(0.166666f, 0.4f, 0.208333f, 0.82f, 0.25f, 1f, 1f, 1f),
)

/** M3 standard：按压形变缓动。 */
internal val M3StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** M3 emphasized accelerate：对勾退出时的缩小缓动。 */
internal val M3EmphasizedAccelerateEasing: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** M3 emphasized decelerate：对勾进入时的描画缓动。 */
internal val M3EmphasizedDecelerateEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Mochi Settle 档位的颜色弹簧：0.28s 响应、临界阻尼。 */
internal val M3ColorSpring: SpringSpec<Color> = spring(dampingRatio = 1f, stiffness = MochiMotions.stiffnessFor(0.28f))

/** 一条三次贝塞尔线段（x 单调递增）。 */
internal data class CubicSegment(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val x3: Float,
    val y3: Float,
) {
    /** 给定 x 用牛顿迭代解出参数 t 后返回 y。 */
    fun solveY(x: Float): Float {
        var t = ((x - x0) / (x3 - x0)).coerceIn(0f, 1f)
        for (i in 0 until 8) {
            val error = cubic(x0, x1, x2, x3, t) - x
            if (error in -1e-5f..1e-5f) break
            val slope = cubicSlope(x0, x1, x2, x3, t)
            if (slope < 1e-6f) break
            t = (t - error / slope).coerceIn(0f, 1f)
        }
        return cubic(y0, y1, y2, y3, t)
    }
}

private fun cubic(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val u = 1f - t
    return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3
}

private fun cubicSlope(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val u = 1f - t
    return 3f * u * u * (p1 - p0) + 6f * u * t * (p2 - p1) + 3f * t * t * (p3 - p2)
}

/** 按 x 分段的路径缓动：每段内部解三次贝塞尔。 */
internal class M3PathEasing(private val first: CubicSegment, private val second: CubicSegment) : Easing {
    override fun transform(fraction: Float): Float {
        val x = fraction.coerceIn(0f, 1f)
        return (if (x <= first.x3) first else second).solveY(x)
    }
}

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
