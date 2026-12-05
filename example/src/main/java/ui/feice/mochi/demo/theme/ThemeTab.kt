// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.theme

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.DemoStyle
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.NothingMode
import ui.feice.mochi.demo.TopBarStyleRow
import ui.feice.mochi.demo.about.AboutButton
import ui.feice.mochi.demo.catalog.CatalogSearchButton
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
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
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiHdr
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.isDark

private val StyleOptions = listOf("Mochi" to DemoStyle.Mochi, "iOS" to DemoStyle.Ios)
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

/** 主题页的分组。 */
internal enum class ThemeSection(val originalTitle: String) {
    Language("语言"),
    Appearance("外观"),
    Materials("材质"),
    Colors("配色"),
    Seed("主题色"),
    Palette("主题色板"),
    Surfaces("表面层级"),
    Experimental("实验性"),
    Onboarding("引导"),
    ;

    val title: String get() = tr(originalTitle)

    companion object {
        fun visible(hasAppearance: Boolean, style: DemoStyle?, nothingPalette: Boolean) = entries.filter {
            when (it) {
                Appearance, Materials, Onboarding -> hasAppearance
                Seed -> !hasAppearance || (style == DemoStyle.Mochi && !nothingPalette)
                else -> true
            }
        }.toImmutableList()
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
    val nothingPalette = appearance?.nothingPalette == true
    val sections =
        remember(hasAppearance, currentStyle, nothingPalette) { ThemeSection.visible(hasAppearance, currentStyle, nothingPalette) }
    val list =
        scroll ?: rememberLazyListState(initialFirstVisibleItemIndex = initialSection?.let { sections.indexOf(it).coerceAtLeast(0) } ?: 0)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    MochiTabReselectHandler { list.animateScrollToItem(0) }
    val barBackdrop = rememberMochiBarBackdrop()
    MochiPageMenuHost {
        val edgeProgress = MochiScrollEdgeDefaults.progress(list)
        LazyColumn(
            Modifier.fillMaxSize().mochiBackdropSource(barBackdrop).mochiScrollEdgeBlur(top + MochiTitleBarDefaults.Height, edgeProgress),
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
                                Toggles(tr("主题"), StyleOptions, settings.style) {
                                    reveal.crossfadeOrChange { settings.style = it }
                                }
                                if (settings.style == DemoStyle.Mochi) {
                                    MochiListRow(tr("Nothing 配色"), trailing = {
                                        MochiSwitch(settings.nothingPalette, { on ->
                                            reveal.crossfadeOrChange { settings.nothingPalette = on }
                                        })
                                    })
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
                                CompositionLocalProvider(LocalMochiBackdrop provides barBackdrop) {
                                    TopBarStyleRow(settings.topBarStyle) { style ->
                                        reveal.crossfadeOrChange { settings.topBarStyle = style }
                                    }
                                }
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

                        ThemeSection.Experimental -> DemoSettingsSection(
                            section.title,
                            footer = if (MochiHdr.supported) {
                                tr("开启后屏幕会提高背光，更耗电。")
                            } else {
                                tr("HDR 高光需要 Android 14 以上和支持 HDR 的屏幕，这台设备上不可用。")
                            },
                        ) {
                            MochiListRow(tr("HDR 高光"), trailing = {
                                MochiSwitch(MochiHdr.enabled && MochiHdr.supported, { MochiHdr.enabled = it }, enabled = MochiHdr.supported)
                            })
                        }

                        ThemeSection.Language -> DemoSettingsSection(section.title) {
                            DemoLocale.entries.forEach { language ->
                                val active = language == DemoLanguage.locale
                                MochiListRow(
                                    language.nativeName,
                                    Modifier.semantics {
                                        selected = active
                                        role = Role.RadioButton
                                    },
                                    onClick = {
                                        if (!active) {
                                            DemoLanguage.select(language)
                                            activity?.recreate()
                                        }
                                    },
                                    trailing = { if (active) Glyph(DemoIcons.CHECK, MochiTheme.colorScheme.primary) },
                                )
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
