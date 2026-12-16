// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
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

/** 常驻导航栏。拖动选中块切换目的地。放不下全部项目时，从其他项起拖可以滚动列表。 */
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
    NavigationRail(items, selectedIndex, onSelect, enabled, showLabels, colors, MochiTabBarDefaults.behavior(), modifier)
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
) {
    val count = items.size
    if (count == 0) return
    val list = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val selected by rememberUpdatedState(selectedIndex)
    val valid = selected in items.indices
    val select by rememberUpdatedState(onSelect)
    val link = LocalTabBarLink.current
    val reduce = mochiReduceMotion()
    val density = LocalDensity.current
    val rowHeight = if (showLabels) {
        val line = MochiTheme.textStyles.labelMedium.lineHeight
        with(density) { maxOf(64.dp, 44.dp + (if (line.isSp) line else 16.sp).toDp()) }
    } else {
        MochiNavigationRailDefaults.MinItemHeight
    }
    val step = with(density) { rowHeight.roundToPx().toFloat() }
    val edge = with(density) { RailInset.roundToPx().toFloat() }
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

    // 选中块和手势都用列表的实际滚动偏移，首项离开视口后仍在同一坐标系中。
    fun origin() = edge - list.firstVisibleItemIndex * step - list.firstVisibleItemScrollOffset
    fun top(index: Float) = origin() + index * step
    fun position() = solid?.pos ?: checkNotNull(lens).value

    LaunchedEffect(list, selected, count, step) {
        if (!valid) return@LaunchedEffect
        snapshotFlow { list.layoutInfo.viewportSize }.collect { viewport ->
            if (viewport.height == 0) return@collect
            val layout = list.layoutInfo
            val item = layout.visibleItemsInfo.find { it.index == selected }
            if (item == null || item.offset < layout.viewportStartOffset || item.offset + item.size > layout.viewportEndOffset) {
                list.scrollToItem(selected)
            }
        }
    }
    Box(
        modifier.width(MochiNavigationRailDefaults.Width).fillMaxHeight()
            .padding(horizontal = MochiNavigationRailDefaults.Padding)
            .alpha(if (enabled || link != null) 1f else MochiDefaults.DisabledAlpha),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().height(with(density) { (step * count + edge * 2).toDp() })
                .then(if (fill == null) Modifier.background(colors.container, MochiCapsule) else Modifier)
                .selectableGroup()
                .then(
                    if (enabled) {
                        Modifier.railGestures(
                            solid, lens, list, count, step, haptics,
                            indexAt = { (it - origin()) / step - 0.5f },
                            selected = { selected },
                            onSelect = { select(it) },
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            RailSurface(fill, lens, colors, rowHeight, valid || held, ::top) { cellColors ->
                Box(
                    Modifier.matchParentSize().clip(MochiCapsule)
                        .then(if (enabled) Modifier.mochiPressGlow(glow, MochiCapsule) else Modifier)
                        .drawBehind {
                            if (solid == null || (!valid && !held)) return@drawBehind
                            fun cell(index: Float) = Rect(edge, top(index), size.width - edge, top(index) + step)
                            val stretch = jellyStretch(solid.vel) * behavior.gel
                            val cross = jellyCrossScale(stretch) * (1f + (lift - 1f) * 0.35f)
                            val rect = cell(solid.pos).scaleAround(cross, (1f + stretch) * lift)
                            drawTabIndicator(solid, rect, step, renderer, colors, glow, behavior.fuseRadius.toPx(), true, ::cell)
                        },
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().mochiContainedScroll(overscroll),
                        state = list,
                        userScrollEnabled = enabled,
                        overscrollEffect = overscroll,
                        contentPadding = PaddingValues(vertical = RailInset),
                    ) {
                        items(count) { index ->
                            RailDestination(
                                items[index],
                                index == selected,
                                enabled,
                                showLabels,
                                cellColors,
                                { if (valid || held) 1f - abs(position() - index).coerceIn(0f, 1f) else 0f },
                                onClick = { select(index) },
                                modifier = Modifier.fillMaxWidth().height(rowHeight),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal val RailInset = 4.dp

@Composable
private fun RailDestination(
    item: MochiTabItem,
    selected: Boolean,
    enabled: Boolean,
    showLabels: Boolean,
    colors: MochiTabBarColors,
    selectedness: () -> Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = selectedness()
    val tint = lerp(colors.content, colors.selectedContent, fraction)
    val active = fraction >= 0.5f
    val previewOnly = LocalMochiPreviewOnly.current
    Column(
        modifier
            .then(if (previewOnly) Modifier else Modifier.mochiFocusRing(MochiCapsule, inset = 2.dp))
            .selectable(selected, null, null, enabled && !previewOnly, Role.Tab, onClick)
            .semantics { if (!showLabels) contentDescription = item.label }
            .padding(horizontal = MochiNavigationRailDefaults.Padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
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
