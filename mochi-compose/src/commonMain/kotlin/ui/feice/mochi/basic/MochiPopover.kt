// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.basic.menu.AlwaysFreezeBackdrop
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.MenuShadowCache
import ui.feice.mochi.basic.menu.MochiPx
import ui.feice.mochi.basic.menu.PanelClipShapeCache
import ui.feice.mochi.basic.menu.PanelGlass
import ui.feice.mochi.basic.menu.computeFrame
import ui.feice.mochi.basic.menu.round
import ui.feice.mochi.basic.menu.unionWith
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.overlay.InWindowOverlay
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.horizontalSafeInsets
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.rememberSafeNavigationBarBottomPx
import ui.feice.mochi.utils.rememberSafeStatusBarTopPx
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.windowOriginOnScreen

/** 弹出层的颜色 */
@Immutable
public data class MochiPopoverColors(
    /** 面板 */
    val panel: Color,
    /** 面板里的默认文字颜色 */
    val content: Color,
    /** 锚点的底色 */
    val anchor: Color,
    val shadow: Color,
)

/** 弹出层的默认值 */
public object MochiPopoverDefaults {
    /** 默认宽度（屏幕放不下时自动收窄） */
    public val Width: Dp = 300.dp

    /** 面板圆角（iOS 26 弹出层比菜单更圆） */
    public val CornerRadius: Dp = 26.dp

    /** 内容内边距；内容里的圆角元素按 圆角 − 内边距 做同心 */
    public val ContentPadding: Dp = 16.dp

    /** 小尖角的高度 */
    public val ArrowHeight: Dp = 8.dp

    /** 小尖角底边的半宽 */
    public val ArrowHalfWidth: Dp = 10.dp

    /** 设置弹出层面板、内容和锚点的配色。 */
    @Composable
    public fun colors(
        panel: Color = MochiTheme.colorScheme.surfaceContainerHigh,
        content: Color = MochiTheme.colorScheme.onSurface,
        anchor: Color = Color.Unspecified,
        shadow: Color = MochiTheme.colorScheme.shadow,
    ): MochiPopoverColors = remember(panel, content, anchor, shadow) { MochiPopoverColors(panel, content, anchor, shadow) }
}

/**
 * 从按钮弹出的弹出层（iOS 的 popover）：按钮和面板是同一个组件，和 [MochiDropdown] 共用同一套实现。
 */
@Composable
public fun MochiPopoverButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    popover: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    width: Dp = MochiPopoverDefaults.Width,
    contentPadding: PaddingValues = PaddingValues(MochiPopoverDefaults.ContentPadding),
    colors: MochiDropdownColors = MochiDropdownDefaults.dropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    buttonPadding: PaddingValues = MochiDropdownDefaults.ButtonPadding,
    buttonMinHeight: Dp = MochiDropdownDefaults.ButtonMinHeight,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    DropdownCore(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = persistentListOf(),
        onItemClick = {},
        modifier = modifier,
        enabled = enabled,
        selectedIndex = -1,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = width,
        buttonPadding = buttonPadding,
        buttonMinWidth = 0.dp,
        buttonMinHeight = buttonMinHeight,
        onClick = null,
        content = popover,
        contentPadding = contentPadding,
        panelCornerRadius = MochiPopoverDefaults.CornerRadius,
        buttonContent = buttonContent,
    )
}

/**
 * 锚在任意内容上的弹出层。
 */
