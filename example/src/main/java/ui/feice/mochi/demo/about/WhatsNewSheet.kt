// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogSearchRoute
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.list.LocalMochiListItemSpacing
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.mochiScrollEdgeFade
import ui.feice.mochi.theme.MochiTheme

internal const val WhatsNewSearchId = "whats-new"

private class UpdateExample(val title: String, val detail: String, val route: String)

private val Examples = listOf(
    UpdateExample("按钮组调节", "在按钮组实验区调节玻璃选择器的按压缩放与折射，按住已选标签并拖动，然后复制 Kotlin 代码。", "button"),
    UpdateExample("浏览与搜索", "轻点搜索旁的视图按钮，选择列表或网格。试着搜索 Siri。", CatalogSearchRoute),
    UpdateExample("可选主题", "试试 Studio 的金色，或选择 Mochi、Nothing 和 iOS。", "theme/Appearance"),
    UpdateExample("三种界面语言", "在英语、西班牙语和简体中文之间切换。", "theme/Language"),
    UpdateExample("玻璃滑块", "在 iOS 外观开启液态玻璃与折射，按住开关或拖动滑条。", "switch"),
    UpdateExample("灵动的图标", "轻点图标预览，在描边和实心之间切换。", "icons"),
    UpdateExample("清晰的按钮文字", "试试染色玻璃按钮，文字会根据底色调整。", "button"),
    UpdateExample("悬浮顶栏控件", "在外观中开启仅显示悬浮控件。", "theme/Toolbar"),
    UpdateExample("照片融入相册", "将照片拖近相册后松手，照片随即缩入相册。", "metaball"),
)

internal val whatsNewSearchSections = Examples.map { it.title } + listOf("开发者寄语", "应用接入指南")

@Composable
internal fun WhatsNewSheet(state: MochiSheetState, onClose: () -> Unit = {}, onOpenDestination: (String) -> Unit) {
    val currentOpenDestination by rememberUpdatedState(onOpenDestination)
    var openAfterDismiss by remember(state) { mutableStateOf<String?>(null) }
    LaunchedEffect(openAfterDismiss) {
        val route = openAfterDismiss ?: return@LaunchedEffect
        openAfterDismiss = null
        if (!state.isVisible) currentOpenDestination(route)
    }
    MochiSheet(state, onDismiss = onClose) {
        var destination by remember { mutableStateOf<String?>(null) }
        // hide() can be reversed before the sheet fully closes. A reopened sheet starts a new selection.
        LaunchedEffect(state.isVisible) { if (state.isVisible) destination = null }
        // The sheet lives in a separate ComposeView. Navigate from the page host after that
        // composition has removed its content and released its drawing layers and back handlers.
        DisposableEffect(state) {
            onDispose { if (!state.isVisible) openAfterDismiss = destination }
        }
        val list = rememberLazyListState()
        var headerHeight by remember { mutableIntStateOf(0) }
        val progress = MochiScrollEdgeDefaults.progress(list)
        val colors = MochiTheme.colorScheme
        val edgeColor = if (colors.isDark) colors.surfaceContainerLow else colors.surfaceContainer
        val headerPadding = with(LocalDensity.current) { headerHeight.toDp() }
        val spacing = 16.dp
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalMochiListItemSpacing provides spacing) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().mochiScrollEdgeBlur(headerPadding, progress),
                    state = list,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = headerPadding + 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    mochiListSection("examples", header = tr("试一试")) {
                        rows(Examples, key = { it.title }) { example ->
                            MochiListRow(
                                tr(example.title),
                                subtitle = tr(example.detail),
                                chevron = true,
                                onClick = {
                                    destination = example.route
                                    state.hide()
                                },
                            )
                        }
                    }
                    item("developer-note") {
                        DemoSection(tr("开发者寄语")) {
                            Text(tr("谢谢你试用 Mochi。打开上面的示例就能亲手体验，在自己的 Compose 应用中也能使用同一套控件。"), style = MochiTheme.textStyles.body)
                        }
                    }
                    item("guide") {
                        MochiListSection {
                            MochiListRow(
                                tr("应用接入指南"),
                                chevron = true,
                                onClick = {
                                    destination = GUIDE_ROUTE
                                    state.hide()
                                },
                            )
                        }
                    }
                    item("usage") {
                        DemoSection(tr("用法")) {
                            Text(tr("在应用根部启用 iOS 玻璃主题。开关和滑条会自动继承按压效果。"), style = MochiTheme.textStyles.body)
                            Code(
                                """
                                var on by remember { mutableStateOf(false) }
                                var level by remember { mutableFloatStateOf(0.5f) }
                                MochiIosTheme(glass = true) {
                                    Column {
                                        MochiSwitch(on, { on = it })
                                        MochiSlider(level, { level = it })
                                    }
                                }
                                """.trimIndent(),
                            )
                        }
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().onSizeChanged { headerHeight = it.height }
                    .mochiScrollEdgeFade(edgeColor, alpha = progress).padding(bottom = 8.dp),
            ) {
                MochiSheetHeader(tr("更新内容"), actions = { MochiBarButton(tr("完成"), onClick = state::hide) })
            }
        }
    }
}
