// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.toSize
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.windowOriginOnScreen

/**
 * 菜单 / 浮层锚点在屏幕上的位置。
 *
 * 锚点的屏幕位置在页面转场和列表滚动里每帧都在变（整页在缩放、平移），如果每帧都写进可观察状态甚至调 JNI 查窗口屏幕坐标，
 * 按钮所在的组合每帧都要分配数组或重组重画。因此浮层关闭期间仅标记坐标待刷新，按需读取时再惰性换算；
 * 浮层打开期间（[tracking]）才实时同步到状态，让浮层跟着锚点走。
 */
@Stable
internal class AnchorTracker {
    private var cachedRect: Rect = Rect.Zero
    private var hasRect: Boolean = false
    private var dirty: Boolean = false
    private var lastCoords: LayoutCoordinates? = null
    private var lastView: HostView? = null

    private var live by mutableStateOf(Rect.Zero)

    /** 最新的位置（不可观察，惰性换算） */
    val rect: Rect
        get() {
            if (dirty) refreshFromCoords()
            return cachedRect
        }

    /** 最新的锚点尺寸（无须换算屏幕原点） */
    val size: Size
        get() {
            val c = lastCoords
            if (c != null && c.isAttached) return c.size.toSize()
            return cachedRect.size
        }

    /** 浮层显示期间设为 true：位置变化会触发读 [observed] 的地方更新 */
    var tracking: Boolean = false
        set(value) {
            field = value
            if (value) {
                if (dirty) refreshFromCoords()
                if (live != cachedRect) live = cachedRect
            }
        }

    fun update(r: Rect) {
        lastCoords = null
        lastView = null
        dirty = false
        hasRect = true
        cachedRect = r
        if (tracking && live != r) live = r
    }

    fun update(coords: LayoutCoordinates, view: HostView) {
        lastCoords = coords
        lastView = view
        if (tracking || !hasRect) {
            val r = computeScreenRect(coords, view)
            cachedRect = r
            hasRect = true
            dirty = false
            if (tracking && live != r) live = r
        } else {
            dirty = true
        }
    }

    /** 组合里读：浮层显示期间跟着变，平时不因位置变化重组 */
    fun observed(): Rect {
        live
        return rect
    }

    private fun refreshFromCoords() {
        dirty = false
        val c = lastCoords
        val v = lastView
        if (c != null && c.isAttached && v != null) {
            cachedRect = computeScreenRect(c, v)
            hasRect = true
        }
    }

    private fun computeScreenRect(coords: LayoutCoordinates, view: HostView): Rect =
        Rect(coords.positionInWindow() + view.windowOriginOnScreen(), coords.size.toSize())
}
