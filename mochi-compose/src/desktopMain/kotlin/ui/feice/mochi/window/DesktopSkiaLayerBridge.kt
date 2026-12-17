// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.Color as AwtColor
import java.awt.Component
import java.awt.Container
import java.beans.PropertyChangeListener
import java.lang.reflect.Field
import java.lang.reflect.Proxy
import java.util.WeakHashMap
import java.util.concurrent.CancellationException
import java.util.concurrent.locks.LockSupport
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.math.ceil
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.PixelGeometry
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate
import ui.feice.mochi.theme.DesktopClearTypeConfig
import ui.feice.mochi.theme.isMochiDesktopSubpixelTextDefault

/**
 * 连接 [ComposeWindow] 内部 [SkiaLayer] 的桌面宿主桥接器：
 * 1. 将宿主显示器的 ClearType [PixelGeometry]（`RGB_H` / `BGR_H`）注入不透明窗口的 [SkiaLayer]，
 *    修复 `SurfaceSkiaLayerComponent` 默认传入 `PixelGeometry.UNKNOWN` 导致 Skia 禁用次像素抗锯齿的问题；
 * 2. 拦截 [SkikoRenderDelegate.onRender]：
 *    - 在每帧渲染前调用 [SkiaLayer.checkContentScale]，解决 Direct3D 模式下 `HardwareLayer.paint` 为空导致
 *      运行时系统缩放（DPI）切换后 `LocalDensity` 漏更新的问题；
 *    - 在 `SkiaLayer.reshape -> renderImmediately()` 期间提前执行 `skiaLayer.doLayout()`，使 `ComposeScene`
 *      在当前帧即按最新窗口宽高同步测量与排版，消除拖拽拉大窗口时右侧/下侧 1~2 帧滞后条带；
 *    - 用当前主题不透明背景色覆盖 Skiko `ContextHandler.draw` 硬编码的 `canvas.clear(0)` 黑底，彻底消除黑边；
 * 3. 在 `window.contentPane`（即 `ComposeSceneMediator.subscribeToInputEvents` 实际注册 `MouseWheelListener` 的 `ComposeWindowPanel`）
 *    上挂载 [DesktopWheelSmoother]，提供零起手延迟的指数衰减平滑滚轮与精确触控板直通。
 */
internal object DesktopSkiaLayerBridge {
    private val sessions = WeakHashMap<ComposeWindow, BridgeSession>()

    fun findSkiaLayer(root: Component?): SkiaLayer? {
        if (root == null) return null
        if (root is SkiaLayer) return root
        if (root is Container) {
            for (i in 0 until root.componentCount) {
                val found = findSkiaLayer(root.getComponent(i))
                if (found != null) return found
            }
        }
        return null
    }

    fun isWindowTransparent(window: ComposeWindow?): Boolean {
        if (window == null) return false
        val layer = sessions[window]?.skiaLayer ?: findSkiaLayer(window.contentPane)
        return layer?.transparency == true
    }

    fun syncWindow(
        window: ComposeWindow,
        state: WindowState?,
        backgroundArgb: Int,
        subpixelText: Boolean = isMochiDesktopSubpixelTextDefault,
    ) {
        val opaqueArgb = backgroundArgb or (0xFF shl 24)
        val awtBg = AwtColor(opaqueArgb, false)
        if (!window.isUndecorated || findSkiaLayer(window.contentPane)?.transparency != true) {
            if (window.background != awtBg) {
                runCatching { window.background = awtBg }
            }
            if (window.rootPane.background != awtBg) {
                window.rootPane.background = awtBg
            }
            if (window.layeredPane.background != awtBg) {
                window.layeredPane.background = awtBg
            }
            if (window.contentPane.background != awtBg) {
                window.contentPane.background = awtBg
            }
        }

        val session = synchronized(sessions) {
            sessions.getOrPut(window) { BridgeSession(window) }
        }
        session.state = state
        session.updateSubpixelText(subpixelText)
        session.updateBackground(opaqueArgb, awtBg)
        session.tryBindSkiaLayer()
    }

