// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.kyant.backdrop.Backdrop
import java.util.IdentityHashMap
import ui.feice.mochi.effect.glass.GlassMotion
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.MotionKeyedBackdrop
import ui.feice.mochi.effect.glass.motionKey
import ui.feice.mochi.utils.HostView

private val overlayCounts = IdentityHashMap<WindowInfo, Int>()

// Skiko 每个 Popup 都有独立的 GraphicsContext。后打开的浮层可以取同一张底图，
// 但模糊图集要随自己的 Popup 创建和释放，否则前一层退场后缩放窗口会访问已关闭的上下文。
private class PopupFace(private val source: Backdrop) :
    Backdrop by source,
    MotionKeyedBackdrop {
    override fun motionKey(coordinates: LayoutCoordinates, out: MutableList<Any>): Boolean = source.motionKey(coordinates, out)
}

internal actual fun HostView.hasMochiOverlay(): Boolean = synchronized(overlayCounts) { overlayCounts.containsKey(window) }

private object WindowOrigin : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

@Composable
internal actual fun PlatformWindowOverlay(leaving: () -> Boolean, source: GlassSource?, content: @Composable () -> Unit) {
    val window = LocalWindowInfo.current
    DisposableEffect(window) {
        synchronized(overlayCounts) {
            overlayCounts[window] = (overlayCounts[window] ?: 0) + 1
        }
        onDispose {
            synchronized(overlayCounts) {
                val remaining = overlayCounts.getValue(window) - 1
                if (remaining == 0) overlayCounts.remove(window) else overlayCounts[window] = remaining
            }
        }
    }

    // Skiko 的 Popup 使用场景图层。坐标从窗口原点算，系统栏和键盘边距由浮层内容处理。
    val closing = leaving()
    // 可聚焦的 Popup 即使关闭 dismissOnBackPress 也会拦截返回。只隔离它自己的处理器，
    // 让菜单触发器、面板和内嵌导航继续按宿主的注册顺序处理返回。
    val hostOwner = LocalNavigationEventDispatcherOwner.current
    val popupOwner = rememberNavigationEventDispatcherOwner(parent = null)
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides popupOwner) {
        Popup(
            popupPositionProvider = WindowOrigin,
            properties = PopupProperties(
                focusable = !closing,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                clippingEnabled = false,
                usePlatformInsets = false,
            ),
        ) {
            val separate = remember(window) { synchronized(overlayCounts) { (overlayCounts[window] ?: 0) > 1 } }
            val localSource = remember(source, separate) {
                if (source != null && separate) GlassSource(source.layer, PopupFace(source.face), source.demand) else source
            }
            // 场景按 Popup 报告的范围分派新手势。退场时清空命中范围，子树仍按原尺寸绘制并接收已按下的手势。
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val child = measurable.measure(constraints)
                        layout(if (closing) 0 else child.width, if (closing) 0 else child.height) {
                            child.place(0, 0)
                        }
                    }
                    .fillMaxSize(),
            ) {
                CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides (hostOwner ?: popupOwner)) {
                    OverlayContent(localSource, remember { GlassMotion() }, content)
                }
            }
        }
    }
}