@Composable
public fun MochiPopoverBox(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    popover: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = MochiPopoverDefaults.Width,
    align: MochiAlign = MochiAlign.Center,
    cover: Boolean = false,
    arrow: Boolean = false,
    anchorCornerRadius: Dp = MochiDropdownDefaults.ButtonCornerRadius,
    contentPadding: PaddingValues = PaddingValues(MochiPopoverDefaults.ContentPadding),
    colors: MochiPopoverColors = MochiPopoverDefaults.colors(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    anchor: @Composable () -> Unit,
) {
    val view = LocalView.current
    val anchorTracker = remember { AnchorTracker() }
    val anchorObservedProvider = remember(anchorTracker) { { anchorTracker.observed() } }
    val progress = remember { Animatable(0f) }
    val effects = remember { Animatable(0f) }
    val effectsProvider = remember(effects) { { effects.value } }
    var visible by remember { mutableStateOf(false) }
    var measured by remember { mutableStateOf(false) }
    val reduceMotion = mochiReduceMotion()
    val dismiss by rememberUpdatedState { onExpandedChange(false) }
    val currentExpanded by rememberUpdatedState(expanded)

    Box(
        modifier.onGloballyPositioned {
            anchorTracker.update(it, view)
        },
    ) {
        anchor()
    }

    val framePeriod = rememberFramePeriodNanos()
    LaunchedEffect(expanded, motion, reduceMotion) {
        if (expanded) {
            val fresh = !visible
            visible = true
            snapshotFlow { measured }.first { it }
            if (reduceMotion) {
                progress.snapTo(1f)
                effects.snapTo(1f)
                return@LaunchedEffect
            }
            if (fresh) awaitFrameSettle(framePeriod)
            coroutineScope {
                launch { progress.animateTo(1f, motion.openSpatial) }
                launch {
                    snapshotFlow { progress.value }.first { it >= motion.contentAt }
                    effects.animateTo(1f, motion.openEffects)
                }
            }
        } else if (visible) {
            if (reduceMotion) {
                effects.snapTo(0f)
                progress.snapTo(0f)
                visible = false
                measured = false
                return@LaunchedEffect
            }
            coroutineScope {
                launch { effects.animateTo(0f, motion.closeEffects) }
                launch { progress.animateTo(0f, motion.closeSpatial) }
            }
            visible = false
            measured = false
        }
    }
    BackHandler(enabled = expanded) { dismiss() }

    val trackAnchor = expanded || visible
    SideEffect { anchorTracker.tracking = trackAnchor }

    if (visible) {
        val baseColors = MochiDropdownDefaults.dropdownColors(
            buttonColor = if (colors.anchor.isSpecified) colors.anchor else colors.panel,
            panelColor = colors.panel,
            panelContentColor = colors.content,
            shadowColor = colors.shadow,
        )
        val style = remember(baseColors, cover, align, width, anchorCornerRadius) {
            mochiStyle(
                baseColors,
                MochiDropdownDefaults.behavior(openMode = if (cover) MochiOpenMode.Cover else MochiOpenMode.Detach, align = align),
                MochiDropdownDefaults.physics(),
                width,
            ).copy(panelCornerRadius = MochiPopoverDefaults.CornerRadius, buttonCornerRadius = anchorCornerRadius)
        }
        val needsBackdrop = glassOn(GlassRole.Menu) || glassOn(GlassRole.Control)
        val leaving = remember { { !currentExpanded } }
        val onDismiss = remember { { dismiss() } }
        val onMeasure = remember { { if (!measured) measured = true } }
        InWindowOverlay(leaving = leaving, needsBackdrop = needsBackdrop) {
            PopoverOverlay(
                anchorOnScreen = anchorObservedProvider,
                progress = progress,
                effects = effectsProvider,
                style = style,
                colors = colors,
                width = width,
                cover = cover,
                arrow = arrow,
                elastic = if (reduceMotion) 0f else 1f,
                contentPadding = contentPadding,
                onDismiss = onDismiss,
                onMeasure = onMeasure,
                content = popover,
            )
        }
    }
}

private class SingleBlobMetaballCache {
    private var lastPanel: Rect = Rect.Zero
    private var lastRadius: Float = -1f
    private var cached: MochiMetaballFrame? = null

    fun get(panel: Rect, radius: Float): MochiMetaballFrame {
        val prev = cached
        if (prev != null && panel == lastPanel && radius == lastRadius) return prev
        lastPanel = panel
        lastRadius = radius
        val blob = MochiBlob(panel, radius)
        return MochiMetaballFrame(blob, blob, 0f).also { cached = it }
    }
}

@Composable
private fun PopoverOverlay(
    anchorOnScreen: () -> Rect,
    progress: Animatable<Float, *>,
    effects: () -> Float,
    style: MochiStyle,
    colors: MochiPopoverColors,
    width: Dp,
    cover: Boolean,
    arrow: Boolean,
    elastic: Float,
    contentPadding: PaddingValues,
    onDismiss: () -> Unit,
    onMeasure: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val px = remember(style, density) { MochiPx(style, density) }
    val renderer = rememberMochiMetaballRenderer()
    var origin by remember { mutableStateOf<Offset?>(null) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    var contentHeight by remember { mutableFloatStateOf(0f) }
    val metaColors = remember(style) {
        MochiMetaballColors(style.buttonColor, style.panelColor, style.shadowColor)
    }
    val panelIsDark = remember(colors.panel) { colors.panel.luminance() < 0.5f }
    val singleBlob = !cover && !colors.anchor.isSpecified
    val singleBlobCache = remember { SingleBlobMetaballCache() }
    val shadowCache = remember { MenuShadowCache() }
    val arrowPath = remember { Path() }
    val clipShapeCache = remember { PanelClipShapeCache() }
    val arrowHalfPx = with(density) { MochiPopoverDefaults.ArrowHalfWidth.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .windowInsetsPadding(horizontalSafeInsets())
            .onGloballyPositioned {
                val nextOrigin = it.positionInWindow() + view.windowOriginOnScreen()
                val nextSize = it.size.toSize()
                if (origin != nextOrigin) origin = nextOrigin
                if (containerSize != nextSize) containerSize = nextSize
            },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val o = origin ?: return@Box
        if (containerSize == Size.Zero) return@Box
        val anchor = anchorOnScreen().translate(-o)
        val safeTop = rememberSafeStatusBarTopPx().toFloat()
        val safeBottom = max(rememberSafeNavigationBarBottomPx(), WindowInsets.safeDrawing.getBottom(density)).toFloat()
        val arrowH = if (arrow && !cover) with(density) { MochiPopoverDefaults.ArrowHeight.toPx() } else 0f
        val placement = popoverPlacement(
            anchor = anchor,
            container = containerSize,
            width = with(density) { width.toPx() },
            contentHeight = contentHeight,
            gap = px.gap + arrowH,
            margin = px.margin,
            safeTop = safeTop,
            safeBottom = safeBottom,
            cover = cover,
            align = style.align,
            rtl = rtl,
            minHeight = px.itemHeight,
        )
        val target = placement.rect
        val upward = placement.upward
        val frameState = remember(anchor, target, upward, px, cover, elastic) {
            derivedStateOf {
                computeFrame(
                    p = progress.value,
                    velocity = progress.velocity,
                    button = anchor,
                    target = target,
                    upward = upward,
                    px = px,
                    pressScale = 1f,
                    pull = Offset.Zero,
                    cover = cover,
                    elastic = elastic,
                )
            }
        }
        val frame = remember(frameState) { { frameState.value } }
        val shadows = MochiTheme.shadows

        val glass = rememberGlassFill(GlassRole.Menu)
        if (glass != null) PopoverGlassMotion(progress)
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer { if (singleBlob) alpha = smoothstep(0f, 0.3f, progress.value) }
                .drawBehind {
                    val v = progress.value
                    val gAlpha = if (glass != null) smoothstep(0f, 0.6f, v) else 0f
                    if (glass != null && gAlpha >= 0.999f) return@drawBehind
                    val f = frame()
                    val cl = v.coerceIn(0f, 1f)
                    val shadowVis = smoothstep(0f, 0.35f, v) * (1f - gAlpha)
                    val shadow = shadowCache.resolve(shadows.rest, shadows.floating, cl, this, panelIsDark, shadowVis)
                    val mf = if (singleBlob) {
                        singleBlobCache.get(f.panel, f.panelRadius)
                    } else {
                        f.metaball
                    }
                    val drawColors = if (gAlpha > 0f) {
                        val fade = 1f - gAlpha
                        MochiMetaballColors(
                            if (singleBlob) metaColors.a.copy(alpha = metaColors.a.alpha * fade) else metaColors.a,
                            metaColors.b.copy(alpha = metaColors.b.alpha * fade),
                            metaColors.shadow,
                        )
                    } else {
                        metaColors
                    }
                    drawMochiMetaball(renderer, mf, drawColors, shadow, style.g2Smoothing)
                    if (arrowH > 0f && glass == null) {
                        val a = smoothstep(0.55f, 1f, cl)
                        if (a > 0f) {
                            val x = popoverArrowX(anchor, f.panel, f.panelRadius, arrowHalfPx)
                            val baseY = if (upward) f.panel.bottom - 0.5f else f.panel.top + 0.5f
                            val tipY = if (upward) baseY + arrowH else baseY - arrowH
                            arrowPath.reset()
                            arrowPath.moveTo(x - arrowHalfPx, baseY)
                            arrowPath.lineTo(x - arrowHalfPx * 0.22f, lerpY(baseY, tipY, 0.85f))
                            arrowPath.quadraticTo(x, tipY, x + arrowHalfPx * 0.22f, lerpY(baseY, tipY, 0.85f))
                            arrowPath.lineTo(x + arrowHalfPx, baseY)
                            arrowPath.close()
                            drawPath(arrowPath, colors.panel, alpha = a)
                        }
                    }
                },
        )

        val pivot = TransformOrigin(0.5f, if (upward) 1f else 0f)
        if (glass != null) {
            val sweep = remember(anchor, target) {
                anchor.unionWith(target).inflate(0.12f * max(target.width, target.height))
            }
            with(density) {
                Box(
                    Modifier
                        .absoluteOffset { target.topLeft.round() }
                        .size(target.width.toDp(), target.height.coerceAtLeast(1f).toDp()),
                ) {
                    PanelGlass(
                        glass,
                        target,
                        frame,
                        style.panelCornerRadius,
                        sweep = { sweep },
                        freezeBackdrop = AlwaysFreezeBackdrop,
                    ) {
                        smoothstep(0f, 0.6f, progress.value)
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val f = frame()
                    val moving = progress.isRunning || progress.value < 0.995f
                    clip = true
                    shape = clipShapeCache.get(
                        f.panel,
                        f.panelRadius,
                        style.g2Smoothing,
                        fast = moving,
                    )
                },
            contentAlignment = AbsoluteAlignment.TopLeft,
        ) {
            with(density) {
                Box(
                    Modifier
                        .absoluteOffset { target.topLeft.round() }
                        .size(target.width.toDp(), target.height.coerceAtLeast(1f).toDp())
                        .pointerInput(Unit) { detectTapGestures { } }
                        .graphicsLayer {
                            val f = frame()
                            val ev = effects().coerceIn(0f, 1f)
                            val moving = progress.isRunning || progress.value < 0.999f || ev < 0.999f
                            alpha = ev
                            val s = 0.94f + 0.06f * ev
                            compositingStrategy = when {
                                ev <= 0.0005f -> CompositingStrategy.Auto
                                moving || abs(s - 1f) > 0.002f -> CompositingStrategy.Offscreen
                                else -> nestedLayerAlphaStrategy
                            }
                            scaleX = s
                            scaleY = s
                            transformOrigin = pivot
                            translationX = f.panel.center.x - target.center.x
                            translationY = f.panel.center.y - target.center.y
                        },
                ) {
                    CompositionLocalProvider(LocalContentColor provides colors.content) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .onSizeChanged {
                                    val h = it.height.toFloat()
                                    if (contentHeight != h) contentHeight = h
                                    onMeasure()
                                }
                                .padding(contentPadding),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

private fun lerpY(a: Float, b: Float, t: Float): Float = a + (b - a) * t

@Composable
private fun PopoverGlassMotion(progress: Animatable<Float, *>) {
    val active by remember(progress) {
        derivedStateOf { progress.value < 0.995f || progress.isRunning }
    }
    GlassMotionWhile(active)
}
