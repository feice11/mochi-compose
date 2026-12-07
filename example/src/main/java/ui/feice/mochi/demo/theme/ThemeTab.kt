// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.DemoStyle
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.NothingMode
import ui.feice.mochi.demo.TopBarStyleRow
import ui.feice.mochi.demo.about.AboutButton
import ui.feice.mochi.demo.catalog.CatalogSearchButton
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsScope
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.isDark
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.crossfadeOrChange
import ui.feice.mochi.effect.content.revealIfShadeChanges
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.haptic.MochiHapticBackend
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.isDark
import ui.feice.mochi.utils.MochiHapticProfile

private val StyleOptions = listOf(
    "Mochi" to DemoStyle.Mochi,
    "Nothing" to DemoStyle.Nothing,
    "iOS" to DemoStyle.Ios,
)
private val LanguageOptions = DemoLocale.entries.map { it.nativeName to it }
private val GlassOpticsOptions get() = listOf(tr("折射") to false, tr("毛玻璃") to true)
private val NothingModeOptions get() = listOf(tr("跟随系统") to NothingMode.System, tr("浅") to NothingMode.Light, tr("深") to NothingMode.Dark)
private val ColorModeOptions get() = listOf(
    tr("系统取色") to ColorSchemeMode.MonetSystem,
    tr("跟随系统") to ColorSchemeMode.System,
    tr("浅") to ColorSchemeMode.Light,
    tr("深") to ColorSchemeMode.Dark,
)
private val PaletteStyleOptions get() = listOf(
    tr("Tonal") to PaletteStyle.TonalSpot,
    tr("Expressive") to PaletteStyle.Expressive,
    tr("Vibrant") to PaletteStyle.Vibrant,
    tr("Neutral") to PaletteStyle.Neutral,
)
private val HapticProfileOptions get() = listOf(
    tr("关闭") to MochiHapticProfile.Off,
    tr("标准") to MochiHapticProfile.IosLike,
    tr("丰富") to MochiHapticProfile.Rich,
)

/** 主题页的分组。 */
internal enum class ThemeSection(val originalTitle: String) {
    Language("语言"),
    Appearance("外观"),
    Toolbar("顶栏"),
    Materials("材质"),
    Haptics("触感"),
    Colors("配色"),
    Seed("主题色"),
    Palette("主题色板"),
    Surfaces("表面层级"),
    Onboarding("引导"),
    ;

    val title: String get() = if (this == Toolbar) tr("顶栏", "Toolbar", "Barra de herramientas") else tr(originalTitle)

    companion object {
        fun visible(hasAppearance: Boolean, style: DemoStyle?) = entries.filter {
            when (it) {
                Appearance, Toolbar, Materials, Haptics, Onboarding -> hasAppearance
                Seed -> !hasAppearance || style == DemoStyle.Mochi
                else -> true
            }
        }.toImmutableList()
    }
}

