// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize

internal expect fun isDiscreteWheelScroll(event: PointerEvent): Boolean

internal expect fun isPanGestureEvent(event: PointerEvent): Boolean

internal fun List<PointerInputChange>.hasPressedChange(): Boolean {
    for (i in 0 until size) {
        if (this[i].pressed) return true
    }
    return false
}

/**
 * 追踪最近一次驱动滚动子树的输入源：
 * - 离散鼠标滚轮（Windows / Linux / Android 鼠标滚轮及整数刻度滚轮事件）到边界即停，不拉出橡皮筋，也不在滚轮停止后触发触摸惯性。
 * - 触摸拖动、鼠标按住拖动与触控板连续滚动保留橡皮筋越界与回弹。
 */
internal object WheelScrollTracker {
    var wheelActive: Boolean = false
        private set
    var discreteWheelActive: Boolean = false
        private set

    fun onPointerEvent(event: PointerEvent): Boolean {
        val type = event.type
        if (type == PointerEventType.Scroll) {
            wheelActive = true
            discreteWheelActive = isDiscreteWheelScroll(event)
            return false
        }
        val clearWheel = isPanGestureEvent(event) ||
            ((type == PointerEventType.Press || type == PointerEventType.Move) && event.changes.hasPressedChange())
        if (clearWheel) {
            wheelActive = false
            discreteWheelActive = false
        }
        return clearWheel
    }

    internal fun resetForTest() {
        wheelActive = false
        discreteWheelActive = false
    }
}

internal fun Modifier.trackWheelScrollInput(): Modifier = this then TrackWheelScrollElement

private data object TrackWheelScrollElement : ModifierNodeElement<TrackWheelScrollNode>() {
    override fun create(): TrackWheelScrollNode = TrackWheelScrollNode()
    override fun update(node: TrackWheelScrollNode) {}
    override fun InspectorInfo.inspectableProperties() {
        name = "trackWheelScrollInput"
    }
}

private class TrackWheelScrollNode :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun sharePointerInputWithSiblings(): Boolean = true

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial) {
            WheelScrollTracker.onPointerEvent(pointerEvent)
        }
    }

    override fun onCancelPointerInput() {}
}
