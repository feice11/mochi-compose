// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/**
 * 光学景深卡片切换堆叠：顶卡保持清晰锐利，后方卡片随景深距离依次缩小、上移露边并线性增强模糊；
 * 拖拽顶卡切换时，后方所有卡片的模糊半径与缩放实时连续前推过渡。
 *
 * @param items 卡片列表
 * @param activeIndex 当前位于最前方的清晰卡片索引
 * @param onActiveIndexChange 切换顶层卡片时的索引回调
 * @param modifier 外层修饰符
 * @param enabled 是否启用拖拽与点击切换手势
 * @param key 数据项稳定唯一键
 * @param visibleCount 最大同时可见卡片层数
 * @param blurStep 每深一层的模糊半径增量
 * @param scaleStep 每深一层的缩放递减步长
 * @param verticalOffset 每深一层向上露出的叠边高度
 * @param cornerRadius 卡片 G2 连续圆角半径
 * @param colors 卡片表面与景深雾化配色
 * @param dragProgressOverride 可选外部归一化拖拽进度覆盖（`-1f..1f`），用于精确帧采样校验
 * @param content 单张卡片内容插槽，`isTop` 标识是否为当前最前层卡片
 */
@Composable
public fun <T> MochiDepthStack(
    items: ImmutableList<T>,
    activeIndex: Int,
    onActiveIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    key: ((item: T) -> Any)? = null,
    visibleCount: Int = MochiDepthStackDefaults.VisibleCount,
    blurStep: Dp = MochiDepthStackDefaults.BlurStep,
    scaleStep: Float = MochiDepthStackDefaults.ScaleStep,
    verticalOffset: Dp = MochiDepthStackDefaults.VerticalOffset,
    cornerRadius: Dp = MochiDepthStackDefaults.CornerRadius,
    colors: MochiDepthStackColors = MochiDepthStackDefaults.colors(),
    dragProgressOverride: (() -> Float)? = null,
    content: @Composable (item: T, isTop: Boolean) -> Unit,
) {
    val total = items.size
    if (total == 0) {
        Spacer(modifier)
        return
    }
    val safeActive = ((activeIndex % total) + total) % total
    val maxVisible = visibleCount.coerceIn(1, 5)
    val renderLayers = min(total, maxVisible + 1)

    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val currentEnabled by rememberUpdatedState(enabled)
    val currentActive by rememberUpdatedState(safeActive)
    val currentTotal by rememberUpdatedState(total)
    val currentOnChange by rememberUpdatedState(onActiveIndexChange)
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    // 顶卡飞出后，后卡从 (1 - handoffDebt) 继续走到 0 深度，消除切换瞬间的深度跳变
    val handoffDebt = remember { Animatable(0f) }
    val outgoingCards = remember { mutableStateListOf<DepthOutgoingCard>() }
    var nextOutgoingId by remember { mutableLongStateOf(1L) }
    var debtJob by remember { mutableStateOf<Job?>(null) }
    var stackWidthPx by remember { mutableFloatStateOf(1f) }
    var thresholdArmed by remember { mutableStateOf(false) }

    val controlPxSpec = remember { MochiMotionTokens.Control.forPixels() }
    val settlePxSpec = remember { MochiMotionTokens.Settle.forPixels() }
    val flingThresholdPx = with(density) { MochiDepthStackDefaults.FlingVelocityThreshold.toPx() }

    fun advanceToNext(side: Float, startX: Float, startY: Float, vx: Float) {
        if (currentTotal <= 1) return
        val w = stackWidthPx.coerceAtLeast(1f)
        val frac = (abs(startX) / (w * 0.36f)).coerceIn(0f, 1f)
        val prevIdx = currentActive
        val nextIdx = (prevIdx + 1) % currentTotal
        currentOnChange(nextIdx)

        if (reduceMotion) {
            debtJob?.cancel()
            outgoingCards.clear()
            scope.launch {
                dragX.snapTo(0f)
                dragY.snapTo(0f)
                handoffDebt.snapTo(0f)
            }
            return
        }
        while (outgoingCards.size >= 3) {
            outgoingCards.removeAt(0)
        }
        val outgoing = DepthOutgoingCard(prevIdx, nextOutgoingId++, startX, startY)
        outgoingCards.add(outgoing)
        debtJob?.cancel()
        debtJob = scope.launch {
            dragX.snapTo(0f)
            dragY.snapTo(0f)
            handoffDebt.snapTo((1f - frac).coerceIn(0f, 1f))
            handoffDebt.animateTo(0f, MochiMotionTokens.Present)
        }
        scope.launch {
            coroutineScope {
                launch {
                    outgoing.x.animateTo(side * w * 1.18f, settlePxSpec, initialVelocity = vx)
                }
                launch {
                    outgoing.progress.animateTo(1f, MochiMotionTokens.FadeOut)
                }
            }
            outgoingCards.remove(outgoing)
        }
    }

    val gestureModifier = if (enabled && total > 1 && dragProgressOverride == null) {
        Modifier.pointerInput(total, flingThresholdPx) {
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentEnabled) return@awaitEachGesture
                tracker.resetTracking()
                tracker.addPosition(down.uptimeMillis, down.position)
                var dx = dragX.value
                var dy = dragY.value
                var dragging = false
                thresholdArmed = false
                val slop = viewConfiguration.touchSlop
                val widthPx = size.width.toFloat().coerceAtLeast(1f)
                val dismissDist = widthPx * 0.34f

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        if (!dragging) {
                            val totalMove = (change.position - down.position)
                            // 水平位移主导时接管，放行外层垂直列表滚动
                            if (abs(totalMove.x) > slop && abs(totalMove.x) >= abs(totalMove.y) * 0.85f) {
                                dragging = true
                                dx = dragX.value + sign(totalMove.x) * (abs(totalMove.x) - slop)
                                dy = totalMove.y * 0.25f
                            } else if (abs(totalMove.y) > slop * 1.25f) {
                                return@awaitEachGesture
                            }
                        } else {
                            dx += delta.x
                            dy += delta.y * 0.28f
                        }
                        if (dragging) {
                            tracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            val armedNow = abs(dx) >= dismissDist
                            if (armedNow != thresholdArmed) {
                                thresholdArmed = armedNow
                                currentFeedback.threshold(armedNow)
                            }
                            scope.launch {
                                dragX.snapTo(dx)
                                dragY.snapTo(dy)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    scope.launch {
                        dragX.animateTo(0f, controlPxSpec)
                        dragY.animateTo(0f, controlPxSpec)
                    }
                    throw e
                }

                if (!dragging) {
                    currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Selection)
                    advanceToNext(side = -1f, startX = 0f, startY = 0f, vx = -flingThresholdPx)
                } else {
                    val vx = tracker.calculateVelocity().x
                    val commit = abs(dx) >= dismissDist || (abs(vx) >= flingThresholdPx && (dx == 0f || sign(vx) == sign(dx)))
                    if (commit) {
                        val side = when {
                            abs(dx) > 1f -> sign(dx)
                            vx != 0f -> sign(vx)
                            else -> -1f
                        }
                        if (!thresholdArmed) currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Settle)
                        advanceToNext(side = side, startX = dx, startY = dy, vx = vx)
                    } else {
                        scope.launch {
                            launch { dragX.animateTo(0f, controlPxSpec, initialVelocity = vx) }
                            launch { dragY.animateTo(0f, controlPxSpec) }
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val semanticsModifier = if (enabled && total > 1) {
        Modifier.semantics {
            role = Role.Button
            onClick(label = "切换下一张卡片") {
                advanceToNext(-1f, 0f, 0f, 0f)
                true
            }
            customActions = listOf(
                CustomAccessibilityAction("上一张卡片") {
                    currentOnChange((currentActive - 1 + currentTotal) % currentTotal)
                    true
                },
            )
        }
    } else {
        Modifier
    }

    val dark = MochiTheme.colorScheme.isDark
    val shadowColor = MochiTheme.colorScheme.shadow
    val raisedSpec = MochiTheme.shadows.raised
    val raisedShadow = remember(raisedSpec, density, dark) { raisedSpec.resolve(density, dark) }
    val cardShape = remember(cornerRadius) { MochiRoundedRectangle(cornerRadius) }
    val cornerPx = with(density) { cornerRadius.toPx() }
    val blurPadPx = with(density) { (blurStep * maxVisible).toPx() }.roundToInt().coerceAtLeast(0)

    fun currentAdvanceProgress(): Float {
        val ext = dragProgressOverride?.invoke()
        if (ext != null) return abs(ext).coerceIn(0f, 1f)
        val dragFrac = (abs(dragX.value) / (stackWidthPx * 0.36f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (dragFrac - handoffDebt.value).coerceIn(-1f, 1f)
    }

    fun effectiveDepthFor(relLayer: Int): Float {
        if (relLayer == 0) {
            return handoffDebt.value.coerceAtLeast(0f) * 0.35f
        }
        val adv = if (handoffDebt.value > 0f) {
            1f - handoffDebt.value
        } else {
            val ext = dragProgressOverride?.invoke()
            if (ext != null) abs(ext).coerceIn(0f, 1f) else (abs(dragX.value) / (stackWidthPx * 0.36f).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
        return (relLayer - adv).coerceAtLeast(0f)
    }

    val orderedEntries = ArrayList<DepthStackEntry>(renderLayers + outgoingCards.size).apply {
        for (rel in renderLayers - 1 downTo 0) {
            val idx = (safeActive + rel) % total
            if (rel == 0 || outgoingCards.none { it.itemIndex == idx }) {
                add(DepthStackEntry(idx, rel, null))
            }
        }
        for (out in outgoingCards) {
            if (out.itemIndex in 0 until total) {
                add(DepthStackEntry(out.itemIndex, -1, out))
            }
        }
    }

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .then(gestureModifier)
            .then(semanticsModifier),
        content = {
            for (entry in orderedEntries) {
                val itemIdx = entry.itemIndex
                val relLayer = entry.relLayer
                val outCard = entry.outgoing
                val item = items[itemIdx]
                val itemKey = key?.invoke(item) ?: itemIdx
                key(itemKey, outCard?.id ?: 0L) {
                    val isOutgoing = outCard != null
                    val isTop = relLayer == 0
                    fun cardBlur(): Dp {
                        if (outCard != null) {
                            return blurStep * (0.35f + 0.65f * outCard.progress.value.coerceIn(0f, 1f))
                        }
                        val d = effectiveDepthFor(relLayer)
                        return if (d <= 0.03f) 0.dp else blurStep * d
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mochiBlur(continuous = true, overflow = 12.dp, radius = ::cardBlur)
                            .drawBehind {
                                val d = if (isOutgoing) 0f else effectiveDepthFor(relLayer)
                                val vis = (1f - smoothstep(maxVisible - 0.6f, maxVisible.toFloat(), d)).coerceIn(0f, 1f)
                                if (vis > 0.01f) {
                                    drawMochiShadow(
                                        rect = size.toRect(),
                                        cornerRadius = cornerPx,
                                        shadow = raisedShadow,
                                        color = shadowColor.copy(alpha = shadowColor.alpha * vis),
                                        opaqueInterior = colors.containerColor.alpha >= 1f,
                                    )
                                }
                            }
                            .clip(cardShape)
                            .background(colors.containerColor, cardShape)
                            .mochiBorder(0.5.dp, colors.borderColor, cardShape)
                            .drawWithContent {
                                drawContent()
                                if (!isOutgoing) {
                                    val d = effectiveDepthFor(relLayer)
                                    if (d > 0.02f) {
                                        val boost = if (MochiGraphics.blur) 1f else 1.45f
                                        val fogA = (colors.depthFogColor.alpha * d * 0.62f * boost).coerceIn(0f, 0.72f)
                                        drawRect(colors.depthFogColor.copy(alpha = fogA))
                                    }
                                }
                            },
                    ) {
                        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
                            content(item, isTop)
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val cardConstraints = if (constraints.hasBoundedWidth) {
            Constraints(
                minWidth = constraints.maxWidth,
                maxWidth = constraints.maxWidth,
                minHeight = 0,
                maxHeight = Constraints.Infinity,
            )
        } else {
            constraints.copy(minWidth = 0, minHeight = 0)
        }
        val placeables = measurables.map { it.measure(cardConstraints) }
        val maxW = placeables.maxOfOrNull { it.width } ?: 0
        val maxH = placeables.maxOfOrNull { it.height } ?: 0
        val layoutW = constraints.constrainWidth(maxW)
        stackWidthPx = layoutW.toFloat().coerceAtLeast(1f)

        val stepOffsetPx = verticalOffset.toPx()
        val topHeadroomPx = ((min(total, maxVisible) - 1).coerceAtLeast(0) * stepOffsetPx + blurPadPx * 0.25f).roundToInt()
        val layoutH = constraints.constrainHeight(maxH + topHeadroomPx)

        layout(layoutW, layoutH) {
            placeables.forEachIndexed { i, pl ->
                val entry = orderedEntries[i]
                val relLayer = entry.relLayer
                val outCard = entry.outgoing
                val baseY = topHeadroomPx + (maxH - pl.height)
                val baseX = (layoutW - pl.width) / 2
                if (outCard != null) {
                    pl.placeWithLayer(baseX, baseY) {
                        val p = outCard.progress.value.coerceIn(0f, 1f)
                        val a = 1f - smoothstep(0.1f, 1f, p)
                        mochiBlurAlpha(a, blurStep * (0.35f + 0.65f * p), continuous = true)
                        translationX = outCard.x.value
                        translationY = outCard.y.value
                        rotationZ = (outCard.x.value / stackWidthPx) * 6f
                    }
                } else if (relLayer == 0) {
                    val ext = dragProgressOverride?.invoke()
                    val dx = if (ext != null) ext * stackWidthPx * 0.36f else dragX.value
                    val dy = if (ext != null) abs(ext) * (-8.dp.toPx()) else dragY.value
                    val debt = handoffDebt.value
                    val sc = lerp(1f, 1f - scaleStep * 0.35f, debt)
                    pl.placeWithLayer(baseX, baseY) {
                        transformOrigin = TopStackOrigin
                        scaleX = sc
                        scaleY = sc
                        translationX = dx
                        translationY = dy - debt * stepOffsetPx * 0.35f
                        rotationZ = (dx / stackWidthPx) * 5.2f
                    }
                } else {
                    val d = effectiveDepthFor(relLayer)
                    val vis = 1f - smoothstep(maxVisible - 0.85f, (maxVisible - 0.05f).coerceAtLeast(0.5f), d)
                    if (vis > 0.005f) {
                        val sc = (1f - d * scaleStep).coerceAtLeast(0.72f)
                        val ty = -d * stepOffsetPx
                        val rBlur = if (d <= 0.03f) 0.dp else blurStep * d
                        pl.placeWithLayer(baseX, baseY) {
                            transformOrigin = TopStackOrigin
                            mochiBlurAlpha(vis, rBlur, continuous = true)
                            scaleX = sc
                            scaleY = sc
                            translationY = ty
                        }
                    }
                }
            }
        }
    }
}

private class DepthOutgoingCard(val itemIndex: Int, val id: Long, startX: Float, startY: Float) {
    val x = Animatable(startX)
    val y = Animatable(startY)
    val progress = Animatable(0f)
}

private class DepthStackEntry(val itemIndex: Int, val relLayer: Int, val outgoing: DepthOutgoingCard?)

private val TopStackOrigin = TransformOrigin(0.5f, 0f)
