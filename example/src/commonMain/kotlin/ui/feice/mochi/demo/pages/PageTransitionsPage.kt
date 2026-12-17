// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiDefaults

internal const val PageTransitionsRoutePrefix = "page-transitions/"

/** 页面切换动画全预设独立演示页（Android 与桌面端共用） */
@Composable
fun PageTransitionsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    var slowMotion by rememberSaveable { mutableStateOf(false) }
    val targetScale = if (slowMotion) 3f else 1f
    val platformDefault = MochiPageTransition.PlatformDefault

    SideEffect {
        nav?.durationScale = targetScale
    }
    DisposableEffect(nav) {
        onDispose {
            if (nav != null && nav.backStack.none { it == "page-transitions" || it.startsWith(PageTransitionsRoutePrefix) }) {
                nav.durationScale = 1f
            }
        }
    }

    DemoPanelsPage(entry, modifier) {
        panel(key = "speed") {
            MochiListSection(
                header = tr("观察速度", "Playback speed", "Velocidad de inspección"),
                footer = tr(
                    "开启后当前页所有预设的打开与返回均放慢为 3 倍时长，支持中途随时手势返回或反向打断。",
                    "Slows down opening and returning transitions by 3x on this page.",
                    "Ralentiza 3x las transiciones al abrir y volver en esta página.",
                ),
            ) {
                MochiListRow(
                    title = tr("放慢 3 倍", "3x slow motion", "Cámara lenta 3x"),
                    subtitle = if (slowMotion) {
                        tr("当前倍率 3.0x", "Current scale 3.0x", "Escala actual 3.0x")
                    } else {
                        tr("当前倍率 1.0x（标准速度）", "Current scale 1.0x (standard)", "Escala actual 1.0x (normal)")
                    },
                    onClick = {
                        val next = !slowMotion
                        slowMotion = next
                        nav?.durationScale = if (next) 3f else 1f
                    },
                    toggleableState = ToggleableState(slowMotion),
                    role = Role.Switch,
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        val tile = if (slowMotion) Tone.Primary.tile() else Tone.Neutral.tile()
                        AppIcon(DemoIcons.PICKER, tile, MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
                    },
                    trailing = {
                        MochiSwitch(checked = slowMotion, onCheckedChange = null)
                    },
                )
            }
        }

        panel(key = "desktop") {
            MochiListSection(
                header = tr("桌面规范", "Desktop", "Escritorio"),
                footer = tr(
                    "全屏保持直角贴窗口，顶栏静止不动，正文自顶栏下沿由上往下进入、返回时对称向上收起，底层窗口不缩放。",
                    "Keeps square window corners without scaling the underlying window.",
                    "Mantiene esquinas rectas sin escalar la ventana inferior.",
                ),
            ) {
                PresetRow(
                    spec = presetDemoSpec(MochiPageTransition.DesktopVertical),
                    platformDefault = platformDefault,
                    onClick = {
                        nav?.push("$PageTransitionsRoutePrefix${MochiPageTransition.DesktopVertical.name}", MochiPageTransition.DesktopVertical)
                    },
                )
            }
        }

        panel(key = "ios") {
            MochiListSection(
                header = tr("iOS 规范", "iOS", "iOS"),
            ) {
                listOf(
                    MochiPageTransition.IosPush,
                    MochiPageTransition.IosModal,
                    MochiPageTransition.IosCover,
                ).forEach { preset ->
                    val spec = presetDemoSpec(preset)
                    PresetRow(
                        spec = spec,
                        platformDefault = platformDefault,
                        onClick = { nav?.push("$PageTransitionsRoutePrefix${preset.name}", preset) },
                    )
                }
            }
            val zoomSpec = presetDemoSpec(MochiPageTransition.IosZoom)
            val sourceKey = "page-transitions.source.ios-zoom"
            MochiListCard(
                modifier = Modifier.mochiNavSource(
                    key = sourceKey,
                    cornerRadius = MochiListDefaults.SectionCorner,
                    color = MochiDefaults.groupedContainer(),
                ),
            ) {
                PresetRow(
                    spec = zoomSpec,
                    platformDefault = platformDefault,
                    onClick = {
                        nav?.push(
                            route = "$PageTransitionsRoutePrefix${MochiPageTransition.IosZoom.name}",
                            transition = MochiPageTransition.IosZoom,
                            from = sourceKey,
                        )
                    },
                )
            }
        }

        panel(key = "material3") {
            MochiListSection(
                header = tr("Material 3 规范", "Material 3", "Material 3"),
            ) {
                listOf(
                    MochiPageTransition.MaterialSharedAxisX,
                    MochiPageTransition.MaterialSharedAxisY,
                    MochiPageTransition.MaterialSharedAxisZ,
                    MochiPageTransition.MaterialFadeThrough,
                    MochiPageTransition.MaterialFade,
                ).forEach { preset ->
                    val spec = presetDemoSpec(preset)
                    PresetRow(
                        spec = spec,
                        platformDefault = platformDefault,
                        onClick = { nav?.push("$PageTransitionsRoutePrefix${preset.name}", preset) },
                    )
                }
            }
            val containerSpec = presetDemoSpec(MochiPageTransition.MaterialContainerTransform)
            val sourceKey = "page-transitions.source.m3-container"
            MochiListCard(
                modifier = Modifier.mochiNavSource(
                    key = sourceKey,
                    cornerRadius = MochiListDefaults.SectionCorner,
                    color = MochiDefaults.groupedContainer(),
                ),
            ) {
                PresetRow(
                    spec = containerSpec,
                    platformDefault = platformDefault,
                    onClick = {
                        nav?.push(
                            route = "$PageTransitionsRoutePrefix${MochiPageTransition.MaterialContainerTransform.name}",
                            transition = MochiPageTransition.MaterialContainerTransform,
                            from = sourceKey,
                        )
                    },
                )
            }
        }
    }
}

