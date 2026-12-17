// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import java.awt.Image as AwtImage
import java.awt.event.HierarchyEvent
import java.awt.event.HierarchyListener
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import kotlinx.coroutines.delay
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.isMochiDesktopSubpixelTextDefault

/**
 * [MochiDesktopWindow] 与 [MochiDesktopWindowFrame] 提供给自定义顶栏与页面正文的窗口控制上下文。
 */
@Stable
public interface MochiDesktopWindowScope {
    public val window: ComposeWindow
    public val state: WindowState
    public val maximized: Boolean
    public val windowActive: Boolean
    public val backState: MochiWindowBackState
    public val hitRegions: MochiWindowHitRegions
    public val dragModifier: Modifier
    public val isNativeWindowsFrameActive: Boolean

    public fun minimize()
    public fun toggleMaximize()
    public fun close()
}

private class DesktopWindowScopeImpl(
    override val window: ComposeWindow,
    override val state: WindowState,
    override val backState: MochiWindowBackState,
    override val hitRegions: MochiWindowHitRegions,
    override val dragModifier: Modifier,
    override val isNativeWindowsFrameActive: Boolean,
    private val gestures: MochiWindowGestures,
    private val closeHandler: () -> Unit,
) : MochiDesktopWindowScope {
    override var maximized: Boolean by mutableStateOf(state.placement == WindowPlacement.Maximized)
    override var windowActive: Boolean by mutableStateOf(window.isActive)

    override fun minimize() {
        gestures.minimize()
    }

    override fun toggleMaximize() {
        gestures.toggleMaximize()
    }

    override fun close() {
        closeHandler()
    }
}

/**
 * 当前运行环境是否启用了 Windows 64 位原生 `WS_OVERLAPPEDWINDOW` + DWM 无边框窗口桥接。
 * 非 Windows 平台自动优雅降级至 Compose 跨平台窗口拖拽、贴边停靠与边缘缩放手势。
 */
public val isMochiNativeWindowsFrameSupported: Boolean
    get() = WindowsNativeFrame.isSupported

/**
 * 桌面窗口锐利文字（ClearType 次像素抗锯齿）的平台默认值：Windows 默认开启（`true`），其他操作系统默认关闭（`false`）。
 */
public val isMochiSubpixelTextDefaultEnabled: Boolean
    get() = isMochiDesktopSubpixelTextDefault

/**
 * 一行接入的 Mochi 桌面窗口宿主：
 * - Windows 64 位下自动挂载 `WS_OVERLAPPEDWINDOW` + DWM 原生无边框桥接，完整保留系统打开/最小化/最大化/还原/关闭过渡动画、
 *   Aero Snap、`Win+方向键`、最大化精确对齐显示器工作区（不盖任务栏）以及拖拽顶边不越出显示器工作区顶边；
 * - macOS / Linux 等非 Windows 平台优雅降级为 Compose 拖拽移动、双击缩放、贴边半屏/四分屏停靠、顶边防越界与边缘缩放手柄；
 * - 默认集成 [MochiWindowTitleBar]（或通过 [topBar] 传入 [MochiDesktopTopBar] 等自定义顶栏）、红绿灯/胶囊控制组、
 *   模态遮罩整窗同步压暗（保持右上角红绿灯可悬停与点击）、鼠标侧键与 `Alt+←` 返回联动及纯图标按钮悬浮提示宿主。
 */
@Composable
public fun MochiDesktopWindow(
    onCloseRequest: () -> Unit,
    state: WindowState = rememberWindowState(),
    visible: Boolean = true,
    title: String = "Mochi",
    icon: Painter? = null,
    awtIcons: List<AwtImage> = emptyList(),
    resizable: Boolean = true,
    minimumSize: Dimension = Dimension(320, 400),
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    subpixelText: Boolean = isMochiSubpixelTextDefaultEnabled,
    onPreviewKeyEvent: (KeyEvent) -> Boolean = { false },
    onKeyEvent: (KeyEvent) -> Boolean = { false },
    titleBarIcon: @Composable () -> Unit = {},
    decorator: @Composable (@Composable () -> Unit) -> Unit = { it() },
    topBar: (@Composable MochiDesktopWindowScope.() -> Unit)? = null,
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    ensureComposeBuiltinWheelSmoothingDisabled()
    var registeredBackDispatcher by remember { mutableStateOf<(() -> Boolean)?>(null) }
    Window(
        onCloseRequest = onCloseRequest,
        state = state,
        visible = visible,
        title = title,
        icon = icon,
        undecorated = true,
        resizable = resizable,
        onPreviewKeyEvent = onPreviewKeyEvent,
        onKeyEvent = { event ->
            if (onKeyEvent(event)) {
                true
            } else if (backEnabled && isMochiWindowBackShortcut(event)) {
                registeredBackDispatcher?.invoke() == true
            } else {
                false
            }
        },
    ) {
        decorator {
            MochiDesktopWindowFrameImpl(
                window = window,
                state = state,
                onCloseRequest = onCloseRequest,
                title = title,
                awtIcons = awtIcons,
                resizable = resizable,
                minimumSize = minimumSize,
                controlsStyle = controlsStyle,
                trafficLightOrder = trafficLightOrder,
                labels = labels,
                subpixelText = subpixelText,
                backEnabled = backEnabled,
                fallbackOnBack = fallbackOnBack,
                onBindBackDispatcher = { registeredBackDispatcher = it },
                titleBarIcon = titleBarIcon,
                topBar = topBar,
                content = content,
            )
        }
    }
}

