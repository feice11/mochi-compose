// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.LocalTextStyle

@Composable
internal fun IntegrationGuide() {
    val context = LocalContext.current
    var copied by rememberSaveable { mutableStateOf<String?>(null) }
    MochiLazyCompactTitleScaffold(
        title = tr("应用接入指南"),
        navigationIcon = { MochiBackButton(history = ::routeTitle) },
    ) {
        for (sample in samples) {
            demoItem(key = sample.title) {
                var expanded by rememberSaveable { mutableStateOf(false) }
                DemoSection(tr(sample.title)) {
                    Text(tr(sample.description))
                    GuideActions(
                        title = tr(sample.title),
                        showLabel = if (expanded) tr("隐藏代码") else tr("显示代码"),
                        copyLabel = if (copied == sample.title) tr("已复制代码") else tr("复制代码"),
                        onToggle = { expanded = !expanded },
                        onCopy = {
                            context.getSystemService(ClipboardManager::class.java)?.let {
                                it.setPrimaryClip(ClipData.newPlainText(tr(sample.title), sample.code))
                                copied = sample.title
                            }
                        },
                    )
                    if (expanded) Code(sample.code)
                }
            }
        }
    }
}

@Composable
private fun GuideActions(title: String, showLabel: String, copyLabel: String, onToggle: () -> Unit, onCopy: () -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current
    val toggle: @Composable () -> Unit = {
        MochiButton(
            onToggle,
            Modifier.semantics {
                contentDescription = "$showLabel · $title"
            },
            style = MochiButtonStyle.Tonal,
        ) { Text(showLabel) }
    }
    val copy: @Composable () -> Unit = {
        MochiButton(
            onCopy,
            Modifier.semantics {
                contentDescription = "$copyLabel · $title"
            },
            style = MochiButtonStyle.Text,
        ) { Text(copyLabel) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val textWidth = measurer.measure(showLabel, style, softWrap = false).size.width +
            measurer.measure(copyLabel, style, softWrap = false).size.width
        val layoutDirection = LocalLayoutDirection.current
        val padding = MochiButtonDefaults.ContentPadding
        val sidePadding = padding.calculateLeftPadding(layoutDirection) + padding.calculateRightPadding(layoutDirection)
        if (textWidth + with(LocalDensity.current) { (sidePadding * 2 + 8.dp).roundToPx() } <= constraints.maxWidth) {
            MochiButtonGroup(spacing = 8.dp) {
                toggle()
                copy()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                toggle()
                copy()
            }
        }
    }
}

private data class GuideSample(val title: String, val description: String, val code: String)

private val samples = listOf(
    GuideSample(
        "直接使用当前源码",
        "合并拉取请求后，可以立即在这个仓库中测试。在本仓库的 app 模块的 build.gradle.kts 中引用这两个项目模块，然后同步 Gradle。仓库内的 example 模块已使用这种方式。",
        """
        dependencies {
            implementation(project(":mochi-compose"))
            implementation(project(":mochi-ios"))
        }
        """.trimIndent(),
    ),
    GuideSample(
        "依赖配置",
        "在应用的 Gradle 配置中添加这两个模块。在 gradle.properties 中，将 mochiVersion 设为包含这些改动的已发布版本。从源码构建时，可参考仓库中的 MochiAppStarter.kt。",
        """
        val mochiVersion = providers.gradleProperty("mochiVersion").get()

        dependencies {
            implementation("io.github.feice11:mochi-compose:${'$'}mochiVersion")
            implementation("io.github.feice11:mochi-ios:${'$'}mochiVersion")
        }
        """.trimIndent(),
    ),
    GuideSample(
        "按下时的玻璃拇指",
        "在应用根部设置一次 iOS 主题。在 Android 13 及更高版本中，启用液态玻璃与折射后，按住开关或滑块即可透过拇指看到轨道，松手后恢复实色。",
        """
        import androidx.compose.foundation.layout.Column
        import androidx.compose.runtime.*
        import androidx.compose.runtime.saveable.rememberSaveable
        import ui.feice.mochi.basic.MochiSlider
        import ui.feice.mochi.basic.MochiSwitch
        import ui.feice.mochi.ios.MochiIosTheme

        @Composable
        fun AudioSettingsApp() {
            var sound by rememberSaveable { mutableStateOf(true) }
            var volume by rememberSaveable { mutableFloatStateOf(0.5f) }
            MochiIosTheme(glass = true) {
                Column {
                    MochiSwitch(sound, { sound = it })
                    MochiSlider(volume, { volume = it }, enabled = sound)
                }
            }
        }
        """.trimIndent(),
    ),
    GuideSample(
        "页面间共享操作",
        "在两个页面的顶栏中，为同一操作使用相同的 navId。MochiNavHost 在推入与返回时连接这两个按钮。MochiBackButton 自动使用当前导航栈。",
        """
        import androidx.compose.runtime.Composable
        import ui.feice.mochi.basic.MochiBarButton
        import ui.feice.mochi.basic.Text
        import ui.feice.mochi.list.MochiListRow
        import ui.feice.mochi.list.MochiListSection
        import ui.feice.mochi.navigation.*

        @Composable
        fun InboxNavigation() {
            val nav = rememberMochiNavigator("inbox")
            MochiNavHost(nav) { route ->
                val title = when (route) {
                    "inbox" -> "Inbox"
                    "draft" -> "New message"
                    else -> "Message"
                }
                MochiCompactTitleScaffold(
                    title = title,
                    navigationIcon = {
                        if (route != "inbox") MochiBackButton()
                    },
                    actions = {
                        if (route != "draft") {
                            MochiBarButton("Compose", { nav.push("draft") }, navId = "compose")
                        }
                    },
                ) {
                    if (route == "inbox") {
                        MochiListSection {
                            MochiListRow("Welcome", onClick = { nav.push("message") }, chevron = true)
                        }
                    } else {
                        Text(title)
                    }
                }
            }
        }
        """.trimIndent(),
    ),
    GuideSample(
        "可搜索的列表与网格",
        "目录数据与筛选逻辑属于你的应用。为每个项目提供稳定的 ID、本地化标题和搜索别名。列表与网格共享查询和结果，点按时把 ID 交给导航。",
        """
        import androidx.compose.foundation.layout.*
        import androidx.compose.foundation.lazy.LazyColumn
        import androidx.compose.foundation.lazy.items
        import androidx.compose.foundation.lazy.grid.GridCells
        import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
        import androidx.compose.foundation.lazy.grid.items
        import androidx.compose.runtime.*
        import androidx.compose.runtime.saveable.rememberSaveable
        import androidx.compose.ui.Modifier
        import androidx.compose.ui.unit.dp
        import ui.feice.mochi.basic.*
        import ui.feice.mochi.list.MochiListRow

        data class CatalogItem(val id: String, val title: String, val aliases: List<String>)

        @Composable
        fun SearchableCatalog(items: List<CatalogItem>, open: (String) -> Unit) {
            var query by rememberSaveable { mutableStateOf("") }
            var grid by rememberSaveable { mutableStateOf(false) }
            val results = remember(items, query) {
                val term = query.trim()
                items.filter { item ->
                    item.title.contains(term, ignoreCase = true) ||
                        item.aliases.any { it.contains(term, ignoreCase = true) }
                }
            }
            Column(Modifier.fillMaxSize()) {
                MochiSearchBar(query, { query = it })
                MochiButton({ grid = !grid }, style = MochiButtonStyle.Text) {
                    Text(if (grid) "Show list" else "Show grid")
                }
                if (results.isEmpty()) {
                    Text("No results")
                } else if (grid) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(120.dp),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(results, key = { it.id }) { item ->
                            MochiButton({ open(item.id) }, style = MochiButtonStyle.Tonal) {
                                Text(item.title)
                            }
                        }
                    }
                } else {
                    LazyColumn(Modifier.weight(1f)) {
                        items(results, key = { it.id }) { item ->
                            MochiListRow(item.title, onClick = { open(item.id) }, chevron = true)
                        }
                    }
                }
            }
        }
        """.trimIndent(),
    ),
    GuideSample(
        "Siri 风格边缘光",
        "把光效放在页面或面板内容的上方，使其与容器同宽同高。visible 控制发光的时间，Siri 调色板提供边缘颜色。",
        """
        import androidx.compose.foundation.layout.Box
        import androidx.compose.foundation.layout.fillMaxSize
        import androidx.compose.runtime.Composable
        import androidx.compose.ui.Modifier
        import ui.feice.mochi.effect.hdr.MochiEdgeGlow
        import ui.feice.mochi.effect.hdr.MochiHdrPalette

        @Composable
        fun ListeningScreen(visible: Boolean, content: @Composable () -> Unit) {
            Box(Modifier.fillMaxSize()) {
                content()
                MochiEdgeGlow(visible, Modifier.matchParentSize(), MochiHdrPalette.Siri)
            }
        }
        """.trimIndent(),
    ),
)
