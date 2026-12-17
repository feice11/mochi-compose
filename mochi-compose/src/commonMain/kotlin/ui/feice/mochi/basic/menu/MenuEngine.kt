// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.basic.BarGroupHandle
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPressStyle
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.PageOrWindowMenuOverlay
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.gesture.MochiCallbacks
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.overlay.InWindowOverlay
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 融球菜单的「引擎」：开关动画（motion 的空间 / 显影两条弹簧）、按压放大和发光（按钮上、面板上两种大小）、
 * 按住滑选的指针状态、滑过选项轻震、选中后延迟关闭、返回键，以及浮层本身（[MochiOverlay]：
 * 融球 shader、果冻、橡皮筋、长列表滚动 / 自动滚动 / 滚动条、内容显影）。
 *
 * [MochiDropdown]、[MochiContextMenu]、带返回历史的返回按钮都用它，所以菜单在哪里出现都是同一套完整的手感，
 * 不会有哪里是「阉割版」。新的菜单入口也应该用它，而不是自己再画一个面板。
 */
@Stable
internal class MochiEngine(
    style: MochiStyle,
    val controller: MochiController,
    val progress: Animatable<Float, *>,
    val effects: Animatable<Float, *>,
    val press: Animatable<Float, *>,
    val glow: MochiGlowState,
    val callbacks: MochiCallbacks,
    val submenus: SubmenuStack,
    val tickHaptic: () -> Unit,
    val confirmHaptic: () -> Unit,
    val selectSubmenuLeaf: (MochiItem) -> Unit,
    elastic: Float,
    /** 照 FlClash 从按钮长出来、收回按钮（见 DropdownMorph）；false = 长按预览菜单的旧编排 */
    morph: Boolean = true,
) {
    /** 样式、弹性系数、开合模式改为可变状态，主题/配色变化时原地同步，不重建引擎导致打开中的菜单蒸发或死锁 */
    var style by mutableStateOf(style)
        internal set

    var elastic by mutableFloatStateOf(elastic)
        internal set

    var morph by mutableStateOf(morph)
        internal set

    /** 开始收起时的进度（morph：收起按它折算时间）；null = 在打开 */
    var closeFrom by mutableStateOf<Float?>(null)
        internal set

    /** 浮层在不在（关闭动画途中还在） */
    var overlayVisible by mutableStateOf(false)
        internal set

    /** 浮层已经就绪（首帧测量完成） */
    var overlayReady by mutableStateOf(false)
        internal set

    /** 浮层是否接管了原入口按钮的绘制（包裹模式或纯色融球模式为 true；玻璃非包裹模式下原按钮保持原地可见） */
    var overlayOwnsAnchor by mutableStateOf(false)
        internal set

    /** 当前关联的按钮组句柄：浮层在主组合关闭的同一 Snapshot 同步恢复 hidden = false，避免跨 ComposeView 延迟一帧闪没 */
    var activeGroup: BarGroupHandle? = null
        internal set

    internal fun hideOverlay() {
        activeGroup?.overlayVisible = null
        overlayVisible = false
        overlayReady = false
        overlayOwnsAnchor = false
    }

    /** 一级菜单展开后，浮层挂上它的坐标换算，用来按触发行弹出二级菜单 */
    var openRootSubmenu: ((index: Int, item: MochiItem) -> Unit)? = null
        internal set

    /** 每次展开递增会话号，防止旧的选中延迟关闭协程把重新打开的新菜单误关掉 */
    var openSession: Int = 0
        internal set

    /** 当前打开会话是否已触发过叶子项选中并正在等待延迟关闭，防止 150ms 内连点重复触发 */
    var closingScheduled: Boolean = false
        internal set

    /** 当前是否处于收起动画途中，供收起中途重新打开时清空残留子菜单栈 */
    var closing: Boolean = false
        internal set
}

/**
 * @param anchorSize 锚点（按钮 / 卡片）此刻的大小，按它算按钮上的光有多大
 * @param onTap 长按触发时的轻点动作；null = 轻点也打开菜单
 */
