// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiContainedMorphIndicator
import ui.feice.mochi.basic.MochiMorphBox
import ui.feice.mochi.basic.MochiMorphIndicator
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.shape.MochiShapeInfo
import ui.feice.mochi.shape.MochiSuperellipse
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape
import ui.feice.mochi.shape.rememberMochiInteractivePolygonShape
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.rememberMochiHaptics

/** 变形加载指示器：不定进度循环变形与滑块 1:1 驱动的定进度旋转变形。 */
@Composable
internal fun MorphIndicatorsSection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var progress by rememberSaveable { mutableFloatStateOf(0.35f) }
    val percentStyle = remember(ts.titleMedium) {
        ts.titleMedium.emphasized().copy(fontFeatureSettings = "tnum")
    }

    DemoSection(
        tr("变形加载指示器", "Morphing indicators", "Indicadores de carga animados"),
        footer = tr(
            "第一排自动循环变形，第二排跟随下方滑块实时旋转插值。",
            "The top row cycles through shapes. The bottom row rotates and changes shape as you drag the slider.",
            "Las formas de la primera fila cambian solas. Las de la segunda giran y cambian al mover el deslizador.",
        ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiMorphIndicator(modifier = Modifier.size(26.dp))
            MochiMorphIndicator(modifier = Modifier.size(38.dp), color = cs.tertiary)
            MochiContainedMorphIndicator(modifier = Modifier.size(46.dp))
            MochiContainedMorphIndicator(
                modifier = Modifier.size(52.dp),
                containerShape = IndicatorSuperellipseShape,
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiMorphIndicator(progress = { progress }, modifier = Modifier.size(44.dp))
            MochiContainedMorphIndicator(progress = { progress }, modifier = Modifier.size(52.dp))
            Text("${(progress * 100).roundToInt()}%", style = percentStyle, color = cs.onSurface)
        }
    }
    MochiListCard {
        MochiListSliderRow(
            value = progress,
            onValueChange = { progress = it },
            valueRange = 0f..1f,
            title = tr("变形进度", "Morph progress", "Progreso"),
            valueText = "${(progress * 100).roundToInt()}%",
            supportingText = tr(
                "按进度比例在预置多边形序列间连续插值",
                "The slider moves smoothly between preset polygons.",
                "El deslizador recorre una secuencia continua de polígonos predefinidos.",
            ),
        )
    }
}