/**
 * 面向已持有 [ComposeWindow] 的一体式桌面窗口外壳内容组件：
 * 自动完成原生边框挂载（或非 Windows 降级手势与边缘缩放手柄）、AWT 背景同步、焦点追踪、窗口级返回与模态遮罩联动。
 */
@Composable
public fun MochiDesktopWindowFrame(
    window: ComposeWindow,
    state: WindowState,
    onCloseRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = window.title.ifBlank { "Mochi" },
    awtIcons: List<AwtImage> = emptyList(),
    resizable: Boolean = window.isResizable,
    minimumSize: Dimension = Dimension(320, 400),
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    subpixelText: Boolean = isMochiSubpixelTextDefaultEnabled,
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    backState: MochiWindowBackState = rememberMochiWindowBackState(
        enabled = backEnabled,
        window = window,
        fallbackOnBack = fallbackOnBack,
    ),
    hitRegions: MochiWindowHitRegions = remember { MochiWindowHitRegions() },
    titleBarIcon: @Composable () -> Unit = {},
    topBar: (@Composable MochiDesktopWindowScope.() -> Unit)? = null,
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    MochiDesktopWindowFrameImpl(
        window = window,
        state = state,
        onCloseRequest = onCloseRequest,
        modifier = modifier,
        title = title,
        awtIcons = awtIcons,
        resizable = resizable,
        minimumSize = minimumSize,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        labels = labels,
        subpixelText = subpixelText,
        backState = backState,
        hitRegions = hitRegions,
        onBindBackDispatcher = null,
        titleBarIcon = titleBarIcon,
        topBar = topBar,
        content = content,
    )
}

