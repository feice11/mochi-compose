// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.utils

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntRect

/**
 * 可选的逻辑视口像素边界（相对于宿主窗口左上角）：当应用在宽屏或手机屏幕上按固定比例居中留黑边运行时，
 * 传入实际内容视口的 [IntRect]，使窗口级浮层（如 [ui.feice.mochi.basic.MochiSheet]、对话框遮罩与菜单裁剪）
 * 严格约束并对齐在该视口之内；默认 `null` 表示铺满整个宿主窗口。
 */
public val LocalMochiViewportBounds: ProvidableCompositionLocal<IntRect?> = staticCompositionLocalOf { null }

/**
 * 是否全局关闭状态栏与顶部挖孔避让（在固定比例测试视口或全屏沉浸模式下置为 `true`，使顶栏、列表、面板与浮层均按 `0` 顶部安全区排布）。
 */
public val LocalMochiIgnoreStatusBarInsets: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

internal fun Modifier.mochiOverlayViewport(bounds: IntRect?): Modifier = if (bounds == null) {
    this
} else {
    this.layout { measurable, constraints ->
        val w = bounds.width.coerceAtLeast(0)
        val h = bounds.height.coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        val outW = maxOf(constraints.maxWidth, bounds.right)
        val outH = maxOf(constraints.maxHeight, bounds.bottom)
        layout(outW, outH) {
            placeable.place(bounds.left, bounds.top)
        }
    }
}