    fun updateSubpixelText(window: ComposeWindow, subpixelText: Boolean) {
        val session = synchronized(sessions) { sessions[window] } ?: return
        session.updateSubpixelText(subpixelText)
    }

    fun onDisplayOrDpiChanged(window: ComposeWindow) {
        val session = synchronized(sessions) { sessions[window] } ?: return
        session.handleDisplayOrDpiChanged()
    }

    fun onNativeResize(window: ComposeWindow, physicalWidth: Int, physicalHeight: Int) {
        val session = synchronized(sessions) { sessions[window] } ?: return
        session.handleNativeResize(physicalWidth, physicalHeight)
    }

    fun detach(window: ComposeWindow) {
        val removed = synchronized(sessions) { sessions.remove(window) }
        removed?.dispose()
    }

    private class BridgeSession(private val window: ComposeWindow) {
        var state: WindowState? = null
        var skiaLayer: SkiaLayer? = null
            private set

        @Volatile
        var opaqueBackgroundArgb: Int = 0xFFF5F5F7.toInt()
        private var awtBackground: AwtColor = AwtColor(opaqueBackgroundArgb, false)
        private var renderWrapper: MochiSkikoRenderDelegate? = null
        private var subpixelTextEnabled: Boolean = isMochiDesktopSubpixelTextDefault
        private var appliedPixelGeometry: PixelGeometry? = null
        private var d3dAsyncFenceBound = false
        private var d3dDrawLock: Any? = null

        @Volatile
        private var pendingAsyncDrawLockEntry = false

        @Volatile
        private var expectedSwapWidth = -1

        @Volatile
        private var expectedSwapHeight = -1

        private val graphicsConfigListener = PropertyChangeListener {
            handleDisplayOrDpiChanged()
        }

        init {
            window.addPropertyChangeListener("graphicsConfiguration", graphicsConfigListener)
        }

        fun updateBackground(opaqueArgb: Int, awtColor: AwtColor) {
            opaqueBackgroundArgb = opaqueArgb
            awtBackground = awtColor
            val layer = skiaLayer ?: return
            if (!layer.transparency) {
                if (layer.background != awtColor) layer.background = awtColor
                if (layer.canvas.background != awtColor) layer.canvas.background = awtColor
            }
        }

        fun updateSubpixelText(enabled: Boolean) {
            if (subpixelTextEnabled != enabled) {
                subpixelTextEnabled = enabled
                skiaLayer?.let(::syncLayerPixelGeometryIfNeeded)
            }
        }

        fun tryBindSkiaLayer() {
            val layer = skiaLayer?.takeIf { it.isDisplayable || it.parent != null }
                ?: findSkiaLayer(window.contentPane)
                ?: return
            if (skiaLayer !== layer) {
                skiaLayer = layer
                appliedPixelGeometry = null
                d3dAsyncFenceBound = false
                d3dDrawLock = null
            }
            DesktopWheelSmootherHost.syncWindow(window)
            bindDirect3DAsyncDrawFenceIfNeeded(layer)

            if (!layer.transparency) {
                if (layer.background != awtBackground) layer.background = awtBackground
                if (layer.canvas.background != awtBackground) layer.canvas.background = awtBackground
            }
            syncLayerPixelGeometryIfNeeded(layer)

            val currentDelegate = layer.renderDelegate
            if (currentDelegate != null && currentDelegate !is MochiSkikoRenderDelegate) {
                val wrapper = MochiSkikoRenderDelegate(window, layer, currentDelegate) { opaqueBackgroundArgb }
                renderWrapper = wrapper
                layer.renderDelegate = wrapper
            }
        }

