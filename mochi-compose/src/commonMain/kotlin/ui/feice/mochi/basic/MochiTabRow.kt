// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 页面里的一排文字标签，用来切换同一主题下的内容，例如「全部、未读、已归档」。
 * 切换应用的主要页面用 [MochiTabBar]，两到五个简短选项也可以用 [MochiSegmentedControl]。
 *
 * @param tabs 标签文字。
 * @param selectedIndex 当前标签的序号，从 0 开始。
 * @param onSelect 切换标签时调用，参数是新的序号。
 * @param scrollable 标签较多或文字较长时设为 `true`，可以横向滚动。为 `false` 时平分宽度。
 */
@Composable
public fun MochiTabRow(
    tabs: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
) {
    val group = modifier.fillMaxWidth().selectableGroup().alpha(if (enabled) 1f else MochiDefaults.DisabledAlpha)
    if (scrollable) {
        val state = rememberLazyListState()
        LaunchedEffect(selectedIndex, tabs.size) {
            if (selectedIndex in tabs.indices) {
                val layout = state.layoutInfo
                val tab = layout.visibleItemsInfo.find { it.index == selectedIndex }
                if (tab == null || tab.offset < 0 || tab.offset + tab.size > layout.viewportEndOffset) {
                    state.scrollToItem(selectedIndex)
                }
            }
        }
        LazyRow(group, state) {
            items(tabs.size) { index ->
                PageTab(tabs[index], index == selectedIndex, { onSelect(index) }, enabled, colors, scrollable = true)
            }
        }
    } else {
        Row(group) {
            tabs.forEachIndexed { index, title ->
                PageTab(
                    title,
                    index == selectedIndex,
                    { onSelect(index) },
                    enabled,
                    colors,
                    scrollable = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PageTab(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    colors: MochiTabBarColors,
    scrollable: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = animateFloatAsState(
        if (selected) 1f else 0f,
        if (mochiReduceMotion()) snap() else MochiMotionTokens.Settle,
        label = "tab",
    )
    val tint = lerp(colors.content, colors.selectedContent, progress.value)
    val previewOnly = LocalMochiPreviewOnly.current
    val tabShape = MochiTheme.shapes.small
    Box(
        modifier
            .widthIn(min = MochiTabRowDefaults.MinHeight)
            .heightIn(min = MochiTabRowDefaults.MinHeight)
            .mochiFocusRing(tabShape, inset = 2.dp)
            .selectable(selected, null, mochiPressIndication(tabShape), enabled && !previewOnly, Role.Tab, onClick)
            .drawBehind {
                val stroke = MochiTabRowDefaults.IndicatorHeight.toPx()
                val y = size.height - stroke / 2f
                val dx = size.width * 0.32f * progress.value
                if (dx > 0f) {
                    drawLine(colors.selectedContent, Offset(center.x - dx, y), Offset(center.x + dx, y), stroke, StrokeCap.Round)
                }
            }
            .padding(horizontal = if (scrollable) MochiTabRowDefaults.HorizontalPadding else 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, color = tint, style = MochiTheme.textStyles.labelLarge.copy(textAlign = TextAlign.Center))
    }
}
