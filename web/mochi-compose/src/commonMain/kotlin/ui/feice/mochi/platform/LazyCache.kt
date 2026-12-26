// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState as rememberCachedGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState as rememberCachedListState
import androidx.compose.runtime.Composable

/** 前后各多留一屏。手机浏览器现搭一行要十几毫秒，等滚到眼前再搭会掉帧。 */
private val CacheWindow = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f)

/** 网页版的列表状态，构建时替换各处的 `rememberLazyListState`：提前搭好下一屏，刚滚出去的一屏也先留着。 */
@Composable
public fun rememberLazyListState(initialFirstVisibleItemIndex: Int = 0, initialFirstVisibleItemScrollOffset: Int = 0): LazyListState =
    rememberCachedListState(CacheWindow, initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset)

/** 网页版的网格状态，构建时替换各处的 `rememberLazyGridState`，作用同 [rememberLazyListState]。 */
@Composable
public fun rememberLazyGridState(initialFirstVisibleItemIndex: Int = 0, initialFirstVisibleItemScrollOffset: Int = 0): LazyGridState =
    rememberCachedGridState(CacheWindow, initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset)
