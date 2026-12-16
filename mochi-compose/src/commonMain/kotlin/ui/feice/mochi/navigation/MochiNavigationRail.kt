// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.BindGlassTabMotion
import ui.feice.mochi.basic.GlassTabState
import ui.feice.mochi.basic.LocalTabBarLink
import ui.feice.mochi.basic.MochiBadgedBox
import ui.feice.mochi.basic.MochiTabBarBehavior
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.TabBarState
import ui.feice.mochi.basic.drawTabIndicator
import ui.feice.mochi.basic.scaleAround
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.barGlassSource
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.rememberSolidBackdrop
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 常驻导航侧栏。默认采用贴紧起始边、自顶向下通高排布的 [MochiNavigationRailStyle.Docked] 样式，
 * 背景融入页面画布（玻璃主题下使用栏玻璃材质），选中胶囊在项目间连续平移并支持随时打断与上下拖选；
 * 可通过 [dividersAfter] 在指定索引后插入分组短分隔线，通过 [footer] 在底部固定辅助入口（如设置），
 * 或传 `style = MochiNavigationRailStyle.Floating` 切换为垂直居中的独立胶囊容器。
 */
@Composable
public fun MochiNavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showLabels: Boolean = true,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    style: MochiNavigationRailStyle = MochiNavigationRailDefaults.Style,
    dividersAfter: Set<Int> = emptySet(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    NavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        enabled = enabled,
        showLabels = showLabels,
        colors = colors,
        behavior = MochiTabBarDefaults.behavior(),
        style = style,
        dividersAfter = dividersAfter,
        footer = footer,
        modifier = modifier,
    )
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiNavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showLabels: Boolean = true,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
) {
    MochiNavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        enabled = enabled,
        showLabels = showLabels,
        colors = colors,
        style = MochiNavigationRailDefaults.Style,
    )
}

/**
 * 常驻侧栏底部固定区域（[MochiNavigationRail] 的 `footer` 插槽）的目的地或操作项，
 * 保持与上方主导航一致的图标在上、标签在下排布与键盘同心连续圆角焦点环。
 */
