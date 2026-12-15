// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 常驻侧栏的几何尺寸。 */
public object MochiNavigationRailDefaults {
    /** 默认宽度，可用外层 width 调整。 */
    public val Width: Dp = 88.dp

    /** 每个目的地的最小高度。 */
    public val MinItemHeight: Dp = 52.dp

    /** 侧栏内容与边界的距离。 */
    public val Padding: Dp = 8.dp
}
