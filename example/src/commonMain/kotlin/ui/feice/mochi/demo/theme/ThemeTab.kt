// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.theme

import androidx.compose.foundation.background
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
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoReadableWidth
import ui.feice.mochi.demo.isDark
import ui.feice.mochi.demo.rememberLanguageSelection
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.supportsForceGlsl
import ui.feice.mochi.demo.supportsLegacyLiquidGlass
import ui.feice.mochi.demo.supportsWallpaperColors
import ui.feice.mochi.demo.tr
import ui.feice.mochi.demo.withoutWallpaper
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
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.isDark

private val StyleOptions = listOf("Mochi" to DemoStyle.Mochi, "iOS" to DemoStyle.Ios)
private val LanguageOptions = DemoLocale.entries.map { it.nativeName to it }
private val GlassOpticsOptions get() = listOf(tr("折射") to false, tr("毛玻璃") to true)
private val NothingModeOptions get() = listOf(tr("跟随系统") to NothingMode.System, tr("浅") to NothingMode.Light, tr("深") to NothingMode.Dark)
private val ColorModeOptions
    get() = listOfNotNull(
        if (supportsWallpaperColors) tr("系统取色") to ColorSchemeMode.MonetSystem else null,
        tr("跟随系统") to ColorSchemeMode.System,
        tr("浅") to ColorSchemeMode.Light,
        tr("深") to ColorSchemeMode.Dark,
    )
private val PaletteStyleOptions
    get() = listOf(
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
    Onboarding("引导"),
    ;

    val title: String get() = tr(originalTitle)

    companion object {
        fun visible(hasAppearance: Boolean, style: DemoStyle?, nothingPalette: Boolean = false) = entries.filter {
            when (it) {
                Appearance, Materials, Onboarding -> hasAppearance

                // iOS 和 Nothing 配色用自己的固定色板，不接受种子色
                Seed -> !hasAppearance || (style == DemoStyle.Mochi && !nothingPalette)

                else -> true
            }
        }.toImmutableList()
    }
}

