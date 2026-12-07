// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:param-order-check") // 保留已有公开签名 onItemClick 默认值在 modifier 前

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.R
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.Overlay
import ui.feice.mochi.basic.menu.rememberMochiEngine
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.windowOriginOnScreen

/**
 * 长按预览与操作菜单（对应 iOS `UIContextMenuInteraction`），与 [MochiDropdown] 共用同一套菜单引擎（[rememberMochiEngine]）：
 * - 按住蓄力时目标平滑微缩至 `0.95×`，中途抬手或外层列表滚动立即弹簧复位；
 * - 达到长按时长后触发触觉反馈，默认将整屏页面背景熔化为 `22.dp` 实时毛玻璃（[blurBackdrop]），并按双模式展示预览主体：
 *   - `preview == null`：卡片原位抬起，若贴近屏幕顶/底导致附件或菜单越界则自动纵向避让，收起时 1:1 落回原位；
 *   - `preview != null`：容器从来源轮廓（[cornerRadius]）平滑形变展开为富预览托盘（[previewCornerRadius]），并从内容交叉淡换到 [preview]；
 * - 支持不松手直接滑选菜单项、多级 [MochiItem.submenu] / [MochiItem.panel]、气泡侧 [accessory]（如 [MochiReactionBar]），
 *   以及轻点已展开预览卡片触发 [onPreviewClick] 提交跳转。
 *
 * `content` 在原位布局与浮层预览中各组合一次，请将可变状态提升至 `MochiContextMenu` 外部。
 *
 * @param items 菜单项列表；为空时不拦截长按手势
 * @param onItemClick 一级菜单项选中回调（在该项自身的 [MochiItem.onClick] 之后执行）
 * @param modifier 作用于包裹容器的修饰符
 * @param enabled 是否启用长按手势与无障碍长按动作
 * @param shape 来源内容的外形轮廓
 * @param cornerRadius 来源内容的圆角半径，应与 [shape] 一致
 * @param colors 菜单面板、高亮、危险项与阴影配色
 * @param behavior 菜单排版、触觉档位与收起延迟配置
 * @param physics G2 连续曲率平滑度与面板外橡皮筋上限
 * @param motion 菜单项错开显影动效配置
 * @param menuWidth 菜单面板宽度
 * @param blurBackdrop 是否在展开期间对窗口底层页面施加实时毛玻璃模糊（API 31+ 且高图形档位生效，其余环境自动回退为压暗遮罩）
 * @param previewCornerRadius 传入 [preview] 时展开后富预览托盘的目标圆角半径
 * @param onPreviewClick 轻点已展开预览卡片时的提交回调（触发确认震动、收起菜单并执行回调）；为 `null` 时仅收起菜单
 * @param preview 可选的展开态富预览内容（如 [MochiWebPreviewCard]、会话速览卡片或大图预览）
 * @param accessory 卡片空闲侧附件插槽（如 [MochiReactionBar]）；调用参数 `close()` 可关闭整个上下文菜单
 * @param content 被包裹的目标内容
 */
