// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiShadowLevel
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 一组可长按拖排的等高卡片。适合数量有限的工具或快捷操作，所有卡片一同布局。
 * [key] 必须唯一且随数据移动。[onMove] 在松手后通知调用方把原下标移到目标下标。
 *
 * [span] 是期望列数，空间不足时只收窄显示。提供 [onSpanChange] 后，可拖动底部末端的手柄，
 * 也可点按它逐列加宽，最宽时回到一列。拖动期间只预览，取消时保留原始数据。
 * [content] 接收数据和实际显示的列数。关闭 [editing] 不影响 [onItemClick]。
 *
 * 父布局需要有限宽度。若在普通竖向滚动容器里使用，传入它的 [scrollState] 开启贴边自动滚动。
 */
@Composable
public fun <T> MochiEditableGrid(
    items: ImmutableList<T>,
    key: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    editing: Boolean = true,
    span: (T) -> Int = { 1 },
    onSpanChange: ((item: T, span: Int) -> Unit)? = null,
    onItemClick: ((T) -> Unit)? = null,
    scrollState: ScrollableState? = null,
    minColumnWidth: Dp = MochiEditableGridDefaults.MinColumnWidth,
    rowHeight: Dp = MochiEditableGridDefaults.RowHeight,
    spacing: Dp = MochiEditableGridDefaults.Spacing,
    actionLabels: MochiGridActionLabels = MochiEditableGridDefaults.actionLabels(),
    content: @Composable BoxScope.(item: T, span: Int) -> Unit,
) {
    require(minColumnWidth.value.isFinite() && minColumnWidth >= MochiEditableGridDefaults.HandleSize)
    require(rowHeight.value.isFinite() && rowHeight >= MochiEditableGridDefaults.HandleSize)
    require(spacing.value.isFinite() && spacing >= 0.dp)
    val gridInputs = remember { GridInputCache() }
    val keys = gridInputs.resolveKeys(items, key)
    val spans = gridInputs.resolveSpans(items, span)
    val currentMove by rememberUpdatedState(onMove)
    val currentResize by rememberUpdatedState(onSpanChange)
    val currentItems by rememberUpdatedState(items)
    val haptics = rememberMochiHaptics()
    val reduce = mochiReduceMotion()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val move: (Int, Int) -> Unit = remember { { from, to -> currentMove(from, to) } }
    val resize: (Int, Int) -> Unit = remember { { index, count -> currentResize?.invoke(currentItems[index], count) } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        require(constraints.hasBoundedWidth) { "MochiEditableGrid requires a bounded width" }
        if (constraints.maxWidth == 0) return@BoxWithConstraints
        val metrics = with(density) {
            GridMetrics(constraints.maxWidth, minColumnWidth.roundToPx(), rowHeight.roundToPx(), spacing.roundToPx(), rtl)
        }
        val resizable = onSpanChange != null && metrics.columns > 1
        val session = remember(keys, spans, metrics, editing, resizable) { GridSession(metrics, spans) }
        val active = session.drag
        val preview = session.preview()
        val buffers = remember { GridMeasureBuffers() }
        LaunchedEffect(active, scrollState) {
            if (active != null && scrollState != null) {
                val edge = with(density) { MochiEditableGridDefaults.ScrollEdge.toPx() }
                val speed = with(density) { MochiEditableGridDefaults.MaxScrollSpeed.toPx() }
                session.autoScroll(scrollState, edge, speed, haptics)
            }
        }
        val input = if (editing) {
            Modifier.pointerInput(session) { gridGestures(session, resizable, haptics, move, resize) }
        } else {
            Modifier
        }
        val shape = MochiEditableGridDefaults.Shape
        val raisedShadow = MochiTheme.shadows.raised
        val dark = MochiTheme.colorScheme.isDark
        val shadowColor = MochiTheme.colorScheme.shadow
        val cardColor = MochiDefaults.groupedContainer()
        val onSurfaceColor = MochiTheme.colorScheme.onSurface
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .mochiAnimateHeight(enabled = !reduce)
                .onGloballyPositioned { session.coordinates = it }
                .semantics {
                    val rows = (preview.height + metrics.gap) / (metrics.rowHeight + metrics.gap)
                    collectionInfo = CollectionInfo(rows, metrics.columns)
                }
                .then(input),
            content = {
                val cells = preview.cells
                for (cellIdx in 0 until cells.size) {
                    val cell = cells[cellIdx]
                    val index = cell.source
                    val item = items[index]
                    androidx.compose.runtime.key(keys[index]) {
                        val motion = remember { GridCardMotion(cell) }
                        DisposableEffect(session) {
                            session.cards[index] = motion
                            onDispose { session.cards.remove(index) }
                        }
                        val dragging = active != null && active.cell.source == index && !active.resizing
                        AnimateGridCard(motion, cell, dragging, reduce)
                        MochiSurface(
                            modifier = Modifier
                                .layoutId(motion)
                                .then(
                                    GridCardShadowElement(
                                        motion = motion,
                                        raisedShadow = raisedShadow,
                                        dark = dark,
                                        shadowColor = shadowColor,
                                        opaqueInterior = cardColor.alpha >= 1f,
                                    ),
                                )
                                .gridActions(cell, metrics, items.size, editing, resizable, actionLabels, move, resize),
                            shape = shape,
                            color = cardColor,
                            contentColor = onSurfaceColor,
                            onClick = onItemClick?.let { click -> { click(item) } },
                        ) {
                            content(item, cell.span)
                            MochiBlurVisibility(editing && resizable, Modifier.align(Alignment.BottomEnd)) {
                                ResizeHandle(rtl)
                            }
                        }
                    }
                }
            },
        ) { measurables, limits ->
            val count = measurables.size
            buffers.ensureCapacity(count)
            val motions = buffers.motions
            val children = buffers.children
            for (i in 0 until count) {
                val child = measurables[i]
                val motion = child.layoutId as GridCardMotion
                motions[i] = motion
                val width = motion.width.value.roundToInt().coerceIn(1, metrics.width)
                children[i] = child.measure(Constraints.fixed(width, metrics.rowHeight))
            }
            buffers.trimTo(count)
            layout(metrics.width, preview.height.coerceIn(limits.minHeight, limits.maxHeight)) {
                for (i in 0 until count) {
                    val child = children[i] ?: continue
                    val motion = motions[i] ?: continue
                    val held = active?.takeIf { it.motion === motion && !it.resizing }
                    val dragging = held != null
                    val point = held?.location ?: motion.position
                    val x = point.x.roundToInt()
                    val y = point.y.roundToInt()
                    val lift = motion.lift.value.coerceIn(0f, 1f)
                    if (lift > 0f) {
                        child.placeWithLayer(x, y, zIndex = if (dragging) 2f else 1f, layerBlock = motion.layerBlock)
                    } else {
                        child.place(x, y, zIndex = if (dragging) 2f else 0f)
                    }
                }
            }
        }
    }
}

