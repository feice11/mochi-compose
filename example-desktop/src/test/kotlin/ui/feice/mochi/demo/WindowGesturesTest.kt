// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import java.awt.Cursor
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WindowGesturesTest {
    private val workArea = Rectangle(-1537, 35, 1537, 801)

    @Test
    fun halvesCoverTheWorkAreaOnAnOffsetDisplay() {
        val left = checkNotNull(workArea.dockAt(Point(-1537, 400)))
        val right = checkNotNull(workArea.dockAt(Point(-1, 400)))
        assertEquals(workArea, left.union(right))
        assertEquals(left.x + left.width, right.x)
    }

    @Test
    fun cornersRespectTaskbarInsets() {
        assertEquals(Rectangle(-1537, 35, 768, 400), workArea.dockAt(Point(-1536, 36)))
        assertEquals(Rectangle(-769, 435, 769, 401), workArea.dockAt(Point(-1, 835)))
    }

    @Test
    fun movingInsideTheScreenDoesNotResize() {
        assertNull(workArea.dockAt(Point(-960, 240)))
    }

    @Test
    fun dragRestoreKeepsProportionalHorizontalAnchor() {
        val offset = dragRestoreOffset(cursorX = 960, windowX = 0, beforeWidth = 1920, restoredWidth = 420, titleY = 24)
        assertEquals(Point(210, 24), offset)
    }

    @Test
    fun resizeBoundsClampsToMinimumSizeWithoutDriftingOppositeEdges() {
        val start = Rectangle(100, 200, 420, 840)
        val min = Dimension(320, 400)
        assertEquals(
            Rectangle(200, 640, 320, 400),
            resizeBounds(start, min, dx = 500, dy = 700, cursor = Cursor.NW_RESIZE_CURSOR),
        )
        assertEquals(
            Rectangle(100, 200, 500, 900),
            resizeBounds(start, min, dx = 80, dy = 60, cursor = Cursor.SE_RESIZE_CURSOR),
        )
        assertEquals(
            Rectangle(70, 200, 450, 400),
            resizeBounds(start, min, dx = -30, dy = -600, cursor = Cursor.SW_RESIZE_CURSOR),
        )
    }

    @Test
    fun clampFloatingWindowLocationPreventsDraggingTitleBarAboveWorkAreaAcrossMonitorsAndScales() {
        // 副屏（负坐标 + 顶部状态栏/任务栏占用 35px，等效 125%/150% 缩放逻辑工作区）
        assertEquals(
            Point(-1200, 35),
            clampFloatingWindowLocation(x = -1200, y = -40, windowWidth = 420, workArea = workArea),
        )
        // 主屏 150% 缩放（逻辑工作区 0, 0, 1280, 680）：往上拖到 -120 时顶边停在 0，不嵌到屏幕外
        val primary150 = Rectangle(0, 0, 1280, 680)
        assertEquals(
            Point(240, 0),
            clampFloatingWindowLocation(x = 240, y = -120, windowWidth = 420, workArea = primary150),
        )
        // 往左右屏幕外拖时至少保留 96px 可抓取标题栏宽度
        assertEquals(
            Point(-324, 60),
            clampFloatingWindowLocation(x = -900, y = 60, windowWidth = 420, workArea = primary150),
        )
    }
}