// 内容故意组合两次：原位一份、浮层里预览一份（见上面的说明）
@Suppress("ktlint:compose:content-slot-reused")
@Composable
public fun MochiContextMenu(
    items: List<MochiItem>,
    onItemClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MochiTheme.shapes.extraLarge,
    cornerRadius: Dp = 28.dp,
    colors: MochiDropdownColors = MochiDropdownDefaults.dropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    menuWidth: Dp = MochiDropdownDefaults.MenuWidth,
    blurBackdrop: Boolean = true,
    previewCornerRadius: Dp = 24.dp,
    onPreviewClick: (() -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    accessory: (@Composable (close: () -> Unit) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    // 卡片位置平时不进可观察状态（转场里每帧都变），菜单打开期间才跟踪
    val anchor = remember { AnchorTracker() }
    var expanded by remember { mutableStateOf(false) }
    // 仅在卡片真正跨越窗口中线时才翻转 alignEnd，避免列表滚动 / 页面转场期间逐帧触发整卡片重组
    var alignEnd by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled && expanded) expanded = false
    }
    val liquid = liquidMenu()
    val dark = MochiTheme.colorScheme.isDark
    val onSurface = MochiTheme.colorScheme.onSurface
    val style = remember(colors, behavior, physics, menuWidth, alignEnd, cornerRadius, liquid, dark, onSurface) {
        mochiStyle(
            // 卡片就是「按钮」：它自己画内容，按钮底色透明；投影、融球颈按卡片的圆角算
            colors.copy(buttonColor = Color.Transparent),
            behavior.copy(openMode = MochiOpenMode.Detach, align = if (alignEnd) MochiAlign.End else MochiAlign.Start),
            physics,
            menuWidth,
        ).copy(buttonCornerRadius = cornerRadius).let { if (liquid) it.liquid(cover = false, dark, onSurface) else it }
    }
    val menuMotion = liquidMotion(liquid, motion)
    val engine = rememberMochiEngine(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        items = items,
        onItemClick = onItemClick,
        style = style,
        motion = menuMotion,
        dismissDelayMillis = behavior.dismissDelayMillis,
        anchorSize = { anchor.rect.size },
        // 和下拉菜单同一套新开合（FlClash 曲线 + 融球），分离式：托盘从卡片边上长出来，卡片不缩成水滴
        morph = true,
        allowSubmenuPanel = true,
    )
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(1f) }
    val haptics = rememberMochiHaptics(behavior.hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentEnabled by rememberUpdatedState(enabled)
    val moreActions = stringResource(R.string.mochi_more_actions)
    val currentItems by rememberUpdatedState(items)

    Box(
        modifier
            .onGloballyPositioned {
                val posInWin = it.positionInWindow()
                val sz = it.size.toSize()
                anchor.update(Rect(posInWin + view.windowOriginOnScreen(), sz))
                val sw = view.rootView.width.toFloat()
                val nextAlignEnd = sw > 0f && (posInWin.x + sz.width / 2f) > sw / 2f
                if (nextAlignEnd != alignEnd) alignEnd = nextAlignEnd
            }
            .graphicsLayer {
                // 菜单打开后卡片由浮层接手画（原地藏起来）；按住时慢慢缩小一点
                alpha = if (engine.overlayReady) 0f else 1f
                scaleX = hold.value
                scaleY = hold.value
            }
            .semantics {
                onLongClick(label = moreActions) {
                    if (currentEnabled && currentItems.isNotEmpty()) engine.callbacks.open(true)
                    true
                }
            }
            .then(
                if (enabled && items.isNotEmpty()) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (engine.callbacks.isExpanded() || !currentEnabled || currentItems.isEmpty()) return@awaitEachGesture
                            val slop = viewConfiguration.touchSlop
                            val longPressMs = viewConfiguration.longPressTimeoutMillis
                            var shrink: Job? = null
                            var charging = false
                            var openedMenu = false
                            var moved = false
                            var completed = false
                            val controller = engine.controller
                            try {
                                shrink = scope.launch {
                                    launch { hold.animateTo(HoldScale, tween(longPressMs.toInt())) }
                                    val chargeDelay = PressDelayMillis.coerceAtMost(longPressMs)
                                    delay(chargeDelay)
                                    val delegate = currentHaptics.delegate
                                    if (delegate.spec.effectiveProfile == MochiHapticProfile.Rich) {
                                        charging = true
                                        delegate.startLongPressCharge((longPressMs - chargeDelay).toInt().coerceAtLeast(120))
                                    }
                                }
                                // 按满时长才算长按；中途松手或滑动都算放弃（交给内容自己的点击 / 外面的滚动）
                                val cancelled = withTimeoutOrNull(longPressMs) {
                                    while (true) {
                                        val e = awaitPointerEvent(PointerEventPass.Initial)
                                        val c = e.changes.firstOrNull { it.id == down.id }
                                        val gone = c == null || !c.pressed || c.isConsumed
                                        if (gone || (c.position - down.position).getDistance() > slop) break
                                    }
                                }
                                shrink.cancel()
                                shrink = null
                                if (cancelled != null) {
                                    if (charging) {
                                        charging = false
                                        currentHaptics.cancel()
                                    }
                                    scope.launch { hold.animateTo(1f, MochiMotions.responseSpring(0.3f, 0.7f)) }
                                    completed = true
                                    return@awaitEachGesture
                                }
                                // 打开：浮层里的卡片从按住时缩小的大小接着弹回（不跳）
                                // 浮层要等首帧排好才接手（overlayReady），在那之前原位的卡片保持按住时的缩小，
                                // 不能先弹回 1 再被浮层里 0.95 的卡片换掉——那样卡片会抽两下
                                openedMenu = true
                                engine.callbacks.open(true)
                                scope.launch {
                                    engine.press.snapTo(hold.value)
                                    snapshotFlow { engine.overlayReady || !expanded }.first { it }
                                    hold.snapTo(1f)
                                    engine.press.animateTo(1f, MochiMotionTokens.PressRelease)
                                }
                                val origin = anchor.rect.topLeft
                                // 打开后这一下手势归菜单（和下拉菜单按住滑选同一套）：Initial 阶段就吃掉，内容收不到松手
                                while (true) {
                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                    for (ch in e.changes) ch.consume()
                                    val p = origin + c.position
                                    controller.touchOnScreen = p
                                    if (!moved && (c.position - down.position).getDistance() > slop) {
                                        moved = true
                                        controller.autoScroll = true
                                    }
                                    if (moved) controller.track(p)
                                    if (!c.pressed) break
                                }
                                completed = true
                            } finally {
                                shrink?.cancel()
                                if (!openedMenu && charging) {
                                    charging = false
                                    currentHaptics.cancel()
                                }
                                controller.autoScroll = false
                                controller.pointer = null
                                if (!openedMenu && !completed) {
                                    scope.launch { hold.animateTo(1f, MochiMotions.responseSpring(0.3f, 0.7f)) }
                                }
                                if (!completed) {
                                    controller.hover = -1
                                }
                            }
                            val h = controller.hover
                            if (moved && h >= 0) engine.callbacks.select(h) else controller.hover = -1
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) { content() }

    val trackAnchor = expanded || engine.overlayVisible
    SideEffect { anchor.tracking = trackAnchor }
    engine.Overlay(
        anchorOnScreen = { anchor.observed() },
        trigger = MochiTrigger.LongPress,
        items = items,
        selectedIndex = -1,
        motion = menuMotion,
        anchorShape = shape,
        anchorPadding = PaddingValues(0.dp),
        scrim = MochiDefaults.scrim(),
        matchAnchorWidth = false,
        allowSubmenuPanel = true,
        detach = true,
        blurBackdrop = blurBackdrop,
        previewCornerRadius = previewCornerRadius,
        onPreviewClick = onPreviewClick,
        preview = preview,
        accessory = accessory?.let { a -> { a { expanded = false } } },
        contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
    ) { content() }
}

/** 保持旧版 13 参数调用方的二进制兼容桥接 */
@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiContextMenu(
    items: List<MochiItem>,
    onItemClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MochiTheme.shapes.extraLarge,
    cornerRadius: Dp = 28.dp,
    colors: MochiDropdownColors = MochiDropdownDefaults.dropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    menuWidth: Dp = MochiDropdownDefaults.MenuWidth,
    accessory: (@Composable (close: () -> Unit) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    MochiContextMenu(
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        cornerRadius = cornerRadius,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = menuWidth,
        blurBackdrop = true,
        previewCornerRadius = 24.dp,
        onPreviewClick = null,
        preview = null,
        accessory = accessory,
        content = content,
    )
}

/** 按住时内容缩到多少 */
private const val HoldScale = 0.95f

/** 长按蓄力震动起振延迟：高于常规轻点按压时长（100–160ms），确保普通点击从不触发长按蓄力 */
private const val PressDelayMillis = 165L
