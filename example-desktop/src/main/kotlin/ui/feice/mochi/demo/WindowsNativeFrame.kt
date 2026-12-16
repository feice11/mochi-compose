// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.sun.jna.Callback
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.util.concurrent.ConcurrentHashMap
import javax.swing.SwingUtilities
import ui.feice.mochi.window.MochiWindowHitRegions

/**
 * Windows 原生无边框自绘标题栏桥接：
 * 1. 为 `ComposeWindow` 保留 `WS_OVERLAPPEDWINDOW`（`WS_CAPTION | WS_THICKFRAME | WS_MINIMIZEBOX | WS_MAXIMIZEBOX | WS_SYSMENU`），
 *    从而完整恢复 DWM 打开、最小化、最大化、还原与关闭动画，同时保留 Aero Snap、`Win+方向键`、标题栏双击最大化与原生边缘缩放；
 * 2. 通过 `WM_NCCALCSIZE` 将整个窗口设为自绘客户区（最大化时精确对齐所在显示器的物理工作区 `rcWork`，不遮挡任务栏）；
 * 3. 通过主窗口与子 `SunAwtCanvas` 的 `WM_NCHITTEST` 协同，将边缘映射为原生缩放热区、标题栏空白区映射为 `HTCAPTION`、
 *    红绿灯/返回键与页面正文保留为 `HTCLIENT`；
 * 4. 通过 `WM_MOVING` 与 `WM_WINDOWPOSCHANGING` 限制窗口模式下顶边不越过目标显示器工作区顶边（`y >= rcWork.top`），
 *    在多显示器与 100%/125%/150% 等任意缩放比例下均保证标题栏始终留在屏幕内可抓取。
 */
@Suppress("ktlint:standard:function-naming", "ktlint:standard:property-naming")
internal object WindowsNativeFrame {
    internal const val GWL_STYLE = -16
    private const val GWLP_WNDPROC = -4

    internal const val WS_OVERLAPPED = 0x00000000L
    internal const val WS_POPUP = 0x80000000L
    internal const val WS_CAPTION = 0x00C00000L
    internal const val WS_SYSMENU = 0x00080000L
    internal const val WS_THICKFRAME = 0x00040000L
    internal const val WS_MINIMIZEBOX = 0x00020000L
    internal const val WS_MAXIMIZEBOX = 0x00010000L

    private const val WM_CREATE = 0x0001
    private const val WM_DESTROY = 0x0002
    private const val WM_SIZE = 0x0005
    internal const val WM_CLOSE = 0x0010
    private const val WM_GETMINMAXINFO = 0x0024
    internal const val WM_WINDOWPOSCHANGING = 0x0046
    private const val WM_NCCALCSIZE = 0x0083
    internal const val WM_NCHITTEST = 0x0084
    private const val WM_NCACTIVATE = 0x0086
    internal const val WM_SYSCOMMAND = 0x0112
    private const val WM_PARENTNOTIFY = 0x0210
    internal const val WM_MOVING = 0x0216

    internal const val SC_MINIMIZE = 0xF020L
    internal const val SC_MAXIMIZE = 0xF030L
    internal const val SC_RESTORE = 0xF120L

    private const val SIZE_RESTORED = 0L
    private const val SIZE_MINIMIZED = 1L
    private const val SIZE_MAXIMIZED = 2L

    private const val SWP_NOSIZE = 0x0001
    internal const val SWP_NOMOVE = 0x0002
    private const val SWP_NOZORDER = 0x0004
    private const val SWP_NOACTIVATE = 0x0010
    private const val SWP_FRAMECHANGED = 0x0020

    internal const val HTTRANSPARENT = -1L
    private const val HTNOWHERE = 0L
    internal const val HTCLIENT = 1L
    internal const val HTCAPTION = 2L
    internal const val HTLEFT = 10L
    internal const val HTRIGHT = 11L
    internal const val HTTOP = 12L
    internal const val HTTOPLEFT = 13L
    internal const val HTTOPRIGHT = 14L
    internal const val HTBOTTOM = 15L
    internal const val HTBOTTOMLEFT = 16L
    internal const val HTBOTTOMRIGHT = 17L