@Composable
public fun MochiNavigationRailItem(
    item: MochiTabItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    showLabel: Boolean = true,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
) {
    val density = LocalDensity.current
    val rowHeight = railDockedRowHeight(showLabel, density)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reduce = mochiReduceMotion()
    val highlight by animateFloatAsState(
        targetValue = when {
            selected -> 1f
            pressed -> 0.55f
            else -> 0f
        },
        animationSpec = if (reduce) snap() else MochiMotionTokens.PressRelease,
        label = "railFooterItem",
    )
    val tint = lerp(colors.content, colors.selectedContent, if (selected) 1f else 0f)
    val previewOnly = LocalMochiPreviewOnly.current
    val indicatorHeight = if (showLabel) MochiNavigationRailDefaults.IndicatorHeight else DockedIconOnlyIndicatorHeight
    val indicatorTop = if (showLabel) DockedIndicatorTop else (rowHeight - indicatorHeight) / 2
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .alpha(if (enabled) 1f else MochiDefaults.DisabledAlpha)
            .then(if (previewOnly) Modifier else Modifier.mochiFocusRing(MochiCapsule, inset = 2.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && !previewOnly,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { if (!showLabel) contentDescription = item.label }
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(indicatorTop))
        Box(
            modifier = Modifier
                .size(MochiNavigationRailDefaults.IndicatorWidth, indicatorHeight)
                .then(
                    if (highlight > 0.005f) {
                        val alpha = if (selected) colors.indicator.alpha else colors.indicator.alpha * 0.7f * highlight
                        Modifier.background(colors.indicator.copy(alpha = alpha), MochiCapsule)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            RailIconContent(item = item, active = selected, tint = tint, colors = colors)
        }
        if (showLabel) {
            Spacer(Modifier.height(DockedLabelGap))
            MochiBlurText(
                item.label,
                color = tint,
                style = MochiTheme.textStyles.labelMedium.copy(textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                contentAlignment = Alignment.Center,
            )
        }
    }
}

@Composable
private fun railDockedRowHeight(showLabels: Boolean, density: androidx.compose.ui.unit.Density): Dp = if (showLabels) {
    val line = MochiTheme.textStyles.labelMedium.lineHeight
    with(density) { maxOf(60.dp, 42.dp + (if (line.isSp) line else 16.sp).toDp()) }
} else {
    MochiNavigationRailDefaults.MinItemHeight
}

@Composable
internal fun NavigationRail(
    items: ImmutableList<MochiTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
    showLabels: Boolean,
    colors: MochiTabBarColors,
    behavior: MochiTabBarBehavior,
    modifier: Modifier = Modifier,
    style: MochiNavigationRailStyle = MochiNavigationRailDefaults.Style,
    dividersAfter: Set<Int> = emptySet(),
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val count = items.size
    if (count == 0) return
    val docked = style == MochiNavigationRailStyle.Docked
    val scroll = rememberScrollState()
    val overscroll = rememberMochiOverscrollEffect()
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val selected by rememberUpdatedState(selectedIndex)
    val valid = selected in items.indices
    val select by rememberUpdatedState(onSelect)
    val link = LocalTabBarLink.current
    val reduce = mochiReduceMotion()
    val density = LocalDensity.current
    val rowHeight = if (docked) {
        railDockedRowHeight(showLabels, density)
    } else if (showLabels) {
        val line = MochiTheme.textStyles.labelMedium.lineHeight
        with(density) { maxOf(64.dp, 44.dp + (if (line.isSp) line else 16.sp).toDp()) }
    } else {
        MochiNavigationRailDefaults.MinItemHeight
    }
    val step = with(density) { rowHeight.roundToPx().toFloat() }
    val verticalPad = if (docked) MochiNavigationRailDefaults.Padding else RailInset
    val padPx = with(density) { verticalPad.roundToPx().toFloat() }
    val edge = with(density) { RailInset.roundToPx().toFloat() }
    val dividerSlotPx = with(density) { RailDividerSlotHeight.roundToPx().toFloat() }
    val indicatorWidth = MochiNavigationRailDefaults.IndicatorWidth
    val indicatorHeight = when {
        !docked -> rowHeight
        showLabels -> MochiNavigationRailDefaults.IndicatorHeight
        else -> DockedIconOnlyIndicatorHeight
    }
    val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
    val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
    val indicatorTopOffsetPx = when {
        !docked -> 0f
        showLabels -> with(density) { DockedIndicatorTop.toPx() }
        else -> (step - indicatorHeightPx) * 0.5f
    }

    val itemOffsetsPx = remember(count, step, padPx, dividerSlotPx, dividersAfter) {
        val offsets = FloatArray(count)
        var acc = padPx
        for (i in 0 until count) {
            offsets[i] = acc
            acc += step
            if (i < count - 1 && i in dividersAfter) {
                acc += dividerSlotPx
            }
        }
        offsets
    }
    val totalContentHeightPx = remember(itemOffsetsPx, count, step, padPx) {
        if (count == 0) 0f else itemOffsetsPx[count - 1] + step + padPx
    }

    val haptics = rememberMochiHaptics(behavior.hapticProfile)
    val scope = rememberCoroutineScope()
    val fill = if (glassOn(GlassRole.Bar)) {
        val base = MochiDefaults.groupedBackground()
        rememberGlassFill(GlassRole.Bar, barGlassSource() ?: rememberSolidBackdrop { base }.source)
    } else {
        null
    }
    val solid = if (fill == null) remember { TabBarState(selected.coerceIn(0, count - 1).toFloat()) } else null
    val lens = if (fill != null) remember(scope) { GlassTabState(scope, selected.coerceIn(0, count - 1).toFloat()) } else null
    if (solid != null) {
        solid.reduceMotion = reduce
        LaunchedEffect(solid, selected) { solid.wake() }
        LaunchedEffect(solid, count, step, link, haptics) {
            solid.run(
                count,
                { link?.shown(count) ?: selected.coerceIn(0, count - 1) },
                haptics,
                { Size(step * count, step) },
                Offset.Zero,
                link,
            )
        }
    }
    if (lens != null) {
        lens.last = (count - 1).toFloat()
        lens.unitDp = step / density.density
        lens.reduceMotion = reduce
        BindGlassTabMotion(lens, link, count) { selected.coerceIn(0, count - 1) }
    }
    val glow = rememberMochiGlowState()
    val renderer = rememberMochiMetaballRenderer()
    val held = solid?.held ?: (lens?.held == true)
    val lift by animateFloatAsState(
        if (solid != null && held && !reduce) behavior.pressScale else 1f,
        if (reduce) {
            snap()
        } else if (held) {
            MochiMotionTokens.PressDown
        } else {
            MochiMotionTokens.PressRelease
        },
        label = "railPress",
    )

    // 选中块和手势共用分段线性偏移与实际滚动量，跨分组分隔线及滚动后均保持零偏差对齐。
    fun top(index: Float): Float {
        val origin = -scroll.value.toFloat()
        if (count <= 1) return origin + itemOffsetsPx[0] + index * step
        val clamped = index.coerceIn(0f, (count - 1).toFloat())
        val lo = clamped.toInt().coerceIn(0, count - 1)
        val hi = (lo + 1).coerceAtMost(count - 1)
        val base = if (lo == hi) {
            itemOffsetsPx[lo] + (index - lo) * step
        } else {
            itemOffsetsPx[lo] + (itemOffsetsPx[hi] - itemOffsetsPx[lo]) * (clamped - lo)
        }
        return origin + base
    }

    fun indexAt(y: Float): Float {
        val localY = y + scroll.value.toFloat()
        val firstCenter = itemOffsetsPx[0] + step * 0.5f
        if (localY <= firstCenter || count <= 1) return (localY - firstCenter) / step
        val lastCenter = itemOffsetsPx[count - 1] + step * 0.5f
        if (localY >= lastCenter) return (count - 1) + (localY - lastCenter) / step
        for (i in 0 until count - 1) {
            val c0 = itemOffsetsPx[i] + step * 0.5f
            val c1 = itemOffsetsPx[i + 1] + step * 0.5f
            if (localY <= c1) {
                return i + (localY - c0) / (c1 - c0)
            }
        }
        return (count - 1).toFloat()
    }

    fun position() = solid?.pos ?: checkNotNull(lens).value

    LaunchedEffect(scroll, selected, viewportHeightPx, itemOffsetsPx, step) {
        if (!valid || viewportHeightPx <= 0) return@LaunchedEffect
        val itemTop = itemOffsetsPx[selected].roundToInt()
        val itemBottom = (itemOffsetsPx[selected] + step).roundToInt()
        if (itemTop < scroll.value) {
            scroll.scrollTo(itemTop)
        } else if (itemBottom > scroll.value + viewportHeightPx) {
            scroll.scrollTo((itemBottom - viewportHeightPx).coerceAtLeast(0))
        }
    }

    val dividerColor = MochiTheme.colorScheme.outlineVariant
    val hairlineColor = dividerColor.copy(alpha = 0.45f)

    @Composable
    fun DestinationsViewport(cellColors: MochiTabBarColors, modifier: Modifier = Modifier) {
        val clipShape = if (docked) RectangleShape else MochiCapsule
        Box(
            modifier
                .selectableGroup()
                .then(
                    if (enabled) {
                        Modifier.railGestures(
                            solid = solid,
                            lens = lens,
                            scroll = scroll,
                            count = count,
                            step = step,
                            haptics = haptics,
                            indexAt = ::indexAt,
                            selected = { selected },
                            onSelect = { select(it) },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            RailGlassLens(
                style = style,
                fill = fill,
                lens = lens,
                colors = colors,
                indicatorWidth = indicatorWidth,
                indicatorHeight = indicatorHeight,
                indicatorTopOffsetPx = indicatorTopOffsetPx,
                showLens = valid || held,
                top = ::top,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .clip(clipShape)
                    .then(if (enabled) Modifier.mochiPressGlow(glow, clipShape) else Modifier)
                    .drawBehind {
                        if (solid == null || (!valid && !held)) return@drawBehind
                        fun cell(index: Float): Rect = if (docked) {
                            val left = (size.width - indicatorWidthPx) * 0.5f
                            val y = top(index) + indicatorTopOffsetPx
                            Rect(left, y, left + indicatorWidthPx, y + indicatorHeightPx)
                        } else {
                            Rect(edge, top(index), size.width - edge, top(index) + step)
                        }
                        val stretch = jellyStretch(solid.vel) * behavior.gel
                        val cross = jellyCrossScale(stretch) * (1f + (lift - 1f) * 0.35f)
                        val rect = cell(solid.pos).scaleAround(cross, (1f + stretch) * lift)
                        drawTabIndicator(solid, rect, step, renderer, colors, glow, behavior.fuseRadius.toPx(), true, ::cell)
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { viewportHeightPx = it.height }
                        .verticalScroll(scroll, enabled = enabled)
                        .mochiContainedScroll(overscroll)
                        .padding(vertical = verticalPad),
                ) {
                    for (index in 0 until count) {
                        RailDestination(
                            item = items[index],
                            selected = index == selected,
                            enabled = enabled,
                            showLabels = showLabels,
                            docked = docked,
                            indicatorHeight = indicatorHeight,
                            colors = cellColors,
                            selectedness = { if (valid || held) 1f - abs(position() - index).coerceIn(0f, 1f) else 0f },
                            onClick = { select(index) },
                            modifier = Modifier.fillMaxWidth().height(rowHeight),
                        )
                        if (index < count - 1 && index in dividersAfter) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(RailDividerSlotHeight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(MochiNavigationRailDefaults.DividerWidth, 1.dp)
                                        .background(dividerColor),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (docked) {
        Box(
            modifier = modifier
                .width(MochiNavigationRailDefaults.Width)
                .fillMaxHeight()
                .alpha(if (enabled || link != null) 1f else MochiDefaults.DisabledAlpha),
        ) {
            RailSurface(
                style = style,
                fill = fill,
                colors = colors,
                hairlineColor = hairlineColor,
            ) { cellColors ->
                Column(Modifier.fillMaxSize()) {
                    DestinationsViewport(
                        cellColors = cellColors,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds(),
                    )
                    if (footer != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = MochiNavigationRailDefaults.Padding),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            content = footer,
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .width(MochiNavigationRailDefaults.Width)
                .fillMaxHeight()
                .padding(horizontal = MochiNavigationRailDefaults.Padding)
                .alpha(if (enabled || link != null) 1f else MochiDefaults.DisabledAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(with(density) { totalContentHeightPx.toDp() })
                        .then(if (fill == null) Modifier.background(colors.container, MochiCapsule) else Modifier),
                ) {
                    RailSurface(
                        style = style,
                        fill = fill,
                        colors = colors,
                        hairlineColor = hairlineColor,
                    ) { cellColors ->
                        DestinationsViewport(
                            cellColors = cellColors,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
            }
            if (footer != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = MochiNavigationRailDefaults.Padding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = footer,
                )
            }
        }
    }
}

internal val RailInset = 4.dp
private val DockedIndicatorTop = 4.dp
private val DockedLabelGap = 4.dp
private val DockedIconOnlyIndicatorHeight = 36.dp
private val RailDividerSlotHeight = 17.dp

@Composable
private fun RailDestination(
    item: MochiTabItem,
    selected: Boolean,
    enabled: Boolean,
    showLabels: Boolean,
    docked: Boolean,
    indicatorHeight: Dp,
    colors: MochiTabBarColors,
    selectedness: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = selectedness()
    val tint = lerp(colors.content, colors.selectedContent, fraction)
    val active = fraction >= 0.5f
    val previewOnly = LocalMochiPreviewOnly.current
    if (docked) {
        Column(
            modifier = modifier
                .then(if (previewOnly) Modifier else Modifier.mochiFocusRing(MochiCapsule, inset = 2.dp))
                .selectable(selected, null, null, enabled && !previewOnly, Role.Tab, onClick)
                .semantics { if (!showLabels) contentDescription = item.label }
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val topGap = if (showLabels) DockedIndicatorTop else (MochiNavigationRailDefaults.MinItemHeight - indicatorHeight) / 2
            Spacer(Modifier.height(topGap))
            Box(
                modifier = Modifier.size(MochiNavigationRailDefaults.IndicatorWidth, indicatorHeight),
                contentAlignment = Alignment.Center,
            ) {
                RailIconContent(item = item, active = active, tint = tint, colors = colors)
            }
            if (showLabels) {
                Spacer(Modifier.height(DockedLabelGap))
                MochiBlurText(
                    item.label,
                    color = tint,
                    style = MochiTheme.textStyles.labelMedium.copy(textAlign = TextAlign.Center),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    contentAlignment = Alignment.Center,
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .then(if (previewOnly) Modifier else Modifier.mochiFocusRing(MochiCapsule, inset = 2.dp))
                .selectable(selected, null, null, enabled && !previewOnly, Role.Tab, onClick)
                .semantics { if (!showLabels) contentDescription = item.label }
                .padding(horizontal = MochiNavigationRailDefaults.Padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            RailIconContent(item = item, active = active, tint = tint, colors = colors)
            if (showLabels) {
                MochiBlurText(
                    item.label,
                    color = tint,
                    style = MochiTheme.textStyles.labelMedium.copy(textAlign = TextAlign.Center),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    contentAlignment = Alignment.Center,
                )
            }
        }
    }
}

@Composable
private fun RailIconContent(item: MochiTabItem, active: Boolean, tint: Color, colors: MochiTabBarColors) {
    MochiBadgedBox(item.badge, color = colors.badge, contentColor = colors.onBadge) {
        val vectors = item.vectors
        when {
            vectors != null -> MochiMorphIcon(
                if (active || glassOn(GlassRole.Bar)) vectors.selectedIcon else vectors.icon,
                tint = tint,
                size = vectors.size,
            )

            item.selectedIcon == null -> item.icon(tint)

            else -> MochiBlurCrossfade(active || glassOn(GlassRole.Bar)) { filled ->
                (if (filled) item.selectedIcon else item.icon)(tint)
            }
        }
    }
}
