// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiGlassSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.theme.MochiTheme

internal fun buttonGroupPlaygroundTitle(): String = tr("调试台", "Playground", "Laboratorio")

@Composable
internal fun ButtonGroupPlayground(state: MochiSheetState) {
    var pills by rememberSaveable { mutableStateOf(false) }
    var roundSettings by rememberSaveable(stateSaver = ButtonGroupSettings.Saver) {
        mutableStateOf(ButtonGroupSettings(width = 48))
    }
    var pillSettings by rememberSaveable(stateSaver = ButtonGroupSettings.Saver) {
        mutableStateOf(ButtonGroupSettings(width = 80))
    }
    var selector by rememberSaveable(stateSaver = GroupSelectorSettings.Saver) { mutableStateOf(GroupSelectorSettings()) }
    MochiSheet(state) {
        val settings = if (pills) pillSettings else roundSettings
        val updateSettings: (ButtonGroupSettings) -> Unit = { if (pills) pillSettings = it else roundSettings = it }
        val tabs = groupTabs()
        val labels = groupLabels(pills)
        BoxWithConstraints {
            val pinPreview = maxHeight >= 420.dp
            val preview: @Composable () -> Unit = {
                GroupPreview(
                    pills,
                    { pills = it },
                    settings,
                    labels,
                    selector,
                    tabs,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                    hint = tr(
                        "按住一个按钮即可查看连接效果。",
                        "Press and hold a button to see the connection.",
                        "Mantén pulsado un botón para ver la unión.",
                    ),
                )
            }
            MochiSheetScaffold(
                header = {
                    Column {
                        MochiSheetHeader(
                            buttonGroupPlaygroundTitle(),
                            navigationIcon = {
                                MochiBarIconButton({ state.hide() }) {
                                    MochiIonicon("close", contentDescription = tr("关闭", "Close", "Cerrar"))
                                }
                            },
                        )
                        if (pinPreview) preview()
                    }
                },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            ) {
                if (!pinPreview) preview()
                DemoSettingsSection(
                    tr("分段选择器", "Tab selector", "Selector de pestañas"),
                    footer = if (selector.glass) {
                        tr(
                            "在 iOS 主题中开启液态玻璃并选择折射，按住已选标签，左右滑动查看效果。",
                            "In the iOS theme, enable Liquid Glass and choose Refraction. Hold the selected tab and slide across the labels.",
                            "En el tema iOS, activa Liquid Glass y elige Refracción. Mantén pulsada la pestaña seleccionada y desliza.",
                        )
                    } else {
                        tr(
                            "按住已选标签，左右滑动即可切换。",
                            "Hold the selected tab and slide across to switch.",
                            "Mantén pulsada la pestaña seleccionada y desliza para cambiar.",
                        )
                    },
                ) {
                    Toggles(
                        tr("选择器样式", "Selector style", "Estilo del selector"),
                        listOf(tr("玻璃", "Glass", "Vidrio") to true, tr("实色", "Solid", "Sólido") to false),
                        selector.glass,
                    ) { selector = selector.copy(glass = it) }
                    GroupSlider(
                        tr("按压缩放", "Press scale", "Escala al pulsar"),
                        selector.pressPercent,
                        100..150,
                        valueText = "${selector.pressPercent}%",
                    ) { selector = selector.copy(pressPercent = it) }
                    if (selector.glass) {
                        GroupSlider(tr("折射", "Refraction", "Refracción"), selector.refraction, 0..24) {
                            selector = selector.copy(refraction = it)
                        }
                    }
                }
                DemoSettingsSection(tr("按钮组")) {
                    Toggles(
                        tr("按钮数量", "Buttons", "Botones"),
                        listOf("2" to 2, "4" to 4),
                        settings.count,
                    ) { updateSettings(settings.copy(count = it)) }
                    GroupSlider(tr("连接颈粗细", "Neck thickness", "Grosor de la unión"), settings.neck, 0..40) {
                        updateSettings(settings.copy(neck = it))
                    }
                    GroupSlider(tr("连接距离", "Connection reach", "Alcance de la unión"), settings.reach, 0..64) {
                        updateSettings(settings.copy(reach = it))
                    }
                    GroupSlider(tr("吸引距离", "Pull distance", "Distancia de atracción"), settings.pull, 0..16) {
                        updateSettings(settings.copy(pull = it))
                    }
                    GroupSlider(tr("按钮间距", "Button spacing", "Espacio entre botones"), settings.spacing, 0..32) {
                        updateSettings(settings.copy(spacing = it))
                    }
                    GroupSlider(tr("圆角半径", "Corner radius", "Radio de esquina"), settings.corner, 0..24) {
                        updateSettings(settings.copy(corner = it))
                    }
                    GroupSlider(tr("按钮宽度", "Button width", "Ancho del botón"), settings.width, 48..144) {
                        updateSettings(settings.copy(width = it))
                    }
                }
                GroupCodeButton(
                    remember(pills, settings, labels, selector, tabs) {
                        { buttonGroupCode(pills, settings, labels, selector, tabs) }
                    },
                )
            }
        }
    }
}

