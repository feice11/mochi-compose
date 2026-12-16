// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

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
}
