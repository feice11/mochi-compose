// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoFooterSlot
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.tab
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.ios.iosControlPalette
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.nothing.nothingControlPalette
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.isDark
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopTopBarDestination
import ui.feice.mochi.window.MochiDesktopTopBarIconButton
import ui.feice.mochi.window.MochiDesktopTopBarScaffold
import ui.feice.mochi.window.MochiWindowControlLabels
import ui.feice.mochi.window.MochiWindowControlsStyle
import ui.feice.mochi.window.MochiWindowTitleBarDefaults
import ui.feice.mochi.window.MochiWindowTooltip
import ui.feice.mochi.window.MochiWindowTooltipPlacement
import ui.feice.mochi.window.MochiWindowTrafficLightOrder
import ui.feice.mochi.window.MochiWindowTrafficLights
import ui.feice.mochi.window.isMochiNativeWindowsFrameSupported

private val ControlsStyleOptions
    get() = listOf(
        tr("红绿灯", "Traffic lights", "Semáforo") to MochiWindowControlsStyle.TrafficLights,
        tr("胶囊组", "Capsule", "Cápsula") to MochiWindowControlsStyle.Windows,
    )

private val TrafficLightOrderOptions
    get() = listOf(
        tr("贴右外侧关闭", "Outer close", "Cerrar afuera") to MochiWindowTrafficLightOrder.RightAligned,
        tr("macOS 左序", "macOS order", "Orden macOS") to MochiWindowTrafficLightOrder.MacOs,
    )

