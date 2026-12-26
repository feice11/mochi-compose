// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.math.roundToInt
import ui.feice.mochi.utils.LocalDesktopTitleBarInsetPx
import ui.feice.mochi.utils.ProvideWindowTopInset

/**
 * 在网页里显示 Compose 界面。应用里还有上一页时，浏览器的后退键和侧滑返回会先退回上一页，退到底才离开网页。
 *
 * @param containerId 用来放界面的网页元素的 id。元素的大小就是界面的大小。
 * @param topInset 顶部留白。网页没有状态栏，留一点空隙，顶栏按钮才不会贴住窗口边缘。
 * @param content 界面内容。
 */
@Suppress("ktlint:standard:function-naming") // 与 Compose 的 ComposeViewport 命名一致
public fun MochiViewport(containerId: String, topInset: Dp = 12.dp, content: @Composable () -> Unit) {
    ComposeViewport(viewportContainerId = containerId) {
        BrowserBackEffect()
        val topPx = (topInset.value * LocalDensity.current.density).roundToInt()
        CompositionLocalProvider(LocalDesktopTitleBarInsetPx provides topPx) {
            ProvideWindowTopInset(topPx, content)
        }
    }
}

@Composable
private fun BrowserBackEffect() {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher ?: return
    val input = remember(dispatcher) { BrowserBackInput() }
    DisposableEffect(dispatcher, input) {
        dispatcher.addInput(input)
        onPopState { input.onPopState() }
        onDispose { dispatcher.removeInput(input) }
    }
}

/**
 * 应用能返回时，在浏览记录里多放一条占位，后退键先消耗它。用应用内的按钮退到底后，再把占位撤掉，
 * 这样离开网页只需要按一次后退。
 */
private class BrowserBackInput : NavigationEventInput() {
    private var guarded = false
    private var withdrawing = 0

    override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
        if (hasEnabledHandlers == guarded) return
        guarded = hasEnabledHandlers
        if (hasEnabledHandlers) {
            pushHistory()
        } else {
            withdrawing++
            popHistory()
        }
    }

    fun onPopState() {
        if (withdrawing > 0) {
            withdrawing--
            return
        }
        if (!guarded) return
        // 先补回占位。这一步退到底时，上面的回调会再撤掉它
        pushHistory()
        dispatchOnBackCompleted()
    }
}

private fun onPopState(callback: () -> Unit) {
    js("window.addEventListener('popstate', () => callback())")
}

private fun pushHistory() {
    js("history.pushState(null, '')")
}

private fun popHistory() {
    js("history.back()")
}
