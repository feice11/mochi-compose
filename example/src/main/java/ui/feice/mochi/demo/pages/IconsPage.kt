// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoAction
import ui.feice.mochi.demo.common.DemoActionButtons
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiDrawIcon
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.icons.MochiIconInfo
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiIonicon
import ui.feice.mochi.icons.MochiIonicons
import ui.feice.mochi.list.LocalMochiListItemSpacing
import ui.feice.mochi.list.MochiIndexBar
import ui.feice.mochi.list.MochiIndexBarDefaults
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 内置图标：mochi-icons 的全套 Ionicons，可搜索、按分类筛选、按字母跳转。 */
@Composable
fun IconsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val toast = rememberMochiToastState()
    val sheet = rememberMochiSheetState(listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large))

    // 目录第一次读资源要几十毫秒，放到后台
    var catalog by remember { mutableStateOf<List<MochiIconInfo>?>(null) }
    LaunchedEffect(Unit) { catalog = withContext(Dispatchers.IO) { MochiIonicons.catalog(context) } }

    var query by rememberSaveable { mutableStateOf("") }
    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
    val category = IconCategory.entries[categoryIndex]
    var gridStyle by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf("heart") }

    val catalogByName = remember(catalog) { catalog?.associateBy { it.name }.orEmpty() }
    val results = remember(catalog, query, category) {
        val all = catalog.orEmpty().filter(category.matches)
        MochiIonicons.search(all, query)
    }
    // 品牌图标都以 logo- 开头，单独成组放最后
    val sections = remember(results, query) {
        if (query.isNotBlank()) {
            listOf(tr("结果") to results)
        } else {
            val (brands, others) = results.partition { it.name.startsWith("logo-") }
            others.groupBy { it.name.first().uppercase() }.toList() +
                listOfNotNull(brands.takeIf { it.isNotEmpty() }?.let { tr("品牌") to it })
        }
    }
    val columns = ((LocalConfiguration.current.screenWidthDp - 32 - 20) / 68).coerceIn(4, 8)
    val sectionRows = remember(sections, columns) {
        sections.map { (title, icons) -> Triple(title, icons.size, icons.chunked(columns)) }
    }
    // 网格前面有几项：头部卡片、试一试、搜索与筛选
    val gridStart = 3
    val headerIndex = remember(sectionRows) {
        var i = gridStart
        sectionRows.map { (_, _, rows) -> i.also { i += 1 + rows.size } }
    }
    val letters = remember(sections) { sections.map { if (it.first == tr("品牌")) "#" else it.first }.toImmutableList() }
    val showIndex by remember(query) { derivedStateOf { query.isBlank() && list.firstVisibleItemIndex >= gridStart - 1 } }
    val cellLabelStyle = remember(ts.labelSmall) { ts.labelSmall.copy(textAlign = TextAlign.Center) }
    val onPickIcon = remember(sheet) {
        { name: String ->
            picked = name
            sheet.show()
        }
    }

    DemoPage(
        entry,
        modifier.mochiSheetBackdrop(sheet),
        list = list,
        overlay = {
            MochiBlurVisibility(showIndex && letters.size > 1, Modifier.align(Alignment.CenterEnd)) {
                MochiIndexBar(letters, onSelect = { i -> scope.launch { list.scrollToItem(headerIndex[i]) } })
            }
        },
    ) {
        demoItem(key = "try") { TryIt(picked, catalogByName[picked], onNext = { picked = catalog?.random()?.name ?: picked }) }
        demoItem(key = "filter") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MochiSearchBar(
                    query,
                    {
                        query = it
                    },
                    placeholder = tr(
                        "搜索 ${catalog?.size ?: ""} 个图标",
                        "Search ${catalog?.size ?: ""} icons",
                        "Buscar entre ${catalog?.size ?: ""} iconos",
                    ),
                )
                MochiChipGroup(contentPadding = PaddingValues(0.dp), bleed = 16.dp) {
                    for (choice in IconFilterOrder) {
                        MochiChip(tr(choice.titleKey), selected = category == choice, onClick = { categoryIndex = choice.ordinal })
                    }
                }
                MochiSegmentedControl(gridStyle, { gridStyle = it }, StyleNames, Modifier.fillMaxWidth())
            }
        }
        if (catalog != null && results.isEmpty()) {
            demoItem(key = "empty") {
                MochiEmptyState(
                    tr("没有找到「$query」", "No results for $query", "Sin resultados para $query"),
                    message = tr("试试其他关键词，如 heart、corazón 或 喜欢。"),
                    icon = { MochiIonicon("search", tint = cs.onSurfaceVariant, size = 44.dp) },
                )
            }
        }
        sectionRows.forEach { (title, count, rows) ->
            item(key = "h-$title", contentType = "header") {
                val header = if (title == tr("结果")) pluralStringResource(R.plurals.demo_icon_results, count, count) else title
                MochiListSectionHeader(header, Modifier.keepBelow(0.dp))
            }
            iconRows(title, rows, columns, StyleValues[gridStyle], cellLabelStyle, reserveIndexBar = query.isBlank(), onPick = onPickIcon)
        }
        demoItem(key = "usage") {
            DemoSection(tr("用法")) {
                Code(
                    "MochiIonicon(\"heart\")\n" +
                        "MochiIonicon(\"heart\", style = Filled)\n" +
                        "MochiIonicon(\"chevron-forward\", optical = false)\n" +
                        "MochiMorphIcon(rememberMochiIonicon(name)!!)\n" +
                        "MochiIonicons.search(catalog, \"喜欢\")",
                )
            }
        }
    }

    IconSheet(sheet, picked, catalogByName[picked], onCopy = { code ->
        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Mochi", code))
        toast.show(tr("已复制代码"), subtitle = code)
    })
    MochiToastHost(toast)
}

