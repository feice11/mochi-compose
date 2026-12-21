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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 同一页面内的文字标签。默认平分宽度，长标题或标签较多时可开启 [scrollable]。 */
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
    val group = modifier
        .fillMaxWidth()
        .selectableGroup()
        .then(if (enabled) Modifier else Modifier.alpha(MochiDefaults.DisabledAlpha))
    val onSelectState = rememberUpdatedState(onSelect)
    val onTabClick: (Int) -> Unit = remember { { index -> onSelectState.value(index) } }
    val reduceMotion = mochiReduceMotion()
    val previewOnly = LocalMochiPreviewOnly.current
    val fontCrossfade = LocalMochiFontCrossfade.current
    val tabShape = MochiTheme.shapes.small
    val labelLarge = MochiTheme.textStyles.labelLarge
    val tabStyle = remember(labelLarge) {
        labelLarge.copy(
            textAlign = TextAlign.Center,
            textMotion = labelLarge.textMotion ?: TextMotion.Animated,
        )
    }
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
                PageTab(
                    title = tabs[index],
                    index = index,
                    selected = index == selectedIndex,
                    onTabClick = onTabClick,
                    enabled = enabled,
                    previewOnly = previewOnly,
                    reduceMotion = reduceMotion,
                    fontCrossfade = fontCrossfade,
                    tabShape = tabShape,
                    tabStyle = tabStyle,
                    colors = colors,
                    scrollable = true,
                )
            }
        }
    } else {
        Row(group) {
            tabs.forEachIndexed { index, title ->
                PageTab(
                    title = title,
                    index = index,
                    selected = index == selectedIndex,
                    onTabClick = onTabClick,
                    enabled = enabled,
                    previewOnly = previewOnly,
                    reduceMotion = reduceMotion,
                    fontCrossfade = fontCrossfade,
                    tabShape = tabShape,
                    tabStyle = tabStyle,
                    colors = colors,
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
    index: Int,
    selected: Boolean,
    onTabClick: (Int) -> Unit,
    enabled: Boolean,
    previewOnly: Boolean,
    reduceMotion: Boolean,
    fontCrossfade: Boolean,
    tabShape: Shape,
    tabStyle: TextStyle,
    colors: MochiTabBarColors,
    scrollable: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = animateFloatAsState(
        if (selected) 1f else 0f,
        if (reduceMotion) snap() else MochiMotionTokens.Settle,
        label = "tab",
    )
    val onTabClickState = rememberUpdatedState(onTabClick)
    val onClick: () -> Unit = remember(index) { { onTabClickState.value(index) } }
    val selectedColorState = rememberUpdatedState(colors.selectedContent)
    val drawIndicator: DrawScope.() -> Unit = remember(progress) {
        {
            val stroke = MochiTabRowDefaults.IndicatorHeight.toPx()
            val y = size.height - stroke / 2f
            val dx = size.width * 0.32f * progress.value
            if (dx > 0f) {
                drawLine(selectedColorState.value, Offset(center.x - dx, y), Offset(center.x + dx, y), stroke, StrokeCap.Round)
            }
        }
    }
    Box(
        modifier
            .widthIn(min = MochiTabRowDefaults.MinHeight)
            .heightIn(min = MochiTabRowDefaults.MinHeight)
            .mochiFocusRing(tabShape, inset = 2.dp)
            .selectable(selected, null, mochiPressIndication(tabShape), enabled && !previewOnly, Role.Tab, onClick)
            .drawBehind(drawIndicator)
            .padding(horizontal = if (scrollable) MochiTabRowDefaults.HorizontalPadding else 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (fontCrossfade) {
            Text(title, color = lerp(colors.content, colors.selectedContent, progress.value), style = tabStyle)
        } else {
            val colorProducer = remember(colors.content, colors.selectedContent, progress) {
                ColorProducer { lerp(colors.content, colors.selectedContent, progress.value) }
            }
            BasicText(title, style = tabStyle, color = colorProducer)
        }
    }
}