@Composable
internal fun ThemeTab(controller: ThemeController, scroll: LazyListState? = null, initialSection: ThemeSection? = null) {
    val selectLanguage = rememberLanguageSelection()
    val appearance = LocalDemoAppearance.current
    val reveal = appearance?.reveal
    val systemDark = isSystemInDarkTheme()
    val nowDark = MochiTheme.colorScheme.isDark
    val nav = MochiNavigator.current
    val hasAppearance = appearance != null
    val currentStyle = appearance?.style
    val nothingPalette = appearance?.nothingPalette == true
    val sections = remember(hasAppearance, currentStyle, nothingPalette) {
        ThemeSection.visible(hasAppearance, currentStyle, nothingPalette)
    }
    val list =
        scroll ?: rememberLazyListState(initialFirstVisibleItemIndex = initialSection?.let { sections.indexOf(it).coerceAtLeast(0) } ?: 0)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    MochiTabReselectHandler { list.animateScrollToItem(0) }
    val barBackdrop = rememberMochiBarBackdrop()
    MochiPageMenuHost(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
        val edgeProgress = MochiScrollEdgeDefaults.progress(list)
        // 顶栏模糊铺满整宽，只有列表限宽
        Box(
            Modifier
                .fillMaxSize()
                .mochiBackdropSource(barBackdrop)
                .mochiScrollEdgeBlur(top + MochiTitleBarDefaults.Height, edgeProgress),
        ) {
            LazyColumn(
                Modifier.fillMaxSize().demoReadableWidth(),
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
                            ThemeSection.Language -> DemoSettingsSection(section.title) {
                                Toggles(tr("选择界面语言"), LanguageOptions, DemoLanguage.locale, stackWhenNarrow = true) { language ->
                                    if (language != DemoLanguage.locale) {
                                        selectLanguage(language)
                                    }
                                }
                            }

                            ThemeSection.Appearance -> appearance?.let { settings ->
                                DemoSettingsSection(section.title) {
                                    Toggles(tr("主题"), StyleOptions, settings.style) {
                                        reveal.crossfadeOrChange { settings.style = it }
                                    }
                                    if (settings.style == DemoStyle.Mochi) {
                                        MochiListRow(
                                            tr("Nothing 配色", "Nothing palette", "Paleta Nothing"),
                                            trailing = {
                                                MochiSwitch(settings.nothingPalette, { on ->
                                                    reveal.crossfadeOrChange { settings.nothingPalette = on }
                                                })
                                            },
                                        )
                                    }
                                    MochiListRow(
                                        tr("预测性返回"),
                                        subtitle = tr("返回手势跟手预览上一页"),
                                        trailing = { MochiSwitch(settings.predictiveBack, { settings.predictiveBack = it }) },
                                    )
                                    MochiListRow(
                                        tr("衬线体标题"),
                                        subtitle = tr("仅标题使用衬线体"),
                                        trailing = {
                                            MochiSwitch(settings.serif, { on -> reveal.crossfadeOrChange { settings.serif = on } })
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
                                    if (supportsLegacyLiquidGlass) {
                                        MochiListRow(
                                            tr(
                                                "低版本完整液态玻璃",
                                                "Full liquid glass on older Android",
                                                "Vidrio líquido completo en Android anterior",
                                            ),
                                            trailing = {
                                                MochiSwitch(MochiGraphics.legacyFullLiquidGlass, {
                                                    MochiGraphics.legacyFullLiquidGlass = it
                                                })
                                            },
                                        )
                                    }
                                    if (supportsForceGlsl) {
                                        MochiListRow(
                                            tr("强制使用 GLSL", "Force GLSL", "Forzar GLSL"),
                                            trailing = { MochiSwitch(MochiGraphics.forceGlsl, { MochiGraphics.forceGlsl = it }) },
                                        )
                                    }
                                    if (settings.glass) {
                                        Toggles(tr("玻璃光学"), GlassOpticsOptions, settings.frosted) { settings.frosted = it }
                                    }
                                    val openGlassPreset: () -> Unit = { nav?.push(GlassPresetRoute) }
                                    MochiListRow(
                                        tr("玻璃样式"),
                                        modifier = Modifier.catalogTarget(onActivate = openGlassPreset),
                                        chevron = true,
                                        onClick = openGlassPreset,
                                    )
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
                                MochiListRow(
                                    tr("纯黑背景", "Pure black background", "Fondo negro puro"),
                                    subtitle = tr(
                                        "深色模式下将页面背景设为纯黑",
                                        "Use pure black page backgrounds in dark mode",
                                        "Usar fondos de página en negro puro en modo oscuro",
                                    ),
                                    trailing = {
                                        if (appearance != null) {
                                            MochiSwitch(appearance.pureBlackDark, { appearance.setPureBlackDark(it) })
                                        } else {
                                            MochiSwitch(controller.pureBlackDark, { controller.pureBlackDark = it })
                                        }
                                    },
                                )
                            }

                            ThemeSection.Seed -> DemoSection(
                                section.title,
                                footer = if (supportsWallpaperColors) tr("选了色块后，「系统取色」换成同样明暗的静态配色。") else null,
                            ) {
                                val mode = controller.colorSchemeMode
                                val monet = mode == ColorSchemeMode.MonetSystem ||
                                    mode == ColorSchemeMode.MonetLight ||
                                    mode == ColorSchemeMode.MonetDark
                                MochiSeedPalette(
                                    selected = if (monet) null else controller.keyColor,
                                    onSelect = { seed ->
                                        controller.keyColor = seed
                                        controller.colorSchemeMode = controller.colorSchemeMode.withoutWallpaper()
                                    },
                                    style = controller.paletteStyle,
                                )
                            }

                            ThemeSection.Palette -> ThemeColorPalette(section.title)

                            ThemeSection.Surfaces -> ThemeSurfaceLevels(section.title)

                            ThemeSection.Onboarding -> appearance?.let { settings ->
                                DemoSettingsSection(section.title) {
                                    val replayOnboarding = { settings.onboarding = true }
                                    MochiListRow(
                                        tr("重新打开引导"),
                                        modifier = Modifier.catalogTarget(onActivate = replayOnboarding),
                                        chevron = true,
                                        onClick = replayOnboarding,
                                    )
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