@Composable
internal fun MochiDesktopWindowFrameImpl(
    window: ComposeWindow,
    state: WindowState,
    onCloseRequest: () -> Unit,
    title: String,
    awtIcons: List<AwtImage>,
    resizable: Boolean,
    minimumSize: Dimension,
    controlsStyle: MochiWindowControlsStyle,
    trafficLightOrder: MochiWindowTrafficLightOrder,
    labels: MochiWindowControlLabels,
    onBindBackDispatcher: (((() -> Boolean)?) -> Unit)?,
    titleBarIcon: @Composable () -> Unit,
    topBar: (@Composable MochiDesktopWindowScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    subpixelText: Boolean = isMochiSubpixelTextDefaultEnabled,
    backEnabled: Boolean = true,
    fallbackOnBack: (() -> Boolean)? = null,
    backState: MochiWindowBackState = rememberMochiWindowBackState(
        enabled = backEnabled,
        window = window,
        fallbackOnBack = fallbackOnBack,
    ),
    hitRegions: MochiWindowHitRegions = remember { MochiWindowHitRegions() },
    content: @Composable MochiDesktopWindowScope.() -> Unit,
) {
    val active = rememberComposeWindowActive(window)
    val maximized = state.placement == WindowPlacement.Maximized
    val gestures = remember(window, state, resizable) { MochiWindowGestures(window, state, resizable) }
    val nativeActive = WindowsNativeFrame.isSupported
    val dragMod = if (nativeActive) Modifier else gestures.dragModifier()
    val currentOnClose by rememberUpdatedState(onCloseRequest)
    val handleClose: () -> Unit = remember(window) {
        {
            if (!WindowsNativeFrame.requestCloseWithAnimation(window)) {
                currentOnClose()
            }
        }
    }

    InstallMochiSystemWindowChrome(
        window = window,
        state = state,
        hitRegions = hitRegions,
        resizable = resizable,
        minimumSize = minimumSize,
        awtIcons = awtIcons,
        subpixelText = subpixelText,
    )

    DisposableEffect(backState, onBindBackDispatcher) {
        onBindBackDispatcher?.invoke(backState::navigateBack)
        onDispose {
            onBindBackDispatcher?.invoke(null)
        }
    }

    val scope = remember(window, state, backState, hitRegions, dragMod, nativeActive, gestures, handleClose) {
        DesktopWindowScopeImpl(
            window = window,
            state = state,
            backState = backState,
            hitRegions = hitRegions,
            dragModifier = dragMod,
            isNativeWindowsFrameActive = nativeActive,
            gestures = gestures,
            closeHandler = handleClose,
        )
    }
    scope.maximized = maximized
    scope.windowActive = active

    Box(modifier.fillMaxSize()) {
        MochiWindowScaffoldLayout(
            onMinimize = scope::minimize,
            onToggleMaximize = scope::toggleMaximize,
            onClose = scope::close,
            window = window,
            maximized = maximized,
            windowActive = active,
            controlsStyle = controlsStyle,
            trafficLightOrder = trafficLightOrder,
            trafficLightColors = trafficLightColors,
            subpixelText = subpixelText,
            backState = backState,
            labels = labels,
            hitRegions = hitRegions,
            topBar = {
                if (topBar != null) {
                    scope.topBar()
                } else {
                    MochiWindowTitleBar(
                        title = title,
                        onMinimize = scope::minimize,
                        onToggleMaximize = scope::toggleMaximize,
                        onClose = scope::close,
                        maximized = maximized,
                        windowActive = active,
                        controlsStyle = controlsStyle,
                        trafficLightOrder = trafficLightOrder,
                        trafficLightColors = trafficLightColors,
                        canNavigateBack = backState.canNavigateBack,
                        onNavigateBack = backState::navigateBack,
                        labels = labels,
                        hitRegions = hitRegions,
                        dragModifier = dragMod,
                        icon = titleBarIcon,
                    )
                }
            },
        ) {
            scope.content()
        }
        if (!nativeActive && resizable && state.placement != WindowPlacement.Maximized) {
            MochiWindowResizeHandles(window, gestures)
        }
    }
}

@Composable
private fun rememberComposeWindowActive(window: ComposeWindow): Boolean {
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
private fun InstallMochiSystemWindowChrome(
    window: ComposeWindow,
    state: WindowState,
    hitRegions: MochiWindowHitRegions,
    resizable: Boolean,
    minimumSize: Dimension,
    awtIcons: List<AwtImage>,
    subpixelText: Boolean,
) {
    val bgArgb = MochiDefaults.groupedBackground().toArgb()
    val currentSubpixel by rememberUpdatedState(subpixelText)
    SideEffect {
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb, subpixelText)
        if (WindowsNativeFrame.isSupported) {
            WindowsNativeFrame.updateBackground(window, bgArgb)
        }
        if (window.minimumSize != minimumSize) window.minimumSize = minimumSize
    }
    LaunchedEffect(window) {
        window.undecoratedResizerThickness = 0.dp
    }
    DisposableEffect(window, state, hitRegions, resizable, awtIcons) {
        if (window.jMenuBar != null) window.jMenuBar = null
        if (awtIcons.isNotEmpty()) {
            window.iconImages = awtIcons
        }
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb, currentSubpixel)
        val display = HierarchyListener {
            if (it.changeFlags and HierarchyEvent.DISPLAYABILITY_CHANGED.toLong() != 0L && window.isDisplayable) {
                DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb, currentSubpixel)
                WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            }
        }
        if (WindowsNativeFrame.isSupported) {
            window.contentPane.addHierarchyListener(display)
            if (window.isDisplayable) {
                WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            }
        }
        onDispose {
            window.contentPane.removeHierarchyListener(display)
            DesktopSkiaLayerBridge.detach(window)
            WindowsNativeFrame.uninstall(window)
        }
    }
    LaunchedEffect(window) {
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb, currentSubpixel)
        if (WindowsNativeFrame.isSupported && window.isDisplayable) {
            WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            WindowsNativeFrame.refreshChildren(window)
        }
        delay(120)
        DesktopSkiaLayerBridge.syncWindow(window, state, bgArgb, currentSubpixel)
        if (WindowsNativeFrame.isSupported && window.isDisplayable) {
            WindowsNativeFrame.install(window, state, hitRegions, resizable, bgArgb)
            WindowsNativeFrame.refreshChildren(window)
        }
    }
}
