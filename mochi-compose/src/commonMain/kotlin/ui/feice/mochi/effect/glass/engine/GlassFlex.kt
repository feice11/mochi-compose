// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.tanh
import ui.feice.mochi.utils.lerp

/** 按下时按长边抬起，跟手与回弹分别使用两组弹簧参数。 */
@Immutable
internal class GlassFlexSpec(
    val lift: Float,
    val threshold: Float,
    val response: Float,
    val damping: Float,
    val trackingResponse: Float,
    val trackingDamping: Float,
)

/**
 * 按控件尺寸选参数（_UIFlexInteraction 的自动档）：长边不到 120 用 ultraSmall；否则在 small（44）和 large（160）之间插值，
 * 放大量和阈值按短边插，弹簧按长边插
 */
internal fun glassFlexSpec(width: Float, height: Float): GlassFlexSpec {
    val long = max(width, height)
    if (long < 120f) return UltraSmall
    val a = ((min(width, height) - 44f) / (160f - 44f)).coerceIn(0f, 1f)
    val b = ((long - 44f) / (160f - 44f)).coerceIn(0f, 1f)
    return GlassFlexSpec(
        lift = lerp(Small.lift, Large.lift, a),
        threshold = lerp(Small.threshold, Large.threshold, a),
        response = lerp(Small.response, Large.response, b),
        damping = lerp(Small.damping, Large.damping, b),
        trackingResponse = lerp(Small.trackingResponse, Large.trackingResponse, b),
        trackingDamping = lerp(Small.trackingDamping, Large.trackingDamping, b),
    )
}

/** 按住时的目标：x / y 方向的缩放和控件的挪动（[size]、[down]、[finger] 同一单位，挪动也是这个单位） */
@Immutable
internal class GlassFlexTarget(val scaleX: Float, val scaleY: Float, val drift: Offset)

// 只采样玻璃本身的位移。手指在静止按钮上划过时，只应产生拖动形变，不叠加惯性。
internal class GlassFlexMotion {
    private var last: Offset? = null
    private var moving = false
    private var velocity = Offset.Zero
    private var acceleration = Offset.Zero

    fun reset() {
        last = null
        moving = false
        velocity = Offset.Zero
        acceleration = Offset.Zero
    }

    /** 位置用 dp。重新按下、窗口切换或帧间隔过长时从静止开始。 */
    fun sample(center: Offset, seconds: Float) {
        val previous = last
        if (previous == null || seconds !in 0.003f..<0.05f) {
            reset()
            last = center
            return
        }
        val step = (center - previous) * 0.3f
        last = previous + step
        val speed = step / seconds
        val next = if (moving) velocity + (speed - velocity) * 0.3f else speed
        val change = Offset(abs(next.x) - abs(velocity.x), abs(next.y) - abs(velocity.y)) / seconds
        acceleration = if (moving) acceleration + (change - acceleration) * 0.3f else change
        velocity = next
        moving = true
    }

    fun target(spec: GlassFlexSpec, width: Float, height: Float, down: Offset, finger: Offset, unit: Float): GlassFlexTarget {
        val longest = max(width, height).coerceAtLeast(1f)
        val lift = 1f + spec.lift * unit / longest
        val cap = lerp(0.12f, 0.02f, ((longest / unit - 44f) / 116f).coerceIn(0f, 1f))

        fun stretch(start: Float, end: Float, span: Float): Float {
            val inside = abs(end.coerceIn(0f, span) - start.coerceIn(0f, span))
            val amount = (abs(end - start) - 0.75f * inside) / (unit * spec.threshold)
            return cap * tanh(amount / cap)
        }

        // 沿运动轴拉长，横向收窄。大控件按 10 dp 限制形变，避免边缘大幅偏移。
        fun inertia(a: Float, span: Float): Float {
            val limit = min(0.1f, 10f * unit / span)
            val raw = a / 10000f * limit
            val bound = raw.coerceIn(-limit, limit)
            val tail = 2f * limit / 3f
            return bound + tail * tanh(0.55f * (raw - bound) / tail)
        }

        val x = stretch(down.x, finger.x, width)
        val y = stretch(down.y, finger.y, height)
        val xx = inertia(acceleration.x, width)
        val yy = inertia(acceleration.y, height)
        val driftX = width * (x * sign(finger.x - down.x) - 0.5f * xx * sign(velocity.x))
        val driftY = height * (y * sign(finger.y - down.y) - 0.5f * yy * sign(velocity.y))
        return GlassFlexTarget(
            scaleX = lift + x - y + xx - inertia(acceleration.y, width),
            scaleY = lift + y - x + yy - inertia(acceleration.x, height),
            drift = Offset(driftX, driftY),
        )
    }
}

/** _UIFlexInteractionSmallVariantSpec（associatedDimension 44） */
private val Small =
    GlassFlexSpec(lift = 16f, threshold = 6000f, response = 0.4f, damping = 0.375f, trackingResponse = 0.262f, trackingDamping = 0.625f)

/** _UIFlexInteractionUltraSmallVariantSpec：small 的子类，只把阈值改成 2000 */
private val UltraSmall =
    GlassFlexSpec(lift = 16f, threshold = 2000f, response = 0.4f, damping = 0.375f, trackingResponse = 0.262f, trackingDamping = 0.625f)

/** _UIFlexInteractionLargeVariantSpec（associatedDimension 160） */
private val Large =
    GlassFlexSpec(lift = 4f, threshold = 24000f, response = 0.36f, damping = 0.6f, trackingResponse = 0.314f, trackingDamping = 0.625f)
