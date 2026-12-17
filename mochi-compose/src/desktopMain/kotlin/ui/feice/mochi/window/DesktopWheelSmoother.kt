// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.ui.awt.ComposeWindow
import java.awt.Component
import java.awt.Container
import java.awt.GraphicsEnvironment
import java.awt.event.MouseWheelEvent
import java.awt.event.MouseWheelListener
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.Timer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import org.jetbrains.skiko.SkiaLayer
import ui.feice.mochi.effect.overscroll.DesktopWheelClassifier
import ui.feice.mochi.effect.overscroll.WheelInputKind

internal fun ensureComposeBuiltinWheelSmoothingDisabled() {
    setComposeRuntimeWheelSmoothConfig(enabled = false)
}

private fun setComposeRuntimeWheelSmoothConfig(enabled: Boolean) {
    val configClasses = arrayOf(
        "androidx.compose.foundation.gestures.WindowsWinUIConfig",
        "androidx.compose.foundation.gestures.LinuxGnomeConfig",
    )
    runCatching {
        val baseClass = Class.forName("androidx.compose.foundation.gestures.DesktopScrollConfig")
        val smoothField = baseClass.getDeclaredField("isSmoothScrollingEnabled").apply { isAccessible = true }
        for (className in configClasses) {
            runCatching {
                val cls = Class.forName(className)
                val instance = cls.getDeclaredField("INSTANCE").get(null)
                if (instance != null) {
                    smoothField.setBoolean(instance, enabled)
                }
            }
        }
    }
}

private val activeSmootherCount = AtomicInteger(0)
private const val ComposeSmoothScrollProperty = "compose.scrolling.smooth.enabled"

/**
 * 由 [DesktopWheelSmoother] 将物理鼠标离散滚轮刻度按帧同步指数衰减拆分后的合成子帧：
 * - `wheelRotation = 0` 且 `preciseWheelRotation` 为小数步进，使 Compose `MouseWheelScrollingLogic` 当帧零延迟应用（不走 100ms 线性插值）；
 * - 通过类型标记保留「离散鼠标滚轮」语义，使 [DesktopWheelClassifier] 与 `OffsetOverscrollEffect` 在列表边界精准即停，不拉橡皮筋、不触发触摸惯性。
 */
internal class SmoothedDiscreteMouseWheelEvent(
    source: Component,
    id: Int,
    whenMillis: Long,
    modifiers: Int,
    x: Int,
    y: Int,
    xAbs: Int,
    yAbs: Int,
    clickCount: Int,
    popupTrigger: Boolean,
    scrollType: Int,
    scrollAmount: Int,
    preciseWheelRotation: Double,
) : MouseWheelEvent(
    source,
    id,
    whenMillis,
    modifiers,
    x,
    y,
    xAbs,
    yAbs,
    clickCount,
    popupTrigger,
    scrollType,
    scrollAmount,
    0,
    preciseWheelRotation,
)

/**
 * 与帧率无关的连续时间指数衰减滚轮平滑累加器（对齐 Windows 原生 WinUI 3 / DirectManipulation 滚轮速度曲线）：
 * - 拨动瞬间（`t = 0ms`）立即输出首帧位移，消除起手死区与输入滞后；
 * - 后续每帧按 `1 - exp(-dt / tauMs)` 指数收敛，连续拨轮时余量直接叠加、速度一阶连续提速；
 * - 反向拨轮立即清空旧方向余量瞬间换向，收尾小于阈值时一次吐清保证总位移严格守恒。
 */
