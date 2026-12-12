// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiBottomToolbar
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiFloatingToolbar
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiKeyboardToolbar
import ui.feice.mochi.basic.MochiSearchToolbar
import ui.feice.mochi.basic.MochiSelectionToolbar
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/** 底部工具栏与键盘工具栏 */
@Composable
fun ToolbarPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    var name by rememberSaveable { mutableStateOf("") }
    var mail by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    val second = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val moreItems = remember { persistentListOf(MochiItem(tr("复制")), MochiItem(tr("重命名")), MochiItem(tr("删除"))) }
    MochiToolbarScaffold(
        modifier = modifier.fillMaxSize(),
        toolbar = {
            MochiKeyboardToolbar(
                onDone = { focus.clearFocus() },
                modifier = Modifier.align(Alignment.BottomCenter),
                onPrevious = { first.requestFocus() },
                onNext = { second.requestFocus() },
            )
        },
    ) {
        DemoPage(entry) {
            demoItem {
                DemoSection(
                    tr("底部工具栏"),
                    footer = tr("按住左侧的箭头试试。右侧的分享和新建按钮是另一组。"),
                    padding = 0.dp,
                ) {
                    ToolbarStage { edge ->
                        MochiBottomToolbar(Modifier.align(Alignment.BottomCenter), edgeColor = edge, windowInsets = WindowInsets(0)) {
                            MochiBarGroup {
                                MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("后退") }) {
                                    Glyph(DemoIcons.BACK, cs.onSurface, size = 20)
                                }
                                MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("前进") }) {
                                    Glyph(DemoIcons.CHEVRON_RIGHT, cs.onSurface, size = 20)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            MochiBarGroup {
                                MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("分享") }) {
                                    Glyph(DemoIcons.SHARE, cs.onSurface)
                                }
                                MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("新建") }) {
                                    Glyph(DemoIcons.PLUS, cs.onSurface)
                                }
                            }
                        }
                    }
                }
            }
            demoItem {
                DemoSection(
                    tr("浮动工具栏"),
                    footer = tr("轻点最右侧的箭头打开菜单。选择一项或轻点菜单外即可关闭。"),
                    padding = 0.dp,
                ) {
                    ToolbarStage { _ ->
                        MochiFloatingToolbar(Modifier.align(Alignment.BottomCenter), windowInsets = WindowInsets(0)) {
                            MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("分享") }) {
                                Glyph(DemoIcons.SHARE, cs.onSurface)
                            }
                            MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("置顶") }) {
                                Glyph(DemoIcons.PIN, cs.onSurface)
                            }
                            MochiBarGroupItem({}, Modifier.semantics { contentDescription = tr("新建") }) {
                                Glyph(DemoIcons.PLUS, cs.onSurface)
                            }
                            MochiBarGroupDropdownItem(
                                expanded = menu,
                                onExpandedChange = { menu = it },
                                items = moreItems,
                                onItemClick = {},
                                modifier = Modifier.semantics { contentDescription = tr("更多") },
                            ) { Glyph(DemoIcons.CHEVRON_RIGHT, cs.onSurface, size = 20) }
                        }
                    }
                }
            }
            demoItem {
                DemoSection(
                    tr("编辑工具栏"),
                    footer = tr("轻点「全选」选中三项，再轻点「取消」或「删除」清除选择。"),
                    padding = 0.dp,
                ) {
                    ToolbarStage { edge ->
                        MochiSelectionToolbar(
                            title = if (picked ==
                                0
                            ) {
                                tr("选择项目", "Select", "Selección")
                            } else {
                                tr("已选择 $picked 项", "$picked selected", "Selección: $picked")
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                            edgeColor = edge,
                            windowInsets = WindowInsets(0),
                            leading = {
                                MochiBarButton(
                                    if (picked == 0) tr("全选", "All", "Todo") else tr("取消", "Cancel", "Salir"),
                                    onClick = { picked = if (picked == 0) 3 else 0 },
                                    modifier = Modifier.semantics {
                                        contentDescription =
                                            if (picked == 0) tr("全选") else tr("取消选择", "Cancel selection", "Cancelar selección")
                                    },
                                )
                            },
                            trailing = {
                                MochiBarButton(
                                    tr("删除", "Delete", "Borrar"),
                                    onClick = { picked = 0 },
                                    modifier = Modifier.semantics {
                                        contentDescription = tr("删除所选项目", "Delete selected items", "Eliminar elementos seleccionados")
                                    },
                                    enabled = picked > 0,
                                    colors = MochiButtonDefaults.barColors().copy(content = cs.error),
                                )
                            },
                        )
                    }
                }
            }
            demoItem {
                DemoSection(
                    tr("底部搜索工具栏"),
                    footer = tr("在底部搜索框中输入文字，轻点清除按钮即可清空。"),
                    padding = 0.dp,
                ) {
                    ToolbarStage { edge ->
                        MochiSearchToolbar(
                            query = query,
                            onQueryChange = { query = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                            edgeColor = edge,
                            windowInsets = WindowInsets(0),
                            trailing = {
                                MochiBarIconButton({}, Modifier.semantics { contentDescription = tr("新建") }) {
                                    Glyph(DemoIcons.PLUS, cs.onSurface)
                                }
                            },
                        )
                    }
                }
            }
            demoItem {
                DemoSection(
                    tr("键盘工具栏"),
                    footer = tr("轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。"),
                ) {
                    MochiTextField(name, { name = it }, Modifier.fillMaxWidth().focusRequester(first), placeholder = tr("姓名"))
                    MochiTextField(mail, { mail = it }, Modifier.fillMaxWidth().focusRequester(second), placeholder = tr("邮箱"))
                }
            }
        }
    }
}

/** 一块示例内容 + 浮在底部的工具栏：内容录成玻璃的背景来源，工具栏按液态玻璃画 */
@Composable
private fun ToolbarStage(toolbar: @Composable BoxScope.(edge: Color) -> Unit) {
    val cs = MochiTheme.colorScheme
    val edge = cs.surfaceContainer
    MochiToolbarScaffold(
        toolbar = { toolbar(edge) },
        modifier = Modifier.fillMaxWidth().height(240.dp),
        background = edge,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(DemoIcons.PIN, Tone.Tertiary.tile(), 44.dp)
                Column {
                    Text(tr("森林步道 8 公里"), style = MochiTheme.textStyles.body.emphasized(), color = cs.onSurface)
                    Text(tr("今天 09:41 杭州"), style = MochiTheme.textStyles.footnote, color = cs.onSurfaceVariant)
                }
            }
            Text(
                tr("清晨从山脚出发，雾还没散，石阶两边的竹林滴着水。走到半山腰的茶亭歇了一会儿，老板泡了一壶今年的明前龙井，山风一吹，整个人都醒了。下山时太阳出来，林子里全是光斑。"),
                style = MochiTheme.textStyles.body,
                color = cs.onSurfaceVariant,
            )
        }
    }
}
