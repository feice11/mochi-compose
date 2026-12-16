// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.Cursor
import java.awt.GraphicsConfiguration
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit

private fun GraphicsConfiguration.workArea(): Rectangle {
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(this)
    return bounds.apply {
        x += insets.left
        y += insets.top
        width -= insets.left + insets.right
        height -= insets.top + insets.bottom
    }
}

internal fun Rectangle.dockAt(cursor: Point): Rectangle? {
    val left = cursor.x <= x + 2
    val right = cursor.x >= x + width - 3
    if (!left && !right) return null
    val top = cursor.y <= y + 16
    val bottom = cursor.y >= y + height - 17
    val half = width / 2
    return Rectangle(
        if (left) x else x + half,
        if (bottom) y + height / 2 else y,
        if (left) half else width - half,
        if (top) {
            height / 2
        } else if (bottom) {
            height - height / 2
        } else {
            height
        },
    )
}

internal class WindowGestures(private val window: ComposeWindow, private val state: WindowState) {
    private var beforeDock: Rectangle? = null
    private var offset = Point()

    fun toggle() {
        if (state.placement == WindowPlacement.Maximized) {
            state.placement = WindowPlacement.Floating
        } else {
            window.maximizedBounds = window.graphicsConfiguration.workArea()
            state.placement = WindowPlacement.Maximized
        }
    }

    private fun start() {
        val point = MouseInfo.getPointerInfo().location
        val anchor = (point.x - window.x).toFloat() / window.width
        val titleY = point.y - window.y
        if (state.placement == WindowPlacement.Maximized) {
            window.placement = WindowPlacement.Floating
        }
        beforeDock?.let { window.size = it.size }
        beforeDock = null
        offset = Point((window.width * anchor).toInt(), titleY)
    }

    private fun end() {
        val pointer = MouseInfo.getPointerInfo()
        val area = pointer.device.defaultConfiguration.workArea()
        val dock = area.dockAt(pointer.location)
        if (dock != null) {
            beforeDock = window.bounds
            window.bounds = dock
        } else if (pointer.location.y <= area.y + 2) {
            toggle()
        }
    }

    fun dragModifier(): Modifier = Modifier
        .pointerInput(this) { detectTapGestures(onDoubleTap = { toggle() }) }
        .pointerInput(this) {
            detectDragGestures(onDragStart = { start() }, onDragEnd = ::end) { change, _ ->
                change.consume()
                val cursor = MouseInfo.getPointerInfo().location
                window.setLocation(cursor.x - offset.x, cursor.y - offset.y)
            }
        }
}

// ComposeWindow 的缩放手柄只覆盖正文，补齐标题栏所在的三条边和两个角。
@Composable
internal fun BoxScope.TitleResizeHandles(window: ComposeWindow) {
    val edge = 5.dp
    val corner = 9.dp
    Box(Modifier.fillMaxWidth().height(edge).resizeEdge(window, Cursor.N_RESIZE_CURSOR))
    Box(Modifier.fillMaxHeight().width(edge).resizeEdge(window, Cursor.W_RESIZE_CURSOR))
    Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width(edge).resizeEdge(window, Cursor.E_RESIZE_CURSOR))
    Box(Modifier.size(corner).resizeEdge(window, Cursor.NW_RESIZE_CURSOR))
    Box(Modifier.align(Alignment.TopEnd).size(corner).resizeEdge(window, Cursor.NE_RESIZE_CURSOR))
}

private fun Modifier.resizeEdge(window: ComposeWindow, cursor: Int): Modifier =
    pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(cursor))).pointerInput(window, cursor) {
        val left = cursor == Cursor.W_RESIZE_CURSOR || cursor == Cursor.NW_RESIZE_CURSOR
        val right = cursor == Cursor.E_RESIZE_CURSOR || cursor == Cursor.NE_RESIZE_CURSOR
        val top = cursor != Cursor.W_RESIZE_CURSOR && cursor != Cursor.E_RESIZE_CURSOR
        var start = Rectangle()
        var origin = Point()
        detectDragGestures(
            onDragStart = {
                start = window.bounds
                origin = MouseInfo.getPointerInfo().location
            },
        ) { change, _ ->
            change.consume()
            val point = MouseInfo.getPointerInfo().location
            val dx = point.x - origin.x
            val dy = point.y - origin.y
            val deltaWidth = if (left) {
                -dx
            } else if (right) {
                dx
            } else {
                0
            }
            val w = maxOf(window.minimumSize.width, start.width + deltaWidth)
            val h = maxOf(window.minimumSize.height, start.height - if (top) dy else 0)
            window.setBounds(if (left) start.x + start.width - w else start.x, start.y + start.height - h, w, h)
        }
    }