@Composable
internal fun rememberMochiEngine(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MochiItem>,
    onItemClick: (Int) -> Unit,
    style: MochiStyle,
    motion: MochiMotion,
    dismissDelayMillis: Long,
    anchorSize: () -> Size,
    onTap: (() -> Unit)? = null,
    morph: Boolean = true,
    allowSubmenuPanel: Boolean = false,
): MochiEngine {
    val progress = remember { Animatable(0f) }
    val effects = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    val controller = remember { MochiController() }
    val submenus = remember { SubmenuStack() }
    // 按压高光：光心追屏幕坐标的触点（按钮和浮层两处共享），颜色来自 colors.glowColor
    val glowSpec = remember(style.glowColor) { MochiGlowSpec(style.glowColor) }
    val glow = rememberMochiGlowState(glowSpec, pointer = { controller.touchOnScreen })
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(style.hapticProfile)
    val reduceMotion = mochiReduceMotion()

    val currentExpanded by rememberUpdatedState(expanded)
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentItems by rememberUpdatedState(items)
    val currentOnItemClick by rememberUpdatedState(onItemClick)
    val currentAllowPanel by rememberUpdatedState(allowSubmenuPanel)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentDismissDelay by rememberUpdatedState(dismissDelayMillis)
    val currentPressStyle by rememberUpdatedState(style.pressStyle)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentAnchorSize by rememberUpdatedState(anchorSize)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)

    controller.itemCount = items.size
    controller.itemHeightPx = with(density) { style.itemHeight.roundToPx().toFloat() }
    controller.dividerSpacePx = with(density) { MenuDividerSpace.roundToPx().toFloat() }
    controller.items = items
    controller.paddingPx = with(density) { style.panelPadding.toPx() }
    controller.contentReady = { effects.value > 0.3f || currentReduceMotion }
    controller.isItemEnabled = { i -> currentItems.getOrNull(i)?.itemEnabled != false }

    // 光的扩散范围跟着元素大小走（MochiGlowDefaults.radius）：按钮上按按钮算，面板里按面板算
    val anchorGlow = { MochiGlowDefaults.radius(currentAnchorSize(), density) }
    val panelGlowPx = { MochiGlowDefaults.radius(controller.panelOnScreen.size, density) }

    val engineHolder = remember { arrayOfNulls<MochiEngine>(1) }
    val tickHaptic = remember { { currentHaptics.tick() } }
    val confirmHaptic = remember { { currentHaptics.confirm() } }
    val selectSubmenuLeaf = remember {
        { item: MochiItem ->
            val eng = engineHolder[0]
            if (item.itemEnabled && eng?.closingScheduled != true) {
                eng?.closingScheduled = true
                val session = eng?.openSession ?: 0
                currentHaptics.confirm()
                item.onClick?.invoke()
                scope.launch {
                    if (!currentReduceMotion && currentDismissDelay > 0L) delay(currentDismissDelay)
                    if (engineHolder[0]?.openSession == session && currentExpanded) {
                        currentOnExpandedChange(false)
                    }
                }
            }
            Unit
        }
    }

    // 这些回调只读 State，所以被 pointerInput 长期持有也拿得到最新值
    val callbacks = remember {
        MochiCallbacks(
            isExpanded = { currentExpanded },
            open = { long ->
                if (long) currentHaptics.longPress() else currentHaptics.tapOpen()
                currentOnExpandedChange(true)
            },
            close = { currentOnExpandedChange(false) },
            select = { i ->
                val item = currentItems.getOrNull(i) ?: return@MochiCallbacks
                if (!item.itemEnabled) return@MochiCallbacks
                if (item.submenu != null || (currentAllowPanel && item.panel != null)) {
                    currentHaptics.tick()
                    controller.hover = -1
                    engineHolder[0]?.openRootSubmenu?.invoke(i, item)
                    return@MochiCallbacks
                }
                val eng = engineHolder[0]
                if (eng?.closingScheduled == true) return@MochiCallbacks
                eng?.closingScheduled = true
                val session = eng?.openSession ?: 0
                currentHaptics.confirm()
                item.onClick?.invoke()
                currentOnItemClick(i)
                scope.launch {
                    if (!currentReduceMotion && currentDismissDelay > 0L) delay(currentDismissDelay)
                    if (engineHolder[0]?.openSession == session && currentExpanded) {
                        currentOnExpandedChange(false)
                    }
                }
            },
            pressed = { down ->
                if (!down) glow.markReleased()
                scope.launch {
                    if (down) {
                        val grow = currentPressStyle == MochiPressStyle.Grow
                        launch { press.animateTo(if (grow) 1.06f else 0.94f, MochiMotionTokens.PressDown) }
                        if (grow) launch { glow.press(radius = anchorGlow()) }
                    } else {
                        launch { press.animateTo(1f, MochiMotionTokens.PressRelease) }
                        launch { glow.release() }
                    }
                }
            },
            panelPressed = { down ->
                if (!down) glow.markReleased()
                // 在面板里按：只发光，按钮不跟着变大
                scope.launch {
                    if (down && currentPressStyle == MochiPressStyle.Grow) {
                        glow.press(radius = panelGlowPx(), intensity = MochiGlowDefaults.SurfaceIntensity)
                    } else if (!down) {
                        glow.release()
                    }
                }
            },
            tap = if (onTap == null) {
                null
            } else {
                { currentOnTap?.invoke() }
            },
        )
    }
    val engine = remember(callbacks) {
        MochiEngine(
            style = style,
            controller = controller,
            progress = progress,
            effects = effects,
            press = press,
            glow = glow,
            callbacks = callbacks,
            submenus = submenus,
            tickHaptic = tickHaptic,
            confirmHaptic = confirmHaptic,
            selectSubmenuLeaf = selectSubmenuLeaf,
            elastic = if (reduceMotion) 0f else 1f,
            morph = morph,
        )
    }
    val nextElastic = if (reduceMotion) 0f else 1f
    SideEffect {
        engine.style = style
        engine.elastic = nextElastic
        engine.morph = morph
    }
    engineHolder[0] = engine

    val framePeriod = rememberFramePeriodNanos()
    LaunchedEffect(expanded, motion, reduceMotion) {
        if (expanded) {
            engine.openSession++
            engine.closingScheduled = false
            val closing = engine.closeFrom
            val fresh = !engine.overlayVisible
            val fromClosing = engine.closing || closing != null
            engine.closing = false
            if (fresh || fromClosing) {
                engine.submenus.clear()
                controller.hover = -1
            }
            if (reduceMotion) {
                engine.closeFrom = null
                engine.overlayVisible = true
                progress.snapTo(1f)
                effects.snapTo(1f)
                return@LaunchedEffect
            }
            // 收起途中又打开：从和此刻形状一样的打开时刻接着走（见 morphReopenProgress）
            if (engine.morph && closing != null && progress.value > 0f) {
                progress.snapTo(
                    morphReopenProgress(
                        closing,
                        progress.value,
                        cover = engine.style.openMode == MochiOpenMode.Cover,
                    ),
                )
            }
            engine.closeFrom = null
            if (fresh) {
                effects.snapTo(0f)
            }
            engine.overlayVisible = true
            // 新打开的浮层先等它组合、排版、画完（含富预览与附件尺寸测量就绪）再动，开头几帧不被吞掉且目标矩形不跳变
            if (fresh) {
                awaitFrameSettle(framePeriod)
                if (!engine.overlayReady) {
                    withTimeoutOrNull(80L) {
                        snapshotFlow { engine.overlayReady }.first { it }
                    }
                }
            }
            if (engine.morph) {
                // FlClash 的时钟：进度线性走 450ms，形状、内容都按时间从 DropdownMorph 算
                coroutineScope {
                    launch {
                        val ms = (MorphOpenSeconds * 1000f * (1f - progress.value)).toInt().coerceAtLeast(1)
                        progress.animateTo(1f, tween(ms, easing = LinearEasing))
                    }
                    launch { effects.animateTo(1f, tween(300, easing = LinearEasing)) }
                }
                return@LaunchedEffect
            }
            coroutineScope {
                launch { progress.animateTo(1f, motion.openSpatial) }
                launch {
                    // 内容跟进度走：形状展开到 contentAt 才开始显影
                    snapshotFlow { progress.value }.first { it >= motion.contentAt }
                    effects.animateTo(1f, motion.openEffects)
                }
            }
        } else if (engine.overlayVisible) {
            engine.closingScheduled = false
            engine.closing = true
            if (reduceMotion) {
                engine.closing = false
                engine.closeFrom = null
                controller.hover = -1
                controller.pointer = null
                glow.markReleased()
                effects.snapTo(0f)
                progress.snapTo(0f)
                engine.hideOverlay()
                engine.submenus.clear()
                return@LaunchedEffect
            }
            if (engine.morph) {
                engine.closeFrom = progress.value.coerceAtLeast(1e-3f)
                controller.hover = -1
                controller.pointer = null
                glow.markReleased()
                coroutineScope {
                    launch { effects.animateTo(0f, tween(100, easing = LinearEasing)) }
                    launch { progress.animateTo(0f, tween((MorphCloseSeconds * 1000f).toInt(), easing = LinearEasing)) }
                }
                engine.closing = false
                engine.hideOverlay()
                engine.submenus.clear()
                return@LaunchedEffect
            }
            coroutineScope {
                launch { effects.animateTo(0f, motion.closeEffects) }
                launch { progress.animateTo(0f, motion.closeSpatial) }
            }
            controller.hover = -1
            controller.pointer = null
            glow.markReleased()
            engine.closing = false
            engine.hideOverlay()
            engine.submenus.clear()
        }
    }

    // 光的大小跟着手指「当前所在的元素」走，而不是跟着手势从哪开始：
    // 从按钮按下、不松手滑进面板（或者包裹模式下按钮已经长成面板）时，光要从按钮那么大过渡到面板那一大片
    val cover = style.openMode == MochiOpenMode.Cover
    LaunchedEffect(controller, cover) {
        snapshotFlow {
            val p = controller.pointer
            val inPanel = p != null && controller.panelOnScreen.contains(p)
            glow.held && glow.intensity > 0.01f && (inPanel || (cover && progress.value > 0.15f))
        }.distinctUntilChanged().collectLatest { onPanel ->
            if (!onPanel || currentPressStyle != MochiPressStyle.Grow) return@collectLatest
            glow.grow(panelGlowPx(), MochiGlowDefaults.SurfaceIntensity)
        }
    }

    // 按住滑选时若手指提前滑到菜单或二级菜单项上并停住不动，当 ready 从 false 变为 true 时自动补算命中
    LaunchedEffect(controller, submenus) {
        snapshotFlow {
            val rootReady = controller.pointer != null && controller.isReady()
            val topSub = submenus.pages.lastOrNull { !it.exiting }
            val subReady = topSub != null && topSub.controller.pointer != null && topSub.controller.isReady()
            rootReady to (if (subReady) topSub else null)
        }.collect { (rootReady, readySub) ->
            if (rootReady) controller.retrackIfReady()
            readySub?.controller?.retrackIfReady()
        }
    }

    // 滑过新选项 → tick
    LaunchedEffect(controller) {
        snapshotFlow { controller.hover }.collect { if (it >= 0) currentHaptics.tick() }
    }

    // 浮层挂在同一窗口里，不抢焦点（抢焦点可能打断正在进行的按住手势），返回键先收起子菜单再关主菜单
    BackHandler(enabled = expanded) {
        if (!submenus.popTop()) currentOnExpandedChange(false)
    }
    return engine
}

