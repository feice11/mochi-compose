// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogTextField
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoAppearance
import ui.feice.mochi.demo.DemoColors
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLayout
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.DemoShade
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.SmallestWidthRange
import ui.feice.mochi.demo.TopBarStyleRow
import ui.feice.mochi.demo.about.AboutButton
import ui.feice.mochi.demo.catalog.CatalogSearchButton
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.colorSchemeMode
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoReadableWidth
import ui.feice.mochi.demo.demoStatusBarTop
import ui.feice.mochi.demo.detectedLayout
import ui.feice.mochi.demo.fadesColorChanges
import ui.feice.mochi.demo.isDark
import ui.feice.mochi.demo.rememberDemoNavigation
import ui.feice.mochi.demo.rememberLanguageSelection
import ui.feice.mochi.demo.shade
import ui.feice.mochi.demo.supportsForceGlsl
import ui.feice.mochi.demo.supportsLegacyLiquidGlass
import ui.feice.mochi.demo.supportsTabletPreview
import ui.feice.mochi.demo.supportsWallpaperColors
import ui.feice.mochi.demo.systemSmallestWidth
import ui.feice.mochi.demo.tablet.LocalTabletSidebarController
import ui.feice.mochi.demo.tr
import ui.feice.mochi.demo.usesWallpaper
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.crossfadeOrChange
import ui.feice.mochi.effect.content.revealIfShadeChanges
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiNavigationPlacement
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.isDark

private val ColorSourceOptions
    get() = listOf(
        tr("主题色", "Theme color", "Color del tema") to DemoColors.Theme,
        "iOS" to DemoColors.Ios,
        "Nothing" to DemoColors.Nothing,
    )
private val ListOptions get() = listOf(tr("整张", "Grouped", "Agrupada") to false, tr("分开", "Separate", "Separada") to true)
private val ControlOptions = listOf("Mochi" to false, "Material 3" to true)
private val LanguageOptions = DemoLocale.entries.map { it.nativeName to it }
private val GlassOpticsOptions get() = listOf(tr("折射") to false, tr("毛玻璃") to true)
private val ShadeOptions get() = listOf(tr("跟随系统") to DemoShade.System, tr("浅") to DemoShade.Light, tr("深") to DemoShade.Dark)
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
    Appearance("整套外观"),
    Mix("自由搭配"),
    Materials("材质"),
    Colors("配色"),
    Display("显示模式"),
    Seed("主题色"),
    Palette("主题色板"),
    Surfaces("表面层级"),
    Onboarding("引导"),
    ;

    val title: String get() = tr(originalTitle)

    companion object {
        fun visible(hasAppearance: Boolean, colors: DemoColors?) = entries.filter {
            when (it) {
                Appearance, Mix, Materials, Display, Onboarding -> hasAppearance

                // iOS 和 Nothing 配色用自己的固定色板，不接受主题色
                Seed -> colors == null || colors == DemoColors.Theme

                else -> true
            }
        }.toImmutableList()
    }
}

@Composable
private fun DisplayModes(settings: DemoAppearance) {
    val selected = settings.layoutOverride
    val current = selected ?: detectedLayout(settings.widthOverride ?: systemSmallestWidth())
    val automatic = selected == null
    fun auto(enabled: Boolean) {
        settings.selectLayout(if (enabled) null else current)
    }
    DemoSettingsSection(ThemeSection.Display.title) {
        MochiListRow(
            tr("预测性返回"),
            subtitle = tr("返回手势跟手预览上一页"),
            trailing = { MochiSwitch(settings.predictiveBack, { settings.predictiveBack = it }) },
        )
        if (current == DemoLayout.Tablet) NavigationRow(settings)
        if (!supportsTabletPreview) {
            if (current == DemoLayout.Phone) {
                MochiListRow(tr("导航", "Navigation", "Navegación"), value = tr("底栏", "Bottom bar", "Barra inferior"))
            }
            return@DemoSettingsSection
        }
        MochiListRow(
            tr("自动识别", "Auto-detect", "Detectar automáticamente"),
            onClick = { auto(!automatic) },
            trailing = { MochiSwitch(automatic, ::auto) },
        )
        SmallestWidthRow(settings)
        DemoLayout.entries.forEach { mode ->
            MochiListRow(
                mode.title,
                checked = current == mode,
                onClick = { settings.selectLayout(mode) },
            )
        }
    }
}

private val NavigationOptions = listOf(null, MochiNavigationPlacement.Rail, MochiNavigationPlacement.Sidebar)

@Composable
private fun NavigationRow(settings: DemoAppearance) {
    MochiListPickerRow(
        tr("导航", "Navigation", "Navegación"),
        listOf(
            tr("自动", "Automatic", "Automática"),
            tr("窄侧栏", "Rail", "Barra estrecha"),
            tr("宽侧栏", "Sidebar", "Barra ancha"),
        ).toImmutableList(),
        NavigationOptions.indexOf(settings.navigationPlacement).coerceAtLeast(0),
        { settings.selectNavigation(NavigationOptions[it]) },
    )
}

