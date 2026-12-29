// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min

private val LightOn = (2 * PI / 0.1).toFloat()
private val LightOff = (2 * PI / 0.5).toFloat()
private val Follow = (2 * PI / 0.15).toFloat()

/** 整体提亮与局部光斑分开推进。长拖只散开局部光斑，松手再一起淡出。坐标单位为 dp。 */
internal class GlassButtonGlow {
    private val plate = LiquidSpring(LightOn, 1f)
    private val spot = LiquidSpring(LightOn, 1f)
    private val spread = LiquidSpring(LightOff, 1f, 1f)
    private val x = LiquidSpring(Follow, 1f)
    private val y = LiquidSpring(Follow, 1f)
    private var start = Offset.Zero
    private var dispersed = false
    private var pending = false

    val matrix get() = plate.x
    val intensity get() = spot.x
    val growth get() = spread.x
    val position get() = Offset(x.x, y.x)

    fun press(at: Offset) {
        start = at
        dispersed = false
        pending = true
        x.snap(at.x)
        y.snap(at.y)
        spread.snap(1f)
        spot.snap(0f)
    }

    fun drag(at: Offset) {
        if ((at - start).getDistanceSquared() > 50f * 50f) dispersed = true
        x.target = at.x
        y.target = at.y
    }

    /** 两个显示帧之间完成的轻触也有一次亮起。静止后停表，指尖移动时再唤醒。 */
    fun step(seconds: Float, held: Boolean, reduced: Boolean): Boolean {
        val active = held || pending
        pending = false
        plate.target = if (active) 1f else 0f
        spot.target = if (!active) {
            0f
        } else if (dispersed) {
            0.5f
        } else {
            1f
        }
        spread.target = if (!active) {
            4f
        } else if (dispersed) {
            2f
        } else {
            1f
        }
        plate.omega = if (active) LightOn else LightOff
        spot.omega = if (active && !dispersed) LightOn else LightOff
        spread.omega = spot.omega
        if (reduced) {
            plate.snap(plate.target)
            spot.snap(spot.target)
            spread.snap(1f)
            x.snap(x.target)
            y.snap(y.target)
        } else {
            plate.step(seconds)
            spot.step(seconds)
            spread.step(seconds)
            follow(x, seconds)
            follow(y, seconds)
        }
        if (active != held || !plate.settled || !spot.settled || !spread.settled || !x.settled || !y.settled) return true
        plate.snap(plate.target)
        spot.snap(spot.target)
        spread.snap(spread.target)
        x.snap(x.target)
        y.snap(y.target)
        return false
    }

    private fun follow(axis: LiquidSpring, seconds: Float) {
        axis.step(seconds)
        // 大坐标下，末段位移可能小于 Float 的最小间隔。此时速度不会归零。
        if (abs(axis.x - axis.target) < 0.01f && abs(axis.v) < 0.5f) axis.snap(axis.target)
    }

    companion object {
        // 用现有高斯光斑匹配模糊圆盘的峰值和方差。着色器自带 0.33 的峰值系数。
        fun sigma(shortSide: Float, growth: Float) = min(160f, 1.5f * shortSide) * 0.559017f * growth

        fun plateWeight(longSide: Float, shortSide: Float) = if (longSide < 120f) 1f else 1f - ((shortSide - 44f) / 116f).coerceIn(0f, 1f)

        fun spotWeight(longSide: Float, shortSide: Float): Float {
            val weight = if (longSide < 120f) 1f else 0.2f + 0.1f * plateWeight(longSide, shortSide)
            return weight * (0.39346934f / 0.33f)
        }
    }
}
