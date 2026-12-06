// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonBehavior
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle

/** 按钮：纯色和玻璃样式、图标按钮、按钮组 */
@Composable
fun ButtonPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val spacing = 8f
    var taps by rememberSaveable { mutableIntStateOf(0) }
    val behavior = MochiButtonDefaults.behavior()
    val tap: () -> Unit = { taps++ }

    val playground = rememberMochiSheetState(listOf(MochiSheetDetent.Large))
    DemoPage(entry, modifier.mochiSheetBackdrop(playground)) {
        demoItem {
            val footer = if (taps == 0) tr("按住按钮拖动。") else pluralStringResource(R.plurals.demo_taps, taps, taps)
            DemoSection(tr("样式"), footer = footer) {
                ButtonStylesRow(tr("填充") to MochiButtonStyle.Filled, tr("色调") to MochiButtonStyle.Tonal, tap, behavior)
                ButtonStylesRow(tr("描边") to MochiButtonStyle.Outlined, tr("文字") to MochiButtonStyle.Text, tap, behavior)
                // 主题没开液态玻璃时，玻璃样式退回填充、色调
                ButtonStylesRow(tr("玻璃填充") to MochiButtonStyle.ProminentGlass, tr("玻璃") to MochiButtonStyle.Glass, tap, behavior)
                MochiButton(tap, Modifier.fillMaxWidth(), behavior = behavior) {
                    Glyph(DemoIcons.PLUS, LocalContentColor.current, size = 20)
                    Text(tr("新建备忘录"))
                }
            }
        }
        demoItem {
            DemoSection(tr("按钮组"), footer = tr("按住组里的一个按钮。")) {
                val groupBehavior = MochiButtonDefaults.groupBehavior()
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                    MochiButtonGroup(spacing = spacing.dp, behavior = groupBehavior) {
                        listOf(
                            DemoIcons.SHARE to tr("分享"),
                            DemoIcons.EDIT to tr("编辑"),
                            DemoIcons.PIN to tr("置顶"),
                            DemoIcons.TRASH to tr("删除"),
                        ).forEach { (icon, label) ->
                            MochiIconButton(
                                tap,
                                Modifier.semantics {
                                    contentDescription = label
                                },
                                style = MochiButtonStyle.Glass,
                                behavior = behavior,
                            ) {
                                Glyph(icon, LocalContentColor.current, size = 22)
                            }
                        }
                    }
                }
                FormattingButtonGroup(onClick = tap, style = MochiButtonStyle.Glass)
                // 样式不同的按钮不融合
                BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 4.dp), contentAlignment = Alignment.Center) {
                    val cancel = tr("取消")
                    val done = tr("完成")
                    val inset = groupLabelPadding(listOf(cancel, done), spacing.dp).coerceIn(0.dp, 24.dp)
                    val padding = PaddingValues(horizontal = inset, vertical = 12.dp)
                    MochiButtonGroup(spacing = spacing.dp, behavior = groupBehavior) {
                        MochiButton(tap, style = MochiButtonStyle.Glass, behavior = behavior, contentPadding = padding) { Text(cancel) }
                        MochiButton(tap, style = MochiButtonStyle.ProminentGlass, behavior = behavior, contentPadding = padding) {
                            Text(done)
                        }
                    }
                }
                ButtonGroupExample(onAction = tap)
                MochiButton({ playground.show() }, Modifier.fillMaxWidth(), style = MochiButtonStyle.Tonal) {
                    Text(buttonGroupPlaygroundTitle())
                }
            }
        }
    }
    ButtonGroupPlayground(playground)
}

@Composable
private fun ButtonStylesRow(
    first: Pair<String, MochiButtonStyle>,
    second: Pair<String, MochiButtonStyle>,
    onClick: () -> Unit,
    behavior: MochiButtonBehavior,
) {
    val spacing = 12.dp
    val textStyle = LocalTextStyle.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val labels = listOf(first, second)
        val labelWidth = labels.maxOf { (label, _) -> measurer.measure(label, textStyle, softWrap = false).size.width }
        val columnWidth = (constraints.maxWidth - with(density) { spacing.roundToPx() }) / 2
        val paddingInRow = with(density) { ((columnWidth - labelWidth) / 2).toDp() }
        val fitsInRow = paddingInRow >= 6.dp
        val padding = with(density) {
            val available = if (fitsInRow) paddingInRow else ((constraints.maxWidth - labelWidth) / 2).toDp()
            PaddingValues(horizontal = available.coerceIn(0.dp, 24.dp), vertical = 12.dp)
        }
        val buttons: @Composable (Modifier) -> Unit = { modifier ->
            labels.forEach { (label, style) ->
                MochiButton(onClick, modifier, style = style, behavior = behavior, contentPadding = padding) { Text(label) }
            }
        }
        if (fitsInRow) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                buttons(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
                buttons(Modifier.fillMaxWidth())
            }
        }
    }
}
