// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.serialization.serializer
import ui.feice.mochi.navigation.LocalMochiPredictiveBack
import ui.feice.mochi.navigation.MochiNavDefaults
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavSpec
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.MochiScreenCorners

/** [MochiTypedNavHost] 的 entry 登记作用域。 */
public class MochiTypedScope @PublishedApi internal constructor() {
    @PublishedApi
    internal val registrations: ArrayList<MochiTypedRegistration<*>> = ArrayList()

    /**
     * 登记 key 类型 [T] 的页面内容。[transition] 是该类型页面的默认转场（null 走宿主默认）；
     * `push(key, transition)` 显式给的预设优先于这里的登记。
     */
    public inline fun <reified T : Any> entry(transition: MochiPageTransition? = null, noinline content: @Composable (T) -> Unit) {
        registrations += MochiTypedRegistration(serializer<T>(), transition) { key -> content(key as T) }
    }
}

/**
 * 类型化导航宿主：按 [navigator] 栈顶的 key 显示对应页面。entry 登记表同时充当
 * 序列化注册表——进程重建后字符串路由经它解码回 key，页面状态由原 [MochiNavHost] 的
 * per-entry SaveableStateHolder 原样恢复。
 *
 * @param fallback 路由无法解码（如升级后 key 类被删）时渲染的内容；null 则跳过
 * @param entries entry 登记 DSL，同一 key 类型重复登记会抛 [IllegalArgumentException]
 */
@Composable
public fun MochiTypedNavHost(
    navigator: MochiTypedNavigator,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    durationScale: Float = 1f,
    fallback: (@Composable (route: String) -> Unit)? = null,
    entries: MochiTypedScope.() -> Unit,
) {
    val registry = MochiTypedRegistry(MochiTypedScope().apply(entries).registrations)
    navigator.registry = registry
    MochiNavHost(
        navigator = navigator.mochiNavigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = durationScale,
        pageTransition = { route -> registry.transitionFor(route) },
    ) { route ->
        registry.Content(route, fallback)
    }
}
