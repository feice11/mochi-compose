// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.unit.IntRect
import ui.feice.mochi.utils.HostView

/** 绘制时更新窗口坐标。异步取样时复制四个边界值，避免动画期间逐帧分配矩形。 */
internal class SampleBounds {
    var left = 0
        private set
    var top = 0
        private set
    var right = 0
        private set
    var bottom = 0
        private set

    fun set(left: Int, top: Int, right: Int, bottom: Int) {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }
}

/** 从玻璃外沿取样亮度，和标签栏取色共用窗口缩略图。 */
internal class LiquidLumaSampler {
    @Volatile
    var luma: Float? = null
        internal set

    fun request(view: HostView, outer: SampleBounds, inner: SampleBounds) {
        if (outer.right - outer.left < 2 || outer.bottom - outer.top < 2) return
        WindowLumaCopy.requestLuma(view, outer, inner, this)
    }
}

internal expect object WindowLumaCopy {
    val available: Boolean

    fun onMotionStateChanged(active: Boolean)

    fun requestLuma(view: HostView, outer: SampleBounds, inner: SampleBounds, target: LiquidLumaSampler)

    fun requestColor(view: HostView, rect: IntRect, target: BackdropSampler)
}