/** 各转场预设打开的真实详情子页面 */
@Composable
fun PageTransitionDetailPage(presetKey: String, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val preset = MochiPageTransition.entries.firstOrNull { it.name.equals(presetKey, ignoreCase = true) }
        ?: MochiPageTransition.PlatformDefault
    val spec = presetDemoSpec(preset)
    val neutralTile = Tone.Neutral.tile()
    val primaryTile = spec.tone.tile()
    val scaleLabel = if ((nav?.durationScale ?: 1f) > 1.5f) {
        tr("3.0x 慢放", "3.0x slow", "3.0x lento")
    } else {
        tr("1.0x 标准", "1.0x normal", "1.0x normal")
    }

    MochiLazyCompactTitleScaffold(
        title = spec.detailPageTitle,
        modifier = modifier,
        navigationIcon = { MochiBackButton(history = ::routeTitle) },
    ) {
        demoItem(key = "records") {
            MochiListSection(
                header = spec.recordSectionHeader,
            ) {
                spec.records.forEachIndexed { idx, pair ->
                    MochiListRow(
                        title = pair.first,
                        value = pair.second,
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            val tile = if (idx == 0) primaryTile else neutralTile
                            val icon = if (idx == 0) spec.icon else DemoIcons.NOTE
                            AppIcon(icon, tile, MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
                        },
                    )
                }
            }
        }

        demoItem(key = "motion") {
            MochiListSection(
                header = tr("当前转场参数", "Active transition", "Transición activa"),
                footer = spec.motionDescription,
            ) {
                MochiListRow(
                    title = tr("预设枚举", "Preset", "Preajuste"),
                    value = preset.name,
                )
                MochiListRow(
                    title = tr("动画倍率", "Speed scale", "Escala de velocidad"),
                    value = scaleLabel,
                )
                MochiListRow(
                    title = tr("返回上一页", "Back to presets", "Volver a la lista"),
                    chevron = true,
                    onClick = { nav?.pop() },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        AppIcon(DemoIcons.PUSH, primaryTile, MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
                    },
                )
            }
        }
    }
}

