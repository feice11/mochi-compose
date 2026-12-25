// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiAxisBlur
import ui.feice.mochi.material3.parts.G2OutlineCache
import ui.feice.mochi.material3.parts.M3EmphasizedEasing
import ui.feice.mochi.material3.parts.M3StandardEasing
import ui.feice.mochi.material3.parts.M3ThumbMorphWaypoint
import ui.feice.mochi.material3.parts.M3ThumbPressMillis
import ui.feice.mochi.material3.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * Material 3 风格的开关，用来打开或关闭一项设置并立即生效。需要 Material 3 的外观与动效时使用；
 * 不需要 M3 几何与形变时用 [MochiSwitch]。提交后才生效的多选用 [M3Checkbox]。
 *
 * 开关状态由调用方保存。点击或按住拇指横向拖动都会调用 [onCheckedChange]，把新值写回 [checked] 后开关才停在新位置。
 * 拖动时拇指实时跟手，松手按越过中点或甩动方向结算到一侧。按住期间拇指加宽，并以对准拇指中心的圆形状态层反馈。
 * 系统关闭动画时，位移、形变与按压直接到位。
 *
 * ```kotlin
 * var wifi by rememberSaveable { mutableStateOf(true) }
 * M3Switch(checked = wifi, onCheckedChange = { wifi = it })
 * ```
 *
 * @param checked 当前是否打开。
 * @param onCheckedChange 用户切换时调用，参数是新值。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param colors 各状态下的配色。
 * @param hapticProfile 切换时的震动方式。
 */
@Composable
public fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3SwitchColors = M3SwitchDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    M3Switch(checked, onCheckedChange, modifier, enabled, colors, hapticProfile, null)
}

/**
 * Material 3 风格的开关，拇指里可以带一枚图标（通常是选中侧的打勾）。
 * 不需要 M3 几何与形变时用 [MochiSwitch]。
 *
 * 开关状态由调用方保存。[thumbContent] 只在选中侧显示，随选中以模糊过渡进出；拇指大小与无图标时一致（未选中 16dp、选中 24dp）。
 * 拖动切换与按压反馈与无图标重载一致。
 *
 * ```kotlin
 * var wifi by rememberSaveable { mutableStateOf(true) }
 * M3Switch(checked = wifi, onCheckedChange = { wifi = it }) {
 *     MochiLucideIcon("check", size = M3SwitchDefaults.IconSize, contentDescription = null)
 * }
 * ```
 *
 * @param checked 当前是否打开。
 * @param onCheckedChange 用户切换时调用，参数是新值。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时使用 M3 禁用配色且不响应交互。
 * @param colors 各状态下的配色。
 * @param hapticProfile 切换时的震动方式。
 * @param thumbContent 拇指中心的内容，应为单色，边长取 [M3SwitchDefaults.IconSize]。传 `null` 时拇指无图标。
 */