        fun handleDisplayOrDpiChanged() {
            tryBindSkiaLayer()
            val layer = skiaLayer ?: return
            // 1. 立即同步 GraphicsConfiguration 缩放变换，驱动 ComposeScene 更新 LocalDensity
            layer.checkContentScale()

            // 2. 消除 OpenJDK 在 WS_OVERLAPPEDWINDOW 样式下于 WM_DPICHANGED 计算出的虚假非客户区 Insets 偏移
            val rootPane = window.rootPane
            val contentPane = window.contentPane
            val w = window.width
            val h = window.height
            if (w > 0 && h > 0) {
                if (rootPane.x != 0 || rootPane.y != 0 || rootPane.width != w || rootPane.height != h) {
                    rootPane.setBounds(0, 0, w, h)
                }
                if (contentPane.x != 0 || contentPane.y != 0 || contentPane.width != w || contentPane.height != h) {
                    contentPane.setBounds(0, 0, w, h)
                }
                if (layer.x != 0 || layer.y != 0 || layer.width != w || layer.height != h) {
                    layer.setBounds(0, 0, w, h)
                }
                if (layer.canvas.width != w || layer.canvas.height != h) {
                    layer.canvas.setBounds(0, 0, w, h)
                }
            }

            // 3. 同步浮动态 WindowState 逻辑尺寸，防止 SwingWindow 的旧 DpSize 反向回写覆盖新 DPI 窗口尺寸
            val winState = state
            if (winState != null && winState.placement == WindowPlacement.Floating && w > 0 && h > 0) {
                // AWT window.width/height 在 Per-Monitor V2 下已经是逻辑坐标（dp）
                val targetW = w.dp
                val targetH = h.dp
                if (abs(winState.size.width.value - targetW.value) >= 1f ||
                    abs(winState.size.height.value - targetH.value) >= 1f
                ) {
                    winState.size = DpSize(targetW, targetH)
                }
            }

            layer.doLayout()
            window.revalidate()
            layer.needRender()
        }

        fun handleNativeResize(physicalWidth: Int, physicalHeight: Int) {
            if (physicalWidth <= 0 || physicalHeight <= 0 || !window.isDisplayable) return
            tryBindSkiaLayer()
            val layer = skiaLayer ?: return
            if (!layer.isShowing) return

            // 先排空 FrameDispatcher 已派发到 skiko-dispatcher-to-block-on 的上一帧异步 drawAndSwap，
            // 防止其持有的旧尺寸 LayerDrawScope 在本次同步上屏之后反向把 DXGI SwapChain 缩回旧宽高
            awaitInFlightDirect3DDraw()

            layer.checkContentScale()
            val gcTransform = layer.graphicsConfiguration?.defaultTransform
            val scaleX = (gcTransform?.scaleX ?: layer.contentScale.toDouble()).coerceAtLeast(0.5)
            val scaleY = (gcTransform?.scaleY ?: layer.contentScale.toDouble()).coerceAtLeast(0.5)
            // 非整倍数缩放（如 125%）下向上取整，防止子 SunAwtCanvas 比物理客户区短 1px 露出底框
            val logW = ceil(physicalWidth / scaleX - 1e-4).toInt().coerceAtLeast(1)
            val logH = ceil(physicalHeight / scaleY - 1e-4).toInt().coerceAtLeast(1)
            val expectedRenderW = (logW * scaleX).toInt()
            val expectedRenderH = (logH * scaleY).toInt()
            expectedSwapWidth = expectedRenderW
            expectedSwapHeight = expectedRenderH

            val wrapper = renderWrapper
            val seqBefore = wrapper?.renderCount ?: 0L

            val rootPane = window.rootPane
            if (rootPane.x != 0 || rootPane.y != 0 || rootPane.width != logW || rootPane.height != logH) {
                rootPane.setBounds(0, 0, logW, logH)
            }
            val layeredPane = window.layeredPane
            if (layeredPane.x != 0 || layeredPane.y != 0 || layeredPane.width != logW || layeredPane.height != logH) {
                layeredPane.setBounds(0, 0, logW, logH)
            }
            val contentPane = window.contentPane
            if (contentPane.x != 0 || contentPane.y != 0 || contentPane.width != logW || contentPane.height != logH) {
                contentPane.setBounds(0, 0, logW, logH)
            }

            val composePanel = findComposeContainerHost(layer) ?: layer.parent
            // 关键：SkiaLayer.reshape 内部先调用 redrawer.syncBounds() + redrawer.renderImmediately()、最后才调用 validate() 更新 layer.canvas；
            // 必须先将 layer.canvas（HardwareLayer / SunAwtCanvas）设为新逻辑宽高，Direct3DContextHandler 才会在当帧直接按新尺寸重建 SwapChain 并上屏
            if (layer.canvas.x != 0 || layer.canvas.y != 0 || layer.canvas.width != logW || layer.canvas.height != logH) {
                layer.canvas.setBounds(0, 0, logW, logH)
            }
            if (composePanel != null &&
                (composePanel.x != 0 || composePanel.y != 0 || composePanel.width != logW || composePanel.height != logH)
            ) {
                composePanel.setBounds(0, 0, logW, logH)
            }
            if (layer.x != 0 || layer.y != 0 || layer.width != logW || layer.height != logH) {
                layer.setBounds(0, 0, logW, logH)
            }

            wrapper?.forceSyncComposeContainerSize()
            if (wrapper == null ||
                wrapper.renderCount == seqBefore ||
                abs(wrapper.lastRenderedWidth - expectedRenderW) > 1 ||
                abs(wrapper.lastRenderedHeight - expectedRenderH) > 1
            ) {
                layer.doLayout()
                layer.renderImmediately()
            }
        }

