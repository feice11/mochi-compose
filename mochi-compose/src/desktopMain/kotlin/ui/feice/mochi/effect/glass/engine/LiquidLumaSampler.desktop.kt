// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.unit.IntRect
import ui.feice.mochi.utils.HostView

// Skiko 没有 Android 窗口的 PixelCopy。无取样结果时沿用主题明暗和标签栏底色。
internal actual object WindowLumaCopy {
    actual val available: Boolean = false

    actual fun onMotionStateChanged(active: Boolean) = Unit

    actual fun requestLuma(view: HostView, outer: SampleBounds, inner: SampleBounds, target: LiquidLumaSampler) = Unit

    actual fun requestColor(view: HostView, rect: IntRect, target: BackdropSampler) = Unit
}