/** 试一试：变形、描绘、弹一下 */
@Composable
private fun TryIt(name: String, info: MochiIconInfo?, onNext: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tryTitleStyle = remember(ts.titleMedium) { ts.titleMedium.copy(textAlign = TextAlign.Center) }
    val context = LocalContext.current
    var style by rememberSaveable { mutableIntStateOf(0) }
    var weight by rememberSaveable { mutableIntStateOf(3) }
    var drawn by remember { mutableStateOf(true) }
    var drawPass by remember { mutableIntStateOf(0) }
    var bounce by remember { mutableIntStateOf(0) }
    val fontWeight = FontWeight((weight + 1) * 100)
    val vector = remember(name, style, weight) { MochiIonicons.vector(context, name, StyleValues[style], fontWeight) }
    LaunchedEffect(name, style, weight) { drawPass = 0 }

    DemoSection(tr("试一试")) {
        IconStylePreview(
            name, info, style, { style = it },
            tileSize = 132.dp, tileColor = cs.primaryContainer, tileShape = TryItTileShape,
            modifier = Modifier.padding(vertical = 8.dp), bounce = bounce,
        ) {
            if (vector != null) {
                MochiMorphIcon(
                    vector,
                    Modifier.graphicsLayer {
                        alpha = if (drawPass ==
                            0
                        ) {
                            1f
                        } else {
                            0f
                        }
                    },
                    tint = cs.onPrimaryContainer,
                    size = 84.dp,
                )
                if (drawPass != 0) {
                    key(drawPass) {
                        MochiDrawIcon(vector, drawn = drawn, tint = cs.onPrimaryContainer, size = 84.dp, initiallyDrawn = false)
                    }
                }
            }
        }
        MochiBlurText(
            name,
            style = tryTitleStyle,
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        )
        MochiSegmentedControl(style, { style = it }, StyleNames, Modifier.fillMaxWidth())
        DemoActionButtons(
            DemoAction(tr("描绘"), MochiButtonStyle.Tonal) {
                drawn = true
                drawPass++
            },
            DemoAction(tr("弹一下"), MochiButtonStyle.Tonal) { bounce++ },
            DemoAction(tr("换一个"), MochiButtonStyle.Tonal, onClick = onNext),
        )
    }
    MochiListCard {
        MochiListSliderRow(
            value = weight.toFloat(),
            onValueChange = { weight = it.roundToInt() },
            valueRange = 0f..8f,
            steps = 7,
            title = tr("粗细"),
            valueText = WeightNames[weight],
            supportingText = tr("列表行里自动取标题的字重"),
        )
    }
}

/** 网格：每行一项（懒加载），一行 [columns] 个 */
private fun LazyListScope.iconRows(
    section: String,
    rows: List<List<MochiIconInfo>>,
    columns: Int,
    style: MochiIconStyle,
    labelStyle: TextStyle,
    reserveIndexBar: Boolean,
    onPick: (String) -> Unit,
) {
    rows.forEachIndexed { r, row ->
        item(key = "$section-$r-${row.first().name}", contentType = "icons") {
            // 首末列贴两边、中间等距：按格子等分居中会两边各空半格，和卡片对不齐
            Layout(
                content = { row.forEach { info -> IconCell(info.name, style, labelStyle, onPick) } },
                modifier = Modifier
                    .then(if (r < rows.lastIndex) Modifier.keepBelow(8.dp) else Modifier)
                    .fillMaxWidth()
                    .then(if (reserveIndexBar) Modifier.padding(end = MochiIndexBarDefaults.Width) else Modifier),
            ) { measurables, constraints ->
                val total = constraints.maxWidth
                val tile = TileSize.roundToPx()
                val cell = total / columns
                val placeables = measurables.map { it.measure(Constraints(minWidth = cell, maxWidth = cell)) }
                val step = (total - tile) / (columns - 1f).coerceAtLeast(1f)
                layout(total, placeables.maxOfOrNull { it.height } ?: 0) {
                    placeables.forEachIndexed { i, p -> p.place((tile / 2f + step * i - cell / 2f).roundToInt(), 0) }
                }
            }
        }
    }
}

