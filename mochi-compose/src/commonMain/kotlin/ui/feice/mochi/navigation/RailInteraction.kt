// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.GlassTabState
import ui.feice.mochi.basic.LensGrowX
import ui.feice.mochi.basic.LensGrowY
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.TabBarState
import ui.feice.mochi.basic.TabDragHandoffSpan
import ui.feice.mochi.basic.TabDragSlop
import ui.feice.mochi.basic.TabDragTracker
import ui.feice.mochi.basic.lensStretchScaleX
import ui.feice.mochi.basic.lensStretchScaleY
import ui.feice.mochi.basic.tabLens
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.LocalMochiGlassDark
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.utils.MochiHaptics

/** 只接管拖选。轻点、键盘和无障碍点击都由各项的 selectable 处理。 */
internal fun Modifier.railGestures(
    solid: TabBarState?,
    lens: GlassTabState?,
    scroll: ScrollState,
    count: Int,
    step: Float,
    haptics: MochiHaptics,
    indexAt: (Float) -> Float,
    selected: () -> Int,
    onSelect: (Int) -> Unit,
): Modifier = pointerInput(solid, lens, scroll, count, step, haptics) {
    val tracker = TabDragTracker(TabDragSlop.toPx(), TabDragHandoffSpan.toPx())
    awaitEachGesture {
        val down = awaitFirstDown(pass = PointerEventPass.Initial)
        val start = tracker.onDown(down.position.y, count, indexAt)
        val scrollable = scroll.canScrollBackward || scroll.canScrollForward
        if (scrollable && (start != selected() || scroll.isScrollInProgress)) return@awaitEachGesture
        solid?.apply {
            finger = start.toFloat()
            held = true
        }
        lens?.press(start.toFloat(), down.position.y)
        var tick = start
        var target: Int? = null
        var releaseTarget: Int? = null
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) break
                if (!change.pressed) {
                    if (tracker.dragging) {
                        target = tracker.currentIndex.roundToInt().coerceIn(0, count - 1)
                        releaseTarget = target
                        change.consume()
                    } else if (
                        start in 0 until count &&
                        change.position.x in 0f..size.width.toFloat() &&
                        change.position.y in 0f..size.height.toFloat() &&
                        indexAt(change.position.y).roundToInt().coerceIn(0, count - 1) == start
                    ) {
                        // 轻点在原按下项内正常松开：不消费事件以交由 selectable 触发 onClick，同时锁定释放目标防止指示器往旧项回抽
                        releaseTarget = start
                    }
                    break
                }
                val y = change.position.y
                if (tracker.onMove(y, indexAt)) {
                    solid?.finger = tracker.currentIndex
                    lens?.drag(tracker.currentIndex, tracker.effectiveDragDx(y), y)
                    val next = tracker.currentIndex.roundToInt().coerceIn(0, count - 1)
                    if (lens != null && next != tick) {
                        tick = next
                        haptics.tick()
                    }
                }
                if (tracker.dragging) change.consume()
            }
        } finally {
            solid?.release(releaseTarget)
            lens?.release((releaseTarget ?: selected()).toFloat())
        }
        if (tracker.dragging && target != null) onSelect(target)
    }
}

@Composable
internal fun BoxScope.RailSurface(
    style: MochiNavigationRailStyle,
    fill: GlassFill?,
    colors: MochiTabBarColors,
    hairlineColor: Color,
    content: @Composable BoxScope.(MochiTabBarColors) -> Unit,
) {
    // 在外观设置里切换玻璃时，保留列表、图标和进行中的文字过渡。
    val currentContent by rememberUpdatedState(content)
    val cells = remember {
        movableContentOf<BoxScope, MochiTabBarColors> { scope, palette -> currentContent(scope, palette) }
    }
    if (fill == null) {
        cells(this, colors)
        return
    }
    val docked = style == MochiNavigationRailStyle.Docked
    GlassSurface(
        fill = fill,
        cornerRadius = if (docked) 0.dp else null,
        glow = null,
        modifier = Modifier
            .matchParentSize()
            .then(
                if (docked) {
                    Modifier.drawWithContent {
                        drawContent()
                        val stroke = 1f
                        val x = size.width - stroke * 0.5f
                        drawLine(
                            color = hairlineColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = stroke,
                        )
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        val adaptive = fill.material.adaptive
        val foreground = LocalContentColor.current
        Box(Modifier.fillMaxSize()) {
            cells(this, if (adaptive) colors.copy(content = foreground) else colors)
        }
    }
}

@Composable
internal fun BoxScope.RailGlassLens(
    style: MochiNavigationRailStyle,
    fill: GlassFill?,
    lens: GlassTabState?,
    colors: MochiTabBarColors,
    indicatorWidth: Dp,
    indicatorHeight: Dp,
    indicatorTopOffsetPx: Float,
    showLens: Boolean,
    top: (Float) -> Float,
) {
    if (fill == null || lens == null || !showLens) return
    val docked = style == MochiNavigationRailStyle.Docked
    val dark = LocalMochiGlassDark.current
    val clipShape = if (docked) RectangleShape else MochiCapsule
    Box(
        Modifier
            .matchParentSize()
            .clip(clipShape)
            .then(if (docked) Modifier else Modifier.padding(horizontal = RailInset)),
    ) {
        val lensSizing = if (docked) {
            Modifier
                .align(Alignment.TopCenter)
                .size(indicatorWidth, indicatorHeight)
        } else {
            Modifier
                .fillMaxWidth()
                .height(indicatorHeight)
        }
        Box(
            lensSizing
                .graphicsLayer { translationY = top(lens.value) + indicatorTopOffsetPx }
                .tabLens(
                    fill.source.layer,
                    fill.material,
                    { lens.pressProgress },
                    { if (fill.material.adaptive) Color.Black.copy(alpha = if (dark) 0.3f else 0.1f) else colors.indicator },
                    { lensStretchScaleY(lens.stretch) * (1f + 2f * LensGrowY.value / indicatorHeight.value * lens.growProgress) },
                    { lensStretchScaleX(lens.stretch) * (1f + 2f * LensGrowX.value / indicatorHeight.value * lens.growProgress) },
                ),
        )
    }
}