internal class WheelSmoothingAccumulator(
    private val tauMs: Double = DefaultTauMs,
    private val minStopRotation: Double = DefaultMinStopRotation,
) {
    var remainingRotation: Double = 0.0
        private set

    val isActive: Boolean
        get() = abs(remainingRotation) > 0.0

    fun onImpulse(deltaRotation: Double, firstFrameDtMs: Double): Double {
        if (!deltaRotation.isFinite() || deltaRotation == 0.0) return 0.0
        // 反向拨轮立即切断残余位移，换向零粘滞
        if (remainingRotation != 0.0 && remainingRotation * deltaRotation < 0.0) {
            remainingRotation = 0.0
        }
        val wasActive = isActive
        remainingRotation += deltaRotation
        // 静止起手当帧（t = 0ms）立即释放第一拍位移（在高刷屏上亦保底按 14ms 起手步幅输出，避免 165Hz 首帧仅推进 ~14% 造成肉眼迟滞）；
        // 已在运动中则累加目标余量交由下一帧无缝加速
        return if (!wasActive) {
            consumeStep(firstFrameDtMs.coerceIn(InitialKickMinDtMs, MaxDtMs))
        } else {
            0.0
        }
    }

    fun onFrame(dtMs: Double): Double {
        if (!isActive) return 0.0
        return consumeStep(dtMs.coerceIn(MinDtMs, MaxDtMs))
    }

    fun reset() {
        remainingRotation = 0.0
    }

    private fun consumeStep(dtMs: Double): Double {
        val rem = remainingRotation
        if (abs(rem) <= minStopRotation) {
            remainingRotation = 0.0
            return rem
        }
        val factor = (1.0 - exp(-dtMs / tauMs)).coerceIn(0.05, 1.0)
        val step = rem * factor
        val next = rem - step
        return if (abs(next) <= minStopRotation * 0.5) {
            remainingRotation = 0.0
            rem
        } else {
            remainingRotation = next
            step
        }
    }

    companion object {
        const val DefaultTauMs: Double = 34.0
        const val DefaultMinStopRotation: Double = 0.006
        private const val InitialKickMinDtMs: Double = 14.0
        private const val MinDtMs: Double = 2.0
        private const val MaxDtMs: Double = 48.0
    }
}

internal class DesktopWheelSmoother(private val targetComponent: Component) {
    private val accumulator = WheelSmoothingAccumulator()
    private var downstreamListeners: Array<MouseWheelListener> = emptyArray()
    private var installed = false
    private var lastX = 0
    private var lastY = 0
    private var lastXAbs = 0
    private var lastYAbs = 0
    private var lastModifiers = 0
    private var lastScrollType = MouseWheelEvent.WHEEL_UNIT_SCROLL
    private var lastScrollAmount = 3
    private var lastTickNanos = 0L

    private val timer = Timer(16) {
        onTimerTick()
    }.apply {
        isCoalesce = true
    }

    private val interceptor = object : MouseWheelListener {
        override fun mouseWheelMoved(e: MouseWheelEvent) {
            handleWheelEvent(e)
        }
    }

    fun install() {
        syncDownstreamListeners()
        if (!installed) {
            installed = true
            activeSmootherCount.incrementAndGet()
        }
        ensureComposeBuiltinWheelSmoothingDisabled()
    }

    private fun syncDownstreamListeners() {
        val current = targetComponent.mouseWheelListeners
        val extra = current.filter { it !== interceptor }
        if (extra.isNotEmpty()) {
            for (listener in extra) {
                targetComponent.removeMouseWheelListener(listener)
            }
            val merged = LinkedHashSet<MouseWheelListener>(downstreamListeners.size + extra.size)
            merged.addAll(downstreamListeners)
            merged.addAll(extra)
            downstreamListeners = merged.toTypedArray()
        }
        if (current.none { it === interceptor }) {
            targetComponent.addMouseWheelListener(interceptor)
        }
    }

    fun uninstall() {
        timer.stop()
        accumulator.reset()
        if (!installed) return
        installed = false
        if (activeSmootherCount.decrementAndGet() <= 0) {
            activeSmootherCount.set(0)
            val defaultSmooth = System.getProperty(ComposeSmoothScrollProperty) != "false"
            setComposeRuntimeWheelSmoothConfig(enabled = defaultSmooth)
        }
        val current = targetComponent.mouseWheelListeners
        for (listener in current) {
            targetComponent.removeMouseWheelListener(listener)
        }
        for (listener in downstreamListeners) {
            if (listener !== interceptor) {
                targetComponent.addMouseWheelListener(listener)
            }
        }
        downstreamListeners = emptyArray()
    }