/** 让这一项和下一项只隔 [gap]：报告高度少掉多余的分组间距，内容照常画 */
@Composable
private fun Modifier.keepBelow(gap: Dp): Modifier {
    val spacing = LocalMochiListItemSpacing.current
    return layout { m, c ->
        val p = m.measure(c)
        val cut = (spacing - gap).roundToPx().coerceIn(0, p.height)
        layout(p.width, p.height - cut) { p.place(0, 0) }
    }
}

@Composable
private fun IconCell(name: String, style: MochiIconStyle, labelStyle: TextStyle, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val onClick = remember(name, onPick) {
        {
            onPick(name)
        }
    }
    Column(
        modifier
            .mochiPressDeform()
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .semantics { contentDescription = name },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(TileSize)
                .background(MochiDefaults.groupedContainer(), IconTileShape),
            contentAlignment = Alignment.Center,
        ) {
            MochiIonicon(name, Modifier, style = style, tint = cs.onSurface, size = 28.dp)
        }
        Text(
            name,
            style = labelStyle,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        )
    }
}

/** 图标详情面板：复用外层已异步加载的 [info]，且矢量解析推迟到面板内容真正组合时执行 */
@Composable
private fun IconSheet(state: MochiSheetState, name: String, info: MochiIconInfo?, onCopy: (String) -> Unit) {
    var style by rememberSaveable { mutableIntStateOf(0) }
    MochiSheet(state) {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        val context = LocalContext.current
        val vector = remember(name, style) { MochiIonicons.vector(context, name, StyleValues[style]) }
        val code = if (style == 0) {
            "MochiIonicon(\"$name\")"
        } else {
            "MochiIonicon(\"$name\", style = MochiIconStyle.${StyleValues[style].name})"
        }
        MochiSheetScaffold(
            header = {
                MochiSheetHeader(
                    name,
                    actions = {
                        MochiBarIconButton({
                            state.hide()
                        }, Modifier.semantics { contentDescription = tr("关闭", "Close", "Cerrar") }) { Glyph(DemoIcons.CLOSE, cs.onSurface) }
                    },
                )
            },
        ) {
            IconStylePreview(
                name,
                info,
                style,
                { style = it },
                tileSize = 120.dp,
                tileColor = MochiDefaults.groupedContainer(),
                tileShape = SheetTileShape,
            ) {
                if (hasAnimatedSymbol(name)) {
                    AnimatedSymbolIcon(name, StyleValues[style], cs.onSurface, 76.dp)
                } else if (vector !=
                    null
                ) {
                    MochiMorphIcon(vector, tint = cs.onSurface, size = 76.dp)
                }
            }
            MochiSegmentedControl(style, { style = it }, StyleNames, Modifier.fillMaxWidth())
            if (info != null) {
                val missing = StyleValues.filterNot(info::has).map { StyleNames[StyleValues.indexOf(it)] }
                Text(
                    buildString {
                        append(tr("中文关键词：")).append(info.keywordsZh.joinToString(tr("、")))
                        append('\n').append(tr("西班牙语关键词：")).append(info.keywordsEs.joinToString(tr("、")))
                        if (info.tags.isNotEmpty()) append(tr("\n英文标签：")).append(info.tags.joinToString(", "))
                        if (missing.isNotEmpty()) append(tr("\n没有")).append(missing.joinToString(tr("、"))).append(tr("画法，用实心代替"))
                    },
                    style = ts.subhead,
                    color = cs.onSurfaceVariant,
                )
            }
            if (hasAnimatedSymbol(name)) {
                Text(tr("动态图标预览", "Animated icon preview", "Vista previa animada"))
                Code("implementation(\"io.github.feice11:mochi-compose:0.3.0\")\nimplementation(\"io.github.feice11:mochi-icons:0.3.0\")")
                Text(
                    tr(
                        "从演示复制 AnimatedSymbolIcon.kt 和 AnimatedWeatherIcon.kt。",
                        "Copy AnimatedSymbolIcon.kt and AnimatedWeatherIcon.kt from the demo.",
                        "Copia AnimatedSymbolIcon.kt y AnimatedWeatherIcon.kt de la demo.",
                    ),
                )
                Code(animatedSymbolSample(name))
                MochiButton({ onCopy(animatedSymbolSample(name)) }, Modifier.fillMaxWidth()) { Text(tr("复制代码")) }
            }
            Code(code)
            MochiButton({ onCopy(code) }, Modifier.fillMaxWidth()) { Text(tr("复制代码")) }
        }
    }
}

