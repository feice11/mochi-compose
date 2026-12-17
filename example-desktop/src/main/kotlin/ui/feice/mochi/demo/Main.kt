// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import ui.feice.mochi.demo.catalog.DesktopWindowShortcuts
import ui.feice.mochi.demo.onboarding.OnboardingLayer
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.icons.MochiLucide

fun main(args: Array<String>) {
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
    WindowChrome(window, state, gestures, appearance, onClose)
    val reveal = rememberMochiThemeRevealState()
    appearance.reveal = reveal
    // 揭开转场包在主题外面，换主题时整屏（含引导层）一起揭开
    MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
        DemoTheme(appearance) {
            Box(Modifier.fillMaxSize()) {
                key(DemoLanguage.locale) {
                    var dismissed by rememberSaveable { mutableStateOf(false) }
                    val showNotice = !dismissed && !appearance.hideNotice && !appearance.onboarding
                    val covered = startRoute == null && (appearance.onboarding || showNotice)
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
                if (state.placement != WindowPlacement.Maximized) {
                    ContentResizeHandles(window, gestures)
                }
            }
        }
    }
}
