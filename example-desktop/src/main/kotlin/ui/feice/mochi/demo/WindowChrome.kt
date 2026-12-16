// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Dimension
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import javax.imageio.ImageIO
import javax.swing.BorderFactory
import javax.swing.JMenuBar
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.window.MochiWindowTitleBar

private val windowIcons by lazy {
    listOf(16, 32, 48, 64, 128, 256).map { size ->
        val url = checkNotNull(DemoAppearance::class.java.getResource("/window/mochi-$size.png"))
        ImageIO.read(url)
    }
}

@Composable
internal fun WindowChrome(
    window: ComposeWindow,
    state: WindowState,
    gestures: WindowGestures,
    appearance: DemoAppearance,
    onClose: () -> Unit,
) {
    val close by rememberUpdatedState(onClose)
    // 标题占用独立的窗口非正文区域。Popup、面板和导航仍以正文左上角为原点。
    DisposableEffect(window, gestures, appearance) {
        val panel = ComposePanel().apply { isFocusable = false }
        val title = JMenuBar().apply {
            layout = BorderLayout()
            border = BorderFactory.createEmptyBorder()
            isBorderPainted = false
            isFocusable = false
            preferredSize = Dimension(0, 56)
            add(panel, BorderLayout.CENTER)
        }
        panel.setContent {
            DemoTheme(appearance) {
                val background = MochiDefaults.groupedBackground().toArgb()
                SideEffect {
                    if (title.background.rgb != background) {
                        title.background = Color(background, true)
                        panel.background = title.background
                    }
                }
                val maximized = state.placement == WindowPlacement.Maximized
                val icon = remember { windowIcons.last().toComposeImageBitmap() }
                Box(Modifier.fillMaxSize()) {
                    MochiWindowTitleBar(
                        title = window.title,
                        dragModifier = gestures.dragModifier(),
                        icon = { Image(icon, null, Modifier.fillMaxSize()) },
                    ) {
                        WindowAction("minus", tr("最小化", "Minimize", "Minimizar")) { state.isMinimized = true }
                        MochiBarGroupItem(
                            onClick = gestures::toggle,
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                            width = 44.dp,
                            contentKey = if (maximized) "restore" else "maximize",
                        ) {
                            MochiBlurCrossfade(maximized) { isMaximized ->
                                val label = if (isMaximized) {
                                    tr("还原", "Restore", "Restaurar")
                                } else {
                                    tr("最大化", "Maximize", "Maximizar")
                                }
                                MochiLucideIcon(if (isMaximized) "copy" else "square", size = 17.dp, contentDescription = label)
                            }
                        }
                        WindowAction("x", tr("关闭", "Close", "Cerrar"), close)
                    }
                    if (!maximized) TitleResizeHandles(window, gestures)
                }
            }
        }
        window.iconImages = windowIcons
        window.jMenuBar = title
        window.validate()
        val display = HierarchyListener {
            if (it.changeFlags and HierarchyEvent.DISPLAYABILITY_CHANGED.toLong() != 0L) {
                WindowsChrome.roundCorners(window)
            }
        }
        if (Platform.isWindows()) {
            window.addHierarchyListener(display)
            WindowsChrome.roundCorners(window)
        }
        onDispose {
            window.removeHierarchyListener(display)
            if (window.jMenuBar === title) window.jMenuBar = null
        }
    }
}

@Composable
private fun RowScope.WindowAction(icon: String, label: String, onClick: () -> Unit) {
    MochiBarGroupItem(onClick = onClick, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand), width = 44.dp) {
        MochiLucideIcon(icon, size = 17.dp, contentDescription = label)
    }
}

@Suppress("ktlint:standard:function-naming") // JNA 按 Win32 导出名查找函数。
private object WindowsChrome {
    private const val DWMWA_WINDOW_CORNER_PREFERENCE = 33
    private const val DWMWCP_ROUND = 2

    private interface Dwm : StdCallLibrary {
        fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, value: IntByReference, size: Int): Int
    }

    fun roundCorners(window: ComposeWindow) {
        if (!window.isDisplayable) return
        val dwm = Native.load("dwmapi", Dwm::class.java)
        dwm.DwmSetWindowAttribute(Native.getWindowPointer(window), DWMWA_WINDOW_CORNER_PREFERENCE, IntByReference(DWMWCP_ROUND), 4)
    }
}
