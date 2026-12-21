// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.Overlay
import ui.feice.mochi.basic.menu.rememberMochiEngine
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.overlayBackdropSource
import ui.feice.mochi.effect.glow.mochiGlow
import ui.feice.mochi.gesture.mochiButtonGesture
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.continuityFor
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.shape.mochiKeyboardActivation
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiHapticProfile
import ui.feice.mochi.utils.rememberMochiHaptics

/** 内部用的扁平参数表（各个公开参数合起来） */
@Immutable
internal data class MochiStyle(
    val buttonColor: Color,
    val onButtonColor: Color,
    val panelColor: Color,
    val onPanelColor: Color,
    val selectedColor: Color,
    val onSelectedColor: Color,
    val highlightColor: Color,
    val destructiveColor: Color,
    val shadowColor: Color,
    val glowColor: Color,
    val openMode: MochiOpenMode,
    val pressStyle: MochiPressStyle,
    val itemLayout: MochiItemLayout,
    val hapticProfile: MochiHapticProfile,
    val buttonCornerRadius: Dp,
    val panelCornerRadius: Dp,
    val g2Smoothing: Float,
    val fuseRadius: Dp,
    val gap: Dp,
    val gel: Float,
    val squash: Float,
    val rubberMax: Dp,
    val menuWidth: Dp,
    val itemHeight: Dp,
    val panelPadding: Dp,
    val align: MochiAlign,
    val screenMargin: Dp,
    /** 玻璃菜单：按 iOS 27 玻璃菜单排版（[LiquidMenu]） */
    val liquid: Boolean = false,
)

/**
 * 开了玻璃（主题有 [ui.feice.mochi.theme.MochiMaterials.menuGlass]，页面有背景录制）时菜单换成 iOS 27 玻璃菜单的样子
 */
internal fun MochiStyle.liquid(cover: Boolean, dark: Boolean, defaultContent: Color): MochiStyle = copy(
    liquid = true,
    onPanelColor = if (onPanelColor == defaultContent) MochiGlassContent.label(dark) else onPanelColor,
    openMode = if (cover) MochiOpenMode.Cover else openMode,
    fuseRadius = 0.dp,
    panelCornerRadius = LiquidMenu.CornerRadius,
    panelPadding = LiquidMenu.Inset,
    itemHeight = LiquidMenu.ItemHeight,
    menuWidth = if (menuWidth in DefaultMenuWidths) LiquidMenu.Width else menuWidth,
)

/**
 * 玻璃菜单没指定动画（用的主题默认）时换成 iOS 27 菜单的原生弹簧。
 */
@Composable
internal fun liquidMotion(liquid: Boolean, motion: MochiMotion): MochiMotion = if (liquid && motion == MochiTheme.motionScheme.menu) {
    MochiMotions.Ios27Menu
} else {
    motion
}

/** 按钮组里的一格按下时图标的不透明度 */
private const val GroupItemPressedAlpha = 0.23f

/** 菜单这会儿是不是玻璃菜单：主题有菜单玻璃，窗口里有页面录制可取样 */
@Composable
internal fun liquidMenu(): Boolean = glassOn(GlassRole.Menu) && overlayBackdropSource() != null

internal object LiquidMenu {
    /** menuCornerRadius */
    val CornerRadius = 32.dp

    /** 列表上下留白（sectionInsets 上下 10），也是高亮块左右的缩进 */
    val Inset = 10.dp

    /** 最小行高 = itemTopToFirstBaseline 27 + itemLastBaselineToBottom 15 */
    val ItemHeight = 42.dp

    /** 文字离行左右边（menuItemInternalPadding 左右 28） */
    val Padding = 28.dp

    /** 有选中项（单选）的菜单左边多留一列给对勾（leadingIndentationWidth） */
    val SelectionIndent = 15.dp

    /** 对勾中心 = 左边距 / 2 + 它（leadingDecorationViewOffset） */
    val CheckOffset = 6.dp

    /** 图标在文字前面 */
    val ImageBox = 40.dp
    val ImageOffset = (-8).dp
    val ImageGap = 4.dp

