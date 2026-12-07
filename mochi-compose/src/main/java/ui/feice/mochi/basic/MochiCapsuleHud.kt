// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiBackdropBlur
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 顶部胶囊展示内容。 */
@Immutable
public class MochiCapsuleHudData internal constructor(
    public val title: String,
    public val subtitle: String?,
    public val leading: (@Composable () -> Unit)?,
    public val trailingText: String?,
    public val expandedContent: (@Composable () -> Unit)?,
    public val durationMillis: Long,
    internal val id: Long,
)

/** 顶部胶囊状态。 */
@Stable
public class MochiCapsuleHudState internal constructor() {
    /** 当前展示的数据；`null` 表示已收起。 */
    public var current: MochiCapsuleHudData? by mutableStateOf(null)
        private set

    /** 是否处于展开态。 */
    public var expanded: Boolean by mutableStateOf(false)

    private var seq = 0L

    /** 显示或更新顶部胶囊。 */
    public fun show(
        title: String,
        subtitle: String? = null,
        trailingText: String? = null,
        expanded: Boolean = false,
        durationMillis: Long = 3200L,
        leading: (@Composable () -> Unit)? = null,
        expandedContent: (@Composable () -> Unit)? = null,
    ) {
        this.expanded = expanded && expandedContent != null
        current = MochiCapsuleHudData(title, subtitle, leading, trailingText, expandedContent, durationMillis, ++seq)
    }

    /** 切换紧凑态与展开态。 */
    public fun toggleExpanded() {
        if (current?.expandedContent != null) {
            expanded = !expanded
        }
    }

    /** 收起当前胶囊。 */
    public fun dismiss() {
        current = null
        expanded = false
    }
}

/** 创建并记住 [MochiCapsuleHudState]。 */
@Composable
public fun rememberMochiCapsuleHudState(): MochiCapsuleHudState = remember { MochiCapsuleHudState() }

/**
 * 顶部毛玻璃胶囊通知宿主：支持紧凑态与展开态切换，按住暂停自动收起，上滑消失。
 *
 * @param state 状态控制器
 * @param modifier 外层修饰符
 * @param backdrop 背景模糊来源
 * @param applyStatusBarPadding 是否避让系统状态栏
 * @param topMargin 距顶部安全区外边距
 * @param colors 胶囊配色
 * @param presenceOverride 外部显示进度覆盖（`0f..1f`），用于帧采样测试
 * @param expandOverride 外部展开进度覆盖（`0f..1f`），用于帧采样测试
 */