@Composable
private fun DemoSettingsScope.ThemeStyleSelector(selected: DemoStyle, onChange: (DemoStyle) -> Unit) {
    val label = tr("主题")
    val measurer = rememberTextMeasurer()
    val textStyle = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.SemiBold)
    val widest = remember(measurer, textStyle) {
        StyleOptions.maxOf { (name, _) -> measurer.measure(name, textStyle, maxLines = 1).size.width }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val inset = with(LocalDensity.current) { 12.dp.roundToPx() }
        if (widest * StyleOptions.size <= constraints.maxWidth - inset) {
            Toggles(label, StyleOptions, selected, stackWhenNarrow = true, onChange = onChange)
        } else {
            Column(
                Modifier.padding(horizontal = MochiListDefaults.RowPadding, vertical = MochiListDefaults.RowVerticalPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(label, style = MochiTheme.textStyles.body, color = MochiTheme.colorScheme.onSurface)
                MochiChipGroup(modifier = Modifier.selectableGroup(), wrap = true, contentPadding = PaddingValues(0.dp)) {
                    for ((name, style) in StyleOptions) {
                        MochiChip(
                            name,
                            selected == style,
                            { onChange(style) },
                            modifier = Modifier.semantics(mergeDescendants = true) { role = Role.Tab },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThemeTab(controller: ThemeController, scroll: LazyListState? = null, initialSection: ThemeSection? = null) {
    val activity = LocalActivity.current
    val appearance = LocalDemoAppearance.current
    val reveal = appearance?.reveal
    val systemDark = isSystemInDarkTheme()
    val nowDark = MochiTheme.colorScheme.isDark
    val nav = MochiNavigator.current
    val hasAppearance = appearance != null
    val currentStyle = appearance?.style
    val sections = remember(hasAppearance, currentStyle) { ThemeSection.visible(hasAppearance, currentStyle) }
    val list =
        scroll ?: rememberLazyListState(initialFirstVisibleItemIndex = initialSection?.let { sections.indexOf(it).coerceAtLeast(0) } ?: 0)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    MochiTabReselectHandler { list.animateScrollToItem(0) }
    val barBackdrop = rememberMochiBarBackdrop()
    MochiPageMenuHost {
        val edgeProgress = MochiScrollEdgeDefaults.progress(list)
        LazyColumn(
            Modifier.fillMaxSize().background(
                MochiDefaults.groupedBackground(),
            ).mochiBackdropSource(barBackdrop).mochiScrollEdgeBlur(top + MochiTitleBarDefaults.Height, edgeProgress),
            state = list,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = top + MochiTitleBarDefaults.Height + 12.dp,
                bottom = MochiTabScaffoldDefaults.contentBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(MochiListDefaults.SectionSpacing),
            flingBehavior = MochiScrollDefaults.flingBehavior(),
        ) {
            items(sections, key = { it }, contentType = { it }) { section ->
                Box(Modifier.fillMaxWidth().animateItem()) {
                    when (section) {
                        ThemeSection.Appearance -> appearance?.let { settings ->
                            DemoSettingsSection(section.title) {
                                ThemeStyleSelector(settings.style) {
                                    reveal.crossfadeOrChange { settings.style = it }
                                }
                                MochiListRow(
                                    tr("预测性返回"),
                                    subtitle = tr("返回手势跟手预览上一页"),
                                    trailing = { MochiSwitch(settings.predictiveBack, { settings.predictiveBack = it }) },
                                )
                                MochiListRow(
                                    tr("衬线体标题"),
                                    subtitle = tr("标题用系统衬线体，正文不变"),
                                    trailing = { MochiSwitch(settings.serif, { on -> reveal.crossfadeOrChange { settings.serif = on } }) },
                                )
                            }
                        }

                        ThemeSection.Toolbar -> appearance?.let { settings ->
                            DemoSettingsSection(section.title) {
                                MochiListRow(
                                    tr("仅显示悬浮控件"),
                                    trailing = { MochiSwitch(settings.floatingControlsOnly, { on -> settings.floatingControlsOnly = on }) },
                                )
                                CompositionLocalProvider(LocalMochiBackdrop provides barBackdrop) {
                                    TopBarStyleRow(
                                        settings.topBarStyle,
                                        enabled = !settings.floatingControlsOnly && settings.blurEffects,
                                    ) { style ->
                                        reveal.crossfadeOrChange { settings.topBarStyle = style }
                                    }
                                }
                                MochiListRow(
                                    tr("模糊效果"),
                                    subtitle = tr("顶栏下面的内容模糊"),
                                    trailing = {
                                        MochiSwitch(settings.blurEffects, { on -> reveal.crossfadeOrChange { settings.blurEffects = on } })
                                    },
                                )
                            }
                        }

                        ThemeSection.Materials -> appearance?.let { settings ->
                            DemoSettingsSection(section.title) {
                                MochiListRow(
                                    GlassLabel,
                                    trailing = {
                                        MochiSwitch(settings.glass, { on -> reveal.crossfadeOrChange { settings.glass = on } })
                                    },
                                )
                                if (settings.glass) {
                                    Toggles(tr("玻璃光学"), GlassOpticsOptions, settings.frosted) { settings.frosted = it }
                                }
                                MochiListRow(tr("玻璃样式"), chevron = true, onClick = { nav?.push(GlassPresetRoute) })
                            }
                        }

                        ThemeSection.Haptics -> appearance?.let { settings ->
                            val caps = MochiTheme.haptic.capabilities
                            DemoSettingsSection(
                                section.title,
                                footer = hapticFooter(settings.hapticProfile),
                            ) {
                                Toggles(tr("触感档位"), HapticProfileOptions, settings.hapticProfile) {
                                    settings.hapticProfile = it
                                }
                                if (settings.hapticProfile != MochiHapticProfile.Off) {
                                    MochiListSliderRow(
                                        value = ((settings.hapticIntensity - 0.2f) / 1.3f).coerceIn(0f, 1f),
                                        onValueChange = { frac ->
                                            settings.hapticIntensity = (0.2f + frac * 1.3f).coerceIn(0.2f, 1.5f)
                                        },
                                        title = tr("触感强度"),
                                        valueText = "${(settings.hapticIntensity * 100f).roundToInt()}%",
                                        detents = HapticUnitDetent,
                                    )
                                    MochiListRow(
                                        tr("融合张力"),
                                        subtitle = tr("控件粘连或拉断时反馈"),
                                        trailing = {
                                            MochiSwitch(settings.hapticLiquidTension, { settings.hapticLiquidTension = it })
                                        },
                                    )
                                }
                                MochiListRow(
                                    tr("交互音效"),
                                    subtitle = tr("随系统触摸提示音与静音状态启停"),
                                    trailing = {
                                        MochiSwitch(settings.soundEnabled, { settings.soundEnabled = it })
                                    },
                                )
                                if (settings.soundEnabled) {
                                    MochiListSliderRow(
                                        value = settings.soundVolume.coerceIn(0f, 1f),
                                        onValueChange = { v ->
                                            settings.soundVolume = v.coerceIn(0f, 1f)
                                        },
                                        title = tr("音效音量"),
                                        valueText = "${(settings.soundVolume.coerceIn(0f, 1f) * 100f).roundToInt()}%",
                                    )
                                }
                                MochiListRow(
                                    tr("触感与音效实验室"),
                                    value = hapticBackendLabel(caps.activeBackend),
                                    chevron = true,
                                    onClick = { nav?.push("haptics") },
                                )
                            }
                        }

                        ThemeSection.Colors -> DemoSettingsSection(section.title) {
                            if (appearance != null && appearance.style != DemoStyle.Mochi) {
                                Toggles(tr("模式"), NothingModeOptions, appearance.nothingMode) {
                                    reveal.revealIfShadeChanges(nowDark, it.isDark(systemDark)) { appearance.nothingMode = it }
                                }
                            } else {
                                Toggles(tr("模式"), ColorModeOptions, controller.colorSchemeMode) {
                                    reveal.revealIfShadeChanges(nowDark, it.isDark(systemDark)) { controller.colorSchemeMode = it }
                                }
                                Toggles(tr("取色算法"), PaletteStyleOptions, controller.paletteStyle) {
                                    controller.paletteStyle = it
                                }
                            }
                        }

                        ThemeSection.Seed -> DemoSection(
                            section.title,
                            footer = tr("选了色块后，「系统取色」换成同样明暗的静态配色。"),
                        ) {
                            val mode = controller.colorSchemeMode
                            val monet = mode == ColorSchemeMode.MonetSystem ||
                                mode == ColorSchemeMode.MonetLight ||
                                mode == ColorSchemeMode.MonetDark
                            MochiSeedPalette(
                                selected = if (monet) null else controller.keyColor,
                                onSelect = { seed ->
                                    controller.keyColor = seed
                                    controller.colorSchemeMode = when (controller.colorSchemeMode) {
                                        ColorSchemeMode.MonetSystem -> ColorSchemeMode.System
                                        ColorSchemeMode.MonetLight -> ColorSchemeMode.Light
                                        ColorSchemeMode.MonetDark -> ColorSchemeMode.Dark
                                        else -> controller.colorSchemeMode
                                    }
                                },
                                style = controller.paletteStyle,
                            )
                        }

                        ThemeSection.Palette -> ThemeColorPalette(section.title)

                        ThemeSection.Surfaces -> ThemeSurfaceLevels(section.title)

                        ThemeSection.Language -> DemoSettingsSection(section.title) {
                            Toggles(tr("选择界面语言"), LanguageOptions, DemoLanguage.locale, stackWhenNarrow = true) { language ->
                                if (language != DemoLanguage.locale) {
                                    DemoLanguage.select(language)
                                    activity?.recreate()
                                }
                            }
                        }

                        ThemeSection.Onboarding -> appearance?.let { settings ->
                            DemoSettingsSection(section.title) {
                                MochiListRow(tr("重新打开引导"), chevron = true, onClick = { settings.onboarding = true })
                                MochiListRow(
                                    tr("下次启动演示软件后重新播放引导"),
                                    trailing = { MochiSwitch(!settings.onboarded, { on -> settings.onboarded = !on }) },
                                )
                            }
                        }
                    }
                }
            }
        }
        MochiTitleBar(
            tr("主题"),
            navigationIcon = { if (initialSection == null) CatalogSearchButton() else MochiBackButton(history = ::routeTitle) },
            actions = { AboutButton() },
            backgroundProgress = edgeProgress,
            backdrop = barBackdrop,
        )
    }
}

private val HapticUnitDetent = listOf((1.0f - 0.2f) / 1.3f).toImmutableList()

internal fun hapticBackendLabel(backend: MochiHapticBackend): String = when (backend) {
    MochiHapticBackend.Auto -> tr("自动")
    MochiHapticBackend.XiaomiCrisp -> tr("小米高清")
    MochiHapticBackend.RichTap -> "RichTap"
    MochiHapticBackend.Android16Envelope -> tr("Android 16 包络")
    MochiHapticBackend.AndroidComposition -> tr("组合原语")
    MochiHapticBackend.SystemView -> tr("系统视图")
}

private fun hapticFooter(profile: MochiHapticProfile): String = when (profile) {
    MochiHapticProfile.Off -> tr("关闭所有控件的触感反馈。")
    MochiHapticProfile.Rich -> tr("滚动触底、无刻度滑块和轻点展开也会有轻微震动。")
    else -> tr("只在切换开关、拨动滚筒和越过阈值时震动。")
}
