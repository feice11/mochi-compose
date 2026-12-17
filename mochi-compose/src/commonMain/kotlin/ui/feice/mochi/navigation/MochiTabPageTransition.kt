// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.Layout
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.animateToSteady
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.basic.TabBarLink
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.theme.MochiTheme

/**
 * 底部标签页的景深切换，保留已访问页面的状态和布局。
 *
 * 给了 [link] 时把这次切换的时钟交给标签栏：页面真正起步（预热完）那一刻写 [TabBarLink.started]，
 * 左右拖时写跟手位置 [TabBarLink.swipe]，松手写速度。[linkIndex] 把页面换成标签栏里的第几项
 */
@Composable
internal fun <T : Any> MochiTabPageTransition(
    targetState: T,
    pages: List<T>?,
    onPageChange: (T) -> Unit,
    background: Color,
    modifier: Modifier = Modifier,
    link: TabBarLink? = null,
    linkIndex: (T) -> Int = { -1 },
    content: @Composable (T) -> Unit,
) {
    val retained = remember { LinkedHashSet<T>() }
    val warmed = remember { HashSet<T>().apply { add(targetState) } }
    val holder = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val framePeriod = rememberFramePeriodNanos()
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val currentPages by rememberUpdatedState(pages)
    val currentOnPageChange by rememberUpdatedState(onPageChange)
    val currentTarget by rememberUpdatedState(targetState)
    val currentLinkIndex by rememberUpdatedState(linkIndex)
    val layers = remember { mutableStateListOf(TabPageLayer(targetState)) }
    // 等新页画好的那几帧：它用几乎看不见的透明度先真正画一次（透明度 0 时渲染线程直接跳过不画），
    // 第一次绘制（文字、离屏层、着色器）的开销落在动画开始之前
    var warming by remember { mutableStateOf<Any?>(null) }

    // 目标页变更的同一组合遍即同步入列置顶（非手势拖拽期），避免等 LaunchedEffect 晚一帧才开始首帧组合与预热
    if (layers.lastOrNull()?.key != targetState && layers.none { it.dragValue.isFinite() }) {
        val existing = layers.firstOrNull { it.key == targetState }
        if (existing == null) {
            layers.add(TabPageLayer(targetState, visible = if (reduceMotion) 1f else 0f))
        } else {
            layers.remove(existing)
            layers.add(existing)
        }
    }

    var owner by remember { mutableStateOf<Job?>(null) }

    // 跨项点击时，镜片经过的标签没有对应的页面，不应短暂撑开。
    DisposableEffect(link, layers) {
        val focus: (Int) -> Float = { index ->
            if (layers.size < 2) {
                Float.NaN
            } else {
                var total = 0f
                var selected = 0f
                for (i in layers.indices) {
                    val layer = layers[i]
                    val weight = tabDepthWeight(layer.progress)
                    total += weight
                    if (currentLinkIndex(layer.key) == index) selected = weight
                }
                if (total > 0f) selected / total else Float.NaN
            }
        }
        link?.pageFocus = focus
        onDispose {
            if (link != null && link.pageFocus === focus) link.pageFocus = null
        }
    }

    suspend fun depthTo(target: TabPageLayer<T>, settledFrameNanos: Long = Long.MIN_VALUE, advanceFirstFrame: Boolean = false) {
        owner = currentCoroutineContext()[Job]
        for (layer in layers) {
            if (layer.dragValue.isFinite()) {
                layer.vis.snapTo(layer.dragValue)
                layer.dragValue = Float.NaN
            }
        }
        if (reduceMotion) {
            link?.let {
                val i = currentLinkIndex(target.key)
                if (i >= 0) it.started = i
                if (it.pending == i) it.pending = -1
            }
            target.vis.snapTo(1f)
            target.velocity = 0f
            layers.removeAll { it !== target }
            return
        }
        coroutineScope {
            fun go(l: TabPageLayer<T>) {
                val to = if (l === target) 1f else 0f
                // 松手换页：目标页带着手指的速度显出，其余同速隐去；否则各自接着当前速度
                val v0 = l.velocity
                if (l.vis.value != to) {
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        l.vis.animateToSteady(
                            target = to,
                            spec = TabPageSpring,
                            initialVelocity = v0,
                            framePeriodNanos = framePeriod,
                            settledFrameNanos = settledFrameNanos,
                            advanceFirstFrame = advanceFirstFrame,
                        ) { l.velocity = it }
                    }
                }
            }
            for (l in layers.toList()) if (l !== target) go(l)
            // 页面这一刻起步：标签栏的选中块同时出发（之前的预热期间它停在原处，见 TabBarLink）
            link?.let {
                val i = currentLinkIndex(target.key)
                if (i >= 0) it.started = i
                if (it.pending == i) it.pending = -1
            }
            go(target)
        }
        // 中途被别的动画接管（换了目标页、又开始拖）就不收拾，交给接管的那一次
        if (target.key == currentTarget && target.vis.value == 1f) layers.removeAll { it !== target }
    }

    LaunchedEffect(targetState, reduceMotion) {
        owner?.cancel()
        owner = currentCoroutineContext()[Job]
        val existing = layers.firstOrNull { it.key == targetState }
        val target = existing ?: TabPageLayer(targetState, visible = 0f).also { layers.add(it) }
        // 要显出的页画在最上面
        if (layers.last() !== target) {
            layers.remove(target)
            layers.add(target)
        }
        if (reduceMotion) {
            warmed.add(targetState)
            depthTo(target)
            return@LaunchedEffect
        }
        // 已组合保留过的标签页无需重复预热等待，当帧直接启动切换动画；仅首次进入的新页预热首绘帧率
        val needsWarmup = targetState !in warmed && target.vis.value < 1f
        link?.pending = if (needsWarmup) currentLinkIndex(targetState) else -1
        var settledAt = Long.MIN_VALUE
        if (needsWarmup) {
            warming = targetState
            try {
                settledAt = awaitFrameSettle(framePeriod)
                warmed.add(targetState)
            } finally {
                warming = null
            }
        }
        depthTo(target, settledFrameNanos = settledAt, advanceFirstFrame = true)
    }

    val swipe = if (pages == null) {
        Modifier
    } else {
        Modifier.pointerInput(pages, targetState, link, reduceMotion) {
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var overSlop = 0f
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                    change.consume()
                    overSlop = over
                } ?: return@awaitEachGesture
                val all = currentPages ?: return@awaitEachGesture
                val current = layers.firstOrNull { it.key == currentTarget } ?: return@awaitEachGesture
                val index = all.indexOf(current.key)
                if (index < 0) return@awaitEachGesture
                owner?.cancel()
                warming = null
                link?.pending = -1
                val width = size.width.toFloat().coerceAtLeast(1f)
                tracker.resetTracking()
                tracker.addPointerInputChange(down)
                tracker.addPointerInputChange(drag)
                val start = layers.associateWith { it.progress.coerceIn(0f, 1f) }
                var dx = overSlop
                var neighbor: TabPageLayer<T>? = null

                // 直接更新绘制所读的进度。松手时交给弹簧，避免队列中最后一个拖动事件晚于松手执行。
                fun follow() {
                    val next = all.getOrNull(index + if (dx < 0f) 1 else -1)
                    if (neighbor?.key != next) {
                        neighbor?.let { if (it !in start) layers.remove(it) }
                        neighbor = next?.let { key ->
                            layers.firstOrNull { it.key == key } ?: TabPageLayer(key, 0f).also { layers.add(it) }
                        }
                    }
                    val raw = -dx / width
                    val pos = if (next == null) rubberBand(raw, 1f, 0.12f) else raw.coerceIn(-1f, 1f)
                    val distance = abs(pos)
                    for (layer in layers) {
                        val initial = start[layer] ?: 0f
                        layer.dragValue = initial * (1f - distance) + if (layer === neighbor) distance else 0f
                    }
                    val li = currentLinkIndex(current.key)
                    if (link != null && li >= 0) link.swipe = li + pos
                }

                fun release(completed: Boolean) {
                    val velocity = if (completed) -tracker.calculateVelocity().x / width else 0f
                    val delta = -dx / width
                    val candidate = neighbor
                    val go = completed && candidate != null &&
                        (abs(delta) > 0.5f || (abs(velocity) > FlingPagesPerSecond && sign(velocity) == sign(delta)))
                    link?.let {
                        it.handOff(velocity)
                        val destination = if (go) checkNotNull(candidate) else current
                        currentLinkIndex(destination.key).takeIf { i -> i >= 0 }?.let { i -> it.started = i }
                        it.swipe = Float.NaN
                    }
                    val toward = velocity * sign(delta)
                    for (layer in layers) {
                        val initial = start[layer] ?: 0f
                        layer.velocity = ((if (layer === candidate) 1f else 0f) - initial) * toward
                    }
                    if (go) {
                        currentOnPageChange(checkNotNull(candidate).key)
                    } else if (currentTarget == current.key) {
                        scope.launch(start = CoroutineStart.UNDISPATCHED) { depthTo(current) }
                    }
                }
                val completed = try {
                    follow()
                    horizontalDrag(drag.id) { change ->
                        dx += change.positionChange().x
                        tracker.addPointerInputChange(change)
                        change.consume()
                        follow()
                    }
                } catch (cancelled: CancellationException) {
                    release(false)
                    throw cancelled
                }
                release(completed)
            }
        }
    }

    Box(
        modifier.then(swipe).drawBehind {
            if (layers.size > 1) {
                // 多页景深切换或横滑期间读取在场层实时进度，驱动同节点的外层玻璃背景源逐帧重录，避免底栏玻璃停留在旧页快照并在收尾帧突变
                for (i in layers.indices) layers[i].progress
                drawRect(background)
            }
        },
    ) {
        // 去过但不在场的页留在组合里，切回来时不用重新组合整页。
        layers.forEach { retained.add(it.key) }
        val shown = retained.toList()
        Layout(
            content = {
                for (k in shown) {
                    key(k) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val layer = layers.firstOrNull { it.key == k } ?: return@graphicsLayer
                                    val v = layer.progress.coerceIn(0f, 1f)
                                    val isWarming = warming == k || (!reduceMotion && k == targetState && k !in warmed)
                                    var below = 0f
                                    for (i in layers.indices) {
                                        val lower = layers[i]
                                        if (lower === layer) break
                                        below += tabDepthWeight(lower.progress)
                                    }
                                    val fadeAlpha = tabDepthAlpha(v, below)
                                    val a = if (isWarming && fadeAlpha < WarmAlpha) WarmAlpha else fadeAlpha
                                    compositingStrategy = when {
                                        fadeAlpha > 0.001f && fadeAlpha < 0.999f -> CompositingStrategy.Offscreen
                                        isWarming -> nestedLayerAlphaStrategy
                                        else -> CompositingStrategy.Auto
                                    }
                                    val scale = TabPageMinScale + (1f - TabPageMinScale) * v
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = a
                                }
                                .drawWithContent {
                                    // 仅在多页景深切换时为缩放卡片补底色，单页静止态由外层 MochiTabScaffold 绘制背景，避免全屏重复过绘
                                    if (layers.size > 1) drawRect(background)
                                    drawContent()
                                },
                        ) {
                            // 切走、留在组合里的页不算在场：它登记的遮挡物、来源、顶栏不参与导航转场
                            val outer = LocalMochiTabPageShown.current
                            val shown = remember(outer) { { outer() && layers.any { it.key == k } } }
                            CompositionLocalProvider(LocalMochiTabPageShown provides shown) {
                                holder.SaveableStateProvider(k) { content(k) }
                            }
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            // 只测量并摆放在场的页（后加入的画在上面）；留在组合里的离屏标签页不重复测量、不绘制、不接收触摸
            val activeCount = layers.size
            val activePlaceables = arrayOfNulls<androidx.compose.ui.layout.Placeable>(activeCount)
            for (idx in 0 until activeCount) {
                val i = shown.indexOf(layers[idx].key)
                if (i in measurables.indices) {
                    activePlaceables[idx] = measurables[i].measure(constraints)
                }
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                for (idx in 0 until activeCount) {
                    activePlaceables[idx]?.place(0, 0)
                }
            }
        }
    }
}