    private const val MONITOR_DEFAULTTONEAREST = 2
    private const val DWMWA_TRANSITIONS_FORCEDISABLED = 3
    private const val DWMWA_WINDOW_CORNER_PREFERENCE = 33
    private const val DWMWCP_ROUND = 2

    val isSupported: Boolean = Platform.isWindows() && Platform.is64Bit()

    interface WndProcCallback : Callback {
        fun callback(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long
    }

    interface EnumChildProc : Callback {
        fun callback(hwnd: Pointer, lParam: Long): Boolean
    }

    @Structure.FieldOrder("left", "top", "right", "bottom")
    open class RECT : Structure {
        @JvmField var left: Int = 0

        @JvmField var top: Int = 0

        @JvmField var right: Int = 0

        @JvmField var bottom: Int = 0

        constructor() : super()
        constructor(p: Pointer) : super(p) {
            read()
        }
    }

    @Structure.FieldOrder("x", "y")
    open class POINT : Structure() {
        @JvmField var x: Int = 0

        @JvmField var y: Int = 0
    }

    @Structure.FieldOrder("cbSize", "rcMonitor", "rcWork", "dwFlags")
    class MONITORINFO : Structure() {
        @JvmField var cbSize: Int = size()

        @JvmField var rcMonitor: RECT = RECT()

        @JvmField var rcWork: RECT = RECT()

        @JvmField var dwFlags: Int = 0
    }

    @Structure.FieldOrder("cxLeftWidth", "cxRightWidth", "cyTopHeight", "cyBottomHeight")
    class MARGINS(
        @JvmField var cxLeftWidth: Int = 0,
        @JvmField var cxRightWidth: Int = 0,
        @JvmField var cyTopHeight: Int = 0,
        @JvmField var cyBottomHeight: Int = 1,
    ) : Structure()

    interface User32Ex : StdCallLibrary {
        fun GetWindowLongPtrW(hwnd: Pointer, nIndex: Int): Long
        fun SetWindowLongPtrW(hwnd: Pointer, nIndex: Int, dwNewLong: Long): Long
        fun SetWindowLongPtrW(hwnd: Pointer, nIndex: Int, dwNewLong: WndProcCallback): Long
        fun CallWindowProcW(lpPrevWndFunc: Long, hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long
        fun DefWindowProcW(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long
        fun SetWindowPos(hwnd: Pointer, hwndInsertAfter: Pointer?, x: Int, y: Int, cx: Int, cy: Int, uFlags: Int): Boolean
        fun PostMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Long): Boolean
        fun SendMessageW(hwnd: Pointer, msg: Int, wParam: Long, lParam: Long): Long
        fun IsZoomed(hwnd: Pointer): Boolean
        fun IsIconic(hwnd: Pointer): Boolean
        fun GetWindowRect(hwnd: Pointer, lpRect: RECT): Boolean
        fun GetClientRect(hwnd: Pointer, lpRect: RECT): Boolean
        fun ScreenToClient(hwnd: Pointer, lpPoint: POINT): Boolean
        fun GetCursorPos(lpPoint: POINT): Boolean
        fun MonitorFromWindow(hwnd: Pointer, dwFlags: Int): Pointer?
        fun MonitorFromPoint(pt: Long, dwFlags: Int): Pointer?
        fun MonitorFromRect(lprc: RECT, dwFlags: Int): Pointer?
        fun GetMonitorInfoW(hMonitor: Pointer, lpmi: MONITORINFO): Boolean
        fun EnumChildWindows(hWndParent: Pointer, lpEnumFunc: EnumChildProc, lParam: Long): Boolean
        fun GetDpiForWindow(hwnd: Pointer): Int
    }

    private interface DwmapiEx : StdCallLibrary {
        fun DwmSetWindowAttribute(hwnd: Pointer, dwAttribute: Int, pvAttribute: IntByReference, cbAttribute: Int): Int
        fun DwmExtendFrameIntoClientArea(hwnd: Pointer, pMarInset: MARGINS): Int
    }