internal fun pageTransitionRouteTitle(presetKey: String): String {
    val preset = MochiPageTransition.entries.firstOrNull { it.name.equals(presetKey, ignoreCase = true) }
        ?: return presetKey
    return presetDemoSpec(preset).detailPageTitle
}

@Composable
private fun PresetRow(spec: PresetDemoSpec, platformDefault: MochiPageTransition, onClick: () -> Unit) {
    val defaultBadge = if (spec.preset == platformDefault) {
        tr("默认", "Default", "Predet.")
    } else {
        null
    }
    MochiListRow(
        title = spec.rowTitle,
        subtitle = spec.rowSubtitle,
        value = defaultBadge,
        chevron = true,
        onClick = onClick,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = {
            AppIcon(spec.icon, spec.tone.tile(), MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
        },
    )
}

@Immutable
private class PresetDemoSpec(
    val preset: MochiPageTransition,
    val rowTitle: String,
    val rowSubtitle: String,
    val icon: DemoIcon,
    val tone: Tone,
    val detailPageTitle: String,
    val recordSectionHeader: String,
    val records: List<Pair<String, String>>,
    val motionDescription: String,
)

private fun presetDemoSpec(preset: MochiPageTransition): PresetDemoSpec = when (preset) {
    MochiPageTransition.DesktopVertical -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("纵向推入（DesktopVertical）", "Vertical push (DesktopVertical)", "Empuje vertical (DesktopVertical)"),
        rowSubtitle = tr("正文自顶栏下沿向下进入，直角贴窗且不缩放底层", "Enters top-to-bottom with square window corners", "Entra de arriba abajo con esquinas rectas"),
        icon = DemoIcons.DESKTOP,
        tone = Tone.Primary,
        detailPageTitle = tr("桌面构建产物", "Desktop build artifact", "Artefacto de escritorio"),
        recordSectionHeader = tr("安装包校验", "Package verification", "Verificación del paquete"),
        records = listOf(
            tr("分发文件", "Package", "Paquete") to "mochi-desktop-1.4.0-x64.msi",
            tr("镜像体积", "Bundle size", "Tamaño") to "42.8 MB",
            tr("签名状态", "Signature", "Firma") to tr("SHA-256 已验证", "SHA-256 verified", "SHA-256 verificado"),
        ),
        motionDescription = tr(
            "桌面端默认转场：新页自顶栏下方顺滑展开，返回时对称向上收起。",
            "Desktop default transition entering top-to-bottom below the top bar.",
            "Transición predeterminada en escritorio de arriba hacia abajo.",
        ),
    )

    MochiPageTransition.IosPush -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("横向侧推（IosPush）", "Horizontal push (IosPush)", "Empuje horizontal (IosPush)"),
        rowSubtitle = tr("尾端全幅推入，底层页 30% 视差退让并压暗", "Full-width horizontal slide with 30% parallax", "Deslizamiento horizontal con paralaje del 30%"),
        icon = DemoIcons.WIFI,
        tone = Tone.Primary,
        detailPageTitle = tr("无线局域网详情", "Wi-Fi network", "Red inalámbrica"),
        recordSectionHeader = tr("连接参数", "Connection info", "Datos de conexión"),
        records = listOf(
            tr("频段信道", "Band and channel", "Banda y canal") to "5 GHz (149)",
            tr("协商速率", "Link speed", "Velocidad") to "1,200 Mbps",
            tr("局域网地址", "IPv4 address", "Dirección IPv4") to "192.168.10.48",
        ),
        motionDescription = tr(
            "Android 端默认转场：支持共享顶栏控件原位变形与全屏右滑返回。",
            "Android default transition with parallax recession and shared top bar morphing.",
            "Transición predeterminada en Android con paralaje y barra compartida.",
        ),
    )

    MochiPageTransition.IosModal -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("底部模态面板（IosModal）", "Modal sheet (IosModal)", "Hoja modal (IosModal)"),
        rowSubtitle = tr("顶部圆角面板自底边升起，底层页退缩至 0.94x", "Rounded modal rises while parent recedes to 0.94x", "Hoja redondeada sube y el fondo retrocede a 0.94x"),
        icon = DemoIcons.FOLDER,
        tone = Tone.Secondary,
        detailPageTitle = tr("新建备份快照", "New backup snapshot", "Nueva instantánea"),
        recordSectionHeader = tr("快照计划", "Snapshot plan", "Plan de copia"),
        records = listOf(
            tr("目标存储卷", "Target volume", "Volumen") to "NVMe-Workspace-02",
            tr("预计增量", "Incremental size", "Tamaño incremental") to "1.84 GB",
            tr("保留策略", "Retention", "Retención") to tr("最近 14 份快照", "Last 14 snapshots", "Últimas 14 copias"),
        ),
        motionDescription = tr(
            "自底部升起并保留顶部层叠边，支持在未消费区域向下拖动跟手收起。",
            "Rises from the bottom with a stacked parent edge and supports downward swipe to dismiss.",
            "Sube desde abajo mostrando el borde superior y permite deslizar hacia abajo para cerrar.",
        ),
    )

    MochiPageTransition.IosCover -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("全屏覆盖升起（IosCover）", "Full-screen cover (IosCover)", "Cubierta completa (IosCover)"),
        rowSubtitle = tr("不透明全屏页自底边垂直升起，底层原位渐暗", "Opaque full-screen page rises from the bottom", "Página opaca sube desde el borde inferior"),
        icon = DemoIcons.LOG_VIEW,
        tone = Tone.Secondary,
        detailPageTitle = tr("构建守护进程日志", "Build daemon log", "Registro del demonio"),
        recordSectionHeader = tr("会话指标", "Session metrics", "Métricas de sesión"),
        records = listOf(
            tr("工作进程", "Worker PID", "Proceso") to "PID 18420 (JBR 21)",
            tr("常驻内存", "Resident memory", "Memoria residente") to "312 MB",
            tr("缓存状态", "Cache status", "Estado de caché") to tr("增量编译已就绪", "Incremental warm", "Incremental listo"),
        ),
        motionDescription = tr(
            "整页不透明自底部覆盖整个窗口，底层页面保持 1.0x 原位静止，返回时垂直下落退出。",
            "Covers the entire host from bottom to top without scaling the underlying page.",
            "Cubre toda la ventana de abajo arriba sin escalar la página inferior.",
        ),
    )

    MochiPageTransition.IosZoom -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("卡片缩放展开（IosZoom）", "Card zoom (IosZoom)", "Zoom desde tarjeta (IosZoom)"),
        rowSubtitle = tr("对齐 iOS 18 .zoom，当前卡片连续变形放大为整页", "Morphs this source card into the destination page", "Expande esta tarjeta hasta ocupar toda la página"),
        icon = DemoIcons.VOLUME_HIGH,
        tone = Tone.Tertiary,
        detailPageTitle = tr("空间音频校准", "Spatial audio calibration", "Calibración de audio"),
        recordSectionHeader = tr("声学管线", "Acoustic pipeline", "Canal acústico"),
        records = listOf(
            tr("输出采样率", "Sample rate", "Muestreo") to "48 kHz / 24-bit",
            tr("声道拓扑", "Channel layout", "Canales") to tr("双耳渲染（HRTF）", "Binaural HRTF", "HRTF binaural"),
            tr("追踪时延", "Tracking latency", "Latencia") to "4.2 ms",
        ),
        motionDescription = tr(
            "配合 mochiNavSource 将当前行所在卡片沿 G2 连续曲率轮廓放大为整页，返回时缩回卡片。",
            "Expands the registered mochiNavSource card using G2 continuous corners and shrinks back on pop.",
            "Expande la tarjeta origen con esquinas continuas G2 y vuelve a ella al regresar.",
        ),
    )

    MochiPageTransition.MaterialSharedAxisX -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("水平共享轴（MaterialSharedAxisX）", "Shared axis X (MaterialSharedAxisX)", "Eje compartido X (MaterialSharedAxisX)"),
        rowSubtitle = tr("旧页向左位移 30dp 淡出，新页自右侧 +30dp 滑入", "Outgoing shifts -30dp out while incoming slides from +30dp", "Sale desplazándose -30dp y entra desde +30dp"),
        icon = DemoIcons.SEGMENTED,
        tone = Tone.Primary,
        detailPageTitle = tr("索引同步步骤", "Index sync step", "Sincronización de índice"),
        recordSectionHeader = tr("同步队列", "Sync queue", "Cola de sincronización"),
        records = listOf(
            tr("待合并索引", "Pending entries", "Entradas pendientes") to "1,420",
            tr("分块校验", "Chunk checksum", "Verificación") to "BLAKE3-256",
            tr("预计耗时", "Estimated time", "Tiempo estimado") to "0.8 s",
        ),
        motionDescription = tr(
            "适用于横向平级流程步骤切换，新旧页面沿水平轴错峰淡出与淡入。",
            "Horizontal shared-axis motion for sequential or peer workflow steps.",
            "Movimiento en eje horizontal compartido para pasos secuenciales.",
        ),
    )

    MochiPageTransition.MaterialSharedAxisY -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("垂直共享轴（MaterialSharedAxisY）", "Shared axis Y (MaterialSharedAxisY)", "Eje compartido Y (MaterialSharedAxisY)"),
        rowSubtitle = tr("旧页向上位移 30dp 淡出，新页自下方 +30dp 滑入", "Outgoing shifts upward -30dp while incoming rises from +30dp", "Sale hacia arriba -30dp y entra desde +30dp"),
        icon = DemoIcons.BOUNCE,
        tone = Tone.Primary,
        detailPageTitle = tr("存储卷健康度", "Storage volume health", "Salud del volumen"),
        recordSectionHeader = tr("介质遥测", "Drive telemetry", "Telemetría del disco"),
        records = listOf(
            tr("顺序读取", "Sequential read", "Lectura secuencial") to "3,480 MB/s",
            tr("工作温度", "Temperature", "Temperatura") to "38 °C",
            tr("剩余寿命", "Remaining life", "Vida restante") to "99%",
        ),
        motionDescription = tr(
            "新旧页面沿垂直共享轴执行 30dp 紧凑位移与错峰透明度交接。",
            "Vertical shared-axis motion with 30dp displacement and staged opacity.",
            "Movimiento en eje vertical compartido con desplazamiento de 30dp.",
        ),
    )

    MochiPageTransition.MaterialSharedAxisZ -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("纵深共享轴（MaterialSharedAxisZ）", "Shared axis Z (MaterialSharedAxisZ)", "Eje compartido Z (MaterialSharedAxisZ)"),
        rowSubtitle = tr("旧页放大至 1.08x 淡出，新页自 0.88x 放大至 1.0x", "Outgoing scales to 1.08x out while incoming grows from 0.88x", "Sale escalando a 1.08x y entra desde 0.88x"),
        icon = DemoIcons.TRANSITION,
        tone = Tone.Primary,
        detailPageTitle = tr("图层合成树分析", "Layer tree inspection", "Árbol de capas"),
        recordSectionHeader = tr("渲染管线统计", "Render pipeline stats", "Estadísticas de renderizado"),
        records = listOf(
            tr("图形接口", "Graphics API", "API gráfica") to "Skia Direct3D / Vulkan",
            tr("离屏合成层", "Offscreen layers", "Capas fuera de pantalla") to "2",
            tr("单帧绘制提交", "Draw calls", "Llamadas de dibujo") to "34",
        ),
        motionDescription = tr(
            "适用于父子层级纵深推进，推入时沿 Z 轴向前深入，返回时向后收拢。",
            "Depth shared-axis transition advancing along the Z axis on push and receding on pop.",
            "Transición de profundidad en el eje Z para navegación jerárquica.",
        ),
    )

    MochiPageTransition.MaterialFadeThrough -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("淡入穿透（MaterialFadeThrough）", "Fade through (MaterialFadeThrough)", "Fundido cruzado (MaterialFadeThrough)"),
        rowSubtitle = tr("旧页前 35% 原位淡出让位，新页自 0.92x 舒展显出", "Outgoing fades out in first 35% before incoming scales from 0.92x", "Sale en el primer 35% antes de expandir desde 0.92x"),
        icon = DemoIcons.CHART,
        tone = Tone.Secondary,
        detailPageTitle = tr("帧耗时采样报告", "Frame timing report", "Informe de fotogramas"),
        recordSectionHeader = tr("采样窗口（120Hz）", "Sampling window (120Hz)", "Ventana de muestreo (120Hz)"),
        records = listOf(
            tr("中位帧耗时", "Median frame time", "Mediana") to "2.9 ms",
            tr("P99 帧耗时", "P99 frame time", "P99") to "6.4 ms",
            tr("丢帧计数", "Jank frames", "Fotogramas perdidos") to "0",
        ),
        motionDescription = tr(
            "适用于无强空间方向关联的目标切换，先净空旧画面再舒展新画面，避免双页混叠发灰。",
            "Clears outgoing content before expanding incoming content from 0.92x without muddy overlap.",
            "Desvanece la vista anterior antes de expandir la nueva desde 0.92x.",
        ),
    )

    MochiPageTransition.MaterialFade -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("纯净淡入淡出（MaterialFade）", "Fade (MaterialFade)", "Fundido (MaterialFade)"),
        rowSubtitle = tr("底层原位静止，顶层以短周期临界阻尼弹簧平滑显隐", "Stationary base with critically damped top opacity fade", "Base fija con fundido suave en la capa superior"),
        icon = DemoIcons.KEYBOARD,
        tone = Tone.Secondary,
        detailPageTitle = tr("键盘快捷键方案", "Keyboard shortcut map", "Mapa de atajos"),
        recordSectionHeader = tr("导航键位", "Navigation bindings", "Atajos de navegación"),
        records = listOf(
            tr("返回上一页", "Navigate back", "Volver atrás") to "Alt + Left",
            tr("全局目录搜索", "Global search", "Búsqueda global") to "Ctrl + K",
            tr("关闭当前弹层", "Dismiss overlay", "Cerrar superposición") to "Esc",
        ),
        motionDescription = tr(
            "不附加位移或缩放，仅用临界阻尼弹簧控制透明度，适合轻量附属页或状态对照页。",
            "Pure opacity transition without translation or scaling.",
            "Transición pura de opacidad sin desplazamiento ni escala.",
        ),
    )

    MochiPageTransition.MaterialContainerTransform -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("容器变换（MaterialContainerTransform）", "Container transform (MaterialContainerTransform)", "Transformación de contenedor"),
        rowSubtitle = tr("当前卡片以零回弹临界阻尼曲线展开为整页", "Critically damped zero-bounce morph from this source card", "Expansión sin rebote desde esta tarjeta origen"),
        icon = DemoIcons.CUSTOM_CONTROLS,
        tone = Tone.Tertiary,
        detailPageTitle = tr("离线资源清单", "Offline asset manifest", "Manifiesto de recursos"),
        recordSectionHeader = tr("本地缓存包", "Cached bundles", "Paquetes en caché"),
        records = listOf(
            tr("图标矢量集", "Vector icon pack", "Paquete de iconos") to "Lucide 1,540 glyphs",
            tr("字体子集", "Font subset", "Subconjunto tipográfico") to "11.2 MB",
            tr("清单版本", "Manifest revision", "Revisión") to "rev-2026.12",
        ),
        motionDescription = tr(
            "Material 3 容器变换：与 mochiNavSource 结合，采用无回弹临界阻尼弹簧在卡片与全屏页间连续变形。",
            "Material 3 container transform morphing smoothly with zero overshoot from the source card.",
            "Transformación de contenedor Material 3 sin sobreimpulso desde la tarjeta origen.",
        ),
    )
}
