// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Desktop uses the resizable window and the adaptive navigation rail.
internal const val supportsTabletPreview = false

@Composable
internal fun systemSmallestWidth(): Int = 0

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun DemoViewport(layout: DemoLayout, widthOverride: Int?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    content()
}