    /** defaultMenuWidth */
    val Width = 250.dp
}

internal fun mochiStyle(c: MochiDropdownColors, b: MochiDropdownBehavior, p: MochiDropdownPhysics, menuWidth: Dp) = MochiStyle(
    buttonColor = opaqueButtonColor(c.buttonColor, c.panelColor),
    onButtonColor = c.buttonContentColor,
    panelColor = c.panelColor,
    onPanelColor = c.panelContentColor,
    selectedColor = c.selectedColor,
    onSelectedColor = c.selectedContentColor,
    highlightColor = c.highlightColor,
    destructiveColor = c.destructiveColor,
    shadowColor = c.shadowColor,
    glowColor = c.glowColor,
    openMode = b.openMode,
    pressStyle = b.pressStyle,
    itemLayout = b.itemLayout,
    hapticProfile = b.hapticProfile,
    buttonCornerRadius = MochiDropdownDefaults.ButtonCornerRadius,
    panelCornerRadius = MochiDropdownDefaults.PanelCornerRadius,
    g2Smoothing = p.g2Smoothing,
    fuseRadius = p.fuseRadius,
    gap = MochiDropdownDefaults.Gap,
    gel = p.gel,
    squash = p.squash,
    rubberMax = p.rubberMax,
    menuWidth = menuWidth,
    itemHeight = MochiDropdownDefaults.ItemHeight,
    panelPadding = MochiDropdownDefaults.PanelPadding,
    align = b.align,
    screenMargin = MochiDropdownDefaults.ScreenMargin,
)

/**
 * 从按钮里「长」出来的融球选择菜单。
 */
@Composable
public fun MochiDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiDropdownColors = MochiDropdownDefaults.dropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    menuWidth: Dp = MochiDropdownDefaults.MenuWidth,
    buttonPadding: PaddingValues = MochiDropdownDefaults.ButtonPadding,
    buttonMinWidth: Dp = 0.dp,
    buttonMinHeight: Dp = MochiDropdownDefaults.ButtonMinHeight,
    buttonCornerRadius: Dp = MochiDropdownDefaults.ButtonCornerRadius,
    onClick: (() -> Unit)? = null,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    DropdownCore(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = menuWidth,
        buttonPadding = buttonPadding,
        buttonMinWidth = buttonMinWidth,
        buttonMinHeight = buttonMinHeight,
        onClick = onClick,
        modifier = modifier,
        buttonCornerRadius = buttonCornerRadius,
        buttonContent = buttonContent,
    )
}

/**
 * 下拉菜单、弹出层按钮（[MochiPopoverButton]）、从按钮弹出的操作确认（[MochiConfirmationDialogBox]）共用的实现。
 */
