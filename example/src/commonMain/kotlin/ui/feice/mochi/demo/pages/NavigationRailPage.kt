// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoFooterSlot
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tab
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.navigation.MochiNavigationRailIndicator
import ui.feice.mochi.navigation.MochiNavigationRailItem
import ui.feice.mochi.navigation.MochiNavigationRailPreset
import ui.feice.mochi.navigation.MochiNavigationRailStyle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private enum class RailDemoLabels { All, SelectedOnly, IconOnly }

private fun MochiNavigationRailPreset.toDemoLabels(): RailDemoLabels = when {
    !behavior.showLabels && !behavior.selectedLabelOnly -> RailDemoLabels.IconOnly
    behavior.selectedLabelOnly -> RailDemoLabels.SelectedOnly
    else -> RailDemoLabels.All
}

private val RailPresetOptions
    get() = listOf(
        tr("底栏同款胶囊", "Tab pill", "Cápsula") to MochiNavigationRailDefaults.PillPreset,
        tr("实心方块", "Solid tile", "Bloque sólido") to MochiNavigationRailDefaults.TilePreset,
        tr("悬浮包裹", "Floating", "Flotante") to MochiNavigationRailDefaults.FloatingPreset,
        tr("纯图标", "Icon only", "Solo iconos") to MochiNavigationRailDefaults.IconOnlyPreset,
        tr("强调色无底块", "Accent text", "Solo acento") to MochiNavigationRailDefaults.AccentOnlyPreset,
    )

private val RailStyleOptions
    get() = listOf(
        tr("贴边", "Docked", "Acoplada") to MochiNavigationRailStyle.Docked,
        tr("悬浮", "Floating", "Flotante") to MochiNavigationRailStyle.Floating,
    )

private val RailIndicatorOptions
    get() = listOf(
        tr("方块", "Tile", "Bloque") to MochiNavigationRailIndicator.Tile,
        tr("胶囊", "Pill", "Cápsula") to MochiNavigationRailIndicator.Pill,
    )

private val RailLabelOptions
    get() = listOf(
        tr("全部", "All", "Todas") to RailDemoLabels.All,
        tr("仅选中", "Selected", "Activa") to RailDemoLabels.SelectedOnly,
        tr("仅图标", "Icons", "Iconos") to RailDemoLabels.IconOnly,
    )