        private fun awaitInFlightDirect3DDraw() {
            val lock = d3dDrawLock ?: return
            if (pendingAsyncDrawLockEntry) {
                val deadline = System.nanoTime() + 25_000_000L
                while (pendingAsyncDrawLockEntry && System.nanoTime() < deadline) {
                    LockSupport.parkNanos(100_000L)
                }
            }
            synchronized(lock) {
                // 等待正在持有 drawLock 的异步 Direct3D swap 完整退出
            }
        }

        @Suppress("UNCHECKED_CAST")
        private fun bindDirect3DAsyncDrawFenceIfNeeded(layer: SkiaLayer) {
            if (d3dAsyncFenceBound) return
            runCatching {
                val redrawer = SkiaLayer::class.java.methods
                    .firstOrNull { it.name.startsWith("getRedrawer") && it.parameterCount == 0 }
                    ?.invoke(layer)
                    ?: return
                if (!redrawer.javaClass.name.endsWith("Direct3DRedrawer")) {
                    d3dAsyncFenceBound = true
                    return
                }
                val lockField = findFieldInHierarchy(redrawer.javaClass, "drawLock") ?: return
                val lockObj = lockField.get(redrawer) ?: return
                val analyticsField = findFieldInHierarchy(redrawer.javaClass, "deviceAnalytics")
                val origAnalytics = analyticsField?.get(redrawer)
                if (analyticsField != null && origAnalytics != null && !Proxy.isProxyClass(origAnalytics.javaClass)) {
                    val analyticsIfaces = origAnalytics.javaClass.interfaces
                    if (analyticsIfaces.isNotEmpty()) {
                        val proxy = Proxy.newProxyInstance(
                            origAnalytics.javaClass.classLoader,
                            analyticsIfaces,
                        ) { _, method, args ->
                            when (method.name) {
                                "beforeFrameRender" -> pendingAsyncDrawLockEntry = true
                                "afterFrameRender" -> pendingAsyncDrawLockEntry = false
                            }
                            if (args == null) {
                                method.invoke(origAnalytics)
                            } else {
                                method.invoke(origAnalytics, *args)
                            }
                        }
                        analyticsField.set(redrawer, proxy)
                    }
                }

                val ctxField = findFieldInHierarchy(redrawer.javaClass, "contextHandler")
                val ctxHandler = ctxField?.get(redrawer)
                if (ctxHandler != null) {
                    val drawContentField = findFieldInHierarchy(ctxHandler.javaClass, "drawContent")
                    val origDrawContent = drawContentField?.get(ctxHandler) as? Function1<Canvas, Unit>
                    if (drawContentField != null && origDrawContent != null) {
                        val curWField = findFieldInHierarchy(ctxHandler.javaClass, "currentWidth")
                        val curHField = findFieldInHierarchy(ctxHandler.javaClass, "currentHeight")
                        val guardedDraw: (Canvas) -> Unit = { d3dCanvas ->
                            pendingAsyncDrawLockEntry = false
                            if (!SwingUtilities.isEventDispatchThread()) {
                                val targetW = expectedSwapWidth
                                val targetH = expectedSwapHeight
                                val curW = curWField?.getInt(ctxHandler) ?: targetW
                                val curH = curHField?.getInt(ctxHandler) ?: targetH
                                if (targetW > 0 && targetH > 0 && (abs(curW - targetW) > 2 || abs(curH - targetH) > 2)) {
                                    SwingUtilities.invokeLater {
                                        if (layer.isShowing) layer.renderImmediately()
                                    }
                                    throw CancellationException("Skip stale pre-resize LayerDrawScope")
                                }
                            }
                            origDrawContent.invoke(d3dCanvas)
                        }
                        drawContentField.set(ctxHandler, guardedDraw)
                    }
                }
                d3dDrawLock = lockObj
                d3dAsyncFenceBound = true
            }
        }

