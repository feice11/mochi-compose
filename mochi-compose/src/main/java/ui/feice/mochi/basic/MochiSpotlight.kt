// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiBackdropBlur
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 聚光检视舞台状态控制器。 */
@Stable
public class MochiSpotlightState internal constructor(initialKey: Any?) {
    /** 当前聚焦的子项键；为 `null` 表示未聚焦。 */
    public var activeKey: Any? by mutableStateOf(initialKey)
        private set

    internal var stageCoordinates: LayoutCoordinates? by mutableStateOf(null)
    internal val entries = mutableStateMapOf<Any, SpotlightEntryRecord>()
    internal val activeSlotKeys = mutableStateMapOf<Any, Boolean>()
    internal var overlayVisible: Boolean by mutableStateOf(initialKey != null)

    internal fun updateEntryBounds(record: SpotlightEntryRecord) {
        val stage = stageCoordinates
        val coords = record.itemCoordinates
        if (stage != null && stage.isAttached && coords != null && coords.isAttached) {
            val topLeft = stage.localPositionOf(coords, Offset.Zero)
            record.boundsInStage = Rect(topLeft, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
        }
    }

    /** 聚焦指定键的子项。 */
    public fun focus(key: Any) {
        activeKey = key
    }

    /** 退出当前聚焦状态。 */
    public fun dismiss() {
        activeKey = null
    }
}

internal class SpotlightEntryRecord(
    initialBounds: Rect,
    var itemCoordinates: LayoutCoordinates?,
    var cornerRadius: Dp,
    var shape: Shape,
    var content: @Composable () -> Unit,
) {
    var boundsInStage: Rect by mutableStateOf(initialBounds)
}

/** 创建并记住 [MochiSpotlightState] 实例。 */
@Composable
public fun rememberMochiSpotlightState(initialKey: Any? = null): MochiSpotlightState = remember { MochiSpotlightState(initialKey) }

/**
 * 将元素登记为 [MochiSpotlightStage] 的可聚焦项：支持轻点或长按浮起放大，聚焦期间隐藏底层原位元素防止毛玻璃重影。
 *
 * @param state 所属聚光舞台状态
 * @param key 元素唯一标识
 * @param modifier 外层修饰符
 * @param enabled 是否允许触发聚焦
 * @param cornerRadius 元素 G2 连续圆角半径
 * @param activateOnTap 轻点是否触发聚焦
 * @param activateOnLongPress 长按是否触发聚焦
 * @param content 元素主体内容（同时用于常态展示与浮层聚焦克隆渲染）
 */
@Composable
public fun MochiSpotlightItem(
    state: MochiSpotlightState,
    key: Any,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 20.dp,
    activateOnTap: Boolean = true,
    activateOnLongPress: Boolean = true,
    content: @Composable () -> Unit,
) {
    val shape = remember(cornerRadius) { MochiRoundedRectangle(cornerRadius) }
    val currentContent by rememberUpdatedState(content)
    val currentEnabled by rememberUpdatedState(enabled)
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)

    DisposableEffect(state, key) {
        onDispose { state.entries.remove(key) }
    }

    val gestureMod = if (enabled && (activateOnTap || activateOnLongPress)) {
        Modifier.pointerInput(state, key, activateOnTap, activateOnLongPress) {
            detectTapGestures(
                onTap = if (activateOnTap) {
                    {
                        if (currentEnabled) {
                            currentFeedback.tap()
                            state.focus(key)
                        }
                    }
                } else {
                    null
                },
                onLongPress = if (activateOnLongPress) {
                    {
                        if (currentEnabled) {
                            currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Rise)
                            state.focus(key)
                        }
                    }
                } else {
                    null
                },
            )
        }
    } else {
        Modifier
    }

    val lifted = state.overlayVisible && (state.activeKey == key || state.activeSlotKeys.containsKey(key))
    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    val existing = state.entries[key]
                    if (existing == null) {
                        val rec = SpotlightEntryRecord(Rect.Zero, coords, cornerRadius, shape) { currentContent() }
                        state.updateEntryBounds(rec)
                        state.entries[key] = rec
                    } else {
                        existing.itemCoordinates = coords
                        existing.cornerRadius = cornerRadius
                        existing.shape = shape
                        existing.content = { currentContent() }
                        state.updateEntryBounds(existing)
                    }
                }
            }
            .graphicsLayer {
                alpha = if (lifted) 0f else 1f
            }
            .clip(shape)
            .then(gestureMod)
            .semantics {
                if (enabled) {
                    role = Role.Button
                    onClick(label = "聚焦检视") {
                        state.focus(key)
                        true
                    }
                }
            },
    ) {
        content()
    }
}