/** 按压与选中变形控件：多边形交互按钮排与 G2 连续圆角连接按钮组。 */
@Composable
internal fun InteractiveShapesSection() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val haptics = rememberMochiHaptics()

    DemoSection(
        tr("按压与选中变形控件", "Press and selection states", "Formas al pulsar y seleccionar"),
        footer = tr(
            "按住工具按钮变为六瓣曲奇，松手切换至专属选中多边形。",
            "Hold a button to turn it into a six-sided cookie. Release to toggle its selected shape.",
            "Mantén pulsado un botón para convertirlo en una galleta de seis lóbulos. Suelta para cambiar su selección.",
        ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            remember(DemoLanguage.locale) { polygonToggleSpecs() }.forEachIndexed { index, item ->
                var selected by rememberSaveable(item.iconName) { mutableStateOf(index == 0) }
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val shape = rememberMochiInteractivePolygonShape(
                    pressed = pressed,
                    selected = selected,
                    restShape = item.restShape,
                    pressedShape = MochiExpressiveShapes.Cookie6Sided,
                    selectedShape = item.selectedShape,
                )
                val glow = rememberMochiGlowState()
                val bgColor by animateColorAsState(
                    if (selected) cs.primary else cs.surfaceContainerHighest,
                    ToggleColorSpring,
                    label = "toggleBg",
                )
                val fgColor by animateColorAsState(
                    if (selected) cs.onPrimary else cs.onSurface,
                    ToggleColorSpring,
                    label = "toggleFg",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(60.dp)
                            .mochiPressDeform()
                            .background(bgColor, shape)
                            .mochiPressGlow(glow, shape)
                            .clickable(interactionSource = interactionSource, indication = null) {
                                selected = !selected
                                haptics.confirm()
                            }
                            .semantics {
                                role = Role.Checkbox
                                this.selected = selected
                                contentDescription = item.label
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiIonicon(
                            item.iconName,
                            style = if (selected) MochiIconStyle.Filled else MochiIconStyle.Outline,
                            tint = fgColor,
                            size = 24.dp,
                        )
                    }
                    Text(item.label, style = ts.footnote, color = cs.onSurfaceVariant)
                }
            }
        }
    }

    var selectedSegment by rememberSaveable { mutableIntStateOf(0) }
    var chipExpanded by rememberSaveable { mutableStateOf(false) }
    val subheadBold = remember(ts.subhead) { ts.subhead.emphasized() }
    DemoSection(
        tr("连续圆角连接按钮组", "Joined rounded buttons", "Botones unidos con esquinas redondeadas"),
        footer = tr(
            "外侧常保 24dp 圆角，相邻内缝常态 8dp；按住收紧为 12dp，选中项四角展开为 24dp 胶囊。",
            "Outer corners have a 24 dp radius and inner corners have an 8 dp radius. Press a button for 12 dp corners, or select it for a 24 dp capsule.",
            "Las esquinas exteriores tienen un radio de 24 dp y las interiores, de 8 dp. Al pulsar un botón, su radio cambia a 12 dp. Al seleccionarlo, adopta una forma de cápsula de 24 dp.",
        ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val groupLabels = ConnectedGroupLabels
            groupLabels.forEachIndexed { index, title ->
                val isSelected = selectedSegment == index
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val leftRadius = when {
                    pressed -> 12.dp
                    isSelected || index == 0 -> 24.dp
                    else -> 8.dp
                }
                val rightRadius = when {
                    pressed -> 12.dp
                    isSelected || index == groupLabels.lastIndex -> 24.dp
                    else -> 8.dp
                }
                val itemShape = rememberMochiAnimatedCornerShape(
                    topLeft = leftRadius,
                    topRight = rightRadius,
                    bottomRight = rightRadius,
                    bottomLeft = leftRadius,
                )
                val glow = rememberMochiGlowState()
                val bg by animateColorAsState(
                    if (isSelected) cs.primary else cs.surfaceContainerHighest,
                    ToggleColorSpring,
                    label = "connBg",
                )
                val fg by animateColorAsState(
                    if (isSelected) cs.onPrimary else cs.onSurface,
                    ToggleColorSpring,
                    label = "connFg",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .mochiPressDeform()
                        .background(bg, itemShape)
                        .mochiPressGlow(glow, itemShape)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            if (selectedSegment != index) {
                                selectedSegment = index
                                haptics.confirm()
                            }
                        }
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        title,
                        style = if (isSelected) subheadBold else ts.subhead,
                        color = fg,
                    )
                }
            }
        }
        val singleCornerShape = rememberMochiAnimatedCornerShape(if (chipExpanded) 24.dp else 10.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .mochiPressDeform()
                .background(cs.secondaryContainer, singleCornerShape)
                .mochiBorder(1.dp, cs.secondary.copy(alpha = 0.35f), singleCornerShape)
                .clickable(interactionSource = null, indication = null) {
                    chipExpanded = !chipExpanded
                    haptics.confirm()
                },
            contentAlignment = Alignment.Center,
        ) {
            MochiBlurText(
                if (chipExpanded) {
                    tr(
                        "单值圆角过渡：当前 24dp 胶囊（点按收紧）",
                        "24 dp capsule. Tap for smaller corners.",
                        "Cápsula de 24 dp. Toca para reducir el radio.",
                    )
                } else {
                    tr("单值圆角过渡：当前 10dp 圆角（点按展开）", "10 dp corners. Tap to expand.", "Esquinas de 10 dp. Toca para ampliar el radio.")
                },
                style = ts.footnote,
                color = cs.onSecondaryContainer,
            )
        }
    }
}