private class GridInputCache {
    private var prevKeys: List<Any> = emptyList()
    private var prevSpans: List<Int> = emptyList()

    fun <T> resolveKeys(items: List<T>, key: (T) -> Any): List<Any> {
        val n = items.size
        if (n == prevKeys.size) {
            var same = true
            for (i in 0 until n) {
                if (key(items[i]) != prevKeys[i]) {
                    same = false
                    break
                }
            }
            if (same) return prevKeys
        }
        val next = ArrayList<Any>(n)
        val seen = HashSet<Any>(n)
        for (i in 0 until n) {
            val k = key(items[i])
            require(seen.add(k)) { "Each grid item must have a unique key" }
            next.add(k)
        }
        prevKeys = next
        return next
    }

    fun <T> resolveSpans(items: List<T>, span: (T) -> Int): List<Int> {
        val n = items.size
        if (n == prevSpans.size) {
            var same = true
            for (i in 0 until n) {
                val s = span(items[i])
                require(s > 0) { "Spans must be positive" }
                if (s != prevSpans[i]) {
                    same = false
                    break
                }
            }
            if (same) return prevSpans
        }
        val next = ArrayList<Int>(n)
        for (i in 0 until n) {
            val s = span(items[i])
            require(s > 0) { "Spans must be positive" }
            next.add(s)
        }
        prevSpans = next
        return next
    }
}

private class GridMeasureBuffers {
    var motions = arrayOfNulls<GridCardMotion>(0)
    var children = arrayOfNulls<Placeable>(0)
    private var highWater = 0

    fun ensureCapacity(n: Int) {
        if (n > motions.size) {
            val cap = maxOf(n, motions.size * 2, 8)
            motions = motions.copyOf(cap)
            children = children.copyOf(cap)
        }
    }

    fun trimTo(n: Int) {
        if (n < highWater) {
            motions.fill(null, n, highWater)
            children.fill(null, n, highWater)
        }
        highWater = n
    }
}

