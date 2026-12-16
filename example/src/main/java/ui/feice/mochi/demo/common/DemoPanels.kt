// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiWidthClass

/** 同一组预览和设置在展开宽度并排。只改测量和摆放，旋转前后的列表项和控件状态共用同一组键。 */
@Composable
internal fun DemoPanelsPage(
    entry: CatalogEntry,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: DemoPanels.() -> Unit,
) {
    val expanded = MochiDefaults.widthClass() == MochiWidthClass.Expanded
    val maxWidth = LocalMochiContentMaxWidth.current
    val pageWidth = if (expanded) maxWidth * 2 else maxWidth
    CompositionLocalProvider(LocalMochiContentMaxWidth provides pageWidth) {
        DemoPage(entry, modifier, actions = actions) {
            DemoPanels().apply(content).panels.chunked(2).forEach { pair ->
                item(key = pair.first().id) {
                    CompositionLocalProvider(LocalMochiContentMaxWidth provides maxWidth) {
                        PanelRow(pair, expanded)
                    }
                }
            }
        }
    }
}

internal class DemoPanels {
    internal class Panel(val id: Any, val content: @Composable ColumnScope.() -> Unit)

    internal val panels = mutableListOf<Panel>()

    fun panel(key: Any = panels.size, content: @Composable ColumnScope.() -> Unit) {
        panels += Panel(key, content)
    }
}

@Composable
private fun PanelRow(panels: List<DemoPanels.Panel>, expanded: Boolean) {
    val bodyWidth = LocalMochiContentMaxWidth.current - MochiDefaults.PageHorizontalPadding * 2
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            for (panel in panels) {
                key(panel.id) {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MochiDefaults.SectionSpacing),
                        content = panel.content,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val gap = MochiDefaults.SectionSpacing.roundToPx()
        val width = constraints.maxWidth
        val split = expanded && measurables.size == 2
        val column = if (split) (width - gap).coerceAtLeast(0) / 2 else minOf(width, bodyWidth.roundToPx().coerceAtLeast(0))
        val child = constraints.copy(minWidth = column, maxWidth = column)
        val start = measurables.first().measure(child)
        val end = measurables.getOrNull(1)?.measure(child)
        val height = when {
            end == null -> start.height
            split -> maxOf(start.height, end.height)
            else -> start.height + gap + end.height
        }
        layout(width, height) {
            val x = if (split) 0 else (width - column) / 2
            start.placeRelative(x, 0)
            if (split) end?.placeRelative(width - column, 0) else end?.placeRelative(x, start.height + gap)
        }
    }
}