/**
 * 聚焦舞台：激活登记项时背景渐进模糊，焦点元素浮起放大并支持拖拽预览与松手回弹。
 *
 * @param state 舞台状态控制器
 * @param modifier 外层修饰符
 * @param enabled 是否允许点击背景或拖拽收起
 * @param blurRadius 背景毛玻璃高斯半径
 * @param backgroundColor 底层画布兜底背景色
 * @param colors 遮罩配色
 * @param progressOverride 可选外部聚焦进度覆盖（`0f..1f`），用于精确帧采样校验
 * @param detail 可选的焦点附属详情插槽
 * @param content 舞台画布内容（内部使用 [MochiSpotlightItem] 登记可聚焦元素）
 */
@Composable
public fun MochiSpotlightStage(
    state: MochiSpotlightState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blurRadius: Dp = MochiSpotlightDefaults.BlurRadius,
    backgroundColor: Color = MochiDefaults.groupedBackground(),
    colors: MochiSpotlightColors = MochiSpotlightDefaults.colors(),
    progressOverride: (() -> Float)? = null,
    detail: (@Composable (key: Any) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)

    val backdrop = rememberMochiBackdrop(backgroundColor)
    val veilProgress = remember { Animatable(if (state.activeKey != null) 1f else 0f) }
    val slots = remember { androidx.compose.runtime.mutableStateListOf<SpotlightOverlaySlot>() }
    var stageSize by remember { mutableStateOf(Size.Zero) }

    val activeKey = state.activeKey
    val activeRecord = if (activeKey != null) state.entries[activeKey] else null
    LaunchedEffect(activeKey, activeRecord, reduceMotion, progressOverride != null) {
        if (progressOverride != null) {
            if (activeKey != null && activeRecord != null) {
                val existing = slots.firstOrNull { it.key == activeKey }
                if (existing == null) {
                    slots.add(SpotlightOverlaySlot(activeKey, activeRecord, initial = 1f))
                } else {
                    existing.record = activeRecord
                }
                state.activeSlotKeys[activeKey] = true
            }
            return@LaunchedEffect
        }
        if (activeKey != null) {
            val rec = activeRecord
            for (s in slots.toList()) {
                if (s.key == activeKey) continue
                s.leaving = true
                s.job?.cancel()
                s.job = scope.launch {
                    if (reduceMotion) s.p.snapTo(0f) else s.p.animateTo(0f, MochiMotionTokens.Settle)
                    slots.remove(s)
                    state.activeSlotKeys.remove(s.key)
                }
            }
            if (rec != null) {
                val targetSlot = slots.firstOrNull { it.key == activeKey }
                    ?: SpotlightOverlaySlot(activeKey, rec, initial = 0f).also { slots.add(it) }
                targetSlot.record = rec
                targetSlot.leaving = false
                state.activeSlotKeys[activeKey] = true
                targetSlot.job?.cancel()
                targetSlot.job = scope.launch {
                    launch {
                        if (reduceMotion) {
                            targetSlot.dragX.snapTo(0f)
                        } else if (targetSlot.dragX.value != 0f) {
                            targetSlot.dragX.animateTo(0f, MochiMotionTokens.Control.forPixels())
                        }
                    }
                    launch {
                        if (reduceMotion) {
                            targetSlot.dragY.snapTo(0f)
                        } else if (targetSlot.dragY.value != 0f) {
                            targetSlot.dragY.animateTo(0f, MochiMotionTokens.Control.forPixels())
                        }
                    }
                    if (reduceMotion) targetSlot.p.snapTo(1f) else targetSlot.p.animateTo(1f, MochiMotionTokens.Pop)
                }
            }
            if (reduceMotion) veilProgress.snapTo(1f) else veilProgress.animateTo(1f, MochiMotionTokens.Present)
        } else {
            for (s in slots.toList()) {
                s.leaving = true
                s.job?.cancel()
                s.job = scope.launch {
                    launch { s.dragX.animateTo(0f, MochiMotionTokens.Settle.forPixels()) }
                    launch { s.dragY.animateTo(0f, MochiMotionTokens.Settle.forPixels()) }
                    if (reduceMotion) s.p.snapTo(0f) else s.p.animateTo(0f, MochiMotionTokens.Settle)
                    slots.remove(s)
                    state.activeSlotKeys.remove(s.key)
                }
            }
            if (reduceMotion) veilProgress.snapTo(0f) else veilProgress.animateTo(0f, MochiMotionTokens.Settle)
        }
    }

    val dismissPx = with(density) { MochiSpotlightDefaults.DismissDragThreshold.toPx() }
    val maxRubberPx = with(density) { 56.dp.toPx() }

    fun effectiveVeilAlpha(): Float {
        val rawP = (progressOverride?.invoke() ?: veilProgress.value).coerceIn(0f, 1f)
        val baseP = if (progressOverride != null) rawP else smoothstep(0f, 0.62f, rawP)
        val topSlot = slots.lastOrNull { !it.leaving }
        val dragDist = if (topSlot != null) {
            Offset(topSlot.rawDragX, topSlot.rawDragY).getDistance()
        } else {
            0f
        }
        val dragFade = (dragDist / (dismissPx * 1.8f).coerceAtLeast(1f)).coerceIn(0f, 0.65f)
        return (baseP * (1f - dragFade)).coerceIn(0f, 1f)
    }

    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MochiGraphics.blur && blurRadius > 0.dp
    val dark = MochiTheme.colorScheme.isDark
    val shadowColor = MochiTheme.colorScheme.shadow
    val floatingSpec = MochiTheme.shadows.floating
    val floatingShadow = remember(floatingSpec, density, dark) { floatingSpec.resolve(density, dark) }

    val extProgress = progressOverride?.invoke()
    val showOverlay = if (extProgress != null) {
        extProgress > 0.001f
    } else {
        activeKey != null || slots.isNotEmpty()
    }
    state.overlayVisible = showOverlay

    Box(
        modifier = modifier
            .onGloballyPositioned {
                state.stageCoordinates = it
                stageSize = Size(it.size.width.toFloat(), it.size.height.toFloat())
                state.entries.values.forEach { rec -> state.updateEntryBounds(rec) }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(backdrop),
            content = content,
        )

        if (showOverlay) {
            if (canBlur) {
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            val a = effectiveVeilAlpha()
                            alpha = a
                            compositingStrategy = if (a in 0.001f..0.999f) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                        }
                        .mochiBackdropBlur(
                            backdrop = backdrop.layer,
                            sigma = blurRadius,
                            saturation = 1.25f,
                        ),
                )
            }

            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (enabled && activeKey != null) {
                            Modifier.pointerInput(state) {
                                detectTapGestures { state.dismiss() }
                            }
                        } else {
                            Modifier
                        },
                    )
                    .drawBehind {
                        val a = effectiveVeilAlpha()
                        if (a > 0.002f) {
                            val c = if (canBlur && backdrop.layer.hasLiveSource()) colors.scrimColor else colors.fallbackScrimColor
                            drawRect(c, alpha = a)
                        }
                    },
            )

            // 浮起焦点元素与附属详情（首帧 LaunchedEffect 入队前同步兜底渲染，消除点击瞬间单帧空白）
            val syncFirstSlot = if (activeKey != null && slots.none { it.key == activeKey }) {
                state.entries[activeKey]?.let { rec ->
                    SpotlightOverlaySlot(
                        key = activeKey,
                        record = rec,
                        initial = if (progressOverride != null || reduceMotion) 1f else 0f,
                    )
                }
            } else {
                null
            }
            val renderSlots = if (syncFirstSlot != null) slots + syncFirstSlot else slots
            for (slot in renderSlots) {
                key(slot.key) {
                    SpotlightFloatingCard(
                        slot = slot,
                        state = state,
                        enabled = enabled,
                        reduceMotion = reduceMotion,
                        stageSize = stageSize,
                        dismissPx = dismissPx,
                        maxRubberPx = maxRubberPx,
                        shadow = floatingShadow,
                        shadowColor = shadowColor,
                        onThresholdHaptic = { armed ->
                            currentFeedback.threshold(armed)
                        },
                        progressOverride = progressOverride,
                        detail = detail,
                    )
                }
            }
        }
    }
}

