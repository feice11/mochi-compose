// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.w3c.dom.url.URLSearchParams
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.platform.MochiViewport
import ui.feice.mochi.platform.loadWebResource
import ui.feice.mochi.platform.preloadWebResources

/** 绘制时立即要用、来不及等下载的文件。照片在打开页面时才下载。 */
private val startupResources = listOf(
    "mochi-icons/lucide.txt",
    "mochi-icons/lucide-index.txt",
    "mochi-icons/lucide-aliases.txt",
    "mochi-icons/lucide-zh.txt",
    "files/font/noto_sans.ttf",
    "files/font/noto_serif.ttf",
    "files/font/noto_mono.otf",
    "files/drawable-nodpi/avatar_feice.webp",
    "font/nothing_inter.ttf",
    "font/nothing_dot.otf",
)

/**
 * 网页入口。地址里可以指定从哪一页打开、用什么语言，例如 `?page=slider&lang=en`。
 */
fun main() {
    val query = URLSearchParams(window.location.search.toJsString())
    val language = query.get("lang")
    DemoLanguage.initialize(DemoLocale.entries.firstOrNull { it.tag.substringBefore('-') == language?.substringBefore('-') }?.tag)
    MainScope().launch {
        preloadWebResources(startupResources)
        MochiLucide.preload()
        MochiViewport("mochi") {
            LoadCommonHanzi()
            DemoRoot(query.get("page"))
        }
        document.getElementById("loading")?.remove()
    }
}

/** 自带字体只收了示例文案用到的字。界面显示后再下载其余常用字，访客自己输入的内容才不会显示成空白。 */
@Composable
private fun LoadCommonHanzi() {
    val resolver = LocalFontFamilyResolver.current
    LaunchedEffect(resolver) {
        val bytes = loadWebResource("font/noto_sans_common.ttf")
        resolver.preload(FontFamily(Font(identity = "noto_sans_common", getData = { bytes })))
    }
}