@Composable
private fun IconStylePreview(
    name: String,
    info: MochiIconInfo?,
    style: Int,
    onStyleChange: (Int) -> Unit,
    tileSize: Dp,
    tileColor: Color,
    tileShape: Shape,
    modifier: Modifier = Modifier,
    bounce: Int = 0,
    content: @Composable () -> Unit,
) {
    val canToggle = info?.supportsStyleMorph == true
    val isFilled = StyleValues[style] == MochiIconStyle.Filled
    val action = if (isFilled) tr("显示描边图标") else tr("显示实心图标")
    val actualStyle = if (info != null && !info.has(StyleValues[style])) MochiIconStyle.Filled else StyleValues[style]
    val styleName = StyleNames[StyleValues.indexOf(actualStyle)]
    val interaction = if (canToggle) {
        Modifier.clickable(interactionSource = null, indication = null, role = Role.Button, onClickLabel = action) {
            onStyleChange(StyleValues.indexOf(if (isFilled) MochiIconStyle.Outline else MochiIconStyle.Filled))
        }
    } else {
        Modifier
    }
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.size(tileSize).background(tileColor, tileShape).mochiBounce(bounce.takeIf { it > 0 }).then(interaction).semantics {
                contentDescription = name
                stateDescription = styleName
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier, contentAlignment = Alignment.Center) { content() }
        }
        if (canToggle) {
            Text(tr("轻点图标切换描边与实心"), style = MochiTheme.textStyles.footnote, color = MochiTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val MochiIconInfo.supportsStyleMorph: Boolean
    get() = has(MochiIconStyle.Outline) && has(MochiIconStyle.Filled)

private val ArrowFamilies = setOf(
    "arrow", "chevron", "caret", "return", "swap", "trending", "expand", "contract", "resize", "move",
    "enter", "exit", "log", "open", "reload", "refresh", "repeat", "sync", "shuffle", "push",
)

private enum class IconCategory(val titleKey: String, val matches: (MochiIconInfo) -> Boolean) {
    All("全部", { true }),
    Arrows("箭头", { it.name.substringBefore('-') in ArrowFamilies || "arrow" in it.tags || "chevron" in it.tags }),
    Media(
        "媒体",
        Regex(
            "^(play|pause|stop|musical|volume|mic|videocam|film|camera|image|albums|radio-?$|recording|headset|disc|aperture|color|brush|easel|tv)",
        ),
    ),
    Devices(
        "设备",
        Regex(
            "^(phone|tablet|laptop|desktop|watch|print|hardware|server|battery|bluetooth|wifi|cellular|keypad|game|power|flashlight|calculator|save)",
        ),
    ),
    Communication("沟通", Regex("^(chat|mail|call|send|paper-plane|notifications|megaphone|share|at|people|person|link|unlink)")),
    Weather(
        "天气",
        Regex("^(sunny|moon|cloud|rainy|snow|thunderstorm|partly|umbrella|thermometer|water|flame|leaf|earth|planet|flower|rose)"),
    ),
    Brands("品牌", Regex("^logo-")),
    Animated("动态图标", { hasAnimatedSymbol(it.name) }),
    Variants("描边", { it.supportsStyleMorph }),
    ;

    constructor(titleKey: String, pattern: Regex) : this(titleKey, { pattern.containsMatchIn(it.name) })
}

private val IconFilterOrder = listOf(IconCategory.All, IconCategory.Animated) + IconCategory.entries.filter {
    it != IconCategory.All && it != IconCategory.Animated
}

private val StyleNames get() = persistentListOf(tr("描边"), tr("实心"), tr("直角"))
private val StyleValues get() = listOf(MochiIconStyle.Outline, MochiIconStyle.Filled, MochiIconStyle.Sharp)
private val WeightNames get() = listOf(tr("极细"), tr("纤细"), tr("细"), tr("常规"), tr("中等"), tr("半粗"), tr("粗"), tr("特粗"), tr("极粗"))

private val TileSize = 56.dp
private val IconTileShape = MochiRoundedRectangle(16.dp)
private val TryItTileShape = MochiRoundedRectangle(36.dp)
private val SheetTileShape = MochiRoundedRectangle(32.dp)
