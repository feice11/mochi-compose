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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.Overlay
import ui.feice.mochi.basic.menu.rememberMochiEngine
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.stringResource

/**
 * 长按预览与操作菜单（对应 iOS `UIContextMenuInteraction`），与 [MochiDropdown] 共用同一套菜单引擎（[rememberMochiEngine]）。
 */
// 内容故意组合两次：原位一份、浮层里预览一份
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
    val moreActions = stringResource(MochiString.MoreActions)
    val view = LocalView.current
    val anchor = remember { AnchorTracker() }
    val anchorSizeProvider = remember(anchor) { { anchor.size } }
    val anchorObservedProvider = remember(anchor) { { anchor.observed() } }
    var expanded by remember { mutableStateOf(false) }
    var screenW by remember { mutableFloatStateOf(0f) }
    val alignEnd = screenW > 0f && anchor.observed().center.x > screenW / 2f
    val liquid = liquidMenu()
    val dark = MochiTheme.colorScheme.isDark
    val onSurface = MochiTheme.colorScheme.onSurface
    val style = remember(colors, behavior, physics, menuWidth, alignEnd, cornerRadius, liquid, dark, onSurface) {
        mochiStyle(
            colors.copy(buttonColor = Color.Transparent),
            behavior.copy(openMode = MochiOpenMode.Detach, align = if (alignEnd) MochiAlign.End else MochiAlign.Start),
            physics,
            menuWidth,
        ).copy(buttonCornerRadius = cornerRadius).let { if (liquid) it.liquid(cover = false, dark, onSurface) else it }
    }
    val menuMotion = liquidMotion(liquid, motion)
    val stage = preview != null || accessory != null
    val onExpandedChange = remember { { next: Boolean -> expanded = next } }
    val engine = rememberMochiEngine(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        style = style,
        motion = menuMotion,
        dismissDelayMillis = behavior.dismissDelayMillis,
        anchorSize = anchorSizeProvider,
        morph = !stage,
        keepAnchorInPlace = !stage,
        allowSubmenuPanel = true,
    )
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(1f) }
    val currentItems by rememberUpdatedState(items)
    val currentStage by rememberUpdatedState(stage)

    Box(
        modifier
            .onGloballyPositioned {
                anchor.update(it, view)
                val rw = view.rootView.width.toFloat()
                if (screenW != rw) screenW = rw
            }
            .graphicsLayer {
                alpha = if (engine.overlayReady && engine.commitTick == null) 0f else 1f
                scaleX = hold.value
                scaleY = hold.value
            }
            .semantics {
                if (enabled && items.isNotEmpty()) {
                    onLongClick(label = moreActions) {
                        if (enabled && currentItems.isNotEmpty()) engine.callbacks.open(true)
                        true
                    }
                }
            }
            .then(
                if (enabled && items.isNotEmpty()) {
                    Modifier.pointerInput(items.size) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (engine.callbacks.isExpanded()) return@awaitEachGesture
                            val slop = viewConfiguration.touchSlop
                            var shrink: Job? = scope.launch {
                                hold.animateTo(HoldScale, tween(viewConfiguration.longPressTimeoutMillis.toInt()))
                            }
                            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                    val c = e.changes.firstOrNull { it.id == down.id }
                                    val gone = c == null || !c.pressed || c.isConsumed
                                    if (gone || (c.position - down.position).getDistance() > slop) break
                                }
                            }
                            shrink?.cancel()
                            shrink = null
                            if (cancelled != null) {
                                scope.launch { hold.animateTo(1f, MochiMotions.responseSpring(0.3f, 0.7f)) }
                                return@awaitEachGesture
                            }
                            scope.launch {
                                engine.press.snapTo(hold.value)
                                if (currentStage) snapshotFlow { engine.overlayReady || !expanded }.first { it }
                                hold.snapTo(1f)
                                engine.press.animateTo(1f, MochiMotionTokens.PressRelease)
                            }
                            engine.callbacks.open(true)
                            val origin = anchor.rect.topLeft
                            val controller = engine.controller
                            var moved = false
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
                            val h = controller.hover
                            controller.autoScroll = false
                            controller.pointer = null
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
    val closeAction = remember { { expanded = false } }
    val wrappedAccessory: (@Composable () -> Unit)? = if (accessory != null) {
        remember(accessory) { { accessory(closeAction) } }
    } else {
        null
    }
    engine.Overlay(
        anchorOnScreen = anchorObservedProvider,
        trigger = MochiTrigger.LongPress,
        items = items,
        selectedIndex = -1,
        motion = menuMotion,
        anchorShape = shape,
        anchorPadding = PaddingValues(0.dp),
        scrim = MochiDefaults.scrim(),
        matchAnchorWidth = false,
        allowSubmenuPanel = true,
        detach = stage,
        blurBackdrop = blurBackdrop,
        previewCornerRadius = previewCornerRadius,
        onPreviewClick = onPreviewClick,
        preview = preview,
        accessory = wrappedAccessory,
        contentPadding = ContextMenuSubpanelPadding,
        anchorContent = { content() },
    )
}

private val ContextMenuSubpanelPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 10.dp)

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
