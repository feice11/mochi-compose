// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sun.jna.Platform
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import kotlin.system.exitProcess
import ui.feice.mochi.demo.catalog.DesktopWindowShortcuts
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.onboarding.OnboardingLayer
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.window.MochiWindowControlLabels
import ui.feice.mochi.window.MochiWindowControlsStyle
import ui.feice.mochi.window.MochiWindowHitRegions
import ui.feice.mochi.window.MochiWindowScaffold
import ui.feice.mochi.window.MochiWindowTrafficLightOrder
import ui.feice.mochi.window.rememberMochiWindowBackState

private fun configureDesktopRuntimeDefaults() {
    if (System.getProperty("skiko.renderApi") == null) {
        System.setProperty("skiko.renderApi", "DIRECT3D")
    }
    if (System.getProperty("skiko.gpu.resourceCacheLimit") == null) {
        System.setProperty("skiko.gpu.resourceCacheLimit", "67108864")
    }
    // 默认遵循系统省电策略（Auto）；仅当显式传入 -Dmochi.gpu=discrete 时强制请求独显
    if (System.getProperty("mochi.gpu")?.equals("discrete", ignoreCase = true) == true) {
        System.setProperty("skiko.gpu.priority", "discrete")
        System.setProperty("skiko.directx.gpu.priority", "discrete")
    }
}

@OptIn(InternalComposeUiApi::class)
private fun runCdsWarmup() {
    DemoLanguage.initialize("zh-CN")
    Platform.isWindows()
    WindowsNativeFrame.isSupported
    check(catalog.isNotEmpty())
    MochiRoundedRectangle(28.dp)
    MochiWindowControlLabels()
    check(MochiWindowControlsStyle.TrafficLights != MochiWindowControlsStyle.Windows)
    check(MochiWindowTrafficLightOrder.RightAligned != MochiWindowTrafficLightOrder.MacOs)
    val scene = ImageComposeScene(width = 420, height = 840)
    try {
        scene.setContent {
            val appearance = rememberDemoAppearance()
            DemoTheme(appearance) {
                MochiWindowScaffold(
                    title = "Mochi",
                    onClose = {},
                    onMinimize = {},
                    onToggleMaximize = {},
                ) {
                    DemoApp(
                        controller = appearance.controller,
                        initialRoute = "home",
                        shortcutsEnabled = false,
                    )
                }
            }
        }
        scene.render(0L).close()
        scene.render(16_000_000L).close()
    } finally {
        scene.close()
    }
}

fun main(args: Array<String>) {
    configureDesktopRuntimeDefaults()
    if ("--cds-warmup" in args) {
        runCdsWarmup()
        exitProcess(0)
    }
    DemoLanguage.initialize()
    val startRoute = StartPageResolver.resolveStartRoute(args)
    val requestedSize = StartPageResolver.resolveWindowSize(args)
    val available = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    application {
        val state = rememberWindowState(
            position = WindowPosition(Alignment.Center),
            width = minOf(requestedSize?.first ?: 420, available.width).dp,
            height = minOf(requestedSize?.second ?: 840, available.height).dp,
        )
        Window(
            onCloseRequest = ::exitApplication,
            state = state,
            title = "Mochi",
            undecorated = true,
            resizable = true,
            onPreviewKeyEvent = DesktopWindowShortcuts::onPreviewKeyEvent,
            onKeyEvent = DesktopWindowShortcuts::onKeyEvent,
        ) {
            LaunchedEffect(window) {
                window.minimumSize = Dimension(320, 400)
                window.undecoratedResizerThickness = 0.dp
                MochiLucide.preload()
            }
            DesktopRoot(window, state, startRoute, ::exitApplication)
        }
    }
}

@Composable
internal fun DesktopRoot(window: ComposeWindow, state: WindowState, startRoute: String?, onClose: () -> Unit) {
    val appearance = rememberDemoAppearance()
    if (startRoute != null && appearance.onboarding) {
        appearance.onboarding = false
        appearance.hideNotice = true
    }
    val gestures = remember(window, state) { WindowGestures(window, state) }
    val hitRegions = remember { MochiWindowHitRegions() }
    val reveal = rememberMochiThemeRevealState()
    appearance.reveal = reveal

    var dismissed by rememberSaveable { mutableStateOf(false) }
    val showNotice = !dismissed && !appearance.hideNotice && !appearance.onboarding
    val covered = startRoute == null && (appearance.onboarding || showNotice)
    val backState = rememberMochiWindowBackState(
        enabled = !covered,
        window = window,
        fallbackOnBack = DesktopWindowShortcuts::invokeRegisteredBack,
    )
    SideEffect {
        DesktopWindowShortcuts.bindWindowBack(backState::navigateBack)
    }

    // 揭开转场包在主题与一体式标题栏最外层，换主题时整窗（含标题栏、红绿灯与引导层）同步揭开无分层
    MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
        DemoTheme(appearance) {
            InstallWindowSystemChrome(window, state, hitRegions)
            Box(Modifier.fillMaxSize()) {
                DesktopWindowScaffold(
                    window = window,
                    state = state,
                    gestures = gestures,
                    backState = backState,
                    hitRegions = hitRegions,
                    onClose = onClose,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        key(DemoLanguage.locale) {
                            DemoApp(
                                controller = appearance.controller,
                                modifier = if (covered) {
                                    Modifier.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
                                } else {
                                    Modifier
                                },
                                initialRoute = startRoute ?: "home",
                                shortcutsEnabled = !covered,
                            )
                            if (startRoute == null) {
                                OnboardingLayer(appearance)
                                DemoNotice(appearance, showNotice) { dismissed = true }
                            }
                        }
                    }
                }
                if (!WindowsNativeFrame.isSupported && state.placement != WindowPlacement.Maximized) {
                    WindowResizeHandles(window, gestures)
                }
            }
        }
    }
}