private data class GridCardShadowElement(
    val motion: GridCardMotion,
    val raisedShadow: MochiShadowLevel,
    val dark: Boolean,
    val shadowColor: Color,
    val opaqueInterior: Boolean,
) : ModifierNodeElement<GridCardShadowNode>() {
    override fun create(): GridCardShadowNode = GridCardShadowNode(motion, raisedShadow, dark, shadowColor, opaqueInterior)

    override fun update(node: GridCardShadowNode) {
        node.motion = motion
        node.raisedShadow = raisedShadow
        node.dark = dark
        node.shadowColor = shadowColor
        node.opaqueInterior = opaqueInterior
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiGridCardShadow"
    }
}

private class GridCardShadowNode(
    var motion: GridCardMotion,
    var raisedShadow: MochiShadowLevel,
    var dark: Boolean,
    var shadowColor: Color,
    var opaqueInterior: Boolean,
) : Modifier.Node(),
    DrawModifierNode {
    private var shadowCache: CachedRaisedShadow? = null

    override fun onDetach() {
        shadowCache?.release(null)
        shadowCache = null
    }

    override fun ContentDrawScope.draw() {
        val lift = motion.lift.value.coerceIn(0f, 1f)
        if (lift > 0.001f) {
            val cache = shadowCache ?: CachedRaisedShadow().also { shadowCache = it }
            cache.draw(
                scope = this,
                graphicsContext = requireGraphicsContext(),
                width = size.width,
                height = size.height,
                cornerRadius = MochiListDefaults.SectionCorner.toPx(),
                level = raisedShadow,
                isDark = dark,
                visibility = lift,
                shadowColor = shadowColor,
                opaqueInterior = opaqueInterior,
            )
        } else {
            shadowCache?.release(requireGraphicsContext())
        }
        drawContent()
    }
}

@Composable
private fun ResizeHandle(rtl: Boolean) {
    Box(Modifier.size(MochiEditableGridDefaults.HandleSize), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .rotate(if (rtl) 45f else -45f)
                .size(18.dp, 3.dp)
                .background(MochiTheme.colorScheme.onSurfaceVariant, MochiCapsule),
        )
    }
}

private val GridPlacementSpring = MochiMotionTokens.Control.forPixels()

@Composable
private fun AnimateGridCard(motion: GridCardMotion, cell: GridSlot, dragging: Boolean, reduce: Boolean) {
    val flight = motion.flight
    val bounds = cell.bounds
    LaunchedEffect(flight, bounds.left, bounds.top, dragging, reduce) {
        if (!dragging) {
            val initial = flight.release
            flight.release = null
            launch { flight.x.follow(bounds.left.toFloat(), reduce, initial?.x) }
            flight.y.follow(bounds.top.toFloat(), reduce, initial?.y)
        }
    }
    LaunchedEffect(bounds.width, reduce) {
        motion.width.follow(bounds.width.toFloat(), reduce)
    }
    LaunchedEffect(dragging, reduce) {
        if (reduce) motion.lift.snapTo(0f) else motion.lift.animateTo(if (dragging) 1f else 0f)
    }
}

private suspend fun MochiSpringState.follow(target: Float, reduce: Boolean, speed: Float? = null) {
    if (reduce) {
        snapTo(target)
    } else if (value != target || (speed ?: velocity) != 0f) {
        animateTo(target, GridPlacementSpring, initialVelocity = speed)
    }
}

private fun Modifier.gridActions(
    cell: GridSlot,
    metrics: GridMetrics,
    size: Int,
    editing: Boolean,
    resizable: Boolean,
    labels: MochiGridActionLabels,
    move: (Int, Int) -> Unit,
    resize: (Int, Int) -> Unit,
): Modifier = semantics(mergeDescendants = true) {
    val start = if (metrics.rtl) metrics.width - cell.bounds.right else cell.bounds.left
    val row = cell.bounds.top / (metrics.rowHeight + metrics.gap)
    collectionItemInfo = CollectionItemInfo(row, 1, (start / metrics.pitch).roundToInt(), cell.span)
    if (editing) {
        val index = cell.source
        customActions = buildList {
            if (index > 0) add(gridAction(labels.earlier) { move(index, index - 1) })
            if (index < size - 1) add(gridAction(labels.later) { move(index, index + 1) })
            if (resizable && cell.span < metrics.columns) add(gridAction(labels.wider) { resize(index, cell.span + 1) })
            if (resizable && cell.span > 1) add(gridAction(labels.narrower) { resize(index, cell.span - 1) })
        }
    }
}

private fun gridAction(label: String, change: () -> Unit): CustomAccessibilityAction = CustomAccessibilityAction(label) {
    change()
    true
}