@Composable
private fun SmallestWidthRow(settings: DemoAppearance) {
    val width = settings.widthOverride
    val title = tr("最小宽度", "Smallest width", "Ancho mínimo")
    val follow = tr("跟随系统", "System", "Sistema")
    val current = systemSmallestWidth()
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    MochiListRow(
        title,
        value = if (width == null) "$follow ($current dp)" else "$width dp",
        onClick = {
            draft = (width ?: current).toString()
            editing = true
        },
    )
    val parsed = draft.toIntOrNull()?.takeIf { it in SmallestWidthRange }
    val range = "${SmallestWidthRange.first}–${SmallestWidthRange.last} dp"
    MochiDialog(
        visible = editing,
        onDismissRequest = { editing = false },
        title = title,
        message = tr(
            "仅对 Mochi 生效。数值越大，界面越小。范围 $range。",
            "Only affects Mochi. Higher values make the UI smaller. Range $range.",
            "Solo afecta a Mochi. Un valor mayor reduce la interfaz. Rango $range.",
        ),
        actions = persistentListOf(
            MochiDialogAction(tr("取消"), MochiDialogActionRole.Cancel),
            MochiDialogAction(follow) { settings.selectWidth(null) },
            MochiDialogAction(tr("应用", "Apply", "Aplicar"), MochiDialogActionRole.Primary, enabled = parsed != null) {
                if (parsed != null) settings.selectWidth(parsed)
            },
        ),
    ) {
        MochiDialogTextField(
            draft,
            { value -> if (value.length <= 4 && value.all { it in '0'..'9' }) draft = value },
            placeholder = range,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
    }
}

@Composable
internal fun ThemeTab(controller: ThemeController, scroll: LazyListState? = null, initialSection: ThemeSection? = null) {
    val selectLanguage = rememberLanguageSelection()
    val appearance = LocalDemoAppearance.current
    val reveal = appearance?.reveal
    val systemDark = isSystemInDarkTheme()
    val nowDark = MochiTheme.colorScheme.isDark
    val hasAppearance = appearance != null
    val colorSource = appearance?.colors
    val sections = remember(hasAppearance, colorSource) { ThemeSection.visible(hasAppearance, colorSource) }
    val startSection = initialSection ?: ThemeSection.Display.takeIf { appearance?.layoutChanged == true }
    val startIndex = startSection?.let { sections.indexOf(it).coerceAtLeast(0) } ?: 0
    val list = scroll ?: rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val top = demoStatusBarTop()
    val tablet = LocalTabletSidebarController.current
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
                    Column(Modifier.fillMaxWidth().animateItem()) {
                        when (section) {
                            ThemeSection.Display -> appearance?.let { DisplayModes(it) }

                            ThemeSection.Language -> DemoSettingsSection(section.title) {
                                Toggles(tr("选择界面语言"), LanguageOptions, DemoLanguage.locale, stackWhenNarrow = true) { language ->
                                    if (language != DemoLanguage.locale) {
                                        selectLanguage(language)
                                    }
                                }
                            }

                            ThemeSection.Appearance -> appearance?.let { LookSection(it) }

                            ThemeSection.Mix -> appearance?.let { settings ->
                                CompositionLocalProvider(LocalMochiBackdrop provides barBackdrop) { MixSection(settings) }
                            }

                            ThemeSection.Materials -> appearance?.let { MaterialSection(it) }

                            ThemeSection.Colors -> DemoSettingsSection(section.title) {
                                Toggles(tr("模式"), ShadeOptions, controller.colorSchemeMode.shade) { shade ->
                                    reveal.revealIfShadeChanges(nowDark, shade.isDark(systemDark)) {
                                        controller.colorSchemeMode = colorSchemeMode(shade, controller.colorSchemeMode.usesWallpaper)
                                    }
                                }
                                if (colorSource == null || colorSource == DemoColors.Theme) {
                                    if (supportsWallpaperColors) {
                                        MochiListRow(
                                            tr("从壁纸取色", "Use wallpaper colors", "Usar colores del fondo"),
                                            trailing = {
                                                MochiSwitch(controller.colorSchemeMode.usesWallpaper, { on ->
                                                    reveal.recolor {
                                                        controller.colorSchemeMode = colorSchemeMode(controller.colorSchemeMode.shade, on)
                                                    }
                                                })
                                            },
                                        )
                                    }
                                    Toggles(tr("取色算法"), PaletteStyleOptions, controller.paletteStyle) {
                                        reveal.recolor { controller.paletteStyle = it }
                                    }
                                    MochiListRow(
                                        tr("带色表面", "Tinted surfaces", "Superficies teñidas"),
                                        subtitle = tr(
                                            "浅色时页面和卡片带主题色调，分组标题用主题色",
                                            "Tint pages and cards in light mode, and color the section headers",
                                            "Teñir páginas y tarjetas en modo claro y colorear los títulos de sección",
                                        ),
                                        trailing = {
                                            MochiSwitch(controller.tonalSurfaces, { on ->
                                                reveal.crossfadeOrChange { controller.tonalSurfaces = on }
                                            })
                                        },
                                    )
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
                                footer = if (supportsWallpaperColors) {
                                    tr(
                                        "选择颜色后会关闭壁纸取色。",
                                        "Picking a color turns off wallpaper colors.",
                                        "Al elegir un color se desactivan los del fondo.",
                                    )
                                } else {
                                    null
                                },
                            ) {
                                MochiSeedPalette(
                                    selected = if (controller.colorSchemeMode.usesWallpaper) null else controller.keyColor,
                                    onSelect = { seed ->
                                        reveal.recolor {
                                            controller.keyColor = seed
                                            controller.colorSchemeMode =
                                                colorSchemeMode(controller.colorSchemeMode.shade, wallpaper = false)
                                        }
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
            navigationIcon = {
                if (initialSection != null) {
                    DemoNavigationButtons()
                } else if (tablet == null) {
                    CatalogSearchButton()
                }
            },
            actions = { AboutButton() },
            backgroundProgress = edgeProgress,
            backdrop = barBackdrop,
        )
    }
}

/** 选整套外观。 */
@Composable
private fun LookSection(settings: DemoAppearance) {
    DemoSection(ThemeSection.Appearance.title) {
        LookPicker(settings, onSelect = { choice -> settings.reveal.crossfadeOrChange { settings.select(choice) } })
    }
}

/** 在整套外观的基础上逐项修改，各项互不影响。改过以后，下方出现恢复原样的按钮。 */
@Composable
private fun MixSection(settings: DemoAppearance) {
    val reveal = settings.reveal
    DemoSettingsSection(
        ThemeSection.Mix.title,
        footer = tr(
            "专门演示某种控件的页面不受影响。",
            "Pages that demo a control keep its own style.",
            "Las páginas de demostración conservan su propio estilo.",
        ),
    ) {
        Toggles(tr("配色"), ColorSourceOptions, settings.colors) { reveal.crossfadeOrChange { settings.colors = it } }
        Toggles(tr("列表"), ListOptions, settings.segmentedLists) { reveal.crossfadeOrChange { settings.segmentedLists = it } }
        Toggles(tr("控件", "Controls", "Controles"), ControlOptions, settings.materialControls) {
            reveal.crossfadeOrChange { settings.materialControls = it }
        }
        MochiListRow(
            GlassLabel,
            trailing = { MochiSwitch(settings.glass, { on -> reveal.crossfadeOrChange { settings.glass = on } }) },
        )
        TopBarStyleRow(settings.topBarStyle) { style -> reveal.crossfadeOrChange { settings.topBarStyle = style } }
        MochiListRow(
            tr("衬线体标题"),
            trailing = { MochiSwitch(settings.serif, { on -> reveal.crossfadeOrChange { settings.serif = on } }) },
        )
    }
    MochiRoomVisibility(settings.customized, axis = MochiRoomAxis.Vertical) {
        val name = settings.preset.label
        MochiButton(
            onClick = { settings.reveal.crossfadeOrChange { settings.select(settings.preset) } },
            modifier = Modifier.padding(top = 12.dp),
            style = MochiButtonStyle.Tonal,
        ) {
            Text(tr("恢复「$name」原样", "Reset to $name", "Restablecer $name"))
        }
    }
}

@Composable
private fun MaterialSection(settings: DemoAppearance) {
    val nav = rememberDemoNavigation()
    DemoSettingsSection(ThemeSection.Materials.title) {
        if (supportsLegacyLiquidGlass) {
            MochiListRow(
                tr("低版本完整液态玻璃", "Full liquid glass on older Android", "Vidrio líquido completo en Android anterior"),
                trailing = {
                    MochiSwitch(MochiGraphics.legacyFullLiquidGlass, { MochiGraphics.legacyFullLiquidGlass = it })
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
        val openGlassPreset: () -> Unit = { nav.open(GlassPresetRoute) }
        MochiListRow(
            tr("玻璃样式"),
            modifier = Modifier.catalogTarget(onActivate = openGlassPreset),
            chevron = true,
            onClick = openGlassPreset,
        )
    }
}

/** 只换颜色时，颜色逐帧渐变。网页在手机上逐帧重画整页太慢，改为换好后整体淡入。 */
private fun MochiThemeRevealState?.recolor(change: () -> Unit) {
    if (fadesColorChanges) crossfadeOrChange(change) else change()
}
