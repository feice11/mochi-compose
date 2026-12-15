// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import ui.feice.mochi.skia.MochiContent

object EffectsApp : MochiContent<Pair<String, (Boolean) -> Unit>> {
    @Composable
    override fun Content(args: Pair<String, (Boolean) -> Unit>) {
        EffectsDemo(start = args.first, onDarkChange = args.second)
    }
}

// 对照页固定中文，避免系统语言影响两台模拟器上的文字和布局。
internal enum class DemoLocale { Chinese, Spanish, English }

internal object DemoLanguage {
    val locale = DemoLocale.Chinese
}

internal fun routeTitle(route: String): String = if (route == "home") "效果" else route

internal fun tr(chinese: String): String = chinese

@Suppress("UNUSED_PARAMETER")
internal fun tr(chinese: String, english: String, spanish: String): String = chinese