private fun groupTabs(): ImmutableList<String> = persistentListOf(
    tr("圆形按钮", "Round buttons", "Redondos"),
    tr("胶囊按钮", "Pills", "Cápsulas"),
)

private fun groupLabels(pills: Boolean): List<String> = if (pills) {
    listOf(tr("粗体"), tr("斜体"), tr("链接"), tr("代码", "Code", "Código"))
} else {
    listOf(tr("添加", "Add", "Añadir"), tr("编辑"), tr("分享"), tr("置顶"))
}

@Composable
internal fun ButtonGroupExample(onAction: () -> Unit) {
    var pills by rememberSaveable { mutableStateOf(false) }
    val tabs = groupTabs()
    val roundLabels = groupLabels(false)
    val pillLabels = groupLabels(true)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        GroupPreview(
            pills = pills,
            onSelect = { pills = it },
            settings = if (pills) ExamplePillSettings else ExampleRoundSettings,
            labels = if (pills) pillLabels else roundLabels,
            selector = ExampleSelector,
            tabs = tabs,
            onAction = onAction,
        )
        GroupCodeButton(
            remember(roundLabels, pillLabels, tabs) {
                { buttonGroupExampleCode(roundLabels, pillLabels, tabs) }
            },
        )
    }
}

@Composable
private fun GroupCodeButton(code: () -> String) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    MochiButton(
        onClick = {
            context.getSystemService(ClipboardManager::class.java)?.let {
                it.setPrimaryClip(ClipData.newPlainText(tr("按钮组"), code()))
                copied = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (copied) tr("已复制代码") else tr("复制代码"))
    }
}

@Composable
private fun GroupPreview(
    pills: Boolean,
    onSelect: (Boolean) -> Unit,
    settings: ButtonGroupSettings,
    labels: List<String>,
    selector: GroupSelectorSettings,
    tabs: ImmutableList<String>,
    modifier: Modifier = Modifier,
    hint: String? = null,
    onAction: () -> Unit = {},
) {
    var lastAction by remember(pills, settings, labels) { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    val behavior = MochiButtonDefaults.behavior(yieldToScroll = scroll.canScrollForward || scroll.canScrollBackward)
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val selectedIndex = if (pills) 1 else 0
        val onTabSelected: (Int) -> Unit = { onSelect(it == 1) }
        val tabBehavior = MochiSegmentedDefaults.behavior(pressScale = selector.pressScale)
        if (selector.glass) {
            MochiGlassSegmentedControl(
                selectedIndex,
                onTabSelected,
                tabs,
                Modifier.fillMaxWidth(),
                behavior = tabBehavior,
                refraction = selector.refraction.dp,
            )
        } else {
            MochiSegmentedControl(selectedIndex, onTabSelected, tabs, Modifier.fillMaxWidth(), behavior = tabBehavior)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MochiButtonGroup(
                modifier = Modifier.mochiScrollFadeMask(scroll, extent = 12.dp, vertical = false)
                    .horizontalScroll(scroll).padding(12.dp),
                spacing = settings.spacing.dp,
                behavior = MochiButtonDefaults.groupBehavior(
                    fuseRadius = settings.neck.dp,
                    reach = settings.reach.dp,
                    attraction = settings.pull.dp,
                ),
            ) {
                labels.take(settings.count).forEachIndexed { index, label ->
                    MochiButton(
                        onClick = {
                            lastAction = label
                            onAction()
                        },
                        modifier = Modifier.width(settings.width.dp),
                        style = MochiButtonStyle.Glass,
                        cornerRadius = settings.corner.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        behavior = behavior,
                    ) {
                        if (pills) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            MochiIonicon(buttonGroupIcons[index], size = 22.dp, contentDescription = label)
                        }
                    }
                }
            }
        }
        val caption = lastAction?.let { tr("已点按“$it”", "Tapped $it", "Has pulsado $it") } ?: hint
        if (caption != null) {
            Text(caption, style = MochiTheme.textStyles.footnote, color = MochiTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GroupSlider(title: String, value: Int, range: IntRange, valueText: String = "$value dp", onChange: (Int) -> Unit) {
    MochiListSliderRow(
        value = value.toFloat(),
        modifier = Modifier.semantics(mergeDescendants = true) {},
        onValueChange = { onChange(it.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        title = title,
        valueText = valueText,
    )
}
