// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalNavPageActive：嵌套宿主内部判断谁接返回

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * 页面列表由应用自己拿着的页面容器：往 [backStack] 里加一项就打开一页，去掉一项就返回。
 * 页面用任意类型表示，参数写成属性，不用拼字符串。
 *
 * ```kotlin
 * sealed interface Screen
 * data object Maps : Screen
 * data class MapDetail(val id: Long) : Screen
 *
 * val stack = remember { mutableStateListOf<Screen>(Maps) }
 * MochiNavDisplay(stack, onBack = { stack.removeAt(stack.lastIndex) }) { screen ->
 *     when (screen) {
 *         Maps -> MapsPage(onOpen = { stack += MapDetail(it) })
 *         is MapDetail -> MapDetailPage(screen.id)
 *     }
 * }
 * ```
 *
 * 转场、共享顶栏、预测性返回和右滑返回与 [MochiNavHost] 相同。可以互相嵌套：返回先退内层，内层退到只剩一页才轮到外层。
 *
 * @param backStack 自底向顶的页面，至少一项。列表暂时为空时保持上一次的画面。用可观察的列表，或每次传入新列表
 * @param onBack 请求返回一页，在这里移除 [backStack] 的最后一项。不移除就相当于拦下返回，页面会弹回原位。
 *   长按返回按钮跳回更早的页时会连续调用多次
 * @param contentKey 页面的身份。相同就当作同一页，只更新内容不播转场。需要在系统回收后恢复页内状态时，
 *   它的 `toString()` 要稳定，data class 已经满足
 * @param source 从哪个 [mochiNavSource] 展开，返回来源的 key。`null` 使用普通转场
 * @param pageTransition 单独指定某一页的转场，返回 `null` 用 [defaultTransition]
 */
@Composable
public fun <K : Any> MochiNavDisplay(
    backStack: List<K>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentKey: (K) -> Any = { it },
    source: (K) -> String? = { null },
    pageTransition: (K) -> MochiPageTransition? = { null },
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    content: @Composable (K) -> Unit,
) {
    val targets = navTargets(backStack, contentKey, source, pageTransition)
    val latestStack by rememberUpdatedState(backStack)
    val latestContentKey by rememberUpdatedState(contentKey)
    val latestSource by rememberUpdatedState(source)
    val latestTransition by rememberUpdatedState(pageTransition)
    val sync = rememberSaveable(saver = NavStackSync.Saver) {
        require(targets.isNotEmpty()) { "MochiNavDisplay 的返回栈至少要有一页 / The back stack needs at least one page" }
        NavStackSync(MochiNavigator("", null, 0)).also { it.navigator.external = it }
    }
    remember(sync) {
        if (targets.isNotEmpty()) sync.start(targets)
        sync.readTargets = { navTargets(latestStack, latestContentKey, latestSource, latestTransition) }
        sync
    }
    SideEffect {
        sync.onBack = onBack
        sync.sync(targets)
    }
    LaunchedEffect(sync) {
        snapshotFlow { sync.needsSettle }.collect { if (it) sync.settle() }
    }
    MochiNavHostImpl(
        navigator = sync.navigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        keyedContent = { key ->
            @Suppress("UNCHECKED_CAST")
            content(key as K)
        },
        content = {},
    )
}

/** 所在的页是不是正在最上面，逐层向外判断。嵌套的宿主据此决定要不要接返回 */
internal val LocalNavPageActive = staticCompositionLocalOf<() -> Boolean> { { true } }
