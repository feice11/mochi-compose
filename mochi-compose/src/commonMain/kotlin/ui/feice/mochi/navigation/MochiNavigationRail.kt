// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiBadgedBox
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 与正文并排的常驻导航栏。父布局提供有限高度并处理系统栏。可与底部标签栏共用目的地。 */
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
    val state = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    LaunchedEffect(state, selectedIndex, items.size) {
        if (selectedIndex !in items.indices) return@LaunchedEffect
        // 只在选中项或视口变化时定位，用户滚动查看其它目的地时不抢回位置。
        snapshotFlow { state.layoutInfo.viewportSize }.collect { viewport ->
            if (viewport.height == 0) return@collect
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.find { it.index == selectedIndex }
            if (item == null || item.offset < layout.viewportStartOffset || item.offset + item.size > layout.viewportEndOffset) {
                state.scrollToItem(selectedIndex)
            }
        }
    }
    LazyColumn(
        modifier = modifier.width(MochiNavigationRailDefaults.Width).fillMaxHeight()
            .background(colors.container).selectableGroup().mochiContainedScroll(overscroll),
        state = state,
        overscrollEffect = overscroll,
        contentPadding = PaddingValues(MochiNavigationRailDefaults.Padding),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(items.size) { index ->
            RailDestination(items[index], index == selectedIndex, enabled, showLabels, colors) { onSelect(index) }
        }
    }
}

@Composable
private fun RailDestination(
    item: MochiTabItem,
    selected: Boolean,
    enabled: Boolean,
    showLabels: Boolean,
    colors: MochiTabBarColors,
    onClick: () -> Unit,
) {
    val fraction = animateFloatAsState(
        if (selected) 1f else 0f,
        if (mochiReduceMotion()) snap() else MochiMotionTokens.Control,
        label = "rail",
    )
    val tint = lerp(colors.content, colors.selectedContent, fraction.value)
    val shape = MochiTheme.shapes.large
    Column(
        modifier = Modifier.fillMaxWidth().heightIn(min = MochiNavigationRailDefaults.MinItemHeight)
            .alpha(if (enabled) 1f else MochiDefaults.DisabledAlpha)
            .background(lerp(colors.container, colors.indicator, fraction.value), shape)
            .selectable(selected, null, mochiPressIndication(shape), enabled, Role.Tab, onClick)
            .semantics { if (!showLabels) contentDescription = item.label }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        MochiBadgedBox(item.badge, color = colors.badge, contentColor = colors.onBadge) {
            MochiBlurCrossfade(selected && item.selectedIcon != null) { active ->
                val icon = if (active) item.selectedIcon ?: item.icon else item.icon
                icon(tint)
            }
        }
        if (showLabels) {
            Text(item.label, color = tint, style = MochiTheme.textStyles.labelMedium.copy(textAlign = TextAlign.Center))
        }
    }
}
