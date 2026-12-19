// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    androidx.compose.ui.InternalComposeUiApi::class,
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.experimental.ExperimentalNativeApi::class,
)

package ui.feice.mochi.nativewin

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.Win32CursorIcon
import androidx.compose.ui.platform.DefaultArchitectureComponentsOwner
import androidx.compose.ui.platform.FrameRecomposer
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.platform.WindowInfoImpl
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.scene.SingleComposeSceneRenderingScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toDpSize
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.enableSavedStateHandles
import kotlin.math.roundToInt
import kotlin.native.internal.NativePtr
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toLong
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.cinterop.wcstr
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.PixelGeometry
import org.jetbrains.skia.Surface
import org.jetbrains.skia.SurfaceProps
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.windows.AdjustWindowRectEx
import platform.windows.BITMAPINFO
import platform.windows.BITMAPINFOHEADER
import platform.windows.BI_RGB
import platform.windows.BeginPaint
import platform.windows.BitBlt
import platform.windows.CREATESTRUCTW
import platform.windows.CS_HREDRAW
import platform.windows.CS_VREDRAW
import platform.windows.CW_USEDEFAULT
import platform.windows.CreateCompatibleDC
import platform.windows.CreateDIBSection
import platform.windows.CreateWindowExW
import platform.windows.DIB_RGB_COLORS
import platform.windows.DefWindowProcW
import platform.windows.DeleteDC
import platform.windows.DeleteObject
import platform.windows.DestroyWindow
import platform.windows.DispatchMessageW
import platform.windows.EndPaint
import platform.windows.GetClientRect
import platform.windows.GetDC
import platform.windows.GetModuleHandleW
import platform.windows.GetWindowRect
import platform.windows.HBITMAP
import platform.windows.HDC
import platform.windows.HGDIOBJ
import platform.windows.HWND
import platform.windows.IDC_ARROW
import platform.windows.InvalidateRect
import platform.windows.LPARAM
import platform.windows.LRESULT
import platform.windows.LoadCursorW
import platform.windows.MSG
import platform.windows.MsgWaitForMultipleObjects
import platform.windows.PAINTSTRUCT
import platform.windows.PM_REMOVE
import platform.windows.PeekMessageW
import platform.windows.PostQuitMessage
import platform.windows.PrintWindow
import platform.windows.QS_ALLINPUT
import platform.windows.RECT
import platform.windows.RegisterClassExW
import platform.windows.ReleaseCapture
import platform.windows.ReleaseDC
import platform.windows.SPI_GETWORKAREA
import platform.windows.SRCCOPY
import platform.windows.SW_SHOWNORMAL
import platform.windows.SelectObject
import platform.windows.SetCapture
import platform.windows.SetCursor
import platform.windows.ShowWindow
import platform.windows.SystemParametersInfoW
import platform.windows.TranslateMessage
import platform.windows.UINT
import platform.windows.UpdateWindow
import platform.windows.WM_ACTIVATE
import platform.windows.WM_CLOSE
import platform.windows.WM_DESTROY
import platform.windows.WM_ERASEBKGND
import platform.windows.WM_LBUTTONDOWN
import platform.windows.WM_LBUTTONUP
import platform.windows.WM_MOUSEMOVE
import platform.windows.WM_NCCREATE
import platform.windows.WM_NCDESTROY
import platform.windows.WM_PAINT
import platform.windows.WM_QUIT
import platform.windows.WM_SETCURSOR
import platform.windows.WM_SIZE
import platform.windows.WNDCLASSEXW
import platform.windows.WPARAM
import platform.windows.WS_OVERLAPPEDWINDOW

/**
 * Scope exposed inside [win32ComposeApplication] / [Win32ComposeWindow] content.
 */
interface Win32WindowScope {
    val hwnd: HWND?
    val density: Density
    val clientSizePx: IntSize
    fun requestClose()
    fun captureClientPng(outputPath: String): Boolean
    fun captureWindowPng(outputPath: String): Boolean
}

private val activeWindows = HashMap<Long, Win32ComposeWindow>()
private var windowClassRegistered = false
private const val WINDOW_CLASS_NAME = "MochiComposeNativeWin32Class"

private fun signedLowWord(lParam: LPARAM): Int = (lParam.toInt() and 0xFFFF).toShort().toInt()