@Composable
fun NavigationRailPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val defaultPreset = MochiNavigationRailDefaults.DefaultPreset
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var style by rememberSaveable { mutableStateOf(defaultPreset.style) }
    var indicator by rememberSaveable { mutableStateOf(defaultPreset.indicator) }
    var labelMode by rememberSaveable { mutableStateOf(defaultPreset.toDemoLabels()) }
    var solidSelected by rememberSaveable { mutableStateOf(defaultPreset.solidSelected) }
    var showDividers by rememberSaveable { mutableStateOf(false) }
    var showFooter by rememberSaveable { mutableStateOf(false) }
    var settingsCount by rememberSaveable { mutableIntStateOf(0) }

    val items = persistentListOf(
        DemoIcons.HOME.tab(tr("主页", "Home", "Inicio")),
        DemoIcons.NAVBAR.tab(tr("发现", "Discover", "Explorar")),
        DemoIcons.FOLDER.tab(tr("资料库", "Library", "Biblioteca")),
        DemoIcons.HEART.tab(tr("收藏", "Favorites", "Favoritos")),
    )
    val settingsItem = DemoIcons.SLIDER.tab(tr("设置"))
    val sel = selected.coerceIn(0, items.lastIndex)

    val railBehavior = when (labelMode) {
        RailDemoLabels.All -> MochiNavigationRailDefaults.behavior(showLabels = true, selectedLabelOnly = false)
        RailDemoLabels.SelectedOnly -> MochiNavigationRailDefaults.behavior(showLabels = true, selectedLabelOnly = true)
        RailDemoLabels.IconOnly -> MochiTabBarDefaults.iconOnlyBehavior()
    }
    val railColors = MochiNavigationRailDefaults.colors(
        solidSelected = solidSelected,
        style = style,
    )
    val stageShape = MochiTheme.shapes.extraLarge

    fun applyPreset(preset: MochiNavigationRailPreset) {
        style = preset.style
        indicator = preset.indicator
        solidSelected = preset.solidSelected
        labelMode = preset.toDemoLabels()
    }

    fun matchesPreset(preset: MochiNavigationRailPreset): Boolean =
        style == preset.style &&
            indicator == preset.indicator &&
            solidSelected == preset.solidSelected &&
            labelMode == preset.toDemoLabels()

    DemoPanelsPage(entry, modifier) {
        panel {
            Column(Modifier.fillMaxWidth()) {
                MochiListSectionHeader(tr("试一试"))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(384.dp)
                        .clip(stageShape)
                        .background(MochiDefaults.groupedBackground())
                        .border(1.dp, MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), stageShape),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiNavigationRail(
                        items = items,
                        selectedIndex = sel,
                        onSelect = { selected = it },
                        modifier = Modifier.fillMaxHeight(),
                        behavior = railBehavior,
                        style = style,
                        indicator = indicator,
                        solidSelected = solidSelected,
                        colors = railColors,
                        dividersAfter = if (showDividers) setOf(1) else emptySet(),
                        footer = if (showFooter) {
                            {
                                MochiNavigationRailItem(
                                    item = settingsItem,
                                    onClick = { settingsCount++ },
                                    behavior = railBehavior,
                                    indicator = indicator,
                                    solidSelected = solidSelected,
                                    colors = railColors,
                                )
                            }
                        } else {
                            null
                        },
                    )
                    RailStageSummary(
                        title = items[sel].label,
                        index = sel,
                        settingsCount = settingsCount,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(top = 16.dp, end = 16.dp, bottom = 16.dp)
                            .clip(MochiTheme.shapes.large)
                            .background(MochiDefaults.groupedContainer()),
                    )
                }
                DemoFooterSlot(
                    tr(
                        "右侧顶部可一键切换底栏派生预设，下方保留细项开关；点选或按住上下拖动切换目的地。",
                        "Pick a tab-derived preset on the top right or fine-tune options below; tap or drag vertically to switch destinations.",
                        "Elige un preajuste arriba o ajusta las opciones abajo; toca o arrastra verticalmente para cambiar de destino.",
                    ),
                )
            }
        }
        panel {
            Column(Modifier.fillMaxWidth()) {
                MochiListSectionHeader(tr("预设", "Presets", "Preajustes"))
                MochiChipGroup(
                    wrap = true,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    for ((presetLabel, preset) in RailPresetOptions) {
                        MochiChip(
                            label = presetLabel,
                            selected = matchesPreset(preset),
                            onClick = { applyPreset(preset) },
                        )
                    }
                }
            }
            DemoSettingsSection(tr("外观", "Appearance", "Apariencia")) {
                Toggles(tr("容器", "Container", "Contenedor"), RailStyleOptions, style) { style = it }
                Toggles(tr("选中块", "Indicator", "Indicador"), RailIndicatorOptions, indicator) { indicator = it }
                Toggles(tr("文字", "Labels", "Etiquetas"), RailLabelOptions, labelMode) { labelMode = it }
                MochiListRow(
                    title = tr("选中实心", "Solid selection", "Selección sólida"),
                    trailing = { MochiSwitch(solidSelected, { solidSelected = it }) },
                )
                MochiListRow(
                    title = tr("分组分隔线", "Group divider", "Divisor de grupo"),
                    trailing = { MochiSwitch(showDividers, { showDividers = it }) },
                )
                MochiListRow(
                    title = tr("底部固定项", "Pinned footer", "Pie fijo"),
                    trailing = { MochiSwitch(showFooter, { showFooter = it }) },
                )
            }
        }
    }
}

@Composable
fun TabRowPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    DemoPage(entry, modifier) {
        demoItem {
            val titles = persistentListOf(tr("照片"), tr("视频"), tr("文档"))
            MochiTabRow(titles, selected, { selected = it })
            StorageSummary(selected, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RailStageSummary(title: String, index: Int, settingsCount: Int, modifier: Modifier = Modifier) {
    val metrics = listOf("128", "42", "8.2 GB", "19")
    val captions = listOf(
        tr("最近打开项目", "Recent items", "Elementos recientes"),
        tr("精选合集", "Curated collections", "Colecciones destacadas"),
        tr("本地资料空间", "Local library storage", "Espacio de biblioteca"),
        tr("已收藏条目", "Saved favorites", "Favoritos guardados"),
    )
    Box(modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        MochiBlurCrossfade(Triple(title, index, settingsCount), Modifier.fillMaxSize()) { (name, page, taps) ->
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Text(metrics[page], style = MochiTheme.textStyles.headlineLarge, color = MochiTheme.colorScheme.onSurface)
                val subtitle = if (taps > 0) {
                    "$name · ${captions[page]} · ${tr("设置")} ×$taps"
                } else {
                    "$name · ${captions[page]}"
                }
                Text(subtitle, style = MochiTheme.textStyles.bodyMedium, color = MochiTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StorageSummary(index: Int, modifier: Modifier = Modifier, settingsCount: Int = 0) {
    MochiBlurCrossfade(index to settingsCount, modifier) { (page, taps) ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(listOf("8.2 GB", "21 GB", "540 MB")[page], style = MochiTheme.textStyles.headlineLarge)
            val subtitle = if (taps > 0) "${tr("已用空间")} · ${tr("设置")} ×$taps" else tr("已用空间")
            Text(subtitle, color = MochiTheme.colorScheme.onSurfaceVariant)
        }
    }
}
