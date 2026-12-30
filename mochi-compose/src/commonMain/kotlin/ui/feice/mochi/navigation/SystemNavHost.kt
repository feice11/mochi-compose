// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** 由系统负责切换页面的平台提供，目前只有 iOS。页面列表仍由 [MochiNavigator] 管理。 */
internal interface SystemNavHost {
    /**
     * @param onRemoved 页面完全离开后调用，用来清除它保存的状态。
     * @param page 显示一个页面。每个页面在独立的画面里，不和其他页面共用布局。
     */
    @Composable
    fun Host(navigator: MochiNavigator, modifier: Modifier, onRemoved: (MochiNavEntry) -> Unit, page: @Composable (MochiNavEntry) -> Unit)
}

internal val LocalSystemNavHost = staticCompositionLocalOf<SystemNavHost?> { null }