private fun signedHighWord(lParam: LPARAM): Int = ((lParam.toInt() ushr 16) and 0xFFFF).toShort().toInt()

private fun win32WndProc(hwnd: HWND?, msg: UINT, wParam: WPARAM, lParam: LPARAM): LRESULT {
    if (hwnd == null) return DefWindowProcW(null, msg, wParam, lParam)
    val key = hwnd.toLong()

    if (msg == WM_NCCREATE.toUInt()) {
        val cs = lParam.toLong().let { ptrVal ->
            if (ptrVal == 0L) null else kotlinx.cinterop.interpretCPointer<CREATESTRUCTW>(NativePtr.NULL + ptrVal)
        }
        val lpCreateParams = cs?.pointed?.lpCreateParams
        if (lpCreateParams != null) {
            val win = lpCreateParams.asStableRef<Win32ComposeWindow>().get()
            win.bindHwnd(hwnd)
            activeWindows[key] = win
        }
        return DefWindowProcW(hwnd, msg, wParam, lParam)
    }

    val window = activeWindows[key]
    if (window != null) {
        val result = window.handleMessage(hwnd, msg, wParam, lParam)
        if (msg == WM_NCDESTROY.toUInt()) {
            activeWindows.remove(key)
        }
        if (result != null) return result
    }
    return DefWindowProcW(hwnd, msg, wParam, lParam)
}

/**
 * Self-developed Win32 Compose window host backed by `CanvasLayersComposeScene`,
 * [Win32MainDispatcher], and a zero-copy Skia DIB raster surface.
 */
