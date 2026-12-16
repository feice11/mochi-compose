// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.navigation.MochiListDetailScaffold
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiWidthClass

@Composable
fun WideScreenPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var limit by rememberSaveable { mutableIntStateOf(2) }
    val widths = listOf(320.dp, 480.dp, MochiDefaults.ContentMaxWidth)
    val tabs = persistentListOf(
        MochiTabItem(tr("窗口", "Window", "Ventana")) { Glyph(DemoIcons.DESKTOP, it) },
        MochiTabItem(tr("正文", "Content", "Contenido")) { Glyph(DemoIcons.NOTE, it) },
        MochiTabItem(tr("导航")) { Glyph(DemoIcons.NAVIGATION_RAIL, it) },
    )
    CompositionLocalProvider(LocalMochiContentMaxWidth provides Dp.Infinity) {
        DemoPage(entry, modifier) {
            demoItem {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val split = MochiDefaults.widthClass(maxWidth) == MochiWidthClass.Expanded
                    MochiListDetailScaffold(
                        showDetail = true,
                        listWidth = MochiNavigationRailDefaults.Width,
                        listPane = {
                            MochiNavigationRail(
                                tabs,
                                selected,
                                { selected = it },
                                Modifier.height(256.dp).clip(MochiTheme.shapes.large),
                            )
                        },
                    ) {
                        val window = MochiDefaults.availableWidth()
                        BoxWithConstraints(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = widths[limit])) {
                            val body = maxWidth
                            val value = when (selected) {
                                0 -> window.label()
                                1 -> body.label()
                                else -> if (split) tr("双栏", "Two panes", "Dos paneles") else tr("单栏", "One pane", "Un panel")
                            }
                            val caption = when (selected) {
                                0 -> when (MochiDefaults.widthClass(window)) {
                                    MochiWidthClass.Compact -> tr("紧凑", "Compact", "Compacta")
                                    MochiWidthClass.Medium -> tr("中等", "Medium", "Mediana")
                                    MochiWidthClass.Expanded -> tr("展开", "Expanded", "Ampliada")
                                }

                                1 -> tr("正文宽度", "Content width", "Ancho del contenido")

                                else -> if (split) tr("常驻侧栏") else tr("页内标签")
                            }
                            Column(
                                Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (!split) MochiTabRow(tabs.map { it.label }.toImmutableList(), selected, { selected = it })
                                MochiBlurText(value, style = MochiTheme.textStyles.headlineLarge)
                                MochiBlurText(caption, color = MochiTheme.colorScheme.onSurfaceVariant)
                                Text(tr("正文宽度上限", "Content width limit", "Ancho máximo"), style = MochiTheme.textStyles.subhead)
                                MochiSegmentedControl(
                                    selectedIndex = limit,
                                    onSelect = { limit = it },
                                    items = widths.map { it.label() }.toImmutableList(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Dp.label(): String = "${value.roundToInt()} dp"
