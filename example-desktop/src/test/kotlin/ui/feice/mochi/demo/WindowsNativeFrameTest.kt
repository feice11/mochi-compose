// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import javax.swing.SwingUtilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.window.MochiWindowHitRegions
import ui.feice.mochi.window.MochiWindowScaffold

class WindowsNativeFrameTest {
    @Test
    fun nativeFrameRestoresAnimatedStylesHitTestsAndClampsTopDragToWorkArea() {
        assumeTrue(WindowsNativeFrame.isSupported)
        assumeFalse(GraphicsEnvironment.isHeadless())

        fun edt(block: () -> Unit) = SwingUtilities.invokeAndWait(block)

        lateinit var w: ComposeWindow
        lateinit var state: WindowState
        val hitRegions = MochiWindowHitRegions()
        try {
            edt {
                w = ComposeWindow()
                w.isUndecorated = true
                w.minimumSize = Dimension(320, 400)
                w.undecoratedResizerThickness = 0.dp
                w.setSize(480, 640)
                w.setLocation(120, 120)
                state = WindowState(size = DpSize(480.dp, 640.dp))
                w.setContent {
                    MochiTheme(systemBarAppearance = false) {
                        InstallWindowSystemChrome(w, state, hitRegions)
                        MochiWindowScaffold(
                            title = "Mochi",
                            onMinimize = {},
                            onToggleMaximize = {},
                            onClose = {},
                            window = w,
                            hitRegions = hitRegions,
                        ) {
                            Box(Modifier.fillMaxSize())
                        }
                    }
                }
                w.isVisible = true
            }
            Thread.sleep(350)
            edt { WindowsNativeFrame.refreshChildren(w) }

            val hwnd = checkNotNull(Native.getWindowPointer(w))
            val u32 = WindowsNativeFrame.user32

            // 1) 验证窗口样式已切换为带完整系统过渡动画的 WS_OVERLAPPEDWINDOW（含 WS_CAPTION / WS_THICKFRAME / MIN / MAX），且移除了 WS_POPUP
            val style = u32.GetWindowLongPtrW(hwnd, WindowsNativeFrame.GWL_STYLE)
            assertEquals("不应残留无系统动画的 WS_POPUP", 0L, style and WindowsNativeFrame.WS_POPUP)
            assertTrue("应包含 WS_CAPTION 以启用打开/关闭/最小化/最大化系统动画", (style and WindowsNativeFrame.WS_CAPTION) == WindowsNativeFrame.WS_CAPTION)
            assertTrue("应包含 WS_THICKFRAME 以启用 Aero Snap 与原生缩放", (style and WindowsNativeFrame.WS_THICKFRAME) != 0L)
            assertTrue("应包含 WS_MINIMIZEBOX", (style and WindowsNativeFrame.WS_MINIMIZEBOX) != 0L)
            assertTrue("应包含 WS_MAXIMIZEBOX", (style and WindowsNativeFrame.WS_MAXIMIZEBOX) != 0L)

            val wr = WindowsNativeFrame.RECT()
            assertTrue(u32.GetWindowRect(hwnd, wr))
            val cr = WindowsNativeFrame.RECT()
            assertTrue(u32.GetClientRect(hwnd, cr))
            // 2) 验证 WM_NCCALCSIZE 移除了原生非客户区白边，客户区宽高与窗口宽高 1:1 对齐
            assertEquals(wr.right - wr.left, cr.right - cr.left)
            assertEquals(wr.bottom - wr.top, cr.bottom - cr.top)

            // 3) 验证 WM_NCHITTEST：标题栏中部为 HTCAPTION，右上红绿灯与正文为 HTCLIENT，外边缘为原生缩放热区
            fun packLParam(sx: Int, sy: Int): Long = (sx.toLong() and 0xFFFFL) or ((sy.toLong() and 0xFFFFL) shl 16)
            val captionHit = u32.SendMessageW(hwnd, WindowsNativeFrame.WM_NCHITTEST, 0L, packLParam(wr.left + 160, wr.top + 20))
            assertEquals("标题栏空白拖拽区应返回 HTCAPTION", WindowsNativeFrame.HTCAPTION, captionHit)

            val rightBtnCenterX =
                wr.left + ((hitRegions.rightInteractiveBoundsPx.left + hitRegions.rightInteractiveBoundsPx.right) * 0.5f).toInt()
            val rightBtnCenterY =
                wr.top + ((hitRegions.rightInteractiveBoundsPx.top + hitRegions.rightInteractiveBoundsPx.bottom) * 0.5f).toInt()
            val trafficHit = u32.SendMessageW(hwnd, WindowsNativeFrame.WM_NCHITTEST, 0L, packLParam(rightBtnCenterX, rightBtnCenterY))
            assertEquals("右上角红绿灯区域应保留为 HTCLIENT 供悬停与点击", WindowsNativeFrame.HTCLIENT, trafficHit)

            val topEdgeHit = u32.SendMessageW(hwnd, WindowsNativeFrame.WM_NCHITTEST, 0L, packLParam(wr.left + 160, wr.top + 1))
            assertEquals("窗口外顶边应返回 HTTOP", WindowsNativeFrame.HTTOP, topEdgeHit)
            val bottomRightHit = u32.SendMessageW(hwnd, WindowsNativeFrame.WM_NCHITTEST, 0L, packLParam(wr.right - 2, wr.bottom - 2))
            assertEquals("窗口右下角应返回 HTBOTTOMRIGHT", WindowsNativeFrame.HTBOTTOMRIGHT, bottomRightHit)

            // 4) 验证窗口模式下往上拖过显示器工作区顶边时：WM_MOVING 与 SetWindowPos 均将顶边钳制在 rcWork.top，绝不嵌出屏幕外
            val mon = checkNotNull(u32.MonitorFromWindow(hwnd, 2))
            val mi = WindowsNativeFrame.MONITORINFO()
            assertTrue(u32.GetMonitorInfoW(mon, mi))

            val movingMem = Memory(16L).apply {
                write(0L, intArrayOf(wr.left, mi.rcWork.top - 90, wr.right, mi.rcWork.top - 90 + (wr.bottom - wr.top)), 0, 4)
            }
            u32.SendMessageW(hwnd, WindowsNativeFrame.WM_MOVING, 0L, Pointer.nativeValue(movingMem))
            val clampedMoving = movingMem.getIntArray(0L, 4)
            assertEquals("WM_MOVING 向上拖动不得越过显示器工作区顶边", mi.rcWork.top, clampedMoving[1])
            assertEquals("WM_MOVING 钳制顶边时应保持窗口高度不变", wr.bottom - wr.top, clampedMoving[3] - clampedMoving[1])

            u32.SetWindowPos(hwnd, null, wr.left, mi.rcWork.top - 120, 0, 0, 0x0001 or 0x0004 or 0x0010)
            val afterMoveRect = WindowsNativeFrame.RECT()
            assertTrue(u32.GetWindowRect(hwnd, afterMoveRect))
            assertEquals("窗口移动后实际顶边不得高于显示器工作区顶边", mi.rcWork.top, afterMoveRect.top)

            // 5) 验证原生最大化命令对齐显示器工作区 rcWork（不越界、不遮挡任务栏）且同步 WindowState.placement
            u32.SendMessageW(hwnd, WindowsNativeFrame.WM_SYSCOMMAND, WindowsNativeFrame.SC_MAXIMIZE, 0L)
            Thread.sleep(150)
            assertTrue(u32.IsZoomed(hwnd))
            val maxClient = WindowsNativeFrame.RECT()
            assertTrue(u32.GetClientRect(hwnd, maxClient))
            assertEquals(mi.rcWork.right - mi.rcWork.left, maxClient.right - maxClient.left)
            assertEquals(mi.rcWork.bottom - mi.rcWork.top, maxClient.bottom - maxClient.top)
            edt {}
            assertEquals(WindowPlacement.Maximized, state.placement)

            u32.SendMessageW(hwnd, WindowsNativeFrame.WM_SYSCOMMAND, WindowsNativeFrame.SC_RESTORE, 0L)
            Thread.sleep(150)
            assertFalse(u32.IsZoomed(hwnd))
            edt {}
            assertEquals(WindowPlacement.Floating, state.placement)
        } finally {
            edt { w.dispose() }
        }
    }
}