class Win32ComposeWindow(
    private val dispatcher: Win32MainDispatcher,
    private val title: String = "Mochi Compose Native (mingwX64)",
    private val initialSize: DpSize = DpSize(520.dp, 420.dp),
    private val onAfterFrame: ((frameIndex: Int, scope: Win32WindowScope) -> Unit)? = null,
    private val content: @Composable Win32WindowScope.() -> Unit,
) : Win32WindowScope {
    private var _hwnd: HWND? = null
    override val hwnd: HWND? get() = _hwnd

    private var _density: Density = Density(1f)
    override val density: Density get() = _density

    private var _clientSizePx: IntSize = IntSize(1, 1)
    override val clientSizePx: IntSize get() = _clientSizePx

    private var currentCursorResource = IDC_ARROW
    private var primaryButtonDown = false
    private var renderDirty = true
    private var isClosed = false
    private var frameCount = 0

    // Reusable zero-copy Win32 DIB section + Skia Surface
    private var memDc: HDC? = null
    private var dibBitmap: HBITMAP? = null
    private var oldBitmap: HGDIOBJ? = null
    private var dibBitsPtr: NativePtr = NativePtr.NULL
    private var dibWidth: Int = 0
    private var dibHeight: Int = 0
    private var skiaSurface: Surface? = null

    private val windowInfo = WindowInfoImpl().apply {
        isWindowFocused = true
    }
    private val archOwner = DefaultArchitectureComponentsOwner()

    private val frameRecomposer = FrameRecomposer(dispatcher) {
        markDirty()
    }
    private val sceneRenderingScope = SingleComposeSceneRenderingScope {
        markDirty()
    }

    private val platformContext: PlatformContext = object : PlatformContext by PlatformContext.Empty() {
        override val windowInfo get() = this@Win32ComposeWindow.windowInfo
        override val architectureComponentsOwner get() = archOwner
        override fun setPointerIcon(pointerIcon: PointerIcon) {
            val iconId = (pointerIcon as? Win32CursorIcon)?.resourceId ?: IDC_ARROW
            currentCursorResource = iconId
            SetCursor(LoadCursorW(null, iconId))
        }
    }

    private val scene = CanvasLayersComposeScene(
        frameRecomposer = frameRecomposer,
        platformContext = platformContext,
        invalidateLayout = sceneRenderingScope::onSceneInvalidation,
        invalidateDraw = sceneRenderingScope::onSceneInvalidation,
    )

    internal fun bindHwnd(handle: HWND) {
        _hwnd = handle
        dispatcher.attachWindow(handle)
    }

    private fun markDirty() {
        if (!renderDirty) {
            renderDirty = true
            _hwnd?.let { InvalidateRect(it, null, 0) }
        }
    }

    override fun requestClose() {
        _hwnd?.let { DestroyWindow(it) }
    }

    fun injectClick(xPx: Float, yPx: Float) {
        sendMouse(PointerEventType.Move, xPx, yPx, button = null, pressed = false)
        sendMouse(PointerEventType.Press, xPx, yPx, button = PointerButton.Primary, pressed = true)
        sendMouse(PointerEventType.Release, xPx, yPx, button = PointerButton.Primary, pressed = false)
    }

    override fun captureClientPng(outputPath: String): Boolean {
        val w = dibWidth
        val h = dibHeight
        if (w <= 0 || h <= 0 || dibBitsPtr == NativePtr.NULL) return false
        return runCatching {
            val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
            val rowBytes = w * 4
            val byteCount = rowBytes * h
            val rawBytes = ByteArray(byteCount)
            rawBytes.usePinned { pinned ->
                platform.posix.memcpy(
                    pinned.addressOf(0),
                    kotlinx.cinterop.interpretCPointer<ByteVar>(dibBitsPtr),
                    byteCount.toULong(),
                )
            }
            return writeBgraPng(outputPath, w, h, rawBytes)
        }.getOrDefault(false)
    }

    override fun captureWindowPng(outputPath: String): Boolean {
        val handle = _hwnd ?: return false
        return runCatching {
            memScoped {
                val rc = alloc<RECT>()
                if (GetWindowRect(handle, rc.ptr) == 0) return captureClientPng(outputPath)
                val w = (rc.right - rc.left).coerceAtLeast(1)
                val h = (rc.bottom - rc.top).coerceAtLeast(1)
                val screenDc = GetDC(null) ?: return captureClientPng(outputPath)
                try {
                    val captureDc = CreateCompatibleDC(screenDc) ?: return captureClientPng(outputPath)
                    try {
                        val bmi = alloc<BITMAPINFO>()
                        bmi.bmiHeader.biSize = sizeOf<BITMAPINFOHEADER>().toUInt()
                        bmi.bmiHeader.biWidth = w
                        bmi.bmiHeader.biHeight = -h
                        bmi.bmiHeader.biPlanes = 1u
                        bmi.bmiHeader.biBitCount = 32u
                        bmi.bmiHeader.biCompression = BI_RGB.toUInt()
                        val bitsOut = alloc<COpaquePointerVar>()
                        val bmp = CreateDIBSection(captureDc, bmi.ptr, DIB_RGB_COLORS.toUInt(), bitsOut.ptr, null, 0u)
                        val bits = bitsOut.value
                        if (bmp == null || bits == null) return captureClientPng(outputPath)
                        val old = SelectObject(captureDc, bmp)
                        try {
                            val ok = PrintWindow(handle, captureDc, 2u) // PW_RENDERFULLCONTENT
                            if (ok == 0) return captureClientPng(outputPath)
                            val byteCount = w * 4 * h
                            val rawBytes = ByteArray(byteCount)
                            rawBytes.usePinned { pinned ->
                                platform.posix.memcpy(
                                    pinned.addressOf(0),
                                    bits.reinterpret<ByteVar>(),
                                    byteCount.toULong(),
                                )
                            }
                            // Force opaque alpha on non-client frame bytes written by GDI/DWM
                            var idx = 3
                            while (idx < rawBytes.size) {
                                rawBytes[idx] = 0xFF.toByte()
                                idx += 4
                            }
                            writeBgraPng(outputPath, w, h, rawBytes)
                        } finally {
                            SelectObject(captureDc, old)
                            DeleteObject(bmp)
                        }
                    } finally {
                        DeleteDC(captureDc)
                    }
                } finally {
                    ReleaseDC(null, screenDc)
                }
            }
        }.getOrElse { captureClientPng(outputPath) }
    }

    private fun writeBgraPng(outputPath: String, w: Int, h: Int, rawBytes: ByteArray): Boolean {
        val info = ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val image = Image.makeRaster(info, rawBytes, w * 4)
        val pngData = image.encodeToData(EncodedImageFormat.PNG, 100) ?: return false
        val pngBytes = pngData.bytes
        val fp = fopen(outputPath, "wb") ?: return false
        try {
            pngBytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1u, pngBytes.size.toULong(), fp)
            }
        } finally {
            fclose(fp)
        }
        return true
    }

    fun run() {
        ensureWindowClassRegistered()

        val style = WS_OVERLAPPEDWINDOW.toUInt()
        val targetClientW = (initialSize.width.value * _density.density).roundToInt().coerceAtLeast(240)
        val targetClientH = (initialSize.height.value * _density.density).roundToInt().coerceAtLeast(180)

        var winW = targetClientW
        var winH = targetClientH
        var posX = CW_USEDEFAULT
        var posY = CW_USEDEFAULT

        memScoped {
            val rect = alloc<RECT>().apply {
                left = 0
                top = 0
                right = targetClientW
                bottom = targetClientH
            }
            if (AdjustWindowRectEx(rect.ptr, style, 0, 0u) != 0) {
                winW = rect.right - rect.left
                winH = rect.bottom - rect.top
            }
            val workArea = alloc<RECT>()
            if (SystemParametersInfoW(SPI_GETWORKAREA.toUInt(), 0u, workArea.ptr, 0u) != 0) {
                val areaW = workArea.right - workArea.left
                val areaH = workArea.bottom - workArea.top
                posX = workArea.left + ((areaW - winW) / 2).coerceAtLeast(0)
                posY = workArea.top + ((areaH - winH) / 2).coerceAtLeast(0)
            }
        }

        // Lifecycle ordering: enableSavedStateHandles & initial setContent at CREATED, then RESUMED
        archOwner.enableSavedStateHandles()
        archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val selfRef = StableRef.create(this)
        val createdHwnd = try {
            CreateWindowExW(
                dwExStyle = 0u,
                lpClassName = WINDOW_CLASS_NAME,
                lpWindowName = title,
                dwStyle = style,
                X = posX,
                Y = posY,
                nWidth = winW,
                nHeight = winH,
                hWndParent = null,
                hMenu = null,
                hInstance = GetModuleHandleW(null),
                lpParam = selfRef.asCPointer(),
            )
        } finally {
            selfRef.dispose()
        } ?: error("CreateWindowExW failed for Win32ComposeWindow")

        updateClientSizeFromHwnd(createdHwnd)
        scene.density = _density
        scene.setContent {
            this@Win32ComposeWindow.content()
        }
        archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
        archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        ShowWindow(createdHwnd, SW_SHOWNORMAL)
        UpdateWindow(createdHwnd)
        renderAndPresent(createdHwnd)

        memScoped {
            val msg = alloc<MSG>()
            while (!isClosed) {
                while (PeekMessageW(msg.ptr, null, 0u, 0u, PM_REMOVE.toUInt()) != 0) {
                    if (msg.message == WM_QUIT.toUInt()) {
                        isClosed = true
                        break
                    }
                    TranslateMessage(msg.ptr)
                    DispatchMessageW(msg.ptr)
                }
                if (isClosed) break

                val nextTimerMs = dispatcher.drainPending()
                val handle = _hwnd
                if (renderDirty && handle != null && !isClosed) {
                    renderAndPresent(handle)
                }
                if (isClosed) break

                val waitMs: UInt = when {
                    renderDirty -> 8u

                    // ~120 Hz frame pacing while animating/dirty
                    nextTimerMs == Long.MAX_VALUE -> 0xFFFFFFFFu

                    // INFINITE sleep (0% CPU)
                    else -> nextTimerMs.coerceIn(0L, 60_000L).toUInt()
                }
                if (waitMs > 0u) {
                    MsgWaitForMultipleObjects(0u, null, 0, waitMs, QS_ALLINPUT.toUInt())
                }
            }
        }

        disposeResources()
    }

    internal fun handleMessage(hwnd: HWND, msg: UINT, wParam: WPARAM, lParam: LPARAM): LRESULT? = when (msg.toInt()) {
        WM_APP_DISPATCH.toInt() -> {
            dispatcher.drainPending()
            0L
        }

        WM_ERASEBKGND -> 1L

        WM_SETCURSOR -> {
            if ((lParam.toInt() and 0xFFFF) == 1) { // HTCLIENT == 1
                SetCursor(LoadCursorW(null, currentCursorResource))
                1L
            } else {
                null
            }
        }

        WM_ACTIVATE -> {
            val active = (wParam.toInt() and 0xFFFF) != 0
            windowInfo.isWindowFocused = active
            if (!isClosed && archOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                archOwner.lifecycle.handleLifecycleEvent(
                    if (active) Lifecycle.Event.ON_RESUME else Lifecycle.Event.ON_PAUSE,
                )
            }
            markDirty()
            0L
        }

        WM_SIZE -> {
            updateClientSizeFromHwnd(hwnd)
            renderDirty = true
            renderAndPresent(hwnd)
            0L
        }

        WM_PAINT -> {
            memScoped {
                val ps = alloc<PAINTSTRUCT>()
                val hdc = BeginPaint(hwnd, ps.ptr)
                if (hdc != null) {
                    if (renderDirty || dibBitmap == null) {
                        renderSceneToDib(hwnd)
                    }
                    blitDibToDc(hdc)
                }
                EndPaint(hwnd, ps.ptr)
            }
            0L
        }

        WM_MOUSEMOVE -> {
            val x = signedLowWord(lParam).toFloat()
            val y = signedHighWord(lParam).toFloat()
            sendMouse(PointerEventType.Move, x, y, button = null, pressed = primaryButtonDown)
            0L
        }

        WM_LBUTTONDOWN -> {
            val x = signedLowWord(lParam).toFloat()
            val y = signedHighWord(lParam).toFloat()
            primaryButtonDown = true
            SetCapture(hwnd)
            sendMouse(PointerEventType.Press, x, y, button = PointerButton.Primary, pressed = true)
            0L
        }

        WM_LBUTTONUP -> {
            val x = signedLowWord(lParam).toFloat()
            val y = signedHighWord(lParam).toFloat()
            primaryButtonDown = false
            ReleaseCapture()
            sendMouse(PointerEventType.Release, x, y, button = PointerButton.Primary, pressed = false)
            0L
        }

        WM_CLOSE -> {
            DestroyWindow(hwnd)
            0L
        }

        WM_DESTROY -> {
            isClosed = true
            PostQuitMessage(0)
            0L
        }

        else -> null
    }

    private fun sendMouse(type: PointerEventType, x: Float, y: Float, button: PointerButton?, pressed: Boolean) {
        if (isClosed) return
        scene.sendPointerEvent(
            eventType = type,
            position = Offset(x, y),
            timeMillis = Win32MonotonicClock.uptimeMillis(),
            button = button,
            buttons = PointerButtons(isPrimaryPressed = pressed),
        )
        markDirty()
    }

    private fun updateClientSizeFromHwnd(hwnd: HWND) {
        memScoped {
            val rc = alloc<RECT>()
            if (GetClientRect(hwnd, rc.ptr) != 0) {
                val w = (rc.right - rc.left).coerceAtLeast(1)
                val h = (rc.bottom - rc.top).coerceAtLeast(1)
                val newSize = IntSize(w, h)
                _clientSizePx = newSize
                windowInfo.containerSize = newSize
                windowInfo.containerDpSize = newSize.toSize().toDpSize(_density)
                scene.size = newSize
            }
        }
    }

    private fun ensureDibSurface(hwnd: HWND, width: Int, height: Int): Surface? {
        if (width <= 0 || height <= 0) return null
        if (skiaSurface != null && width == dibWidth && height == dibHeight) {
            return skiaSurface
        }
        releaseDibSurface()

        val windowDc = GetDC(hwnd) ?: return null
        try {
            val createdDc = CreateCompatibleDC(windowDc) ?: return null
            memScoped {
                val bmi = alloc<BITMAPINFO>()
                bmi.bmiHeader.biSize = sizeOf<BITMAPINFOHEADER>().toUInt()
                bmi.bmiHeader.biWidth = width
                bmi.bmiHeader.biHeight = -height // Top-down DIB so Skia row order matches GDI directly
                bmi.bmiHeader.biPlanes = 1u
                bmi.bmiHeader.biBitCount = 32u
                bmi.bmiHeader.biCompression = BI_RGB.toUInt()

                val bitsOut = alloc<COpaquePointerVar>()
                val hBmp = CreateDIBSection(
                    createdDc,
                    bmi.ptr,
                    DIB_RGB_COLORS.toUInt(),
                    bitsOut.ptr,
                    null,
                    0u,
                )
                val bits = bitsOut.value
                if (hBmp == null || bits == null) {
                    DeleteDC(createdDc)
                    return null
                }

                val prevObj = SelectObject(createdDc, hBmp)
                val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
                val surface = Surface.makeRasterDirect(
                    imageInfo = info,
                    pixelsPtr = bits.rawValue,
                    rowBytes = width * 4,
                    surfaceProps = SurfaceProps(pixelGeometry = PixelGeometry.RGB_H),
                )

                memDc = createdDc
                dibBitmap = hBmp
                oldBitmap = prevObj
                dibBitsPtr = bits.rawValue
                dibWidth = width
                dibHeight = height
                skiaSurface = surface
                return surface
            }
        } finally {
            ReleaseDC(hwnd, windowDc)
        }
    }

    private fun renderSceneToDib(hwnd: HWND) {
        val w = _clientSizePx.width
        val h = _clientSizePx.height
        val surface = ensureDibSurface(hwnd, w, h) ?: return
        renderDirty = false

        val nanoTime = Win32MonotonicClock.nanoTime()
        scene.size = _clientSizePx
        scene.density = _density
        with(sceneRenderingScope) {
            scene.render(frameRecomposer, surface.canvas.asComposeCanvas(), nanoTime)
        }
        surface.flushAndSubmit()
    }

    private fun blitDibToDc(targetDc: HDC) {
        val srcDc = memDc ?: return
        if (dibWidth <= 0 || dibHeight <= 0) return
        BitBlt(targetDc, 0, 0, dibWidth, dibHeight, srcDc, 0, 0, SRCCOPY.toUInt())
    }

    private fun renderAndPresent(hwnd: HWND) {
        if (isClosed) return
        renderSceneToDib(hwnd)
        val dc = GetDC(hwnd)
        if (dc != null) {
            try {
                blitDibToDc(dc)
            } finally {
                ReleaseDC(hwnd, dc)
            }
        }
        frameCount++
        onAfterFrame?.invoke(frameCount, this)
    }

    private fun releaseDibSurface() {
        skiaSurface?.close()
        skiaSurface = null
        val dc = memDc
        if (dc != null) {
            oldBitmap?.let { SelectObject(dc, it) }
            dibBitmap?.let { DeleteObject(it) }
            DeleteDC(dc)
        }
        memDc = null
        dibBitmap = null
        oldBitmap = null
        dibBitsPtr = NativePtr.NULL
        dibWidth = 0
        dibHeight = 0
    }

    private fun disposeResources() {
        dispatcher.attachWindow(null)
        runCatching {
            if (archOwner.lifecycle.currentState != Lifecycle.State.DESTROYED) {
                archOwner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
            archOwner.viewModelStore.clear()
        }
        runCatching { scene.close() }
        runCatching { frameRecomposer.close() }
        releaseDibSurface()
    }

    private fun ensureWindowClassRegistered() {
        if (windowClassRegistered) return
        memScoped {
            val wc = alloc<WNDCLASSEXW>()
            wc.cbSize = sizeOf<WNDCLASSEXW>().toUInt()
            wc.style = (CS_HREDRAW or CS_VREDRAW).toUInt()
            wc.lpfnWndProc = staticCFunction(::win32WndProc)
            wc.hInstance = GetModuleHandleW(null)
            wc.hCursor = LoadCursorW(null, IDC_ARROW)
            wc.hbrBackground = null
            wc.lpszClassName = WINDOW_CLASS_NAME.wcstr.ptr
            RegisterClassExW(wc.ptr)
            windowClassRegistered = true
        }
    }
}

/**
 * Entry point to run a single-window native Win32 Compose Desktop application on `mingwX64`.
 */
fun win32ComposeApplication(
    title: String = "Mochi Compose Native (mingwX64)",
    size: DpSize = DpSize(520.dp, 420.dp),
    onAfterFrame: ((frameIndex: Int, scope: Win32WindowScope) -> Unit)? = null,
    content: @Composable Win32WindowScope.() -> Unit,
) {
    withWin32MainDispatcher { dispatcher ->
        Win32ComposeWindow(
            dispatcher = dispatcher,
            title = title,
            initialSize = size,
            onAfterFrame = onAfterFrame,
            content = content,
        ).run()
    }
}