@Composable
public fun MochiCapsuleHudHost(
    state: MochiCapsuleHudState,
    modifier: Modifier = Modifier,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    applyStatusBarPadding: Boolean = true,
    topMargin: Dp = MochiCapsuleHudDefaults.TopMargin,
    colors: MochiCapsuleHudColors = MochiCapsuleHudDefaults.colors(),
    presenceOverride: (() -> Float)? = null,
    expandOverride: (() -> Float)? = null,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)

    var shown by remember { mutableStateOf(state.current) }
    var held by remember { mutableStateOf(false) }
    val presence = remember { Animatable(if (state.current != null) 1f else 0f) }
    val expandAnim = remember { Animatable(if (state.expanded) 1f else 0f) }
    val dragY = remember { Animatable(0f) }
    var cardHeightPx by remember { mutableFloatStateOf(0f) }

    val controlPxSpec = remember { MochiMotionTokens.Control.forPixels() }
    val settlePxSpec = remember { MochiMotionTokens.Settle.forPixels() }

    LaunchedEffect(state.expanded, reduceMotion, expandOverride != null) {
        if (expandOverride != null) return@LaunchedEffect
        val goal = if (state.expanded && (state.current?.expandedContent != null || shown?.expandedContent != null)) 1f else 0f
        if (reduceMotion) {
            expandAnim.snapTo(goal)
        } else {
            val spec = if (goal > 0.5f) MochiMotionTokens.Present else MochiMotionTokens.Settle
            expandAnim.animateTo(goal, spec)
        }
    }

    LaunchedEffect(state.current, reduceMotion, presenceOverride != null) {
        val target = state.current
        if (target != null) {
            shown = target
            if (presenceOverride != null) return@LaunchedEffect
            if (reduceMotion) {
                dragY.snapTo(0f)
                presence.snapTo(1f)
            } else {
                coroutineScope {
                    launch { dragY.animateTo(0f, controlPxSpec) }
                    launch { presence.animateTo(1f, MochiMotionTokens.Pop) }
                }
            }
            var left = target.durationMillis
            while (left > 0L) {
                if (held || state.expanded) {
                    snapshotFlow { held || state.expanded }.first { !it }
                    left = left.coerceAtLeast(1600L)
                }
                val t0 = SystemClock.uptimeMillis()
                val paused = withTimeoutOrNull(left) {
                    snapshotFlow { held || state.expanded }.first { it }
                }
                if (paused == null) break
                val elapsed = (SystemClock.uptimeMillis() - t0).coerceAtLeast(0L)
                left = (left - elapsed).coerceAtLeast(1200L)
            }
            if (state.current?.id == target.id && left > 0L) {
                state.dismiss()
            }
        } else if (shown != null && presenceOverride == null) {
            if (reduceMotion) {
                presence.snapTo(0f)
            } else {
                presence.animateTo(0f, MochiMotionTokens.Settle)
            }
            dragY.snapTo(0f)
            shown = null
        }
    }

    val active = shown ?: state.current ?: return
    val rawPresence = presenceOverride?.invoke() ?: presence.value
    val pClamped = rawPresence.coerceIn(0f, 1f)
    if (pClamped <= 0.001f && state.current == null) return

    val expVal = (expandOverride?.invoke() ?: expandAnim.value).coerceIn(0f, 1f)
    val topMarginPx = with(density) { topMargin.toPx() }
    val curDragY = dragY.value
    val swipeSpanPx = cardHeightPx.coerceAtLeast(88f) * 0.85f
    val dragFade = if (curDragY < 0f) (1f - (-curDragY / swipeSpanPx)).coerceIn(0f, 1f) else 1f
    val vis = (pClamped * dragFade).coerceIn(0f, 1f)
    if (vis <= 0.002f && state.current == null) return

    // 收起与上滑时先让内部文字模糊淡出（vis 1.0->0.46），期间毛玻璃底保持满强度，杜绝文字与底层页面叠字
    val surfaceAlpha = smoothstep(0f, 0.42f, vis)
    val contentVis = smoothstep(0.46f, 0.94f, vis)
    // 向上位移限制在 topMarginPx 以内并配合状态栏下沿裁剪，避免胶囊压入状态栏
    val upwardLimitPx = topMarginPx
    val entryTy = if (reduceMotion) 0f else -upwardLimitPx * (1f - pClamped)
    val dragTy = if (curDragY < 0f) curDragY.coerceAtLeast(-upwardLimitPx) else curDragY
    val totalTy = (entryTy + dragTy).coerceAtLeast(-upwardLimitPx)

    val currentActive by rememberUpdatedState(active)
    Box(modifier = modifier.fillMaxSize()) {
        val backdropLayer = backdrop?.layer
        val canBlur = backdropLayer != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            MochiGraphics.blur
        val dark = MochiTheme.colorScheme.isDark
        val shadowColor = MochiTheme.colorScheme.shadow
        val floatingSpec = MochiTheme.shadows.floating
        val floatingShadow = remember(floatingSpec, density, dark) { floatingSpec.resolve(density, dark) }

        val dynamicCorner = lerp(
            MochiCapsuleHudDefaults.CompactCornerRadius.value,
            MochiCapsuleHudDefaults.ExpandedCornerRadius.value,
            expVal,
        ).dp
        val cornerPx = with(density) { dynamicCorner.toPx() }
        val shape = MochiRoundedRectangle(dynamicCorner)
        val scX = if (reduceMotion) 1f else lerp(0.72f, 1f, vis).coerceAtLeast(0.4f)
        val scY = if (reduceMotion) 1f else lerp(0.68f, 1f, vis).coerceAtLeast(0.4f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .clipToBounds()
                .padding(top = topMargin, start = 16.dp, end = 16.dp, bottom = 24.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .onSizeChanged { cardHeightPx = it.height.toFloat() }
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        role = Role.Button
                        onClick(label = if (active.expandedContent != null) "展开或收起" else "关闭") {
                            if (active.expandedContent != null) state.toggleExpanded() else state.dismiss()
                            true
                        }
                    }
                    .pointerInput(state, reduceMotion) {
                        val dismissPx = 26.dp.toPx()
                        val maxRubber = 18.dp.toPx()
                        val tracker = VelocityTracker()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            held = true
                            tracker.resetTracking()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            var dy = 0f
                            var shownDy = 0f
                            var moved = false
                            try {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) {
                                        ch.consume()
                                        break
                                    }
                                    tracker.addPosition(ch.uptimeMillis, ch.position)
                                    dy += ch.positionChange().y
                                    if (!moved && abs(dy) > viewConfiguration.touchSlop) moved = true
                                    ch.consume()
                                    if (moved) {
                                        shownDy = when {
                                            dy < 0f -> dy
                                            reduceMotion -> 0f
                                            else -> rubberBand(dy, size.height.coerceAtLeast(1) * 3f, maxRubber)
                                        }
                                        scope.launch { dragY.snapTo(shownDy) }
                                    }
                                }
                            } finally {
                                held = false
                            }
                            val vy = tracker.calculateVelocity().y
                            if (moved && (dy < -dismissPx || vy < -600f)) {
                                if (!reduceMotion) {
                                    val away = shownDy - size.height * 1.1f
                                    scope.launch {
                                        dragY.snapTo(shownDy)
                                        dragY.animateTo(away, settlePxSpec, initialVelocity = vy.coerceAtMost(0f))
                                    }
                                }
                                state.dismiss()
                            } else if (!moved) {
                                if (currentActive.expandedContent != null) {
                                    currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Selection)
                                    state.toggleExpanded()
                                } else {
                                    currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Light)
                                    state.dismiss()
                                }
                            } else {
                                scope.launch {
                                    dragY.snapTo(shownDy)
                                    dragY.animateTo(0f, controlPxSpec, initialVelocity = vy)
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = scX
                        scaleY = scY
                        translationY = totalTy
                        alpha = surfaceAlpha
                        compositingStrategy = if (surfaceAlpha in 0.001f..0.999f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
                    .drawBehind {
                        val frosted = canBlur && backdropLayer.hasLiveSource()
                        drawMochiShadow(
                            rect = size.toRect(),
                            cornerRadius = cornerPx,
                            shadow = floatingShadow,
                            color = shadowColor.copy(alpha = shadowColor.alpha * surfaceAlpha),
                            opaqueInterior = frosted || colors.solidContainerColor.alpha >= 1f,
                        )
                    }
                    .clip(shape)
                    .then(
                        if (canBlur) {
                            Modifier.mochiBackdropBlur(
                                backdrop = backdropLayer,
                                sigma = MochiCapsuleHudDefaults.SurfaceBlurRadius,
                                saturation = 1.35f,
                                padEdges = true,
                                layerBlock = {
                                    this.scaleX = scX
                                    this.scaleY = scY
                                },
                            )
                        } else {
                            Modifier
                        },
                    )
                    .drawBehind {
                        val frosted = canBlur && backdropLayer.hasLiveSource()
                        drawRect(if (frosted) colors.frostedContainerColor else colors.solidContainerColor)
                    }
                    .mochiBorder(0.75.dp, colors.borderColor, shape),
            ) {
                CapsuleMorphBody(
                    data = active,
                    expandProgress = expVal,
                    contentVis = contentVis,
                    colors = colors,
                )
            }
        }
    }
}