        private fun findFieldInHierarchy(startClass: Class<*>, fieldName: String): Field? {
            var current: Class<*>? = startClass
            while (current != null && current != Any::class.java) {
                val found = current.declaredFields.firstOrNull { it.name == fieldName }
                if (found != null) {
                    found.isAccessible = true
                    return found
                }
                current = current.superclass
            }
            return null
        }

        private fun findComposeContainerHost(start: Component): Component? = generateSequence(start.parent) { it.parent }
            .firstOrNull { candidate ->
                candidate.javaClass.declaredFields.any { it.name == "_composeContainer" }
            }

        private fun syncLayerPixelGeometryIfNeeded(layer: SkiaLayer) {
            val desired = if (subpixelTextEnabled && !layer.transparency) {
                DesktopClearTypeConfig.systemPixelGeometry
            } else {
                PixelGeometry.UNKNOWN
            }
            if (appliedPixelGeometry == desired && layer.pixelGeometry == desired) return
            appliedPixelGeometry = desired
            runCatching {
                val field = SkiaLayer::class.java.getDeclaredField("pixelGeometry")
                field.isAccessible = true
                val current = field.get(layer) as? PixelGeometry
                if (current != desired) {
                    field.set(layer, desired)
                    // 将 Direct3DContextHandler.currentWidth 置 0，使下一帧立即按新的 SurfaceProps(pixelGeometry) 重建 DXGI Surface
                    val redrawer = SkiaLayer::class.java.methods
                        .firstOrNull { it.name.startsWith("getRedrawer") && it.parameterCount == 0 }
                        ?.invoke(layer)
                    if (redrawer != null) {
                        val ctxField = redrawer.javaClass.declaredFields.firstOrNull { it.name == "contextHandler" }
                        if (ctxField != null) {
                            ctxField.isAccessible = true
                            val ctxHandler = ctxField.get(redrawer)
                            if (ctxHandler != null) {
                                val widthField = ctxHandler.javaClass.declaredFields.firstOrNull { it.name == "currentWidth" }
                                widthField?.isAccessible = true
                                widthField?.setInt(ctxHandler, 0)
                            }
                        }
                    }
                    layer.needRender()
                }
            }
        }