@Stable
private class SpotlightOverlaySlot(val key: Any, var record: SpotlightEntryRecord, initial: Float) {
    val p = Animatable(initial)
    val dragX = Animatable(0f)
    val dragY = Animatable(0f)
    var rawDragX by mutableFloatStateOf(0f)
    var rawDragY by mutableFloatStateOf(0f)
    var leaving by mutableStateOf(false)
    var job: Job? = null
}

@Composable
private fun SpotlightFloatingCard(
    slot: SpotlightOverlaySlot,
    state: MochiSpotlightState,
    enabled: Boolean,
    reduceMotion: Boolean,
    stageSize: Size,
    dismissPx: Float,
    maxRubberPx: Float,
    shadow: ui.feice.mochi.effect.metaball.MochiMetaballShadow,
    shadowColor: Color,
    onThresholdHaptic: (Boolean) -> Unit,
    progressOverride: (() -> Float)?,
    detail: (@Composable (key: Any) -> Unit)?,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val controlPx = remember { MochiMotionTokens.Control.forPixels() }
    val rec = slot.record
    val bounds = rec.boundsInStage
    val cornerPx = with(density) { rec.cornerRadius.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }

    // 靠近舞台边缘时轻微向安全区内移，保证放大后不被裁边
    val safeScale = MochiSpotlightDefaults.FocusScale
    val padX = bounds.width * (safeScale - 1f) * 0.5f + marginPx
    val padY = bounds.height * (safeScale - 1f) * 0.5f + marginPx
    val targetLeft = if (stageSize.width > bounds.width + padX * 2f) {
        bounds.left.coerceIn(padX, stageSize.width - bounds.width - padX)
    } else {
        bounds.left
    }
    val targetTop = if (stageSize.height > bounds.height + padY * 2f) {
        bounds.top.coerceIn(padY, stageSize.height - bounds.height - padY)
    } else {
        bounds.top
    }

    fun slotProgress(): Float = progressOverride?.invoke() ?: slot.p.value

    val dragMod = if (enabled && !slot.leaving && progressOverride == null) {
        Modifier.pointerInput(slot.key, reduceMotion) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var rx = 0f
                var ry = 0f
                var armed = false
                var moved = false
                try {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) {
                            ch.consume()
                            break
                        }
                        val d = ch.positionChange()
                        rx += d.x
                        ry += d.y
                        if (!moved && Offset(rx, ry).getDistance() > viewConfiguration.touchSlop) {
                            moved = true
                        }
                        ch.consume()
                        if (moved) {
                            slot.rawDragX = rx
                            slot.rawDragY = ry
                            val nowArmed = Offset(rx, ry).getDistance() >= dismissPx
                            if (nowArmed != armed) {
                                armed = nowArmed
                                onThresholdHaptic(nowArmed)
                            }
                            val shownX = if (reduceMotion) rx * 0.35f else rubberBand(rx, maxRubberPx * 3.5f, maxRubberPx)
                            val shownY = if (reduceMotion) ry * 0.35f else rubberBand(ry, maxRubberPx * 3.5f, maxRubberPx)
                            scope.launch {
                                slot.dragX.snapTo(shownX)
                                slot.dragY.snapTo(shownY)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    slot.rawDragX = 0f
                    slot.rawDragY = 0f
                    throw e
                }
                val dist = Offset(rx, ry).getDistance()
                slot.rawDragX = 0f
                slot.rawDragY = 0f
                if (!moved || dist >= dismissPx) {
                    state.dismiss()
                } else {
                    scope.launch {
                        launch { slot.dragX.animateTo(0f, controlPx) }
                        launch { slot.dragY.animateTo(0f, controlPx) }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val widthDp = with(density) { bounds.width.coerceAtLeast(1f).toDp() }
    val heightDp = with(density) { bounds.height.coerceAtLeast(1f).toDp() }

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .offset {
                    val p = slotProgress()
                    val lx = lerp(bounds.left, targetLeft, p) + slot.dragX.value
                    val ly = lerp(bounds.top, targetTop, p) + slot.dragY.value
                    IntOffset(lx.roundToInt(), ly.roundToInt())
                }
                .size(widthDp, heightDp)
                .graphicsLayer {
                    val p = slotProgress()
                    val sc = lerp(1f, MochiSpotlightDefaults.FocusScale, p)
                    scaleX = sc
                    scaleY = sc
                }
                .drawBehind {
                    val vis = slotProgress().coerceIn(0f, 1f)
                    if (vis > 0.01f) {
                        drawMochiShadow(
                            rect = size.toRect(),
                            cornerRadius = cornerPx,
                            shadow = shadow,
                            color = shadowColor.copy(alpha = shadowColor.alpha * vis),
                            opaqueInterior = true,
                        )
                    }
                }
                .clip(rec.shape)
                .then(dragMod),
        ) {
            rec.content()
        }

        if (detail != null) {
            val placeAbove = targetTop + bounds.height + with(density) { 120.dp.toPx() } > stageSize.height
            fun detailBlur(): Dp {
                val p = slotProgress().coerceIn(0f, 1f)
                return if (p >= 0.99f) 0.dp else 8.dp * (1f - p)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .offset {
                        val p = slotProgress().coerceIn(0f, 1f)
                        val gapPx = 14.dp.roundToPx()
                        val anchorY = if (placeAbove) {
                            (targetTop - gapPx - 76.dp.roundToPx()).roundToInt()
                        } else {
                            (targetTop + bounds.height * MochiSpotlightDefaults.FocusScale + gapPx).roundToInt()
                        }
                        val slide = ((1f - p) * (if (placeAbove) 10.dp.toPx() else -10.dp.toPx())).roundToInt()
                        IntOffset(0, anchorY + slide + (slot.dragY.value * 0.35f).roundToInt())
                    }
                    .graphicsLayer {
                        val p = slotProgress().coerceIn(0f, 1f)
                        val a = smoothstep(0.56f, 0.96f, p)
                        mochiBlurAlpha(a, detailBlur(), continuous = true)
                    }
                    .mochiBlur(continuous = true, radius = ::detailBlur),
                contentAlignment = Alignment.Center,
            ) {
                detail(slot.key)
            }
        }
    }
}