@Composable
internal fun DropdownCore(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    enabled: Boolean,
    selectedIndex: Int,
    colors: MochiDropdownColors,
    behavior: MochiDropdownBehavior,
    physics: MochiDropdownPhysics,
    motion: MochiMotion,
    menuWidth: Dp,
    buttonPadding: PaddingValues,
    buttonMinWidth: Dp,
    buttonMinHeight: Dp,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    header: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    panelCornerRadius: Dp? = null,
    group: BarGroupHandle? = null,
    buttonCornerRadius: Dp = MochiDropdownDefaults.ButtonCornerRadius,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    val liquid = content == null && glassOn(GlassRole.Menu) && menuBackdropSource(behavior.trigger) != null
    val dark = MochiTheme.colorScheme.isDark
    val onSurface = MochiTheme.colorScheme.onSurface
    val buttonGroup = LocalMochiButtonGroup.current
    val groupRowHeight = LocalButtonGroupRowHeight.current
    val ambientBarGroup = LocalBarGroup.current
    val keepAnchorInPlace = buttonGroup != null || (group == null && ambientBarGroup != null)
    val style =
        remember(colors, behavior, physics, menuWidth, panelCornerRadius, liquid, dark, onSurface, buttonCornerRadius, keepAnchorInPlace) {
            val effectiveBehavior = if (keepAnchorInPlace) {
                behavior.copy(openMode = MochiOpenMode.Detach, liquidCover = false)
            } else {
                behavior
            }
            mochiStyle(colors, effectiveBehavior, physics, menuWidth).copy(buttonCornerRadius = buttonCornerRadius).let {
                if (panelCornerRadius != null) {
                    it.copy(panelCornerRadius = panelCornerRadius)
                } else {
                    it
                }
            }.let {
                if (liquid) {
                    it.liquid(
                        cover = !keepAnchorInPlace && (effectiveBehavior.liquidCover || effectiveBehavior.openMode == MochiOpenMode.Cover),
                        dark = dark,
                        defaultContent = onSurface,
                    )
                } else {
                    it
                }
            }
        }
    val menuMotion = liquidMotion(liquid, motion)
    val trigger = behavior.trigger
    val view = LocalView.current
    val anchor = remember { AnchorTracker() }
    val anchorSizeProvider = remember(anchor) { { anchor.size } }
    val anchorTopLeftProvider = remember(anchor) { { anchor.rect.topLeft } }
    val anchorObservedProvider = remember(anchor) { { anchor.observed() } }
    val engine = rememberMochiEngine(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        style = style,
        motion = menuMotion,
        dismissDelayMillis = behavior.dismissDelayMillis,
        anchorSize = anchorSizeProvider,
        onTap = onClick,
        keepAnchorInPlace = keepAnchorInPlace,
    )
    val controller = engine.controller
    val callbacks = engine.callbacks
    val glow = engine.glow
    val press = engine.press
    val currentExpanded by rememberUpdatedState(expanded)
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentOnClick by rememberUpdatedState(onClick)
    val haptics = rememberMochiHaptics(style.hapticProfile)
    val currentHaptics by rememberUpdatedState(haptics)
    LaunchedEffect(enabled) {
        if (!enabled && currentExpanded) currentOnExpandedChange(false)
    }
    if (group != null) {
        val capturingGroup = expanded || engine.overlayVisible
        if (capturingGroup) {
            DisposableEffect(group) {
                group.capturingCount++
                onDispose { group.capturingCount-- }
            }
        }
    }

    val buttonShape: Shape = remember(style.buttonCornerRadius, style.g2Smoothing) {
        ContinuousRoundedRectangle(style.buttonCornerRadius, continuityFor(style.g2Smoothing))
    }

    val buttonGlass = if (group == null) LocalBarControlGlass.current else null
    val flex = if (buttonGlass != null) {
        remember {
            ButtonVisual().apply {
                flex = true
                lift = false
            }
        }.also { it.unit = LocalDensity.current.density }
    } else {
        null
    }
    val barFlex = if (group == null) LocalBarFlex.current else null
    if (barFlex != null) {
        barFlex.visual = flex
        barFlex.extraScale = remember(engine, press) { { if (engine.overlayReady && !engine.anchorShown) 1f else press.value } }
    }
    val flexScope = rememberCoroutineScope()
    val previewOnly = LocalMochiPreviewOnly.current
    Box(
        modifier = modifier
            .mochiFocusRing(buttonShape)
            .onGloballyPositioned { anchor.update(it, view) }
            .then(
                if (enabled && flex != null) {
                    Modifier.onPlaced { flex.coords = it }.glassFlexGesture(flex, flexScope)
                } else {
                    Modifier
                },
            )
            .then(if (enabled) Modifier.mochiButtonGesture(trigger, controller, anchorTopLeftProvider, callbacks) else Modifier)
            .mochiKeyboardActivation(enabled = enabled && !previewOnly) {
                val c = currentOnClick
                if (c != null) {
                    currentHaptics.tapOpen()
                    c()
                } else {
                    if (!currentExpanded) currentHaptics.tapOpen()
                    currentOnExpandedChange(!currentExpanded)
                }
            }
            .semantics {
                role = Role.Button
                if (enabled) {
                    onClick {
                        val c = currentOnClick
                        if (c != null) {
                            currentHaptics.tapOpen()
                            c()
                        } else {
                            if (!currentExpanded) currentHaptics.tapOpen()
                            currentOnExpandedChange(!currentExpanded)
                        }
                        true
                    }
                    if (currentOnClick != null) {
                        onLongClick {
                            currentHaptics.longPress()
                            currentOnExpandedChange(true)
                            true
                        }
                    }
                } else {
                    disabled()
                }
            }
            .graphicsLayer {
                if (engine.overlayReady && group == null && !engine.anchorShown) {
                    alpha = 0f
                    return@graphicsLayer
                }
                alpha = if (!enabled) {
                    0.38f
                } else if (group != null && glow.held) {
                    GroupItemPressedAlpha
                } else {
                    1f
                }
                val s = if (group != null) 1f else press.value
                val activeFlex = if (flex != null && (!engine.overlayReady || engine.anchorShown)) flex else null
                scaleX = s * (activeFlex?.flexX ?: 1f)
                scaleY = s * (activeFlex?.flexY ?: 1f)
                translationX = activeFlex?.shift?.x ?: 0f
                translationY = activeFlex?.shift?.y ?: 0f
            }
            .drawWithCache {
                val outline = buttonShape.createOutline(size, layoutDirection, this)
                onDrawBehind { if (buttonGlass == null) drawOutline(outline, style.buttonColor) }
            }
            .then(
                if (group == null && buttonGlass == null) {
                    Modifier.mochiGlow(glow, buttonShape, origin = anchorTopLeftProvider)
                } else {
                    Modifier
                },
            )
            .sizeIn(minWidth = buttonMinWidth, minHeight = buttonMinHeight)
            .then(if (groupRowHeight != null) GroupMinHeightElement(groupRowHeight) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (buttonGlass != null) GlassSurface(buttonGlass, null, null, Modifier.matchParentSize())
        val resolvedButtonPad = if (buttonPadding === MochiDropdownDefaults.ButtonPadding) {
            DropdownElasticButtonPadding
        } else {
            Modifier.padding(buttonPadding)
        }
        CompositionLocalProvider(
            LocalContentColor provides style.onButtonColor,
            LocalBarControlGlass provides null,
            LocalMochiButtonGroup provides null,
            LocalButtonGroupRowHeight provides null,
            LocalMochiSingleLineButtonText provides true,
        ) {
            MochiButtonContentRow(
                modifier = resolvedButtonPad,
                horizontalSpacing = 0.dp,
                centerContent = true,
                content = buttonContent,
            )
        }
        val trackAnchor = expanded || engine.overlayVisible
        SideEffect { anchor.tracking = trackAnchor }
        CompositionLocalProvider(
            LocalMochiButtonGroup provides null,
            LocalButtonGroupRowHeight provides null,
        ) {
            engine.Overlay(
                anchorOnScreen = anchorObservedProvider,
                trigger = trigger,
                items = items,
                selectedIndex = selectedIndex,
                motion = menuMotion,
                anchorShape = buttonShape,
                anchorPadding = buttonPadding,
                header = header,
                content = content,
                contentPadding = contentPadding,
                group = group,
                keepAnchorWhenApart = content == null && group == null,
                anchorContent = buttonContent,
            )
        }
    }
}

/** 圆形图标按钮版（⋯、+ 这类），默认包裹模式、右对齐 */
@Composable
public fun MochiIconDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiDropdownColors = MochiDropdownDefaults.iconDropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.iconBehavior(),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    menuWidth: Dp = MochiDropdownDefaults.IconMenuWidth,
    size: Dp = MochiDropdownDefaults.IconButtonSize,
    onClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    MochiDropdown(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = menuWidth,
        buttonPadding = PaddingValues(0.dp),
        buttonMinWidth = size,
        buttonMinHeight = size,
        onClick = onClick,
    ) { icon() }
}

/** 半透明的按钮色合成到 [under] 上变成不透明色；不透明和完全透明的原样返回 */
internal fun opaqueButtonColor(color: Color, under: Color): Color =
    if (color.alpha > 0f && color.alpha < 1f) color.compositeOver(under.copy(alpha = 1f)) else color

/** 没改过的默认菜单宽度：液态菜单换成自己的宽度 */
private val DefaultMenuWidths = setOf(MochiDropdownDefaults.MenuWidth, MochiDropdownDefaults.IconMenuWidth)
