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
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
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
        panel(key = "speed-and-desktop") {
            MochiListSection(
                header = tr("观察速度", "Playback speed", "Velocidad"),
                footer = tr(
                    "开启后本页所有转场的打开与返回均放慢 3 倍，过渡中途可随时返回打断。",
                    "Slows down opening and returning transitions by 3x on this page.",
                    "Ralentiza 3x las transiciones al abrir y volver en esta página.",
                ),
            ) {
                MochiListRow(
                    title = tr("放慢 3 倍", "3x slow motion", "Cámara lenta 3x"),
                    onClick = {
                        val next = !slowMotion
                        slowMotion = next
                        nav?.durationScale = if (next) 3f else 1f
                    },
                    toggleableState = ToggleableState(slowMotion),
                    role = Role.Switch,
                    trailing = {
                        MochiSwitch(checked = slowMotion, onCheckedChange = null)
                    },
                )
            }

            MochiListSection(
                header = tr("桌面转场", "Desktop", "Escritorio"),
            ) {
                PresetRow(
                    spec = presetDemoSpec(MochiPageTransition.DesktopVertical),
                    platformDefault = platformDefault,
                    onClick = {
                        nav?.push(
                            "$PageTransitionsRoutePrefix${MochiPageTransition.DesktopVertical.name}",
                            MochiPageTransition.DesktopVertical,
                        )
                    },
                )
            }
        }

        panel(key = "card-morph") {
            DemoSection(
                title = tr("从卡片展开", "Expand from card", "Expandir desde tarjeta"),
                footer = tr(
                    "点击卡片直接展开为详情页，返回时缩回原卡片位置。",
                    "Tap a card to expand it into the detail page and shrink back on return.",
                    "Toca una tarjeta para expandirla y volver a su posición al regresar.",
                ),
                container = false,
            ) {
                val zoomSpec = presetDemoSpec(MochiPageTransition.IosZoom)
                val zoomSourceKey = "page-transitions.source.ios-zoom"
                MochiListCard(
                    modifier = Modifier.mochiNavSource(
                        key = zoomSourceKey,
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
                                from = zoomSourceKey,
                            )
                        },
                    )
                }

                val containerSpec = presetDemoSpec(MochiPageTransition.MaterialContainerTransform)
                val containerSourceKey = "page-transitions.source.m3-container"
                MochiListCard(
                    modifier = Modifier.mochiNavSource(
                        key = containerSourceKey,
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
                                from = containerSourceKey,
                            )
                        },
                    )
                }
            }
        }

        panel(key = "ios") {
            MochiListSection(
                header = tr("iOS 转场", "iOS", "iOS"),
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
        }

        panel(key = "material3") {
            MochiListSection(
                header = tr("Material 3 转场", "Material 3", "Material 3"),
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
                spec.records.forEach { pair ->
                    MochiListRow(
                        title = pair.first,
                        value = pair.second,
                    )
                }
            }
        }

        demoItem(key = "motion") {
            MochiListSection(
                header = tr("当前转场参数", "Active transition", "Transición activa"),
            ) {
                MochiListRow(
                    title = tr("预设枚举", "Preset", "Preajuste"),
                    value = preset.name,
                )
                MochiListRow(
                    title = tr("几何特征", "Geometry", "Geometría"),
                    subtitle = spec.geometryParameter,
                )
                MochiListRow(
                    title = tr("弹簧规格", "Spring token", "Resorte"),
                    subtitle = spec.springParameter,
                )
                MochiListRow(
                    title = tr("动画倍率", "Speed scale", "Escala"),
                    value = scaleLabel,
                )
                MochiListRow(
                    title = tr("返回上一页", "Back to presets", "Volver a la lista"),
                    chevron = true,
                    onClick = { nav?.pop() },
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
    )
}

@Immutable
private class PresetDemoSpec(
    val preset: MochiPageTransition,
    val rowTitle: String,
    val rowSubtitle: String,
    val detailPageTitle: String,
    val recordSectionHeader: String,
    val records: List<Pair<String, String>>,
    val geometryParameter: String,
    val springParameter: String,
)

private fun presetDemoSpec(preset: MochiPageTransition): PresetDemoSpec = when (preset) {
    MochiPageTransition.DesktopVertical -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("纵向共享轴", "Vertical shared axis", "Eje compartido vertical"),
        rowSubtitle = tr(
            "旧页先向下微移淡出净空，新页随后从上方下落显出，顶栏保持静止",
            "Outgoing page clears downward before the new page drops in below a stationary bar",
            "La vista actual baja al salir y la nueva cae en su lugar con barra fija",
        ),
        detailPageTitle = tr("桌面构建产物", "Desktop build artifact", "Artefacto de escritorio"),
        recordSectionHeader = tr("安装包校验", "Package verification", "Verificación del paquete"),
        records = listOf(
            tr("分发文件", "Package", "Paquete") to "mochi-desktop-1.4.0-x64.msi",
            tr("镜像体积", "Bundle size", "Tamaño") to "42.8 MB",
            tr("签名状态", "Signature", "Firma") to tr("SHA-256 已验证", "SHA-256 verified", "SHA-256 verificado"),
        ),
        geometryParameter = tr("纵向 ±24dp 错峰交替，0px 直角", "Vertical ±24dp staggered, 0px corners", "Vertical ±24dp, 0px"),
        springParameter = "MochiMotionTokens.Page",
    )

    MochiPageTransition.IosPush -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("横向侧推", "Horizontal push", "Empuje horizontal"),
        rowSubtitle = tr(
            "新页从右侧全幅推入，旧页向左退让并微微压暗",
            "Pushes in from the trailing edge while the previous page recedes",
            "Entra desde el borde derecho mientras la anterior retrocede",
        ),
        detailPageTitle = tr("无线局域网详情", "Wi-Fi network", "Red inalámbrica"),
        recordSectionHeader = tr("连接参数", "Connection info", "Datos de conexión"),
        records = listOf(
            tr("频段信道", "Band and channel", "Banda y canal") to "5 GHz (149)",
            tr("协商速率", "Link speed", "Velocidad") to "1,200 Mbps",
            tr("局域网地址", "IPv4 address", "Dirección IPv4") to "192.168.10.48",
        ),
        geometryParameter = tr("全幅侧推，底层 30% 视差", "Full slide, 30% parallax", "Ancho total, paralaje 30%"),
        springParameter = "MochiMotionTokens.Page",
    )

    MochiPageTransition.IosModal -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("底部模态面板", "Modal sheet", "Hoja modal"),
        rowSubtitle = tr(
            "圆角面板从底部升起，旧页向后退缩并在顶部露出一截边缘",
            "Rounded sheet rises from bottom while parent recedes behind",
            "Hoja redondeada sube mientras la vista anterior retrocede",
        ),
        detailPageTitle = tr("新建备份快照", "New backup snapshot", "Nueva instantánea"),
        recordSectionHeader = tr("快照计划", "Snapshot plan", "Plan de copia"),
        records = listOf(
            tr("目标存储卷", "Target volume", "Volumen") to "NVMe-Workspace-02",
            tr("预计增量", "Incremental size", "Tamaño incremental") to "1.84 GB",
            tr("保留策略", "Retention", "Retención") to tr("最近 14 份快照", "Last 14 snapshots", "Últimas 14 copias"),
        ),
        geometryParameter = tr("22dp 顶圆角，底层 0.94x", "22dp corners, 0.94x base", "22dp esquinas, base 0.94x"),
        springParameter = "smooth(420) / smooth(360)",
    )

    MochiPageTransition.IosCover -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("全屏覆盖", "Full-screen cover", "Cubierta completa"),
        rowSubtitle = tr(
            "整页从屏幕底边垂直升起盖满窗口，旧页留在原位",
            "Opaque full-screen page rises from bottom over stationary base",
            "Página opaca sube desde abajo sobre la base fija",
        ),
        detailPageTitle = tr("构建守护进程日志", "Build daemon log", "Registro del demonio"),
        recordSectionHeader = tr("会话指标", "Session metrics", "Métricas de sesión"),
        records = listOf(
            tr("工作进程", "Worker PID", "Proceso") to "PID 18420 (JBR 21)",
            tr("常驻内存", "Resident memory", "Memoria residente") to "312 MB",
            tr("缓存状态", "Cache status", "Estado de caché") to tr("增量编译已就绪", "Incremental warm", "Incremental listo"),
        ),
        geometryParameter = tr("底边全屏升起，底层 1.0x", "100% rise, 1.0x base", "Subida 100%, base 1.0x"),
        springParameter = "MochiSprings.smooth(400)",
    )

    MochiPageTransition.IosZoom -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("卡片缩放（iOS Zoom）", "Card zoom (iOS Zoom)", "Zoom desde tarjeta (iOS Zoom)"),
        rowSubtitle = tr(
            "卡片顺着圆角轮廓直接放大成整页，返回时原路缩回",
            "Expands this card smoothly into the full page and shrinks back",
            "Expande esta tarjeta a pantalla completa y vuelve a ella",
        ),
        detailPageTitle = tr("空间音频校准", "Spatial audio calibration", "Calibración de audio"),
        recordSectionHeader = tr("声学管线", "Acoustic pipeline", "Canal acústico"),
        records = listOf(
            tr("输出采样率", "Sample rate", "Muestreo") to "48 kHz / 24-bit",
            tr("声道拓扑", "Channel layout", "Canales") to tr("双耳渲染（HRTF）", "Binaural HRTF", "HRTF binaural"),
            tr("追踪时延", "Tracking latency", "Latencia") to "4.2 ms",
        ),
        geometryParameter = tr("G2 源卡变形（30% 交接）", "G2 morph (30% switch)", "Morfismo G2 (30%)"),
        springParameter = "smooth(300) / snappy(300)",
    )

    MochiPageTransition.MaterialSharedAxisX -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("水平共享轴", "Shared axis X", "Eje compartido X"),
        rowSubtitle = tr(
            "旧页向左淡出让位，新页紧接着从右侧滑入",
            "Outgoing page fades left before incoming page slides in from right",
            "La vista actual sale a la izquierda y la nueva entra por la derecha",
        ),
        detailPageTitle = tr("索引同步步骤", "Index sync step", "Sincronización de índice"),
        recordSectionHeader = tr("同步队列", "Sync queue", "Cola de sincronización"),
        records = listOf(
            tr("待合并索引", "Pending entries", "Entradas pendientes") to "1,420",
            tr("分块校验", "Chunk checksum", "Verificación") to "BLAKE3-256",
            tr("预计耗时", "Estimated time", "Tiempo estimado") to "0.8 s",
        ),
        geometryParameter = tr("水平 ±30dp 错峰交替", "Horizontal ±30dp shift", "Horizontal ±30dp"),
        springParameter = "MochiSprings.smooth(380)",
    )

    MochiPageTransition.MaterialSharedAxisY -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("垂直共享轴", "Shared axis Y", "Eje compartido Y"),
        rowSubtitle = tr(
            "旧页向上淡出让位，新页紧接着从下方升起",
            "Outgoing page fades upward before incoming page rises into place",
            "La vista actual sale hacia arriba y la nueva sube a su lugar",
        ),
        detailPageTitle = tr("存储卷健康度", "Storage volume health", "Salud del volumen"),
        recordSectionHeader = tr("介质遥测", "Drive telemetry", "Telemetría del disco"),
        records = listOf(
            tr("顺序读取", "Sequential read", "Lectura secuencial") to "3,480 MB/s",
            tr("工作温度", "Temperature", "Temperatura") to "38 °C",
            tr("剩余寿命", "Remaining life", "Vida restante") to "99%",
        ),
        geometryParameter = tr("垂直 ±30dp 错峰交替", "Vertical ±30dp shift", "Vertical ±30dp"),
        springParameter = "MochiSprings.smooth(380)",
    )

    MochiPageTransition.MaterialSharedAxisZ -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("纵深共享轴", "Shared axis Z", "Eje compartido Z"),
        rowSubtitle = tr(
            "旧页向近处淡出，新页从纵深处放大浮现",
            "Outgoing page advances and fades while incoming page grows forward",
            "La vista actual avanza al salir y la nueva emerge desde el fondo",
        ),
        detailPageTitle = tr("图层合成树分析", "Layer tree inspection", "Árbol de capas"),
        recordSectionHeader = tr("渲染管线统计", "Render pipeline stats", "Estadísticas de renderizado"),
        records = listOf(
            tr("图形接口", "Graphics API", "API gráfica") to "Skia Direct3D / Vulkan",
            tr("离屏合成层", "Offscreen layers", "Capas fuera de pantalla") to "2",
            tr("单帧绘制提交", "Draw calls", "Llamadas de dibujo") to "34",
        ),
        geometryParameter = tr("旧页 1.08x，新页 0.88x", "Out 1.08x, in 0.88x", "Sale 1.08x, entra 0.88x"),
        springParameter = "MochiSprings.smooth(380)",
    )

    MochiPageTransition.MaterialFadeThrough -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("淡入穿透", "Fade through", "Fundido cruzado"),
        rowSubtitle = tr(
            "旧页先在原位淡出净空，新页随后轻微舒展显出",
            "Clears the current page in place before gently expanding the new one",
            "Despeja la vista actual antes de desplegar suavemente la nueva",
        ),
        detailPageTitle = tr("帧耗时采样报告", "Frame timing report", "Informe de fotogramas"),
        recordSectionHeader = tr("采样窗口（120Hz）", "Sampling window (120Hz)", "Ventana de muestreo (120Hz)"),
        records = listOf(
            tr("中位帧耗时", "Median frame time", "Mediana") to "2.9 ms",
            tr("P99 帧耗时", "P99 frame time", "P99") to "6.4 ms",
            tr("丢帧计数", "Jank frames", "Fotogramas perdidos") to "0",
        ),
        geometryParameter = tr("36% 净空，0.92x 舒展", "36% clear, 0.92x scale", "Salida 36%, entra 0.92x"),
        springParameter = "MochiSprings.smooth(380)",
    )

    MochiPageTransition.MaterialFade -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("淡入淡出", "Fade", "Fundido"),
        rowSubtitle = tr(
            "不附加位移或缩放，新旧页面在原位平滑交替",
            "Replaces the page in place without sliding or scaling",
            "Alterna las páginas en su sitio sin deslizar ni escalar",
        ),
        detailPageTitle = tr("键盘快捷键方案", "Keyboard shortcut map", "Mapa de atajos"),
        recordSectionHeader = tr("导航键位", "Navigation bindings", "Atajos de navegación"),
        records = listOf(
            tr("返回上一页", "Navigate back", "Volver atrás") to "Alt + Left",
            tr("全局目录搜索", "Global search", "Búsqueda global") to "Ctrl + K",
            tr("关闭当前弹层", "Dismiss overlay", "Cerrar superposición") to "Esc",
        ),
        geometryParameter = tr("1.0x 静止，不透明交替", "1.0x opaque fade", "1.0x fundido opaco"),
        springParameter = "MochiMotionTokens.Settle",
    )

    MochiPageTransition.MaterialContainerTransform -> PresetDemoSpec(
        preset = preset,
        rowTitle = tr("容器变换（Material Container）", "Container transform", "Transformación de contenedor"),
        rowSubtitle = tr(
            "卡片平稳舒展为目标页面，全程无回弹过冲",
            "Steadily unfolds this card into the destination page without bounce",
            "Despliega esta tarjeta de forma estable sin rebote",
        ),
        detailPageTitle = tr("离线资源清单", "Offline asset manifest", "Manifiesto de recursos"),
        recordSectionHeader = tr("本地缓存包", "Cached bundles", "Paquetes en caché"),
        records = listOf(
            tr("图标矢量集", "Vector icon pack", "Paquete de iconos") to "Lucide 1,540 glyphs",
            tr("字体子集", "Font subset", "Subconjunto tipográfico") to "11.2 MB",
            tr("清单版本", "Manifest revision", "Revisión") to "rev-2026.12",
        ),
        geometryParameter = tr("临界阻尼零回弹（30% 交接）", "Zero-bounce (30% switch)", "Sin rebote (30%)"),
        springParameter = "MochiSprings.smooth(400)",
    )
}