@Composable
public fun M3Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3SwitchColors = M3SwitchDefaults.colors(),
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
    thumbContent: (@Composable () -> Unit)?,
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = m3ReduceMotion()
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    val interactionSource = remember { MutableInteractionSource() }
    // 位移：Mochi 交互弹簧，中途反向从当前速度衔接；拖动时改用 snapTo 跟手
    val position = remember { MochiSpringState(if (checked) 1f else 0f) }
    // 拇指形变：圆 → 胶囊 → 圆，回弹明显的 Mochi 弹簧，允许过冲压扁
    val morph = remember { MochiSpringState(if (checked) 1f else 0f) }
    // 按压：拇指向 28dp 圆过渡，同时点亮状态层
    val press = remember { Animatable(0f) }
    // 手指按住（含拖动全程）；键盘按住由 interactionSource 提供
    var held by remember { mutableStateOf(false) }
    val keyboardPressed by interactionSource.collectIsPressedAsState()
    val pressed = held || keyboardPressed
    val currentHeld by rememberUpdatedState(held)
    val currentReduce by rememberUpdatedState(reduce)

    // 运动模糊速度源：绘制位置的帧间速度（拖动 / 点击 / 甩动一致生效，拇指停住即归零）
    val thumbSpeedPx = remember { mutableFloatStateOf(0f) }
    // 几何（像素）常数：52×32 轨道，拇指中心在 16 / 36 两处
    val geom = remember(density) { SwitchGeometry(density) }
    LaunchedEffect(reduce, geom) {
        if (reduce) {
            thumbSpeedPx.floatValue = 0f
            return@LaunchedEffect
        }
        // 只在拇指活动（弹簧运行或手指按住）时挂帧循环，静止时零常驻帧回调
        snapshotFlow { position.isRunning || held }.collectLatest { active ->
            if (!active) {
                thumbSpeedPx.floatValue = 0f
                return@collectLatest
            }
            var lastP = position.value
            var lastT = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val p = position.value
                val dt = ((now - lastT) / 1e9f).coerceIn(1e-4f, 0.05f)
                val inst = abs(p - lastP) * geom.travel / dt
                // 平滑升得快降得更快，与滚动速度模糊同一手感
                val prev = thumbSpeedPx.floatValue
                val tau = if (inst >= prev) BlurSpeedTauUp else BlurSpeedTauDown
                thumbSpeedPx.floatValue = prev + (inst - prev) * (1f - exp(-dt / tau))
                lastP = p
                lastT = now
            }
        }
    }

    LaunchedEffect(checked, reduce) {
        val target = if (checked) 1f else 0f
        if (reduce) {
            position.snapTo(target)
        } else if (position.targetValue != target) {
            // 拖动松手的结算动画已带甩动速度出发，目标一致时不再重新驱动
            position.animateTo(target, MochiMotionTokens.Control)
        }
    }
    LaunchedEffect(checked, reduce) {
        val target = if (checked) 1f else 0f
        if (reduce) morph.snapTo(target) else morph.animateTo(target, MochiMotionTokens.Bounce)
    }
    LaunchedEffect(pressed, checked, reduce) {
        // MDC：按下与松手回到选中侧用 standard，松手回到未选中侧用 emphasized
        val easing = if (!pressed && !checked) M3EmphasizedEasing else M3StandardEasing
        if (reduce) {
            press.snapTo(if (pressed) 1f else 0f)
        } else {
            press.animateTo(if (pressed) 1f else 0f, tween(M3ThumbPressMillis, easing = easing))
        }
    }

    val interactive = onCheckedChange != null
    val input = if (!interactive) {
        Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            if (!enabled) disabled()
        }
    } else {
        Modifier
            .sizeIn(minWidth = M3SwitchDefaults.TrackWidth, minHeight = M3SwitchDefaults.TouchHeight)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
            ) {
                currentHaptics.confirm()
                currentOnChange?.invoke(it)
            }
            .then(
                if (enabled) {
                    Modifier.m3ThumbDrag(
                        rtl = rtl,
                        geom = geom,
                        position = position,
                        scope = scope,
                        haptics = { currentHaptics },
                        checked = { currentChecked },
                        held = { currentHeld },
                        reduce = { currentReduce },
                        onHeldChange = { held = it },
                        onToggle = { target ->
                            currentHaptics.confirm()
                            currentOnChange?.invoke(target)
                        },
                    )
                } else {
                    Modifier
                },
            )
    }

    // 运动模糊半径：拇指画出来的位置动得越快横向越糊，静止与低速为零；减弱动态效果时速度源已归零
    val blurRadiusX: () -> Dp = remember(density) {
        {
            val speed = with(density) { thumbSpeedPx.floatValue.toDp() }
            val t = ((speed - ThumbBlurDeadSpeed) / (ThumbBlurFullSpeed - ThumbBlurDeadSpeed)).coerceIn(0f, 1f)
            ThumbBlurMax * (t * t * (3f - 2f * t))
        }
    }

    // 内嵌的 Mochi 效果（图标模糊过渡、按压反馈等）与组件本体读同一个减弱值
    CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
        Box(modifier.then(input), contentAlignment = Alignment.Center) {
            val trackCache = remember { G2OutlineCache() }
            val borderCache = remember { G2OutlineCache() }
            val thumbCache = remember { G2OutlineCache() }
            Box(
                Modifier
                    .size(M3SwitchDefaults.TrackWidth, M3SwitchDefaults.TrackHeight)
                    .then(if (interactive) Modifier.mochiFocusRing(MochiCapsule, inset = (-2).dp) else Modifier)
                    .drawBehind {
                        // 轨道与描边不参与运动模糊，边缘始终清晰
                        val p = position.value.coerceIn(0f, 1f)
                        val trackColor = if (enabled) lerp(colors.uncheckedTrack, colors.checkedTrack, p) else colors.track(false, checked)
                        val borderColor = if (enabled) colors.uncheckedBorder else colors.border(false, checked)
                        val borderAlpha = if (enabled) 1f - p else 1f
                        drawOutline(trackCache.capsule(size.width, size.height), trackColor)
                        if (borderAlpha > 0f && borderColor.alpha > 0f) {
                            // 描边收进轨道边界：内缩半个线宽后沿线居中描画，外缘与轨道对齐
                            translate(geom.outline / 2f, geom.outline / 2f) {
                                drawOutline(
                                    borderCache.capsule(size.width - geom.outline, size.height - geom.outline),
                                    borderColor,
                                    alpha = borderAlpha * borderColor.alpha,
                                    style = Stroke(geom.outline),
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                // 仅拇指与跟随它的状态层参与横向运动模糊；状态层超出轨道 4dp，overflow 再让出模糊半径
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .mochiAxisBlur(overflow = StateLayerOverflow + ThumbBlurMax, radiusX = blurRadiusX, radiusY = { 0.dp })
                        .drawBehind {
                            val p = position.value.coerceIn(0f, 1f)
                            // 基准形变夹取在 0..1：行程与到位全程只做横向拉伸；弹簧过冲不转成竖向形变，
                            // 转成到位时的纯宽度脉冲（高度不动，宽恒不小于高，绝不竖向翻转）
                            val clampedM = morph.value.coerceIn(0f, 1f)
                            val overshoot = (morph.value - clampedM).coerceIn(-MaxOvershoot, MaxOvershoot)
                            val k = press.value.coerceIn(0f, 1f)
                            // 颜色随拇指位置逐帧插值；禁用时不走动画，直接取禁用配色
                            val thumbColor = if (enabled) {
                                lerp(colors.uncheckedThumb, colors.checkedThumb, p)
                            } else {
                                colors.thumb(false, checked)
                            }
                            val cx = if (rtl) {
                                size.width - lerp(geom.thumbCenterStart, geom.thumbCenterEnd, p)
                            } else {
                                lerp(geom.thumbCenterStart, geom.thumbCenterEnd, p)
                            }
                            val cy = size.height / 2f
                            if (k > 0f) {
                                // 按压状态层：40dp 圆，圆心始终对准拇指中心，取拇指同色
                                drawCircle(
                                    thumbColor,
                                    radius = geom.stateLayer / 2f,
                                    center = Offset(cx, cy),
                                    alpha = k * StateLayerAlpha,
                                )
                            }
                            // 拇指形变：0 → 未选中圆，0.6 → 32×22 胶囊，1 → 选中圆；按压向 28dp 圆过渡
                            // 图标只在选中侧显示，不影响未选中拇指大小（M3 会撑到 24dp，这里按无图标行为处理）
                            val base = geom.uncheckedThumb
                            val w0: Float
                            val h0: Float
                            if (clampedM <= M3ThumbMorphWaypoint) {
                                val t = clampedM / M3ThumbMorphWaypoint
                                w0 = lerp(base, geom.stadiumWidth, t)
                                h0 = lerp(base, geom.stadiumHeight, t)
                            } else {
                                val t = (clampedM - M3ThumbMorphWaypoint) / (1f - M3ThumbMorphWaypoint)
                                w0 = lerp(geom.stadiumWidth, geom.checkedThumb, t)
                                h0 = lerp(geom.stadiumHeight, geom.checkedThumb, t)
                            }
                            // 到位脉冲：行程中过冲恒为 0，接近终点振荡时宽度短暂多出约一成，高度不变
                            val w = lerp(w0, geom.pressedThumb, k) * (1f + abs(overshoot) * ArrivalStretch)
                            val h = lerp(h0, geom.pressedThumb, k)
                            translate(cx - w / 2f, (size.height - h) / 2f) {
                                drawOutline(thumbCache.capsule(w, h), thumbColor)
                            }
                        },
                )
                if (thumbContent != null) {
                    Box(
                        Modifier
                            .graphicsLayer {
                                val p = position.value.coerceIn(0f, 1f)
                                val cx = if (rtl) {
                                    geom.trackWidth - lerp(geom.thumbCenterStart, geom.thumbCenterEnd, p)
                                } else {
                                    lerp(geom.thumbCenterStart, geom.thumbCenterEnd, p)
                                }
                                // CenterStart 在 RTL 下把盒子排在轨道右缘，偏移要减去这个起点
                                val origin = if (rtl) geom.trackWidth - geom.thumbBox else 0f
                                translationX = cx - geom.thumbBox / 2f - origin
                                val iconColor = if (enabled) {
                                    lerp(colors.uncheckedIcon, colors.checkedIcon, p)
                                } else {
                                    colors.icon(false, checked)
                                }
                                colorFilter = ColorFilter.tint(iconColor)
                            }
                            .size(M3SwitchDefaults.CheckedThumbSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurVisibility(visible = checked, transition = MochiBlurTransitions.Subtle) {
                            thumbContent()
                        }
                    }
                }
            }
        }
    }
}

/** 按住拇指横向拖动的手势：跟手、过半或甩动方向结算；纵向越过阈值或事件被抢时交还外层。 */
private fun Modifier.m3ThumbDrag(
    rtl: Boolean,
    geom: SwitchGeometry,
    position: MochiSpringState,
    scope: CoroutineScope,
    haptics: () -> MochiHaptics,
    checked: () -> Boolean,
    held: () -> Boolean,
    reduce: () -> Boolean,
    onHeldChange: (Boolean) -> Unit,
    onToggle: (Boolean) -> Unit,
): Modifier = pointerInput(rtl, geom) {
    val dirSign = if (rtl) -1f else 1f
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        onHeldChange(true)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        val slop = viewConfiguration.touchSlop
        var dx = 0f
        var dy = 0f
        var dragged = false
        var canceled = false
        var released = false
        var dragBase = position.value
        var side = dragBase > 0.5f
        // 最后一次跟手位置，松手结算读它（snapTo 是异步投递的）
        var dragTarget = dragBase
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed) {
                    canceled = true
                    break
                }
                if (!change.pressed) {
                    // 抬起：已在拖动则消费并结算；从未拖动则原样留给点击，避免一次手势触发两次
                    if (dragged) {
                        change.consume()
                        released = true
                    }
                    break
                }
                val delta = change.positionChange()
                dx += delta.x * dirSign
                dy += delta.y
                tracker.addPosition(change.uptimeMillis, change.position)
                if (!dragged) {
                    // 纵向意图明确时不拦截，让滚动容器接管
                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        canceled = true
                        break
                    }
                    if (abs(dx) > slop) {
                        dx -= sign(dx) * slop
                        dragged = true
                        // 以拖动起点处的实际位置为基准，避免未播完的动画把拇指拽回按下时刻
                        dragBase = position.value
                        dragTarget = dragBase
                        side = dragBase > 0.5f
                    }
                }
                if (dragged) {
                    // 消耗事件后 toggleable 自动放弃本次点击；拇指逐事件跟手
                    change.consume()
                    val target = (dragBase + dx / geom.travel).coerceIn(0f, 1f)
                    dragTarget = target
                    // 手势作用域不能调用挂起函数，跟手位移投递给弹簧队列
                    scope.launch { position.snapTo(target) }
                    val now = target > 0.5f
                    if (now != side) {
                        side = now
                        haptics().tick()
                    }
                }
            }
        } finally {
            onHeldChange(false)
        }
        when {
            released && !canceled -> {
                // 甩动初速限幅，高速甩动不会一帧瞬移到位
                val velocityPx = tracker.calculateVelocity().x * dirSign
                val velocity = (velocityPx / geom.travel).coerceIn(-FlingMaxVelocity, FlingMaxVelocity)
                val target = when {
                    velocityPx > geom.flingVelocity -> true
                    velocityPx < -geom.flingVelocity -> false
                    else -> dragTarget > 0.5f
                }
                if (target != checked()) onToggle(target)
                // 甩动速度交给弹簧，松手后顺势冲到一侧；减弱动态效果时直接到位
                scope.launch {
                    if (reduce()) {
                        position.snapTo(if (target) 1f else 0f)
                    } else {
                        position.animateTo(if (target) 1f else 0f, MochiMotionTokens.Control, initialVelocity = velocity)
                    }
                }
                // 乐观结算：几帧内回调没被写回说明被否决，弹回原侧；期间再次按住则取消调和
                scope.launch {
                    repeat(PendingWriteBackFrames) { withFrameNanos { } }
                    val back = checked()
                    if (!held() && back != target) {
                        if (reduce()) {
                            position.snapTo(if (back) 1f else 0f)
                        } else {
                            position.animateTo(if (back) 1f else 0f, MochiMotionTokens.Control)
                        }
                    }
                }
            }

            dragged -> {
                // 已拖动但手势被取消（指针丢失、滚动接管）：按当前状态回弹
                scope.launch {
                    if (reduce()) {
                        position.snapTo(if (checked()) 1f else 0f)
                    } else {
                        position.animateTo(if (checked()) 1f else 0f, MochiMotionTokens.Control)
                    }
                }
            }
        }
    }
}