/**
 * 这一页此刻是否在场（在 [MochiTabPageTransition] 里显示或正在过渡）。去过、切走但留在组合里的页是 false：
 * 页里登记给导航的东西（遮挡物、来源卡片、收起的栏、共享顶栏）这时不能参与转场，不然会画出别的标签页的栏
 */
internal val LocalMochiTabPageShown = staticCompositionLocalOf<() -> Boolean> { AlwaysShown }

internal val AlwaysShown: () -> Boolean = { true }

@Stable
private class TabPageLayer<T>(val key: T, visible: Float = 1f) {
    /** 景深样式：这一页显出了多少（0 = 退到最远、看不见，1 = 到位） */
    val vis = Animatable(visible)
    var dragValue by mutableFloatStateOf(Float.NaN)
    val progress: Float get() = if (dragValue.isFinite()) dragValue else vis.value

    /** [vis] 此刻的速度（按帧推进的动画每帧 snapTo，Animatable 自己读不到） */
    var velocity = 0f
}

private const val TabPageMinScale = 0.94f
private val TabPageSpring = MochiMotionTokens.Page

internal fun tabDepthWeight(progress: Float): Float = progress.coerceIn(0f, 1f)

// 从下往上合成。下方已有内容时按权重让出画面，最下面的可见页始终铺底。
internal fun tabDepthAlpha(progress: Float, below: Float): Float {
    val weight = tabDepthWeight(progress)
    return if (weight > 0f) weight / (below + weight) else 0f
}

/** 新页预热时的透明度：渲染线程会真正画它，肉眼看不出来 */
private const val WarmAlpha = 1f / 255f

/** 甩得多快（页 / 秒）就算要换页，不用拖过一半 */
private const val FlingPagesPerSecond = 1.2f