    private fun handleWheelEvent(event: MouseWheelEvent) {
        // 1. 合成子帧或 Ctrl/Alt/Meta 修饰快捷键（如缩放）原样直通
        val hasZoomOrCommandModifier = event.isControlDown || event.isAltDown || event.isMetaDown
        if (event is SmoothedDiscreteMouseWheelEvent || hasZoomOrCommandModifier) {
            if (event !is SmoothedDiscreteMouseWheelEvent) {
                stopSmoothing()
            }
            forwardToDownstream(event)
            return
        }

        // 2. 精确触控板连续手势流：零延迟 1:1 像素级直通，保留系统 PTP 驱动原生惯性，不叠加二次平滑
        if (DesktopWheelClassifier.classifyMouseWheel(event) == WheelInputKind.Trackpad) {
            stopSmoothing()
            forwardToDownstream(event)
            return
        }

        // 3. 物理鼠标离散滚轮：按窗口所在显示器刷新率做零起手延迟的指数衰减平滑拆分
        val movedFar = accumulator.isActive && hypot((event.x - lastX).toDouble(), (event.y - lastY).toDouble()) > CursorResetThresholdPx
        val modifierChanged = accumulator.isActive && (event.modifiersEx != lastModifiers || event.scrollType != lastScrollType)
        if (movedFar || modifierChanged) {
            accumulator.reset()
        }

        lastX = event.x
        lastY = event.y
        lastXAbs = event.xOnScreen
        lastYAbs = event.yOnScreen
        lastModifiers = event.modifiersEx
        lastScrollType = event.scrollType
        lastScrollAmount = event.scrollAmount.coerceAtLeast(1)

        val intervalMs = resolveFrameIntervalMs()
        event.consume()
        val nowNanos = System.nanoTime()
        val firstStep = accumulator.onImpulse(event.preciseWheelRotation, intervalMs.toDouble())
        if (firstStep != 0.0) {
            lastTickNanos = nowNanos
            dispatchSyntheticStep(firstStep, event.`when`)
        }
        if (accumulator.isActive) {
            if (timer.delay != intervalMs) {
                timer.delay = intervalMs
                timer.initialDelay = intervalMs
            }
            if (!timer.isRunning) {
                lastTickNanos = nowNanos
                timer.start()
            }
        } else {
            timer.stop()
        }
    }

    private fun onTimerTick() {
        if (!targetComponent.isShowing || !accumulator.isActive) {
            stopSmoothing()
            return
        }
        val nowNanos = System.nanoTime()
        val dtMs = if (lastTickNanos == 0L) {
            timer.delay.toDouble()
        } else {
            (nowNanos - lastTickNanos) / 1_000_000.0
        }
        lastTickNanos = nowNanos
        val step = accumulator.onFrame(dtMs)
        if (step != 0.0) {
            dispatchSyntheticStep(step, System.currentTimeMillis())
        }
        if (!accumulator.isActive) {
            timer.stop()
        }
    }

    private fun dispatchSyntheticStep(stepRotation: Double, whenMillis: Long) {
        val synthetic = SmoothedDiscreteMouseWheelEvent(
            source = targetComponent,
            id = MouseWheelEvent.MOUSE_WHEEL,
            whenMillis = whenMillis,
            modifiers = lastModifiers,
            x = lastX,
            y = lastY,
            xAbs = lastXAbs,
            yAbs = lastYAbs,
            clickCount = 0,
            popupTrigger = false,
            scrollType = lastScrollType,
            scrollAmount = lastScrollAmount,
            preciseWheelRotation = stepRotation,
        )
        forwardToDownstream(synthetic)
    }

    private fun forwardToDownstream(event: MouseWheelEvent) {
        syncDownstreamListeners()
        val targets = downstreamListeners
        for (listener in targets) {
            listener.mouseWheelMoved(event)
        }
    }

    private fun stopSmoothing() {
        timer.stop()
        accumulator.reset()
        lastTickNanos = 0L
    }

    private fun resolveFrameIntervalMs(): Int {
        val rate = runCatching {
            targetComponent.graphicsConfiguration?.device?.displayMode?.refreshRate
                ?: GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.displayMode.refreshRate
        }.getOrDefault(60)
        val hz = if (rate in 30..360) rate else 60
        return (1000 / hz).coerceIn(4, 16)
    }

    private companion object {
        private const val CursorResetThresholdPx = 36.0
    }
}

internal object DesktopWheelSmootherHost {
    private class WindowBinding(var hostComponent: Component, var smoother: DesktopWheelSmoother)

    private val bindings = WeakHashMap<ComposeWindow, WindowBinding>()

    fun syncWindow(window: ComposeWindow) {
        val layer = findSkiaLayer(window.contentPane) ?: return
        val host = layer.parent ?: window.contentPane
        synchronized(bindings) {
            val existing = bindings[window]
            if (existing == null) {
                val smoother = DesktopWheelSmoother(host).also { it.install() }
                bindings[window] = WindowBinding(host, smoother)
            } else if (existing.hostComponent !== host) {
                existing.smoother.uninstall()
                val smoother = DesktopWheelSmoother(host).also { it.install() }
                existing.hostComponent = host
                existing.smoother = smoother
            } else {
                existing.smoother.install()
            }
        }
    }

    fun detach(window: ComposeWindow) {
        val removed = synchronized(bindings) { bindings.remove(window) }
        removed?.smoother?.uninstall()
    }

    private fun findSkiaLayer(root: Component?): SkiaLayer? {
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
}