/**
 * 菜单浮层。锚点是按钮时 [anchorContent] 是按钮的内容；锚点是长按预览的卡片时，
 * [anchorContent] 是卡片本身、[scrim] 给背景压暗、[matchAnchorWidth] = false（面板不跟卡片一样宽）。
 */
@Composable
internal fun MochiEngine.Overlay(
    anchorOnScreen: () -> Rect,
    trigger: MochiTrigger,
    items: List<MochiItem>,
    selectedIndex: Int,
    motion: MochiMotion,
    anchorShape: Shape,
    anchorPadding: PaddingValues,
    scrim: Color = Color.Transparent,
    matchAnchorWidth: Boolean = true,
    header: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    group: BarGroupHandle? = null,
    allowSubmenuPanel: Boolean = false,
    detach: Boolean = false,
    blurBackdrop: Boolean = false,
    previewCornerRadius: Dp = 24.dp,
    onPreviewClick: (() -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    accessory: (@Composable () -> Unit)? = null,
    anchorContent: @Composable RowScope.() -> Unit,
) {
    if (!overlayVisible) return
    SideEffect { activeGroup = group }
    val canUsePage = content == null && accessory == null && !detach && !blurBackdrop && preview == null
    if (!canUsePage) {
        val needsBackdrop = blurBackdrop || glassOn(GlassRole.Menu) || glassOn(GlassRole.Control)
        InWindowOverlay(
            leaving = { !callbacks.isExpanded() },
            needsBackdrop = needsBackdrop,
        ) {
            MochiOverlay(
                anchorOnScreen = anchorOnScreen,
                progress = progress,
                effects = { effects.value },
                press = { press.value },
                glow = glow,
                controller = controller,
                callbacks = callbacks,
                submenus = submenus,
                tickHaptic = tickHaptic,
                confirmHaptic = confirmHaptic,
                selectSubmenuLeaf = selectSubmenuLeaf,
                onAttachRootSubmenu = { openRootSubmenu = it },
                trigger = trigger,
                items = items,
                selectedIndex = selectedIndex,
                style = style,
                motion = motion,
                elastic = elastic,
                buttonShape = anchorShape,
                buttonPadding = anchorPadding,
                scrim = scrim,
                matchAnchorWidth = matchAnchorWidth,
                morph = if (morph) ({ closeFrom }) else null,
                onReady = { ownsAnchor ->
                    overlayOwnsAnchor = ownsAnchor
                    overlayReady = true
                },
                onDisposeOverlay = {
                    overlayReady = false
                    overlayOwnsAnchor = false
                },
                overlayVisible = { overlayVisible },
                header = header,
                content = content,
                contentPadding = contentPadding,
                group = group,
                allowSubmenuPanel = allowSubmenuPanel,
                detach = detach,
                blurBackdrop = blurBackdrop,
                previewCornerRadius = previewCornerRadius,
                onPreviewClick = onPreviewClick,
                preview = preview,
                accessory = accessory,
                interactive = true,
                buttonContent = anchorContent,
            )
        }
        return
    }
    PageOrWindowMenuOverlay(
        trigger,
        canUsePage = true,
        leaving = { !callbacks.isExpanded() },
    ) { interactive ->
        MochiOverlay(
            anchorOnScreen = anchorOnScreen,
            progress = progress,
            effects = { effects.value },
            press = { press.value },
            glow = glow,
            controller = controller,
            callbacks = callbacks,
            submenus = submenus,
            tickHaptic = tickHaptic,
            confirmHaptic = confirmHaptic,
            selectSubmenuLeaf = selectSubmenuLeaf,
            onAttachRootSubmenu = { openRootSubmenu = it },
            trigger = trigger,
            items = items,
            selectedIndex = selectedIndex,
            style = style,
            motion = motion,
            elastic = elastic,
            buttonShape = anchorShape,
            buttonPadding = anchorPadding,
            scrim = scrim,
            matchAnchorWidth = matchAnchorWidth,
            morph = if (morph) ({ closeFrom }) else null,
            onReady = { ownsAnchor ->
                overlayOwnsAnchor = ownsAnchor
                overlayReady = true
            },
            onDisposeOverlay = {
                overlayReady = false
                overlayOwnsAnchor = false
            },
            overlayVisible = { overlayVisible },
            header = header,
            content = content,
            contentPadding = contentPadding,
            group = group,
            allowSubmenuPanel = allowSubmenuPanel,
            detach = false,
            interactive = interactive,
            buttonContent = anchorContent,
        )
    }
}