@Composable
internal fun DesktopWindowPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var railIndex by rememberSaveable { mutableIntStateOf(0) }
    var topDestIndex by rememberSaveable { mutableIntStateOf(0) }
    var controlsStyle by rememberSaveable { mutableStateOf(MochiWindowControlsStyle.TrafficLights) }
    var trafficOrder by rememberSaveable { mutableStateOf(MochiWindowTrafficLightOrder.RightAligned) }
    var simulatedActive by rememberSaveable { mutableStateOf(true) }

    val railNames = listOf(
        tr("工作台", "Workspace", "Espacio"),
        tr("资源包", "Packages", "Paquetes"),
        tr("终端日志", "Console", "Consola"),
    )
    val subLevels = listOf(
        tr("环境与运行时", "Runtime & Env", "Entorno y ejecución"),
        tr("图形与着色器", "Graphics & Shaders", "Gráficos y sombreadores"),
        tr("帧率与缓存细节", "Frame & Cache", "Fotogramas y caché"),
    )
    val depthState = rememberSaveable { mutableIntStateOf(1) }
    val depth = depthState.intValue.coerceIn(0, subLevels.size)

    val breadcrumbs = remember(railIndex, depth, railNames, subLevels) {
        buildList {
            add(railNames[railIndex.coerceIn(0, railNames.lastIndex)])
            for (i in 0 until depth) {
                add(subLevels[i])
            }
        }.toImmutableList()
    }

    val railItems = persistentListOf(
        DemoIcons.HOME.tab(railNames[0]),
        DemoIcons.FOLDER.tab(railNames[1]),
        DemoIcons.LOG_VIEW.tab(railNames[2]),
    )

    val tasksVec = DemoIcons.PULSE.vector()
    val settingsVec = DemoIcons.SLIDER.vector()
    val refreshVec = DemoIcons.REFRESH.vector()
    val topDestinations = remember(tasksVec, settingsVec, railNames) {
        persistentListOf(
            MochiDesktopTopBarDestination(
                label = tr("任务", "Tasks", "Tareas"),
                icon = tasksVec,
                showLabel = true,
                badgeCount = 2,
            ),
            MochiDesktopTopBarDestination(
                label = tr("全局偏好", "Preferences", "Preferencias"),
                icon = settingsVec,
                showLabel = false,
            ),
        )
    }
    val labels = MochiWindowControlLabels(
        back = tr("返回"),
        close = tr("关闭", "Close", "Cerrar"),
        minimize = tr("最小化", "Minimize", "Minimizar"),
        maximize = tr("最大化", "Maximize", "Maximizar"),
        restore = tr("还原", "Restore", "Restaurar"),
    )

    DemoPanelsPage(entry, modifier) {
        // 面板 1：一体式桌面顶栏导航实时交互沙盒
        panel("topbar-stage") {
            Column(Modifier.fillMaxWidth()) {
                MochiListSectionHeader(tr("桌面一体式顶栏导航", "Integrated Desktop Top Bar", "Barra superior integrada"))
                val stageShape = MochiTheme.shapes.extraLarge
                val stageSurface = MochiDefaults.groupedContainer()
                MochiTheme(
                    colors = MochiTheme.colorScheme,
                    materials = MochiTheme.materials.copy(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.Frosted)),
                    shapes = MochiTheme.shapes,
                    textStyles = MochiTheme.textStyles,
                    systemBarAppearance = false,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(344.dp)
                            .clip(stageShape),
                    ) {
                        MochiDesktopTopBarScaffold(
                            background = stageSurface,
                            topBar = {
                                MochiDesktopTopBar(
                                    breadcrumbs = breadcrumbs,
                                    subtitle = if (depth == 0) {
                                        tr("顶栏横跨侧栏与正文", "Spans rail and content", "Cruza barra lateral y contenido")
                                    } else {
                                        null
                                    },
                                    onMinimize = {},
                                    onToggleMaximize = {},
                                    onClose = {},
                                    windowActive = simulatedActive,
                                    canNavigateBack = depth > 0,
                                    onNavigateBack = { if (depthState.intValue > 0) depthState.intValue-- },
                                    canNavigateHome = depth >= 2,
                                    onNavigateHome = { depthState.intValue = 0 },
                                    homeLabel = tr("回到根页", "Back to root", "Volver al inicio"),
                                    onBreadcrumbClick = { idx -> depthState.intValue = idx.coerceAtLeast(0) },
                                    destinations = topDestinations,
                                    selectedDestinationIndex = topDestIndex,
                                    onSelectDestination = { topDestIndex = it },
                                    background = stageSurface,
                                    controlsStyle = controlsStyle,
                                    trafficLightOrder = trafficOrder,
                                    labels = labels,
                                    actions = {
                                        MochiDesktopTopBarIconButton(
                                            icon = refreshVec,
                                            contentDescription = tr("同步配置", "Sync config", "Sincronizar"),
                                            onClick = {},
                                            showBadgeDot = true,
                                        )
                                    },
                                )
                            },
                            navigationRail = {
                                MochiNavigationRail(
                                    items = railItems,
                                    selectedIndex = railIndex,
                                    onSelect = { railIndex = it },
                                    modifier = Modifier.fillMaxHeight(),
                                    colors = MochiNavigationRailDefaults.colors(container = stageSurface),
                                )
                            },
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                MochiBlurCrossfade(breadcrumbs.joinToString(" › ")) { pathLabel ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = pathLabel,
                                            style = MochiTheme.textStyles.titleMedium,
                                            color = MochiTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = tr(
                                                "当前第 $depth 级（共 ${subLevels.size} 级，第 2 级起显示回根页键）",
                                                "Level $depth of ${subLevels.size} (home reset shown from level 2)",
                                                "Nivel $depth de ${subLevels.size} (inicio visible desde nivel 2)",
                                            ),
                                            style = MochiTheme.textStyles.footnote,
                                            color = MochiTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MochiButton(
                                        onClick = { if (depthState.intValue < subLevels.size) depthState.intValue++ },
                                        enabled = depth < subLevels.size,
                                        style = MochiButtonStyle.Filled,
                                    ) {
                                        Text(tr("进入下一级子页", "Drill deeper", "Entrar un nivel"))
                                    }
                                    MochiButton(
                                        onClick = { if (depthState.intValue > 0) depthState.intValue-- },
                                        enabled = depth > 0,
                                        style = MochiButtonStyle.Tonal,
                                    ) {
                                        Text(tr("返回上一级", "Step back", "Subir un nivel"))
                                    }
                                }
                            }
                        }
                    }
                }
                DemoFooterSlot(
                    tr(
                        "点击按钮或顶栏面包屑切换层级，悬停各图标查看提示。",
                        "Click buttons or breadcrumbs to change depth; hover icons for tooltips.",
                        "Pulsa botones o migas de pan para cambiar de nivel; pasa el cursor para ver pistas.",
                    ),
                )
            }
        }

        // 面板 2：顶栏控制项 + 三种主题红绿灯配色列表行对比
        panel("controls-and-traffic-lights") {
            DemoSettingsSection(tr("顶栏控制与状态", "Top Bar Controls", "Controles de barra")) {
                Toggles(tr("控制样式", "Controls", "Estilo"), ControlsStyleOptions, controlsStyle) { controlsStyle = it }
                if (controlsStyle == MochiWindowControlsStyle.TrafficLights) {
                    Toggles(tr("圆点顺序", "Dot order", "Orden"), TrafficLightOrderOptions, trafficOrder) { trafficOrder = it }
                }
                MochiListRow(
                    title = tr("模拟窗口聚焦态", "Window focused", "Ventana activa"),
                    subtitle = tr("失焦时圆点与标题退为灰阶", "Dims dots and title when unfocused", "Atenúa puntos y título sin foco"),
                    trailing = { MochiSwitch(simulatedActive, { simulatedActive = it }) },
                )
            }

            DemoSection(
                title = tr("红绿灯三种主题配色", "Three Theme Traffic-Light Palettes", "Tres paletas de semáforo"),
                footer = tr(
                    "鼠标移入任意一组圆点可同时显示操作符号。",
                    "Hover any dot group to reveal action glyphs.",
                    "Pasa el cursor sobre un grupo para ver los símbolos.",
                ),
            ) {
                MochiListRow(
                    title = tr("Mochi 莫奈派生", "Mochi Monet", "Mochi Monet"),
                    subtitle = tr("随主题种子色派生三色", "Derived from theme seed color", "Derivado del color semilla"),
                    trailing = {
                        MochiWindowTrafficLights(
                            onClose = {},
                            onMinimize = {},
                            onToggleMaximize = {},
                            order = trafficOrder,
                            colors = MochiWindowTitleBarDefaults.monetTrafficLightColors(),
                            labels = labels,
                        )
                    },
                )

                val isDark = MochiTheme.colorScheme.isDark
                val iosScheme = iosColorScheme(isDark)
                MochiListRow(
                    title = tr("iOS 标准红黄绿", "iOS Standard", "Estándar iOS"),
                    subtitle = "#FF5F57, #FEBC2E, #28C840",
                    trailing = {
                        CompositionLocalProvider(LocalMochiControlPalette provides iosControlPalette(isDark)) {
                            MochiTheme(colors = iosScheme, systemBarAppearance = false) {
                                MochiWindowTrafficLights(
                                    onClose = {},
                                    onMinimize = {},
                                    onToggleMaximize = {},
                                    order = trafficOrder,
                                    colors = MochiWindowTitleBarDefaults.trafficLightColors(),
                                    labels = labels,
                                )
                            }
                        }
                    },
                )

                val nothingScheme = nothingColorScheme(true)
                MochiListRow(
                    title = tr("Nothing 高对比表面", "Nothing Monochrome", "Nothing monocromo"),
                    subtitle = tr(
                        "固定使用标准红黄绿圆点",
                        "Uses standard red, yellow, and green dots",
                        "Usa puntos rojo, amarillo y verde estándar",
                    ),
                    trailing = {
                        CompositionLocalProvider(LocalMochiControlPalette provides nothingControlPalette(true)) {
                            MochiTheme(colors = nothingScheme, systemBarAppearance = false) {
                                MochiWindowTrafficLights(
                                    onClose = {},
                                    onMinimize = {},
                                    onToggleMaximize = {},
                                    order = trafficOrder,
                                    colors = MochiWindowTitleBarDefaults.trafficLightColors(),
                                    labels = labels,
                                )
                            }
                        }
                    },
                )
            }
        }

        // 面板 3：通用桌面悬浮提示 MochiWindowTooltip 交互演示
        panel("window-tooltip-demo") {
            DemoSection(
                title = tr("通用桌面悬浮提示", "Desktop Hover Tooltip", "Descripción emergente de escritorio"),
                footer = tr(
                    "首次悬停 420ms 显示，相邻按钮 80ms 切换，点击即收起。",
                    "420ms initial delay, 80ms warm switch across neighbors, dismisses on click.",
                    "420 ms inicial, 80 ms entre botones vecinos, se cierra al pulsar.",
                ),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiWindowTooltip(
                        text = tr("自适应定位（420ms 首显）", "Auto placement (420ms)", "Posición automática (420 ms)"),
                    ) {
                        MochiIconButton(onClick = {}) {
                            Glyph(DemoIcons.SEARCH, MochiTheme.colorScheme.onSurface)
                        }
                    }
                    MochiWindowTooltip(
                        text = tr("上方弹出（Above）", "Above placement", "Arriba del botón"),
                        placement = MochiWindowTooltipPlacement.Above,
                    ) {
                        MochiBarIconButton(onClick = {}) {
                            Glyph(DemoIcons.STAR, MochiTheme.colorScheme.primary)
                        }
                    }
                    MochiWindowTooltip(
                        text = tr("120ms 快速延迟", "120ms delay", "Retardo de 120 ms"),
                        delayMillis = 120L,
                    ) {
                        MochiBarIconButton(onClick = {}) {
                            Glyph(DemoIcons.BELL, MochiTheme.colorScheme.onSurface)
                        }
                    }
                    MochiWindowTooltip(
                        text = tr("点击按钮立即收起", "Dismisses on click", "Se cierra al pulsar"),
                    ) {
                        MochiIconButton(onClick = {}) {
                            Glyph(DemoIcons.FLAME, MochiTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }

        // 面板 4：窗口外壳与平台行为说明
        panel("window-shell-behaviors") {
            val nativeSupported = isMochiNativeWindowsFrameSupported
            DemoSection(
                title = tr("窗口外壳与平台行为", "Window Shell & Platform Behavior", "Marco de ventana y plataforma"),
                footer = tr(
                    "非 Windows 平台自动回退至 Compose 拖拽、贴边停靠与边缘缩放。",
                    "Non-Windows platforms fall back to Compose drag, edge dock, and resize handles.",
                    "En otros sistemas usa arrastre, acoplamiento y bordes de Compose.",
                ),
            ) {
                MochiListRow(
                    title = tr("当前窗口桥接", "Active frame bridge", "Puente actual"),
                    value = if (nativeSupported) tr("原生 DWM", "Native DWM", "DWM nativo") else "Compose",
                    subtitle = if (nativeSupported) {
                        "WS_OVERLAPPEDWINDOW + DWM"
                    } else {
                        tr("跨平台拖拽与边缘缩放", "Cross-platform drag and resize", "Arrastre y bordes multiplataforma")
                    },
                )
                MochiListRow(
                    title = tr("系统动画与分屏", "Animations & Aero Snap", "Animaciones y Snap"),
                    subtitle = tr(
                        "保留最小化、最大化动画与边缘贴靠分屏",
                        "Keeps minimize/maximize animations and edge snap",
                        "Conserva animaciones y acoplamiento en bordes",
                    ),
                )
                MochiListRow(
                    title = tr("工作区顶边限位", "Top work-area clamp", "Límite superior"),
                    subtitle = tr(
                        "向上拖动不越出当前显示器工作区顶边",
                        "Prevents dragging above monitor work area",
                        "No supera el borde superior del área útil",
                    ),
                )
                MochiListRow(
                    title = tr("遮罩联动与返回", "Modal dimming & back", "Velo modal y atrás"),
                    subtitle = tr(
                        "弹窗时顶栏同步压暗，支持鼠标侧键与 Alt+←",
                        "Dims top bar with dialogs; supports mouse Back and Alt+Left",
                        "Oscurece la barra con diálogos; soporta botón lateral y Alt+←",
                    ),
                )
            }
        }
    }
}