    internal val user32: User32Ex by lazy {
        Native.load("user32", User32Ex::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private val dwmapi: DwmapiEx by lazy {
        Native.load("dwmapi", DwmapiEx::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private class ChildHook(val childHwnd: Pointer, val prevWndProc: Long, val callback: WndProcCallback)

    private class FrameSession(
        val window: ComposeWindow,
        val state: WindowState,
        val hitRegions: MochiWindowHitRegions,
        val frameHwnd: Pointer,
        var prevFrameProc: Long = 0L,
        val children: ConcurrentHashMap<Long, ChildHook> = ConcurrentHashMap(),
    ) {
        val frameCallback = object : WndProcCallback {
            override fun callback(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long =
                handleFrameMessage(this@FrameSession, hwnd, uMsg, wParam, lParam)
        }

        val enumChildCallback = object : EnumChildProc {
            override fun callback(hwnd: Pointer, lParam: Long): Boolean {
                hookChild(hwnd)
                return true
            }
        }

        fun hookChild(childHwnd: Pointer) {
            val key = Pointer.nativeValue(childHwnd)
            if (key == 0L || key == Pointer.nativeValue(frameHwnd) || children.containsKey(key)) return
            val cb = object : WndProcCallback {
                override fun callback(hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long {
                    val hook = children[Pointer.nativeValue(hwnd)] ?: return user32.DefWindowProcW(hwnd, uMsg, wParam, lParam)
                    if (uMsg == WM_NCHITTEST) {
                        val sx = signedLowWord(lParam)
                        val sy = signedHighWord(lParam)
                        val hit = hitTestFrame(this@FrameSession, sx, sy)
                        if (hit != HTCLIENT) return HTTRANSPARENT
                    } else if (uMsg == WM_PARENTNOTIFY && (wParam.toInt() and 0xFFFF) == WM_CREATE && lParam != 0L) {
                        hookChild(Pointer(lParam))
                        user32.EnumChildWindows(hwnd, enumChildCallback, 0L)
                    } else if (uMsg == WM_DESTROY) {
                        unhookChild(hwnd)
                    }
                    return user32.CallWindowProcW(hook.prevWndProc, hwnd, uMsg, wParam, lParam)
                }
            }
            val prev = user32.SetWindowLongPtrW(childHwnd, GWLP_WNDPROC, cb)
            if (prev != 0L) {
                children[key] = ChildHook(childHwnd, prev, cb)
                // 递归挂载更深层子句柄（例如 ComposePanel -> SkiaLayer -> SunAwtCanvas）
                user32.EnumChildWindows(childHwnd, enumChildCallback, 0L)
            }
        }

        fun unhookChild(childHwnd: Pointer) {
            val key = Pointer.nativeValue(childHwnd)
            val removed = children.remove(key) ?: return
            runCatching { user32.SetWindowLongPtrW(removed.childHwnd, GWLP_WNDPROC, removed.prevWndProc) }
        }

        fun dispose() {
            for (key in children.keys.toList()) {
                children.remove(key)?.let { hook ->
                    runCatching { user32.SetWindowLongPtrW(hook.childHwnd, GWLP_WNDPROC, hook.prevWndProc) }
                }
            }
            if (prevFrameProc != 0L) {
                runCatching { user32.SetWindowLongPtrW(frameHwnd, GWLP_WNDPROC, prevFrameProc) }
                prevFrameProc = 0L
            }
        }
    }

    private val sessions = ConcurrentHashMap<Long, FrameSession>()

    fun install(window: ComposeWindow, state: WindowState, hitRegions: MochiWindowHitRegions) {
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        val key = Pointer.nativeValue(hwnd)
        if (key == 0L) return

        val existing = sessions[key]
        if (existing != null) {
            user32.EnumChildWindows(hwnd, existing.enumChildCallback, 0L)
            return
        }

        val session = FrameSession(window, state, hitRegions, hwnd)
        val prev = user32.SetWindowLongPtrW(hwnd, GWLP_WNDPROC, session.frameCallback)
        if (prev == 0L) return
        session.prevFrameProc = prev
        sessions[key] = session

        // 切换为带完整系统过渡动画的 WS_OVERLAPPEDWINDOW 样式，移除无动画的 WS_POPUP
        val oldStyle = user32.GetWindowLongPtrW(hwnd, GWL_STYLE)
        val desiredStyle = (oldStyle and WS_POPUP.inv()) or
            WS_OVERLAPPED or WS_CAPTION or WS_SYSMENU or WS_THICKFRAME or WS_MINIMIZEBOX or WS_MAXIMIZEBOX
        if (oldStyle != desiredStyle) {
            user32.SetWindowLongPtrW(hwnd, GWL_STYLE, desiredStyle)
        }

        runCatching {
            dwmapi.DwmSetWindowAttribute(hwnd, DWMWA_TRANSITIONS_FORCEDISABLED, IntByReference(0), 4)
            dwmapi.DwmSetWindowAttribute(hwnd, DWMWA_WINDOW_CORNER_PREFERENCE, IntByReference(DWMWCP_ROUND), 4)
            dwmapi.DwmExtendFrameIntoClientArea(hwnd, MARGINS(0, 0, 0, 1))
        }

        user32.EnumChildWindows(hwnd, session.enumChildCallback, 0L)
        user32.SetWindowPos(
            hwnd,
            null,
            0,
            0,
            0,
            0,
            SWP_FRAMECHANGED or SWP_NOMOVE or SWP_NOSIZE or SWP_NOZORDER or SWP_NOACTIVATE,
        )
    }

    fun refreshChildren(window: ComposeWindow) {
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        val session = sessions[Pointer.nativeValue(hwnd)] ?: return
        user32.EnumChildWindows(hwnd, session.enumChildCallback, 0L)
    }

    fun uninstall(window: ComposeWindow) {
        if (!isSupported || !window.isDisplayable) return
        val hwnd = Native.getWindowPointer(window) ?: return
        sessions.remove(Pointer.nativeValue(hwnd))?.dispose()
    }

    fun minimize(window: ComposeWindow, state: WindowState): Boolean {
        if (!isSupported || !window.isDisplayable) return false
        val hwnd = Native.getWindowPointer(window) ?: return false
        return user32.PostMessageW(hwnd, WM_SYSCOMMAND, SC_MINIMIZE, 0L)
    }

    fun toggleMaximize(window: ComposeWindow, state: WindowState): Boolean {
        if (!isSupported || !window.isDisplayable) return false
        val hwnd = Native.getWindowPointer(window) ?: return false
        val cmd = if (user32.IsZoomed(hwnd)) SC_RESTORE else SC_MAXIMIZE
        return user32.PostMessageW(hwnd, WM_SYSCOMMAND, cmd, 0L)
    }

    fun requestCloseWithAnimation(window: ComposeWindow): Boolean {
        if (!isSupported || !window.isDisplayable) return false
        val hwnd = Native.getWindowPointer(window) ?: return false
        return user32.PostMessageW(hwnd, WM_CLOSE, 0L, 0L)
    }

    private fun handleFrameMessage(session: FrameSession, hwnd: Pointer, uMsg: Int, wParam: Long, lParam: Long): Long {
        when (uMsg) {
            WM_NCCALCSIZE -> {
                if (wParam != 0L && lParam != 0L) {
                    if (user32.IsZoomed(hwnd)) {
                        val mon = user32.MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST)
                        if (mon != null) {
                            val mi = MONITORINFO()
                            if (user32.GetMonitorInfoW(mon, mi)) {
                                Pointer(lParam).write(
                                    0,
                                    intArrayOf(mi.rcWork.left, mi.rcWork.top, mi.rcWork.right, mi.rcWork.bottom),
                                    0,
                                    4,
                                )
                            }
                        }
                    }
                    return 0L
                }
            }

            WM_NCACTIVATE -> {
                // lParam = -1L 阻止经典非客户区重绘白色标题条，同时让 DWM 正常切换激活/失焦阴影
                return user32.DefWindowProcW(hwnd, uMsg, wParam, -1L)
            }

            WM_NCHITTEST -> {
                val sx = signedLowWord(lParam)
                val sy = signedHighWord(lParam)
                return hitTestFrame(session, sx, sy)
            }

            WM_GETMINMAXINFO -> {
                if (lParam != 0L) {
                    val prev = user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
                    val dpi = runCatching { user32.GetDpiForWindow(hwnd) }.getOrDefault(96).coerceAtLeast(96)
                    val minSize = session.window.minimumSize
                    val minW = ((minSize.width * dpi + 48) / 96).coerceAtLeast(240)
                    val minH = ((minSize.height * dpi + 48) / 96).coerceAtLeast(300)
                    // MINMAXINFO: ptReserved(0..7), ptMaxSize(8..15), ptMaxPosition(16..23), ptMinTrackSize(24..31)
                    Pointer(lParam).write(24L, intArrayOf(minW, minH), 0, 2)
                    return prev
                }
            }

            WM_MOVING -> {
                if (lParam != 0L && !user32.IsZoomed(hwnd) && !user32.IsIconic(hwnd)) {
                    val p = Pointer(lParam)
                    val coords = p.getIntArray(0L, 4)
                    val cursor = POINT()
                    val mon = if (user32.GetCursorPos(cursor)) {
                        user32.MonitorFromPoint(packPoint(cursor.x, cursor.y), MONITOR_DEFAULTTONEAREST)
                    } else {
                        val r = RECT().apply {
                            left = coords[0]
                            top = coords[1]
                            right = coords[2]
                            bottom = coords[3]
                        }
                        user32.MonitorFromRect(r, MONITOR_DEFAULTTONEAREST)
                    }
                    if (mon != null) {
                        val mi = MONITORINFO()
                        if (user32.GetMonitorInfoW(mon, mi) && coords[1] < mi.rcWork.top) {
                            val shift = mi.rcWork.top - coords[1]
                            coords[1] += shift
                            coords[3] += shift
                            p.write(0L, coords, 0, 4)
                            return 1L
                        }
                    }
                }
            }

            WM_WINDOWPOSCHANGING -> {
                if (lParam != 0L && !user32.IsZoomed(hwnd) && !user32.IsIconic(hwnd)) {
                    // WINDOWPOS (x64): hwnd(0..7), hwndInsertAfter(8..15), x(16..19), y(20..23), cx(24..27), cy(28..31), flags(32..35)
                    val p = Pointer(lParam)
                    val flags = p.getInt(32L)
                    if ((flags and SWP_NOMOVE) == 0) {
                        val x = p.getInt(16L)
                        val y = p.getInt(20L)
                        val cx = p.getInt(24L)
                        val cy = p.getInt(28L)
                        val targetRect = RECT().apply {
                            left = x
                            top = y
                            right = x + cx.coerceAtLeast(1)
                            bottom = y + cy.coerceAtLeast(1)
                        }
                        val mon = user32.MonitorFromRect(targetRect, MONITOR_DEFAULTTONEAREST)
                            ?: user32.MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST)
                        if (mon != null) {
                            val mi = MONITORINFO()
                            if (user32.GetMonitorInfoW(mon, mi) && y < mi.rcWork.top) {
                                p.setInt(20L, mi.rcWork.top)
                            }
                        }
                    }
                }
            }

            WM_PARENTNOTIFY -> {
                if ((wParam.toInt() and 0xFFFF) == WM_CREATE && lParam != 0L) {
                    session.hookChild(Pointer(lParam))
                    user32.EnumChildWindows(hwnd, session.enumChildCallback, 0L)
                }
            }

            WM_SIZE -> {
                when (wParam) {
                    SIZE_MAXIMIZED -> syncWindowState(session.state, maximized = true, minimized = false)
                    SIZE_MINIMIZED -> syncWindowState(session.state, maximized = null, minimized = true)
                    SIZE_RESTORED -> syncWindowState(session.state, maximized = false, minimized = false)
                }
            }

            WM_DESTROY -> {
                val prev = session.prevFrameProc
                sessions.remove(Pointer.nativeValue(hwnd))?.dispose()
                if (prev != 0L) {
                    return user32.CallWindowProcW(prev, hwnd, uMsg, wParam, lParam)
                }
            }
        }
        return user32.CallWindowProcW(session.prevFrameProc, hwnd, uMsg, wParam, lParam)
    }

    private fun syncWindowState(state: WindowState, maximized: Boolean?, minimized: Boolean) {
        val update = {
            if (state.isMinimized != minimized) state.isMinimized = minimized
            if (maximized != null) {
                val desired = if (maximized) WindowPlacement.Maximized else WindowPlacement.Floating
                if (state.placement != desired) state.placement = desired
            }
        }
        if (SwingUtilities.isEventDispatchThread()) update() else SwingUtilities.invokeLater(update)
    }

    private fun hitTestFrame(session: FrameSession, screenX: Int, screenY: Int): Long {
        val hwnd = session.frameHwnd
        val wr = RECT()
        if (!user32.GetWindowRect(hwnd, wr)) return HTNOWHERE
        if (screenX < wr.left || screenX >= wr.right || screenY < wr.top || screenY >= wr.bottom) {
            return HTNOWHERE
        }

        val pt = POINT().apply {
            x = screenX
            y = screenY
        }
        user32.ScreenToClient(hwnd, pt)
        val cx = pt.x.toFloat()
        val cy = pt.y.toFloat()

        // 优先保护红绿灯与左上返回按钮的可交互客户区，避免右上角缩放区吞掉靠近边缘的按钮
        val leftBtn = session.hitRegions.leftInteractiveBoundsPx
        if (!leftBtn.isEmpty && cx >= leftBtn.left && cx <= leftBtn.right && cy >= leftBtn.top && cy <= leftBtn.bottom) {
            return HTCLIENT
        }
        val rightBtn = session.hitRegions.rightInteractiveBoundsPx
        if (!rightBtn.isEmpty && cx >= rightBtn.left && cx <= rightBtn.right && cy >= rightBtn.top && cy <= rightBtn.bottom) {
            return HTCLIENT
        }

        if (!user32.IsZoomed(hwnd)) {
            val dpi = runCatching { user32.GetDpiForWindow(hwnd) }.getOrDefault(96).coerceAtLeast(96)
            val border = ((6 * dpi + 48) / 96).coerceAtLeast(5)
            val corner = ((12 * dpi + 48) / 96).coerceAtLeast(10)
            val onLeft = screenX < wr.left + border
            val onRight = screenX >= wr.right - border
            val onTop = screenY < wr.top + border
            val onBottom = screenY >= wr.bottom - border

            if (onTop && screenX < wr.left + corner) return HTTOPLEFT
            if (onTop && screenX >= wr.right - corner) return HTTOPRIGHT
            if (onBottom && screenX < wr.left + corner) return HTBOTTOMLEFT
            if (onBottom && screenX >= wr.right - corner) return HTBOTTOMRIGHT
            if (onLeft && screenY < wr.top + corner) return HTTOPLEFT
            if (onRight && screenY < wr.top + corner) return HTTOPRIGHT
            if (onLeft && screenY >= wr.bottom - corner) return HTBOTTOMLEFT
            if (onRight && screenY >= wr.bottom - corner) return HTBOTTOMRIGHT
            if (onLeft) return HTLEFT
            if (onRight) return HTRIGHT
            if (onTop) return HTTOP
            if (onBottom) return HTBOTTOM
        }

        if (session.hitRegions.isCaptionArea(cx, cy)) {
            return HTCAPTION
        }
        return HTCLIENT
    }

    private fun signedLowWord(lParam: Long): Int = (lParam and 0xFFFFL).toShort().toInt()

    private fun signedHighWord(lParam: Long): Int = ((lParam ushr 16) and 0xFFFFL).toShort().toInt()

    private fun packPoint(x: Int, y: Int): Long = (x.toLong() and 0xFFFFFFFFL) or (y.toLong() shl 32)
}