/** 自定义多边形生成器：调节顶点数、内凹比例与圆角半径，实时输出调用代码。 */
@Composable
internal fun PolygonLabSection() {
    var vertices by rememberSaveable { mutableIntStateOf(6) }
    var innerRadius by rememberSaveable { mutableFloatStateOf(0.65f) }
    var rounding by rememberSaveable { mutableFloatStateOf(0.24f) }
    var bounce by remember { mutableIntStateOf(0) }

    val qInner = (innerRadius * 100).roundToInt() / 100f
    val qRounding = (rounding * 100).roundToInt() / 100f
    val isRegular = qInner >= 0.99f
    val numberLocale = if (DemoLanguage.locale == DemoLocale.Spanish) Locale.forLanguageTag("es") else Locale.US
    val customPolygon = remember(vertices, qInner, qRounding) {
        if (isRegular) {
            MochiPolygon.regular(vertices = vertices, rounding = qRounding)
        } else {
            MochiPolygon.star(verticesPerRadius = vertices, innerRadius = qInner, rounding = qRounding)
        }
    }
    val codeLine = remember(vertices, qInner, qRounding, isRegular) {
        if (isRegular) {
            String.format(Locale.US, "MochiPolygon.regular(vertices = %d, rounding = %.2ff)", vertices, qRounding)
        } else {
            String.format(
                Locale.US,
                "MochiPolygon.star(verticesPerRadius = %d, innerRadius = %.2ff, rounding = %.2ff)",
                vertices,
                qInner,
                qRounding,
            )
        }
    }

    DemoSection(tr("自定义多边形生成器", "Polygon builder", "Generador de polígonos")) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            MochiMorphBox(
                shape = customPolygon,
                pressedShape = MochiExpressiveShapes.Circle,
                onClick = { bounce++ },
                modifier = Modifier
                    .size(124.dp)
                    .mochiBounce(bounce.takeIf { it > 0 }),
            ) {}
        }
        Code(codeLine)
    }
    MochiListSection {
        MochiListSliderRow(
            value = vertices.toFloat(),
            onValueChange = { vertices = it.roundToInt().coerceIn(3, 12) },
            valueRange = 3f..12f,
            steps = 8,
            title = tr("顶点数", "Vertices", "Vértices"),
            valueText = "$vertices",
        )
        MochiListSliderRow(
            value = innerRadius,
            onValueChange = { innerRadius = it },
            valueRange = 0.35f..1.0f,
            title = tr("内凹比例", "Inner radius ratio", "Proporción del radio interior"),
            valueText = if (isRegular) {
                tr(
                    "1.00（正多边形）",
                    "1.00 (regular polygon)",
                    "1,00 (polígono regular)",
                )
            } else {
                String.format(numberLocale, "%.2f", qInner)
            },
            supportingText = tr(
                "推至 1.00 时自动退化为 MochiPolygon.regular",
                "At 1.00, the shape becomes a regular polygon (MochiPolygon.regular).",
                "Al llegar a 1,00, la forma se convierte en un polígono regular (MochiPolygon.regular).",
            ),
        )
        MochiListSliderRow(
            value = rounding,
            onValueChange = { rounding = it },
            valueRange = 0f..0.6f,
            title = tr("圆角半径", "Corner radius", "Radio de esquina"),
            valueText = String.format(numberLocale, "%.2f", qRounding),
        )
    }
}

/** 形状详情底部面板：点击来回变形预览、自然成句元数据与三种代码写法复制。 */
@Composable
internal fun ShapeDetailSheet(state: MochiSheetState, info: MochiShapeInfo, onCopy: (String) -> Unit) {
    var codeTab by rememberSaveable { mutableIntStateOf(0) }
    var previewPhase by rememberSaveable(info.id) { mutableIntStateOf(0) }

    MochiSheet(state) {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        val propName = remember(info.id, info.kebabName) { info.kotlinPropertyName() }
        val altFirst = if (info.shape == MochiExpressiveShapes.Circle) {
            MochiExpressiveShapes.VerySunny to tr("VerySunny", "Very Sunny", "Sol radiante")
        } else {
            MochiExpressiveShapes.Circle to tr("Circle", "Circle", "Círculo")
        }
        val altSecond = if (info.shape == MochiExpressiveShapes.Sunny) {
            MochiExpressiveShapes.Cookie9Sided to tr("Cookie9Sided", "9-Sided Cookie", "Galleta de 9 lóbulos")
        } else {
            MochiExpressiveShapes.Sunny to tr("Sunny", "Sunny", "Sol")
        }
        val title = info.localizedTitle
        val (previewShape, previewHint) = when (previewPhase % 3) {
            0 ->
                info.shape to
                    tr("当前展示 $title（点按形状试看变形）", "$title. Tap the shape to morph it.", "$title. Toca la forma para transformarla.")

            1 ->
                altFirst.first to
                    tr(
                        "已变形至对比形状 ${altFirst.second}（再点继续切换）",
                        "${altFirst.second}. Tap for the next shape.",
                        "${altFirst.second}. Toca para ver la siguiente forma.",
                    )

            else ->
                altSecond.first to
                    tr(
                        "已变形至对比形状 ${altSecond.second}（再点回到原形状）",
                        "${altSecond.second}. Tap to return to $title.",
                        "${altSecond.second}. Toca para volver a $title.",
                    )
        }
        val hintStyle = remember(ts.footnote) { ts.footnote.copy(textAlign = TextAlign.Center) }
        val code = remember(propName, codeTab, DemoLanguage.locale) { buildShapeSnippet(propName, codeTab) }

        MochiSheetScaffold(
            header = {
                MochiSheetHeader(
                    title,
                    actions = {
                        MochiBarIconButton(
                            { state.hide() },
                            Modifier.semantics { contentDescription = tr("关闭", "Close", "Cerrar") },
                        ) { Glyph(DemoIcons.CLOSE, cs.onSurface) }
                    },
                )
            },
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MochiMorphBox(
                    shape = previewShape,
                    pressedShape = altFirst.first,
                    onClick = { previewPhase = (previewPhase + 1) % 3 },
                    modifier = Modifier.size(128.dp),
                ) {}
                MochiBlurText(
                    previewHint,
                    style = hintStyle,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                )
            }
            Text(
                info.description(propName),
                style = ts.subhead,
                color = cs.onSurfaceVariant,
            )
            MochiSegmentedControl(codeTab, { codeTab = it }, CodeModeLabels, Modifier.fillMaxWidth())
            Code(code)
            MochiButton({ onCopy(code) }, Modifier.fillMaxWidth()) { Text(tr("复制代码", "Copy code", "Copiar código")) }
        }
    }
}