        fun dispose() {
            window.removePropertyChangeListener("graphicsConfiguration", graphicsConfigListener)
            DesktopWheelSmootherHost.detach(window)
            val layer = skiaLayer
            val wrapper = renderWrapper
            if (layer != null && wrapper != null && layer.renderDelegate === wrapper) {
                runCatching { layer.renderDelegate = wrapper.delegate }
            }
            renderWrapper = null
            skiaLayer = null
        }
    }

    private class MochiSkikoRenderDelegate(
        private val window: ComposeWindow,
        private val skiaLayer: SkiaLayer,
        val delegate: SkikoRenderDelegate,
        private val backgroundArgbProvider: () -> Int,
    ) : SkikoRenderDelegate {
        var renderCount: Long = 0L
            private set
        var lastRenderedWidth: Int = -1
            private set
        var lastRenderedHeight: Int = -1
            private set
        private var lastSyncedWidth = -1
        private var lastSyncedHeight = -1
        private var syncingLayout = false
        private var cachedContainerResolved = false
        private var cachedComposeContainer: Any? = null
        private var cachedSizeChangedMethod: java.lang.reflect.Method? = null

        override fun onRender(canvas: Canvas, width: Int, height: Int, nanoTime: Long) {
            // 1. 保证运行中 DPI 缩放变化在首帧绘制前即触发 LocalDensity 更新
            skiaLayer.checkContentScale()

            // 2. 修复 ComposeContainer.setBounds 先调用 SkiaLayer.setSize -> reshape -> renderImmediately()、
            //    后调用 onWindowContainerSizeChanged() 导致 ComposeScene 在首帧按旧窗口宽高排版的 1 帧滞后问题
            val layerW = skiaLayer.width
            val layerH = skiaLayer.height
            if (!syncingLayout && layerW > 0 && layerH > 0 &&
                (!skiaLayer.isValid || width != lastSyncedWidth || height != lastSyncedHeight)
            ) {
                syncingLayout = true
                try {
                    lastSyncedWidth = width
                    lastSyncedHeight = height
                    skiaLayer.doLayout()
                    syncComposeContainerSize()
                } finally {
                    syncingLayout = false
                }
            }

            // 3. 覆盖 Skiko ContextHandler.draw 默认的 canvas.clear(0) 纯黑底，彻底消除拖拽缩放边缘黑边
            if (!skiaLayer.transparency) {
                canvas.clear(backgroundArgbProvider())
            }

            delegate.onRender(canvas, width, height, nanoTime)
            lastRenderedWidth = width
            lastRenderedHeight = height
            renderCount++
        }

        fun forceSyncComposeContainerSize() {
            syncComposeContainerSize()
        }

        private fun syncComposeContainerSize() {
            runCatching {
                if (!cachedContainerResolved) {
                    cachedContainerResolved = true
                    val pane = generateSequence<Component>(skiaLayer.parent) { it.parent }
                        .firstOrNull { candidate ->
                            candidate.javaClass.declaredFields.any { it.name == "_composeContainer" }
                        }
                        ?: skiaLayer.parent
                        ?: window.contentPane
                    val containerField = pane.javaClass.declaredFields.firstOrNull { it.name == "_composeContainer" }
                    if (containerField != null) {
                        containerField.isAccessible = true
                        val container = containerField.get(pane)
                        if (container != null) {
                            val method = container.javaClass.declaredMethods.firstOrNull {
                                it.name == "onWindowContainerSizeChanged" && it.parameterCount == 0
                            }
                            method?.isAccessible = true
                            cachedComposeContainer = container
                            cachedSizeChangedMethod = method
                        }
                    }
                }
                val container = cachedComposeContainer
                val method = cachedSizeChangedMethod
                if (container != null && method != null) {
                    method.invoke(container)
                }
            }
        }
    }
}
