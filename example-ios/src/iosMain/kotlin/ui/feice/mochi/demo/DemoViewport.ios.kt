// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo

internal const val supportsTabletPreview = false

/** 取较短的一边，横屏时不会把手机当成平板。 */
@Composable
internal fun systemSmallestWidth(): Int {
    val size = LocalWindowInfo.current.containerSize
    return (minOf(size.width, size.height) / LocalDensity.current.density).toInt()
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun DemoViewport(layout: DemoLayout, widthOverride: Int?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    content()
}