internal fun MochiShapeInfo.kotlinPropertyName(): String {
    if ('-' !in id && id.firstOrNull()?.isUpperCase() == true) return id
    val raw = if ('-' in kebabName) kebabName else id
    return raw.split('-', '_').filter { it.isNotEmpty() }.joinToString("") { part ->
        part.replaceFirstChar { it.uppercaseChar() }
    }
}

private fun buildShapeSnippet(propName: String, tab: Int): String = when (tab) {
    0 -> "Box(Modifier.size(64.dp).background(color, MochiExpressiveShapes.$propName))"

    1 ->
        "val shape = rememberMochiMorphShape(\n" +
            "    if (active) MochiExpressiveShapes.$propName else MochiExpressiveShapes.Circle,\n" +
            ")\n" +
            "Box(Modifier.size(72.dp).background(color, shape))"

    else ->
        "MochiMorphBox(\n" +
            "    shape = MochiExpressiveShapes.$propName,\n" +
            "    pressedShape = MochiExpressiveShapes.Sunny,\n" +
            "    onClick = { /* " + tr("处理点击", "Handle click", "Manejar el toque") + " */ },\n" +
            "    modifier = Modifier.size(96.dp),\n" +
            ") {\n" +
            "    MochiIonicon(\"sparkles\")\n" +
            "}"
}

@Immutable
private class PolygonToggleSpec(val label: String, val iconName: String, val restShape: MochiPolygon, val selectedShape: MochiPolygon)

private fun polygonToggleSpecs() = listOf(
    PolygonToggleSpec(tr("收藏", "Favorite", "Favorito"), "heart", MochiExpressiveShapes.Circle, MochiExpressiveShapes.Heart),
    PolygonToggleSpec(tr("晴天", "Sunny", "Sol"), "sunny", MochiExpressiveShapes.Squircle, MochiExpressiveShapes.Sunny),
    PolygonToggleSpec(tr("守护", "Shield", "Escudo"), "shield-checkmark", MochiExpressiveShapes.Squircle, MochiExpressiveShapes.Shield),
    PolygonToggleSpec(tr("四叶", "Clover", "Trébol"), "leaf", MochiExpressiveShapes.Circle, MochiExpressiveShapes.Clover4Leaf),
)

private val ConnectedGroupLabels get() = listOf(tr("日视图", "Day", "Día"), tr("周视图", "Week", "Semana"), tr("月视图", "Month", "Mes"))
private val CodeModeLabels get() = persistentListOf(
    tr("静态形状", "Static", "Estática"),
    tr("动态变形", "Morph", "Animación"),
    tr("表现力容器", "Container", "Contenedor"),
)
private val IndicatorSuperellipseShape = MochiSuperellipse(5f)
private val ToggleColorSpring = MochiSprings.smooth<androidx.compose.ui.graphics.Color>(280)