/** 按密度换算一次的像素几何（52×32 轨道，拇指中心在 16 / 36 两处）。 */
private class SwitchGeometry(density: Density) {
    val trackWidth: Float = with(density) { 52.dp.toPx() }
    val outline: Float = with(density) { 2.dp.toPx() }
    val uncheckedThumb: Float = with(density) { 16.dp.toPx() }
    val checkedThumb: Float = with(density) { 24.dp.toPx() }
    val pressedThumb: Float = with(density) { 28.dp.toPx() }
    val stadiumWidth: Float = with(density) { 32.dp.toPx() }
    val stadiumHeight: Float = with(density) { 22.dp.toPx() }
    val thumbCenterStart: Float = with(density) { 16.dp.toPx() }
    val thumbCenterEnd: Float = with(density) { 36.dp.toPx() }
    val thumbBox: Float = with(density) { 24.dp.toPx() }
    val stateLayer: Float = with(density) { M3SwitchDefaults.StateLayerSize.toPx() }

    /** 拇指中心从一侧到另一侧的行程。 */
    val travel: Float = thumbCenterEnd - thumbCenterStart

    /** 松手速度超过它时按甩动方向而不是位置结算。 */
    val flingVelocity: Float = with(density) { FlingVelocityThreshold.toPx() }
}

