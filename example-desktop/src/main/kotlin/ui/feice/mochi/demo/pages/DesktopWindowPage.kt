// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSurface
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
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.nothing.nothingControlPalette
import ui.feice.mochi.shape.MochiRoundedRectangle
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
    var tooltipCount by rememberSaveable { mutableIntStateOf(0) }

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
                            .height(352.dp)
                            .clip(stageShape)
                            .border(1.dp, MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.48f), stageShape),
                    ) {
                        MochiDesktopTopBarScaffold(
                            topBar = {
                                MochiDesktopTopBar(
                                    breadcrumbs = breadcrumbs,
                                    subtitle = if (depth == 0) {
                                        tr("通栏横跨侧栏与正文 · 无垂直断口", "Spans rail and content seamlessly", "Cruza barra lateral y contenido")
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
                                    controlsStyle = controlsStyle,
                                    trafficLightOrder = trafficOrder,
                                    labels = labels,
                                    actions = {
                                        MochiDesktopTopBarIconButton(
                                            icon = refreshVec,
                                            contentDescription = tr("同步配置", "Sync config", "Sincronizar"),
                                            onClick = { tooltipCount++ },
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
                                )
                            },
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                                    .clip(MochiTheme.shapes.large)
                                    .background(MochiDefaults.groupedContainer())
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
                                                "当前层级深度：$depth / ${subLevels.size}（深达 2 级以上时左侧自动浮现一键回根页按钮）",
                                                "Hierarchy depth: $depth / ${subLevels.size} (Home reset appears at depth ≥ 2)",
                                                "Profundidad: $depth / ${subLevels.size} (Botón de inicio aparece en nivel ≥ 2)",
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
                        "点击「进入下一级子页」或顶栏面包屑观察返回键浮现、回到根页键与 MochiBlurText 标题过渡；鼠标悬停各图标可查看提示气泡。",
                        "Drill deeper or click breadcrumbs to inspect smooth back/root buttons and MochiBlurText transitions; hover icons for tooltips.",
                        "Explora niveles o haz clic en las migas de pan para ver las transiciones suaves y las descripciones emergentes.",
                    ),
                )
            }
        }

        // 面板 2：顶栏控制项 + 三种主题红绿灯配色同屏对比
        panel("controls-and-traffic-lights") {
            DemoSettingsSection(tr("顶栏控制与状态", "Top Bar Controls", "Controles de barra")) {
                Toggles(tr("控制样式", "Controls", "Estilo"), ControlsStyleOptions, controlsStyle) { controlsStyle = it }
                if (controlsStyle == MochiWindowControlsStyle.TrafficLights) {
                    Toggles(tr("圆点顺序", "Dot order", "Orden"), TrafficLightOrderOptions, trafficOrder) { trafficOrder = it }
                }
                MochiListRow(
                    title = tr("模拟窗口聚焦态", "Window focused", "Ventana activa"),
                    subtitle = tr("失焦时圆点与标题自动退为柔和灰阶", "Dims dots and title when unfocused", "Atenúa puntos y título sin foco"),
                    trailing = { MochiSwitch(simulatedActive, { simulatedActive = it }) },
                )
            }

            DemoSection(
                title = tr("红绿灯三种主题配色", "Three Theme Traffic-Light Palettes", "Tres paletas de semáforo"),
                footer = tr(
                    "Mochi 主题从当前莫奈种子色派生协调三色并保持红/黄/绿语义区分；iOS 与 Nothing 主题自动采用标准红黄绿。将鼠标移入任意一组即可同时浮现 × − + 符号。",
                    "Mochi derives harmonious Monet hues while preserving red/amber/green semantics; iOS and Nothing use classic red/yellow/green. Hover any group to reveal symbols.",
                    "Mochi deriva tonos Monet armónicos; iOS y Nothing usan rojo/amarillo/verde clásicos. Pasa el cursor para ver los símbolos.",
                ),
            ) {
                TrafficLightPalettePreviewRow(
                    name = tr("Mochi 莫奈派生", "Mochi Monet", "Mochi Monet"),
                    caption = tr("随主题种子色动态调和，关闭键贴最外侧", "Seed-harmonized palette, outer close dot", "Armonizado con el color semilla"),
                    containerColor = MochiDefaults.groupedContainer(),
                    contentColor = MochiTheme.colorScheme.onSurface,
                ) {
                    MochiWindowTrafficLights(
                        onClose = {},
                        onMinimize = {},
                        onToggleMaximize = {},
                        order = trafficOrder,
                        colors = MochiWindowTitleBarDefaults.monetTrafficLightColors(),
                        labels = labels,
                    )
                }

                val isDark = MochiTheme.colorScheme.isDark
                val iosScheme = iosColorScheme(isDark)
                CompositionLocalProvider(LocalMochiControlPalette provides iosControlPalette(isDark)) {
                    MochiTheme(colors = iosScheme, systemBarAppearance = false) {
                        TrafficLightPalettePreviewRow(
                            name = tr("iOS 标准红黄绿", "iOS Standard", "Estándar iOS"),
                            caption = "#FF5F57 · #FEBC2E · #28C840",
                            containerColor = MochiDefaults.groupedContainer(),
                            contentColor = MochiTheme.colorScheme.onSurface,
                        ) {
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
                }

                val nothingScheme = nothingColorScheme(true)
                CompositionLocalProvider(LocalMochiControlPalette provides nothingControlPalette(true)) {
                    MochiTheme(colors = nothingScheme, systemBarAppearance = false) {
                        TrafficLightPalettePreviewRow(
                            name = tr("Nothing 高对比表面", "Nothing Monochrome", "Nothing monocromo"),
                            caption = tr(
                                "深色纯黑栏底自动配标准三色圆点",
                                "High-contrast dark surface with classic dots",
                                "Superficie oscura con puntos clásicos",
                            ),
                            containerColor = MochiDefaults.groupedContainer(),
                            contentColor = MochiTheme.colorScheme.onSurface,
                        ) {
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
                }
            }
        }

        // 面板 3：通用桌面悬浮提示 MochiWindowTooltip 交互演示
        panel("window-tooltip-demo") {
            DemoSection(
                title = tr("通用桌面悬浮提示（MochiWindowTooltip）", "Universal Desktop Tooltip", "Descripción emergente de escritorio"),
                footer = tr(
                    "任意 MochiIconButton 与栏按钮均可挂载：首次悬停 420ms 弹出，600ms 内滑过相邻按钮 80ms 热切换；开启液态玻璃主题时气泡自动切换为折射玻璃材质。",
                    "Wraps any MochiIconButton or bar button: 420ms initial delay, 80ms warm switch across siblings, and automatic liquid-glass refraction when enabled.",
                    "Compatible con cualquier botón: 420 ms inicial, 80 ms entre botones vecinos y vidrio líquido automático.",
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
                        text = tr("默认自适应定位（420ms 首显）", "Auto placement (420ms)", "Posición automática (420 ms)"),
                    ) {
                        MochiIconButton(onClick = { tooltipCount++ }) {
                            Glyph(DemoIcons.SEARCH, MochiTheme.colorScheme.onSurface)
                        }
                    }
                    MochiWindowTooltip(
                        text = tr("显式上方弹出（Above）", "Explicit Above placement", "Arriba del botón"),
                        placement = MochiWindowTooltipPlacement.Above,
                    ) {
                        MochiBarIconButton(onClick = { tooltipCount++ }) {
                            Glyph(DemoIcons.STAR, MochiTheme.colorScheme.primary)
                        }
                    }
                    MochiWindowTooltip(
                        text = tr("快速响应（120ms 延迟）", "Fast 120ms delay", "Respuesta rápida (120 ms)"),
                        delayMillis = 120L,
                    ) {
                        MochiBarIconButton(onClick = { tooltipCount++ }) {
                            Glyph(DemoIcons.BELL, MochiTheme.colorScheme.onSurface)
                        }
                    }
                    MochiWindowTooltip(
                        text = tr(
                            "点击按钮立即收起提示（已点 $tooltipCount 次）",
                            "Dismisses on click ($tooltipCount taps)",
                            "Se cierra al pulsar ($tooltipCount)",
                        ),
                    ) {
                        MochiIconButton(onClick = { tooltipCount++ }) {
                            Glyph(DemoIcons.FLAME, MochiTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }

        // 面板 4：窗口外壳能力与跨平台行为说明
        panel("window-shell-behaviors") {
            val nativeSupported = isMochiNativeWindowsFrameSupported
            DemoSection(
                title = tr("窗口外壳与原生行为（MochiDesktopWindow）", "Window Shell & Native Frame", "Marco nativo y comportamiento"),
                footer = tr(
                    "消费方仅需一行 MochiDesktopWindow { ... } 即可完整接入，无需复制任何 JNA 或手势桥接代码。",
                    "Apps integrate with a single MochiDesktopWindow { ... } call without copying any JNA or gesture boilerplate.",
                    "Integración en una sola línea con MochiDesktopWindow { ... } sin copiar código nativo.",
                ),
            ) {
                MochiListRow(
                    title = tr("当前窗口桥接", "Active frame bridge", "Puente de ventana actual"),
                    subtitle = if (nativeSupported) {
                        tr(
                            "Windows 64 位原生 WS_OVERLAPPEDWINDOW + DWM",
                            "Windows 64-bit native WS_OVERLAPPEDWINDOW + DWM",
                            "Windows 64 bits nativo WS_OVERLAPPEDWINDOW + DWM",
                        )
                    } else {
                        tr(
                            "跨平台 Compose 拖拽、贴边停靠与边缘缩放回退",
                            "Cross-platform Compose drag, edge dock & resize fallback",
                            "Arrastre, acoplamiento y redimensionado multiplataforma",
                        )
                    },
                )
                MochiListRow(
                    title = tr("系统动画与分屏贴靠", "System animations & Aero Snap", "Animaciones del sistema y Snap"),
                    subtitle = tr(
                        "保留打开、最小化、最大化、还原与关闭动画，支持拖向屏幕边缘分屏与 Win+方向键",
                        "Preserves open/minimize/maximize/close transitions, edge snap, and Win+Arrow shortcuts",
                        "Conserva animaciones del sistema, acoplamiento en bordes y atajos Win+Flechas",
                    ),
                )
                MochiListRow(
                    title = tr("工作区顶边防越界", "Work-area top clamping", "Límite superior del área de trabajo"),
                    subtitle = tr(
                        "多屏与高分屏缩放下向上拖动永不越出显示器工作区顶边，标题栏始终可抓回",
                        "Clamps top edge to monitor rcWork.top across multi-DPI displays so the bar stays reachable",
                        "Impide arrastrar la barra por encima del área útil del monitor en cualquier escala DPI",
                    ),
                )
                MochiListRow(
                    title = tr("遮罩同步压暗与全局返回", "Unified modal dimming & global back", "Oscurecimiento modal y retroceso global"),
                    subtitle = tr(
                        "弹窗期间顶栏与正文同步压暗且红绿灯保持可点；支持鼠标后退侧键与 Alt+← 返回",
                        "Dims top bar and content together while keeping traffic lights clickable; supports mouse Back & Alt+Left",
                        "Oscurece barra y contenido juntos manteniendo activo el semáforo; soporta botón lateral y Alt+←",
                    ),
                )
            }
        }
    }
}

@Composable
private fun TrafficLightPalettePreviewRow(
    name: String,
    caption: String,
    containerColor: Color,
    contentColor: Color,
    controls: @Composable () -> Unit,
) {
    MochiSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp),
        shape = MochiRoundedRectangle(14.dp),
        color = containerColor,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = name, style = MochiTheme.textStyles.subhead, color = contentColor)
                Text(text = caption, style = MochiTheme.textStyles.labelSmall, color = contentColor.copy(alpha = 0.65f))
            }
            Spacer(Modifier.width(12.dp))
            controls()
        }
    }
}
