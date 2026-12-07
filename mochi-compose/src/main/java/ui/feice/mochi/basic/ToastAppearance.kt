// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** inverseOnSurface 在部分动态配色中偏灰；默认提示前景向同明暗方向提至高对比，保留可用的色相。 */
internal fun toastContentColor(container: Color, preferred: Color): Color = contrastingContentColor(container, preferred, 12f)

internal fun contrastRatio(a: Color, b: Color): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

internal fun contrastingContentColor(container: Color, preferred: Color, target: Float): Color {
    val base = preferred.copy(alpha = 1f)
    if (contrastRatio(base, container) >= target) return base
    val extreme = if (contrastRatio(Color.White, container) >= contrastRatio(Color.Black, container)) Color.White else Color.Black
    if (contrastRatio(extreme, container) < target) return extreme
    var low = 0f
    var high = 1f
    repeat(16) {
        val mid = (low + high) / 2f
        if (contrastRatio(lerp(base, extreme, mid), container) >= target) high = mid else low = mid
    }
    return lerp(base, extreme, high)
}