/** 按压状态层的透明度（M3 state layer，取拇指同色叠加）。 */
private const val StateLayerAlpha = 0.12f

/** 圆形状态层超出轨道上下左右各 4dp。 */
private val StateLayerOverflow: Dp = (M3SwitchDefaults.StateLayerSize - M3SwitchDefaults.TrackHeight) / 2

/** 甩动结算的速度阈值。 */
private val FlingVelocityThreshold: Dp = 300.dp

/** 松手交给弹簧的最大初速（每秒进度），超出按瞬移处理。 */
private const val FlingMaxVelocity = 25f

/** 拖动乐观结算后等待回调写回的帧数，超时未写回视为否决。 */
private const val PendingWriteBackFrames = 8

/** 拇指横向运动模糊的峰值半径。 */
private val ThumbBlurMax: Dp = 6.dp

/** 拇指运动模糊的起算速度（每秒），低于它不模糊；点击切换的峰值速度约 150dp/s。 */
private val ThumbBlurDeadSpeed: Dp = 24.dp

/** 拇指运动模糊达到峰值的速度（每秒），标定为点击峰值的一倍半左右。 */
private val ThumbBlurFullSpeed: Dp = 240.dp

/** 拇指速度平滑的时间常数：变快时跟踪快。 */
private const val BlurSpeedTauUp = 0.022f

/** 拇指速度平滑的时间常数：变慢时衰减更快，停下立即清晰。 */
private const val BlurSpeedTauDown = 0.010f

/** 到位宽度脉冲强度：弹簧过冲峰值约 0.063 时，宽度多出约一成。 */
private const val ArrivalStretch = 1.6f

/** 过冲的最大取值，防御极端弹簧参数把拇指拉成负尺寸。 */
private const val MaxOvershoot = 0.12f