@Composable
private fun CapsuleMorphBody(data: MochiCapsuleHudData, expandProgress: Float, contentVis: Float, colors: MochiCapsuleHudColors) {
    val ts = MochiTheme.textStyles

    // 形变中段与进退场期间施加前景模糊，静止态归零释放图层
    fun bodyBlur(): Dp {
        val morphBlur = if (expandProgress <= 0.01f || expandProgress >= 0.99f) {
            0f
        } else {
            5f * sin(PI.toFloat() * expandProgress).coerceIn(0f, 1f)
        }
        val exitBlur = if (contentVis >= 0.99f) 0f else 10f * (1f - contentVis)
        val r = max(morphBlur, exitBlur)
        return if (r < 0.1f) 0.dp else r.dp
    }

    Layout(
        modifier = Modifier
            .graphicsLayer {
                mochiBlurAlpha(contentVis, bodyBlur(), continuous = true)
            }
            .mochiBlur(continuous = true, radius = ::bodyBlur),
        content = {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (data.leading != null) {
                    CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
                        data.leading.invoke()
                    }
                }
                MochiBlurText(
                    text = data.title,
                    style = ts.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.contentColor,
                    maxLines = 1,
                )
                if (data.trailingText != null) {
                    MochiBlurText(
                        text = data.trailingText,
                        style = ts.footnote.copy(fontWeight = FontWeight.Medium),
                        color = colors.secondaryColor,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (data.leading != null) {
                        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
                            data.leading.invoke()
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MochiBlurText(
                            text = data.title,
                            style = ts.body.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.contentColor,
                            maxLines = 1,
                        )
                        if (data.subtitle != null) {
                            MochiBlurText(
                                text = data.subtitle,
                                style = ts.footnote,
                                color = colors.secondaryColor,
                                maxLines = 1,
                            )
                        }
                    }
                    if (data.trailingText != null) {
                        MochiBlurText(
                            text = data.trailingText,
                            style = ts.footnote.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.secondaryColor,
                            maxLines = 1,
                        )
                    }
                }
                if (data.expandedContent != null) {
                    CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
                        data.expandedContent.invoke()
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val compactPl = measurables[0].measure(loose)
        val hasExpanded = data.expandedContent != null
        val expandedPl = if (hasExpanded) measurables[1].measure(loose) else compactPl

        val targetW = lerp(compactPl.width.toFloat(), expandedPl.width.toFloat(), expandProgress).roundToInt()
        val targetH = lerp(compactPl.height.toFloat(), expandedPl.height.toFloat(), expandProgress).roundToInt()
        val w = constraints.constrainWidth(targetW)
        val h = constraints.constrainHeight(targetH)

        layout(w, h) {
            if (contentVis <= 0.01f) return@layout
            if (!hasExpanded || expandProgress <= 0.002f) {
                compactPl.place((w - compactPl.width) / 2, (h - compactPl.height) / 2)
            } else if (expandProgress >= 0.998f) {
                expandedPl.place((w - expandedPl.width) / 2, 0)
            } else {
                // 紧凑槽先隐退（0..0.48），展开槽后显现（0.48..1.0），避免形变中途两套文字重叠可读
                val compactAlpha = 1f - smoothstep(0.06f, 0.48f, expandProgress)
                val expandedAlpha = smoothstep(0.46f, 0.94f, expandProgress)
                val curBlur = bodyBlur()
                val compactY = lerp(((h - compactPl.height) * 0.5f), 0f, expandProgress).roundToInt()
                if (compactAlpha > 0.01f) {
                    compactPl.placeWithLayer((w - compactPl.width) / 2, compactY) {
                        mochiBlurAlpha(compactAlpha, curBlur, continuous = true)
                    }
                }
                if (expandedAlpha > 0.01f) {
                    expandedPl.placeWithLayer((w - expandedPl.width) / 2, 0) {
                        mochiBlurAlpha(expandedAlpha, curBlur, continuous = true)
                    }
                }
            }
        }
    }
}
