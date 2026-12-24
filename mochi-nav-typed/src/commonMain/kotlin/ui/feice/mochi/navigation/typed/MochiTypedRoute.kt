// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation.typed

import androidx.compose.runtime.Composable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import ui.feice.mochi.navigation.MochiPageTransition

/**
 * key 与路由字符串的编解码：格式 `<serialName>:<json>`。
 * ignoreUnknownKeys 让 key 类后续新增字段时，旧版本存下的路由仍能按默认值恢复。
 */
@PublishedApi
internal val MochiTypedJson: Json = Json { ignoreUnknownKeys = true }

@PublishedApi
internal fun <T : Any> encodeMochiTypedRoute(serializer: KSerializer<T>, key: T): String {
    val name = serializer.descriptor.serialName
    // 路由以第一个冒号分隔类型与数据；类型名带冒号会在解码时静默落空，提前报错
    require(':' !in name) { "serialName of a typed route must not contain ':': $name" }
    return name + ":" + MochiTypedJson.encodeToString(serializer, key)
}

/** 一条 entry 登记：类型的序列化器、该类型页面的默认转场与内容（创建时已按 key 的真实类型包好） */
@PublishedApi
internal class MochiTypedRegistration<T : Any>(
    val serializer: KSerializer<T>,
    val transition: MochiPageTransition?,
    val content: @Composable (Any) -> Unit,
) {
    val serialName: String get() = serializer.descriptor.serialName
}

/** MochiTypedNavHost 的 DSL 构建出的登记表：serialName → 登记。重复登记同一类型直接报错。 */
internal class MochiTypedRegistry(registrations: List<MochiTypedRegistration<*>>) {
    private val byName: Map<String, MochiTypedRegistration<*>>

    init {
        byName = buildMap {
            for (r in registrations) {
                require(':' !in r.serialName) { "serialName of a typed route must not contain ':': ${r.serialName}" }
                require(!containsKey(r.serialName)) { "duplicate entry type: ${r.serialName}" }
                put(r.serialName, r)
            }
        }
    }

    fun transitionFor(route: String): MochiPageTransition? = byName[route.substringBefore(':', missingDelimiterValue = "")]?.transition

    /** 未登记或 JSON 损坏时返回 null；不含冒号的外部字符串路由同样返回 null */
    fun decode(route: String): Any? {
        val i = route.indexOf(':')
        if (i <= 0) return null
        val reg = byName[route.substring(0, i)] ?: return null
        return runCatching { MochiTypedJson.decodeFromString(reg.serializer, route.substring(i + 1)) }.getOrNull()
    }

    @Composable
    fun Content(route: String, fallback: (@Composable (String) -> Unit)?) {
        val i = route.indexOf(':')
        val reg = if (i > 0) byName[route.substring(0, i)] else null
        val key = reg?.let {
            runCatching { MochiTypedJson.decodeFromString(it.serializer, route.substring(i + 1)) }.getOrNull()
        }
        if (reg == null || key == null) {
            fallback?.invoke(route)
        } else {
            reg.content(key)
        }
    }
}
