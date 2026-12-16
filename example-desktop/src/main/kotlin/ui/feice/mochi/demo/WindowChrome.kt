// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.Color
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.imageio.ImageIO
import kotlinx.coroutines.delay
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.window.MochiWindowBackState
import ui.feice.mochi.window.MochiWindowControlLabels
import ui.feice.mochi.window.MochiWindowControlsStyle
import ui.feice.mochi.window.MochiWindowHitRegions
import ui.feice.mochi.window.MochiWindowScaffold

private val windowIcons by lazy {
    listOf(16, 32, 48, 64, 128, 256).map { size ->
        val url = checkNotNull(DemoAppearance::class.java.getResource("/window/mochi-$size.png"))
        ImageIO.read(url)
    }
}

@Composable
internal fun rememberWindowActive(window: ComposeWindow): Boolean {
    var active by remember(window) { mutableStateOf(window.isActive) }
    DisposableEffect(window) {
        active = window.isActive
        val listener = object : WindowFocusListener {
            override fun windowGainedFocus(e: WindowEvent?) {
                active = true
            }

            override fun windowLostFocus(e: WindowEvent?) {
                active = false
            }
        }
        window.addWindowFocusListener(listener)
        onDispose { window.removeWindowFocusListener(listener) }
    }
    return active
}

@Composable
internal fun InstallWindowSystemChrome(window: ComposeWindow, state: WindowState, hitRegions: MochiWindowHitRegions) {
    val bgArgb = MochiDefaults.groupedBackground().toArgb()
    SideEffect {
        val awtBg = Color(bgArgb, true)
        if (window.background != awtBg) window.background = awtBg
        if (window.contentPane.background != awtBg) window.contentPane.background = awtBg
    }
    DisposableEffect(window, state, hitRegions) {
        if (window.jMenuBar != null) window.jMenuBar = null
        window.iconImages = windowIcons
        val display = HierarchyListener {
            if (it.changeFlags and HierarchyEvent.DISPLAYABILITY_CHANGED.toLong() != 0L && window.isDisplayable) {
                WindowsNativeFrame.install(window, state, hitRegions)
            }
        }
        if (WindowsNativeFrame.isSupported) {
            window.addHierarchyListener(display)
            if (window.isDisplayable) {
                WindowsNativeFrame.install(window, state, hitRegions)
            }
        }
        onDispose {
            window.removeHierarchyListener(display)
            WindowsNativeFrame.uninstall(window)
        }
    }
    // SkiaLayer 的 SunAwtCanvas 子句柄在首帧挂载后补做一次枚举校验，确保 HTCAPTION 穿透万无一失
    LaunchedEffect(window) {
        if (WindowsNativeFrame.isSupported) {
            WindowsNativeFrame.refreshChildren(window)
            delay(120)
            WindowsNativeFrame.refreshChildren(window)
        }
    }
}

@Composable
internal fun DesktopWindowScaffold(
    window: ComposeWindow,
    state: WindowState,
    gestures: WindowGestures,
    backState: MochiWindowBackState,
    hitRegions: MochiWindowHitRegions,
    onClose: () -> Unit,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    content: @Composable () -> Unit,
) {
    val active = rememberWindowActive(window)
    val maximized = state.placement == WindowPlacement.Maximized
    val iconBitmap = remember { windowIcons.last().toComposeImageBitmap() }
    val labels = MochiWindowControlLabels(
        back = tr("返回"),
        close = tr("关闭", "Close", "Cerrar"),
        minimize = tr("最小化", "Minimize", "Minimizar"),
        maximize = tr("最大化", "Maximize", "Maximizar"),
        restore = tr("还原", "Restore", "Restaurar"),
    )
    // Windows 64 位下由 Win32 HTCAPTION 原生接管拖拽、Aero Snap 与双击缩放（保留完整系统过渡动画），其他平台回退至 Compose 拖拽
    val dragMod = if (WindowsNativeFrame.isSupported) Modifier else gestures.dragModifier()
    val handleClose: () -> Unit = {
        if (!WindowsNativeFrame.requestCloseWithAnimation(window)) {
            onClose()
        }
    }

    MochiWindowScaffold(
        title = window.title.ifBlank { "Mochi" },
        onMinimize = gestures::minimize,
        onToggleMaximize = gestures::toggle,
        onClose = handleClose,
        dragModifier = dragMod,
        window = window,
        maximized = maximized,
        windowActive = active,
        controlsStyle = controlsStyle,
        backState = backState,
        labels = labels,
        hitRegions = hitRegions,
        icon = { Image(iconBitmap, contentDescription = null, modifier = Modifier.fillMaxSize()) },
        content = content,
    )
}
