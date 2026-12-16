// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import ui.feice.mochi.icons.MochiLucide

fun main(args: Array<String>) {
    DemoLanguage.initialize()
    val available = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    application {
        val state = rememberWindowState(
            position = WindowPosition(Alignment.Center),
            width = minOf(420, available.width).dp,
            height = minOf(840, available.height).dp,
        )
        Window(onCloseRequest = ::exitApplication, state = state, title = "Mochi", resizable = true) {
            LaunchedEffect(window) {
                window.minimumSize = Dimension(320, 400)
                MochiLucide.preload()
            }
            DemoRoot(startRoute = args.firstOrNull())
        }
    }
}
