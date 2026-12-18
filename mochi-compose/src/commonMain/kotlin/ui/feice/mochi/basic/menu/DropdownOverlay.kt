// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerInputEventHandler
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.BarGroupHandle
import ui.feice.mochi.basic.DropdownElasticButtonPadding
import ui.feice.mochi.basic.LocalBarControlGlass
import ui.feice.mochi.basic.LocalMochiSingleLineButtonText
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiButtonContentRow
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.opaqueButtonColor
import ui.feice.mochi.basic.popoverPlacement
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.elastic.rememberMochiRubberBandState
import ui.feice.mochi.effect.elastic.rubberStretched
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.ScrollFadeAmount
import ui.feice.mochi.effect.mask.mochiFadeMask
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.gesture.MochiCallbacks
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.gesture.mochiButtonGesture
import ui.feice.mochi.shape.G2RectClipShape
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.horizontalSafeInsets
import ui.feice.mochi.theme.lerp
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberSafeNavigationBarBottomPx
import ui.feice.mochi.utils.rememberSafeStatusBarTopPx
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.stringResource
import ui.feice.mochi.utils.windowOriginOnScreen

private fun Modifier.menuPointerInput(interactive: Boolean, vararg keys: Any?, block: PointerInputEventHandler): Modifier =
    if (interactive) pointerInput(*keys, block = block) else this

// ───────────────────────── 浮层 ─────────────────────────

@Composable
internal fun MochiOverlay(
    anchorOnScreen: () -> Rect,
    progress: Animatable<Float, *>,
    effects: () -> Float,
    press: () -> Float,
    glow: MochiGlowState,
    controller: MochiController,
    callbacks: MochiCallbacks,
    submenus: SubmenuStack,
    tickHaptic: () -> Unit,
    selectSubmenuLeaf: (MochiItem) -> Unit,
    onAttachRootSubmenu: (((Int, MochiItem) -> Unit)?) -> Unit,
    trigger: MochiTrigger,
    items: List<MochiItem>,
    selectedIndex: Int,
    style: MochiStyle,
    motion: MochiMotion,
    elastic: Float,
    buttonShape: Shape,
    buttonPadding: PaddingValues,
    scrim: Color,
    matchAnchorWidth: Boolean,
    onReady: (ownsAnchor: Boolean) -> Unit,
    onDisposeOverlay: () -> Unit = {},
    overlayVisible: () -> Boolean = { true },
    /** 照 FlClash 开合（见 DropdownMorph）：给出开始收起时的进度，null = 在打开；整个参数为 null 用旧编排 */
    morph: (() -> Float?)? = null,
    header: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    group: BarGroupHandle? = null,
    allowSubmenuPanel: Boolean = false,
    /** 分离式开合（长按预览）：托盘从卡片边上长出来，卡片原地不动、不缩成水滴，见 [detachSeed] */
    detach: Boolean = false,
    confirmHaptic: () -> Unit = {},
    blurBackdrop: Boolean = false,
    previewCornerRadius: Dp = 24.dp,
    onPreviewClick: (() -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    /** 长按预览卡片另一侧的附件（iOS Telegram 气泡上方的表情回应条），见 [AccessoryLayer] */
    accessory: (@Composable () -> Unit)? = null,
    interactive: Boolean = true,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    val view = LocalView.current
    val headerMeasurer = rememberTextMeasurer()
    val headerStyle = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center)
    var contentHeight by remember { mutableFloatStateOf(0f) }
    var contentMeasured by remember { mutableStateOf(false) }
    var lastPanelHeight by remember { mutableFloatStateOf(0f) }
    val reduceMotion = mochiReduceMotion()
    val density = LocalDensity.current
    val px = remember(style, density) { MochiPx(style, density) }
    val renderer = rememberMochiMetaballRenderer()
    var origin by remember { mutableStateOf<Offset?>(null) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    val cover = style.openMode == MochiOpenMode.Cover
    val metaballColors = remember(style) { MochiMetaballColors(style.buttonColor, style.panelColor, style.shadowColor) }
    val scope = rememberCoroutineScope()
    val scroller = remember(controller, density) { DropdownScroller(controller, scope, density) }
    DisposableEffect(scroller) {
        onDispose { scroller.stop(hold = false) }
    }
    val barAlpha = rememberMenuScrollbarAlpha(controller)

    // 从按钮按住滑选时，手指贴近面板上下沿就自动滚（越深越快）；手指要先进过面板，刚从按钮滑出来不算
    LaunchedEffect(controller, px, scroller) {
        snapshotFlow { controller.autoScroll && controller.pointer != null && controller.maxScroll > 0f }.collectLatest { on ->
            if (!on) return@collectLatest
            var entered = false
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (last == 0L) 0f else (now - last) / 1e9f
                last = now
                val p = controller.pointer ?: continue
                if (controller.hover >= 0) entered = true
                if (!entered || controller.maxScroll <= 0f) continue
                val r = controller.panelOnScreen
                val zone = px.itemHeight
                val top = r.top + px.panelPadding + zone
                val bottom = r.bottom - px.panelPadding - zone
                val depth = when {
                    p.y < top -> -((top - p.y) / zone).coerceAtMost(2.5f)
                    p.y > bottom -> ((p.y - bottom) / zone).coerceAtMost(2.5f)
                    else -> 0f
                }
                if (depth == 0f || p.x < r.left - zone || p.x > r.right + zone) continue
                scroller.scrollByClamped(depth * abs(depth) * zone * AutoScrollSpeed * dt)
                controller.track(p)
            }
        }
    }

    // 橡皮筋：手指在面板外时，面板被拉过去（往按钮方向拉得少一点）
    val rubber = rememberMochiRubberBandState(
        pointer = { controller.pointer },
        bounds = { controller.panelOnScreen },
        maxPull = style.rubberMax,
        adjust = { towardButtonResist(it, controller.upward) },
    )

    val closeTopLevel: () -> Unit = {
        if (!submenus.popTop()) callbacks.close()
    }
    val rootActive = interactive && !submenus.hasActive
    val backToParentLabel = stringResource(MochiString.BackToParentMenu)
    val closeMenuLabel = stringResource(MochiString.CloseMenu)
    val menuPaneTitle = stringResource(MochiString.Menu)

    val contextMorphTickState = remember(morph, reduceMotion) {
        derivedStateOf {
            if (morph != null) {
                computeContextMenuMorphTick(
                    progressValue = progress.value,
                    closeFrom = morph.invoke(),
                    reduceMotion = reduceMotion,
                )
            } else {
                val sp = progress.value
                val set = sp.coerceIn(0f, 1f)
                val rev = effects().coerceIn(0f, 1f)
                ContextMenuMorphTick(
                    openSeconds = set * MorphOpenSeconds,
                    spatial = sp,
                    settled = set,
                    reveal = rev,
                    closing = progress.targetValue <= 0f,
                )
            }
        }
    }
    val contextMorphTick = { contextMorphTickState.value }
    // 遮罩覆盖整个宿主，菜单和子菜单在左右安全区内共用坐标原点。
    ContextMenuBackdropVeil(
        enabled = detach && blurBackdrop,
        scrim = scrim,
        tick = contextMorphTick,
    )
    Box(
        Modifier
            .fillMaxSize()
            .menuPointerInput(interactive, submenus) { detectTapGestures { closeTopLevel() } }
            .then(
                if (interactive) {
                    Modifier.semantics {
                        contentDescription = if (submenus.hasActive) backToParentLabel else closeMenuLabel
                        onClick {
                            closeTopLevel()
                            true
                        }
                    }
                } else {
                    Modifier.semantics { hideFromAccessibility() }
                },
            )
            .windowInsetsPadding(horizontalSafeInsets())
            .onGloballyPositioned {
                origin = it.positionInWindow() + view.windowOriginOnScreen()
                containerSize = it.size.toSize()
            },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val o = origin ?: return@Box
        if (containerSize == Size.Zero) return@Box
        val button = anchorOnScreen().translate(-o)
        val safeTop = rememberSafeStatusBarTopPx().toFloat()
        val safeBottom = max(rememberSafeNavigationBarBottomPx(), WindowInsets.safeDrawing.getBottom(density)).toFloat()
        // 主题有菜单玻璃（menuGlass）且浮层底下有页面录制时，面板画成玻璃
        val glass = rememberGlassFill(GlassRole.Menu)
        // iOS 的玻璃菜单（style.liquid）：从按钮开始就是玻璃，跟着当前面板实时变形，开合途中玻璃里有透镜
        val liquidGlass = glass != null && style.liquid
        // 菜单从玻璃按钮组里弹出来：整个组直接变形成菜单（组藏起来，面板从组的胶囊长出来，收起时缩回组的胶囊），
        // 组里的图标（连同弹菜单的那一格）画在面板上，开头淡出、收起最后淡回。不画成两块：单独从那一格长出来时组还留在原地，像分开的两块玻璃
        // 纯色的组（group.color）也一样：融球从组的胶囊长出面板，按钮那一端用组的底色
        val mergeGroup = if (liquidGlass || group?.color != null) group else null
        // 按钮本身已经是玻璃（按钮组、栏里的玻璃下拉按钮）：浮层从头到尾都是玻璃，开头、结尾不先画成按钮的纯色
        // 按钮组看组自己是不是纯色（group.color）；不能再看 LocalBarControlGlass：顶栏外层会提供它，
        // 纯色按钮组被当成玻璃，开合时组的纯色胶囊不画（只剩图标），也走不到纯色按钮的 grow
        val glassButton = liquidGlass && (if (group != null) group.color == null else LocalBarControlGlass.current != null)
        val anchor = mergeGroup?.rect?.translate(-o) ?: button
        val maxPanelWidth = (containerSize.width - px.margin * 2f).coerceAtLeast(1f)
        val panelWidth = min(if (matchAnchorWidth) max(px.menuWidth, anchor.width) else px.menuWidth, maxPanelWidth)
        val measuredHeader = remember(header, content != null, headerStyle, panelWidth, px.panelPadding, density) {
            if (header == null || content != null) {
                0f
            } else {
                val hp = with(density) { HeaderPadding.toPx() }
                val layout = headerMeasurer.measure(
                    header,
                    headerStyle,
                    constraints = Constraints(maxWidth = (panelWidth - px.panelPadding * 2f - hp * 2f).roundToInt().coerceAtLeast(1)),
                )
                layout.size.height + with(density) { (HeaderTop + HeaderBottom).toPx() }
            }
        }
        // 操作确认的长说明单独滚动，至少给列表留一行。
        val maxPanelHeight = containerSize.height - safeTop - safeBottom - 2f * px.margin
        val headerPx = min(measuredHeader, (maxPanelHeight - px.itemHeight - 2f * px.panelPadding).coerceAtLeast(0f))
        val headerScrolls = headerPx < measuredHeader
        val itemsContentHeight = items.itemsContentHeightPx(px.itemHeight, px.dividerSpace)
        var accessorySize by remember { mutableStateOf(Size.Zero) }
        var accessoryMeasured by remember { mutableStateOf(false) }
        var previewSize by remember { mutableStateOf(Size.Zero) }
        var previewMeasured by remember { mutableStateOf(false) }
        val accGapPx = with(density) { ContextMenuAccessoryGap.toPx() }
        val menuGapPx = with(density) { ContextMenuPanelGap.toPx() }
        val previewRadiusPx = with(density) { previewCornerRadius.toPx() }
        val wantedMenuHeight = itemsContentHeight + px.panelPadding * 2f + headerPx
        val minMenuHeight = min(
            wantedMenuHeight,
            3.5f * px.itemHeight + px.panelPadding * 2f + headerPx,
        ).coerceAtLeast(px.itemHeight + px.panelPadding * 2f + headerPx)
        val maxPreviewSize = if (detach && preview != null) {
            computePreviewMaxSize(
                container = containerSize,
                safeTop = safeTop,
                safeBottom = safeBottom,
                margin = px.margin,
                accessoryHeight = if (accessory != null) accessorySize.height else 0f,
                accessoryGap = accGapPx,
                menuGap = menuGapPx,
                wantedMenuHeight = wantedMenuHeight,
                minMenuHeight = minMenuHeight,
            )
        } else {
            Size.Zero
        }
        val contextStagePlacement = if (detach) {
            val effAcc = if (accessory != null) accessorySize else Size.Zero
            if (preview != null) {
                computeRichPreviewPlacement(
                    anchor = anchor,
                    previewSize = previewSize,
                    container = containerSize,
                    menuWidth = panelWidth,
                    wantedMenuHeight = wantedMenuHeight,
                    minMenuHeight = minMenuHeight,
                    accessorySize = effAcc,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    margin = px.margin,
                    accessoryGap = accGapPx,
                    menuGap = menuGapPx,
                    align = style.align,
                )
            } else {
                computeLiftedCardPlacement(
                    anchor = anchor,
                    container = containerSize,
                    menuWidth = panelWidth,
                    wantedMenuHeight = wantedMenuHeight,
                    minMenuHeight = minMenuHeight,
                    accessorySize = effAcc,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    margin = px.margin,
                    accessoryGap = accGapPx,
                    menuGap = menuGapPx,
                    align = style.align,
                )
            }
        } else {
            null
        }
        val start = contextStagePlacement?.cardTarget ?: anchor
        val (target, upward) = if (contextStagePlacement != null) {
            contextStagePlacement.menuTarget to contextStagePlacement.menuUpward
        } else if (content != null) {
            popoverPlacement(
                button,
                containerSize,
                panelWidth,
                if (contentHeight > 0f) contentHeight else lastPanelHeight,
                gap = if (cover) 0f else px.gap,
                margin = px.margin,
                safeTop = safeTop,
                safeBottom = safeBottom,
                cover = cover,
                align = style.align,
                minHeight = px.itemHeight,
            ).let { it.rect to it.upward }
        } else {
            computeTarget(
                button = anchor,
                container = containerSize,
                itemCount = items.size,
                mode = style.openMode,
                px = px,
                matchAnchorWidth = matchAnchorWidth,
                safeTop = safeTop,
                safeBottom = safeBottom,
                headerPx = headerPx,
                dividerCount = items.totalDividers(),
            )
        }
        val pivot = TransformOrigin(
            pivotFractionX = if (style.align == MochiAlign.End) {
                1f
            } else if (style.align == MochiAlign.Center) {
                0.5f
            } else {
                0f
            },
            pivotFractionY = if (upward) 1f else 0f,
        )
        val viewport = target.height - px.panelPadding * 2f - headerPx
        // 长菜单也保留完整玻璃；可滚动与面板高度只影响内容布局，不改变材质。
        val morphOn = morph != null
        // 纯色按钮（或纯色按钮组）弹玻璃菜单：玻璃面板从按钮自己的矩形、圆角长出来，不走水滴（见 DropdownMorph 的 grow）
        // grow（纯放大）暂不启用：纯色按钮照样走水滴开合（保留原动画），只修接手处的跳变
        val grow = false
        val anchorRadius = if (mergeGroup != null) {
            min(anchor.width, anchor.height) / 2f
        } else {
            min(px.buttonRadius, min(anchor.width, anchor.height) / 2f)
        }
        val distortContent = liquidGlass && !morphOn && glass.material.style != ui.feice.mochi.theme.MochiGlassStyle.Frosted
        val currentAttachRootSubmenu by rememberUpdatedState(onAttachRootSubmenu)
        val currentOnDisposeOverlay by rememberUpdatedState(onDisposeOverlay)
        SideEffect {
            lastPanelHeight = target.height
            controller.panelOnScreen = target.translate(o)
            controller.itemCount = items.size
            controller.itemHeightPx = px.itemHeight
            controller.dividerSpacePx = px.dividerSpace
            controller.items = items
            controller.paddingPx = px.panelPadding
            controller.headerPx = headerPx
            controller.upward = upward
            controller.maxScroll = max(0f, itemsContentHeight - viewport)
            scroller.viewport = viewport
            currentAttachRootSubmenu { index, item ->
                val rowRect = submenuSourceRowRect(target, index, px, headerPx, controller.scroll, items = items)
                submenus.open(0, index, item, target, rowRect, allowSubmenuPanel)
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                currentAttachRootSubmenu(null)
                currentOnDisposeOverlay()
            }
        }
        // 打开时把选中项滚到视口中间
        LaunchedEffect(scroller, items) {
            scroller.stop()
            val initialScroll = if (selectedIndex >= 0) {
                items.itemTopPx(selectedIndex, px.itemHeight, px.dividerSpace) - (viewport - px.itemHeight) / 2f
            } else {
                0f
            }
            scroller.snapTo(initialScroll)
        }
        var backdropFrozen by remember { mutableStateOf(false) }
        val currentOnReady by rememberUpdatedState(onReady)
        // 按 0.3.0：非包裹选择列表 / 按钮弹出层同样由入口胶囊本身缩成水滴、融进面板（纯色与液态玻璃一致），
        // 不再保留入口原位、另从边上长出面板的分离写法
        val separated = false
        // 按 0.3.0：浮层就绪后一律接管绘制入口（按钮组由组自己藏，分离式预览卡片不接管）
        val ownsAnchor = !detach && mergeGroup == null
        val stageReady = (content == null || contentMeasured) &&
            ((!detach) || ((preview == null || previewMeasured) && (accessory == null || accessoryMeasured)))
        SideEffect {
            if (stageReady) currentOnReady(ownsAnchor)
        }
        LaunchedEffect(stageReady) {
            if (!stageReady) return@LaunchedEffect
            currentOnReady(ownsAnchor)
            withFrameNanos {}
            withFrameNanos {}
            backdropFrozen = true
        }

        // iOS 玻璃菜单开合时的透镜和 kick（见 MenuLens；仅旧非 morph 玻璃菜单使用，morphOn 时不分配 5 个空 Animatable）
        val lens = remember(liquidGlass, morphOn) { if (liquidGlass && !morphOn) MenuLens() else null }
        val clipShapeCache = remember { PanelClipShapeCache() }
        val contentBlurCache = remember { BlurEffectCache() }
        val glyphBlurCache = remember { BlurEffectCache() }
        val groupBlurCache = remember { BlurEffectCache() }
        // FlClash 开合：按线性进度折算成时间，算托盘、水滴和内容（见 DropdownMorph）
        val dens = density.density
        val morphState = remember(
            anchor,
            contextStagePlacement,
            target,
            px,
            morph,
            dens,
            grow,
            anchorRadius,
            mergeGroup,
            cover,
            detach,
            separated,
            reduceMotion,
        ) {
            derivedStateOf {
                val clock = morph ?: return@derivedStateOf null
                val v = progress.value
                if (reduceMotion) {
                    val c = v.coerceIn(0f, 1f)
                    return@derivedStateOf MorphFrame(
                        platter = target,
                        radius = px.panelRadius,
                        droplet = contextStagePlacement?.cardTarget ?: anchor,
                        blend = 0f,
                        settled = c,
                        reveal = c,
                        blur = 0f,
                        contentScale = 1f,
                        glyphAlpha = if (detach || separated) 1f else 1f - c,
                        glyphBlur = 0f,
                        absorbed = 1f - c,
                    )
                }
                val from = clock()
                // 真按钮按下时放大（press，Grow 档到 1.06）、玻璃组按下时 flex 放大挪动，之后才被浮层接手：
                // 水滴从放大后的样子开始，不然接手那一帧先缩回原大小（尺寸、圆角一跳，玻璃组还会叠成两层）。松手后回弹，水滴跟着平滑回到原大小
                val liveAnchor = if (mergeGroup == null) anchor.scaledAround(press()) else mergeGroup.visual(anchor)
                if (grow) {
                    return@derivedStateOf if (from == null) {
                        growOpen(v.coerceIn(0f, 1f) * MorphOpenSeconds, liveAnchor, anchorRadius, target, px.panelRadius)
                    } else {
                        val t = (1f - v / from).coerceIn(0f, 1f) * MorphCloseSeconds
                        growClose(
                            t,
                            if (from >= 1f) null else from * MorphOpenSeconds,
                            liveAnchor,
                            anchorRadius,
                            target,
                            px.panelRadius,
                        )
                    }
                }
                val seedCard = contextStagePlacement?.cardTarget ?: liveAnchor
                val seedFrom = if (detach) detachSeed(seedCard, target, dens) else liveAnchor
                val keepGlyph = detach || separated
                // 托盘顶边钳制只给分离式预览用；按钮开合保持 0.3.0 原轨迹
                val minPlatterTop = if (detach) safeTop + px.margin else Float.NEGATIVE_INFINITY
                if (from == null) {
                    morphOpen(
                        v.coerceIn(0f, 1f) * MorphOpenSeconds,
                        seedFrom,
                        target,
                        px.panelRadius,
                        dens,
                        detach = keepGlyph,
                        minTop = minPlatterTop,
                    )
                } else {
                    val t = (1f - v / from).coerceIn(0f, 1f) * MorphCloseSeconds
                    morphClose(
                        t,
                        if (from >= 1f) null else from * MorphOpenSeconds,
                        seedFrom,
                        target,
                        px.panelRadius,
                        dens,
                        detach = keepGlyph,
                        minTop = minPlatterTop,
                        cover = cover,
                    )
                }
            }
        }
        val morphFrame = { morphState.value }
        val contextStageFrameState = if (contextStagePlacement != null) {
            remember(anchor, anchorRadius, contextStagePlacement, previewRadiusPx, preview != null, contextMorphTickState) {
                derivedStateOf {
                    val tick = contextMorphTickState.value
                    interpolateContextMenuStage(
                        anchor = anchor,
                        anchorRadiusPx = anchorRadius,
                        placement = contextStagePlacement,
                        previewRadiusPx = previewRadiusPx,
                        progress = tick.settled,
                        hasRichPreview = preview != null,
                        pressScale = press(),
                        spatialProgress = tick.spatial,
                    )
                }
            }
        } else {
            null
        }
        val targetFrame = remember(target, px) { DropdownFrame(target, px.panelRadius, target, px.panelRadius, 0f, 1f, 1f, 0f) }
        val firstChildRetreat = { (submenus.pages.firstOrNull()?.currentSettled() ?: 0f).coerceIn(0f, 1f) }
        // 一帧的几何只算一次：shader、克隆按钮、裁剪、内容四处都要读，用 derivedStateOf 缓存
        val hasSolidSeparated = separated && glass == null
        val frameState = remember(
            start,
            anchor,
            anchorRadius,
            target,
            upward,
            pivot,
            px,
            cover,
            elastic,
            morph,
            submenus,
            separated,
            hasSolidSeparated,
            reduceMotion,
        ) {
            derivedStateOf {
                val childSettled = firstChildRetreat()
                val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * childSettled
                fun applyRetreat(panel: Rect, radius: Float): Pair<Rect, Float> {
                    if (retreatScale == 1f) return panel to radius
                    val pivotPoint = Offset(
                        panel.left + panel.width * pivot.pivotFractionX,
                        panel.top + panel.height * pivot.pivotFractionY,
                    )
                    return panel.scaledAround(pivotPoint, retreatScale) to (radius * retreatScale)
                }
                morphState.value?.let { m ->
                    val k = m.settled * elastic
                    val stretched = m.platter.rubberStretched(Offset(rubber.pull.x * k, rubber.pull.y * k))
                    val (panel, radius) = applyRetreat(stretched, m.radius)
                    if (separated) {
                        val currentPress = press()
                        val liveAnchor = anchor.scaledAround(currentPress)
                        val neck = if (hasSolidSeparated) {
                            val openingNeck = smoothstep(0.02f, 0.18f, m.settled) *
                                (1f - smoothstep(0.52f, 0.88f, m.settled)) *
                                (1f - m.absorbed)
                            val nearNeck = proximityFuse(liveAnchor, panel, px.gap) *
                                smoothstep(0.82f, 1f, m.settled) *
                                (1f - m.absorbed)
                            val rawNeck = px.fuse * max(openingNeck, nearNeck) * elastic
                            containedBlend(rawNeck, panel, radius, liveAnchor)
                        } else {
                            0f
                        }
                        return@derivedStateOf DropdownFrame(
                            liveAnchor,
                            anchorRadius * currentPress,
                            panel,
                            radius,
                            neck,
                            m.settled,
                            currentPress,
                            0f,
                        )
                    }
                    // 水滴的圆角跟着按钮自己的圆角按比例缩（胶囊按钮还是胶囊）：开头和真按钮同形，不在接手那一帧突然变圆
                    val pill = min(m.droplet.width, m.droplet.height) / 2f
                    val shrink = m.droplet.width / anchor.width.coerceAtLeast(1f)
                    val corner = if (grow) {
                        anchorRadius
                    } else if (mergeGroup != null || detach) {
                        pill
                    } else {
                        min(pill, px.buttonRadius * shrink)
                    }
                    return@derivedStateOf DropdownFrame(m.droplet, corner, panel, radius, m.blend, 1f, 1f, 0f)
                }
                val f = computeFrame(
                    p = progress.value, velocity = progress.velocity,
                    button = start, target = target, upward = upward, px = px,
                    pressScale = if (mergeGroup !=
                        null
                    ) {
                        1f
                    } else {
                        press()
                    },
                    pull = rubber.pull, cover = cover, elastic = elastic, liquid = style.liquid,
                )
                // 按钮组菜单收起时不踢（iOS 录屏里收起没有往外踢的那一下）
                val dy = lens?.kickOffset(density, anchor, target) ?: 0f
                val shifted = if (dy == 0f) f else f.panelShifted(0f, dy, cover)
                if (retreatScale == 1f) {
                    shifted
                } else {
                    val (panel, radius) = applyRetreat(shifted.panel, shifted.panelRadius)
                    DropdownFrame(
                        if (cover) panel else shifted.button,
                        if (cover) radius else shifted.buttonRadius,
                        panel,
                        radius,
                        shifted.fuse,
                        shifted.blend,
                        shifted.scale,
                        shifted.cover,
                    )
                }
            }
        }
        val frame = { frameState.value }
        val shadows = MochiTheme.shadows

        // 玻璃菜单开合途中（从首帧回稳到动画停稳）保持运动档画玻璃，隔离在独立叶组合里避免重组整个 MochiOverlay
        if (glass != null) MenuGlassMotion(progress, submenus)
        if (lens != null) {
            LaunchedEffect(progress, lens, distortContent) {
                snapshotFlow { progress.targetValue >= 1f }.dropWhile { !it }.collectLatest { open ->
                    lens.run(open, distortContent = distortContent)
                }
            }
        }
        // 菜单从玻璃按钮组里脱出来：浮层接手画整个组，组和面板画成一块玻璃（光滑并集，见 MenuLens），
        // 组里的内容（连同弹菜单的那一格）画在玻璃上面；组自己藏起来。组的位置跟着来源的 kick 走。
        if (mergeGroup != null) {
            SideEffect { mergeGroup.overlayVisible = overlayVisible }
            DisposableEffect(mergeGroup, overlayVisible) {
                mergeGroup.overlayVisible = overlayVisible
                onDispose { if (mergeGroup.overlayVisible === overlayVisible) mergeGroup.overlayVisible = null }
            }
        }

        if (contextStagePlacement != null && contextStageFrameState != null) {
            ContextMenuPreviewShadow(
                stageFrame = { contextStageFrameState.value },
                style = style,
                hasRichPreview = preview != null,
            )
        }

        // 1) shader 层：按钮 + 面板 + 融球 + 阴影 + 发光
        val panelGlassAlpha = {
            overlayPanelGlassAlpha(
                hasGlass = glass != null,
                liquidGlass = liquidGlass,
                glassButton = glassButton,
                grow = grow,
                morph = morphFrame(),
                progress = progress.value,
                separated = separated,
                closeFrom = morph?.invoke(),
            )
        }
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawBehind {
                    val m = morphFrame()
                    val gAlpha = panelGlassAlpha()
                    val f = frame()
                    if (
                        shouldSkipSolidMetaballUnderGlass(
                            hasGlass = glass != null,
                            liquidGlass = liquidGlass,
                            glassButton = glassButton,
                            grow = grow,
                            cover = cover,
                            frameCover = f.cover,
                            hasGroup = group != null,
                            glowIntensity = glow.intensity,
                            buttonColorAlpha = (mergeGroup?.color ?: style.buttonColor).alpha,
                            morph = m,
                            glassAlpha = gAlpha,
                            separated = separated,
                        )
                    ) {
                        return@drawBehind
                    }
                    val cl = progress.value.coerceIn(0f, 1f)
                    // 两层阴影，面板越大越深越软（官方说法：大尺寸的玻璃投更深更柔的影子）；
                    // 只跟着展开出现：按住入口时没有，收起回到入口前淡光，入口本身永远不带影子
                    val vis = if (m != null) (m.settled * (1f - m.absorbed)).coerceIn(0f, 1f) else smoothstep(0f, 0.35f, progress.value)
                    val dark = style.panelColor.luminance() < 0.5f
                    // 玻璃菜单与带玻璃弹出层的底层纯色阴影按 (1 - gAlpha) 平滑退场，杜绝硬切跳变与双层阴影
                    val shadowVis = solidShadowVisibilityUnderGlass(
                        hasGlass = glass != null,
                        liquidGlass = liquidGlass,
                        glassButton = glassButton,
                        baseVisibility = vis,
                        glassAlpha = gAlpha,
                    )
                    val shadow = lerp(shadows.rest, shadows.floating, cl).resolve(this, dark, shadowVis)
                    // 先画阴影 + 融球颈，再用 Kyant 连续曲率 Path 画本体（形状抗锯齿），
                    // 本体颜色也由 shader 算：按钮色 → 面板色的渐变融色和按压发光都在里面
                    // 玻璃菜单 / 玻璃弹出层：面板的纯色跟着玻璃淡入连续淡掉，收起最后一段按钮的颜色回来
                    val base = mergeGroup?.color?.let {
                        metaballColors.copy(a = opaqueButtonColor(it, style.panelColor))
                    } ?: metaballColors
                    val colors = if (m != null) {
                        if (separated) {
                            if (glass != null) {
                                // 玻璃弹出层（!liquidGlass）的非包裹模式：原按钮在页面层，这里仅绘制面板在玻璃淡入前的微弱衬底
                                val fade = ((1f - gAlpha) * smoothstep(0f, 0.25f, m.settled) * (1f - m.absorbed)).coerceIn(0f, 1f)
                                val faded = base.b.copy(alpha = base.b.alpha * fade)
                                base.copy(a = faded, b = faded)
                            } else {
                                // 纯色非包裹选择列表 / 弹出层：入口按钮始终保持原色，面板自按钮色平滑融变至面板色，收起末尾在按钮内干净淡去
                                val panelCol = androidx.compose.ui.graphics.lerp(base.a, base.b, m.settled)
                                base.copy(a = base.a, b = panelCol.copy(alpha = panelCol.alpha * (1f - m.absorbed)))
                            }
                        } else if (liquidGlass) {
                            // 恢复 0.3.0 原位包裹与按钮组液态玻璃交接融色：整块水滴+托盘融球按 (1 - settled) 染上按钮底色，
                            // 关闭回收 160~240ms 期间玻璃水滴逐渐变蓝并与入口胶囊融为一体（SinglePassMetaballShader 单遍直绘，零 saveLayer）
                            val c = if (glassButton || grow) {
                                base.a.copy(alpha = 0f)
                            } else {
                                base.a.copy(alpha = base.a.alpha * (1f - m.settled))
                            }
                            base.copy(a = c, b = c)
                        } else if (glass != null) {
                            val c = androidx.compose.ui.graphics.lerp(base.a, base.b, m.settled)
                            val faded = c.copy(alpha = c.alpha * (1f - gAlpha))
                            base.copy(a = faded, b = faded)
                        } else {
                            // FlClash：一整块从按钮色过渡到面板色
                            val c = androidx.compose.ui.graphics.lerp(base.a, base.b, m.settled)
                            base.copy(a = c, b = c)
                        }
                    } else if (glass != null) {
                        val b = base.b
                        base.copy(b = b.copy(alpha = b.alpha * (1f - gAlpha)))
                    } else {
                        base
                    }
                    val drawFrame = when {
                        m != null && separated && glass != null -> MochiMetaballFrame(
                            a = f.metaball.b,
                            b = f.metaball.b,
                            fuse = 0f,
                            blend = 1f,
                            merge = 0f,
                        )

                        else -> f.metaball
                    }
                    // 从按钮组里脱出来时按压的光交给组的玻璃，这里不画
                    drawMochiMetaball(
                        renderer,
                        drawFrame,
                        colors,
                        shadow,
                        style.g2Smoothing,
                        if (group != null) null else glow,
                        glowOrigin = o,
                    )
                },
        )

        // 开合会扫过的范围：按钮和展开后的面板，再留出橡皮筋和过冲（长边的 1/10，FlClash 同样的余量）
        val sweepStart = contextStagePlacement?.cardTarget ?: start
        val sweep = remember(sweepStart, target, px) {
            val m = px.rubberMax + 0.1f * max(target.width, target.height)
            sweepStart.unionWith(target).inflate(m)
        }
        if (liquidGlass) {
            LiquidPanelGlass(
                glass,
                frame,
                style.panelCornerRadius,
                // 玻璃按钮：水滴（按钮本身）一直并进玻璃。不能按融合半径 > 0 才并：半径从 0 长起 / 收起最后归 0 的那几帧
                // 按钮的形状会整个消失，只剩托盘那条细胶囊（按下和收起末尾按钮组胶囊闪没）。半径 0 时 shader 用硬并集
                if (morphOn && glassButton) ({ frame().button }) else null,
                { frame().fuse },
                { sweep },
                // 玻璃按钮由小胶囊连续插值短边与厚度到菜单厚磨砂，零首帧跳变；
                // 金字塔采样外扩与层级通过 holdRecipeSide 首帧锁定目标菜单短边，开合全程零重建金字塔。
                recipeSide = if (morphOn && glassButton) {
                    {
                        val s = morphFrame()?.settled ?: 1f
                        lerp(min(anchor.width, anchor.height), min(target.width, target.height), s)
                    }
                } else if (morphOn) {
                    { min(target.width, target.height) }
                } else {
                    null
                },
                holdRecipeSide = { min(target.width, target.height) },
                recipeThick = if (morphOn && glassButton) ({ morphFrame()?.settled ?: 1f }) else null,
                shadowScale = { morphFrame()?.settled ?: 1f },
                freezeBackdrop = { backdropFrozen },
                alpha = panelGlassAlpha,
            )
        }
        if (grow) {
            // 纯色盖层：和面板同形（开头就是按钮的矩形和圆角），面板长到 GrowSolidOut 时淡完；收起最后一段淡回
            val solid = mergeGroup?.color ?: style.buttonColor
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val m = morphFrame() ?: return@drawBehind
                        val a = 1f - smoothstep(0f, GrowSolidOut, m.settled)
                        if (a <= 0.001f) return@drawBehind
                        val f = frame()
                        val outline = G2RectClipShape(f.panel, f.panelRadius, style.g2Smoothing).createOutline(size, layoutDirection, this)
                        drawOutline(outline, solid, alpha = a)
                    },
            )
        }
        if (mergeGroup != null) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val m = morphFrame()
                        val a = m?.glyphAlpha ?: (1f - smoothstep(0f, 0.25f, progress.value))
                        val blur = if (m != null) groupBlurCache.get(m.glyphBlur * dens, visibleAlpha = a) else null
                        alpha = a
                        renderEffect = blur
                        compositingStrategy = if (blur != null) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    }
                    .drawBehind {
                        val m = morphFrame()
                        if (m != null) {
                            val d = m.droplet
                            val sx = d.width / anchor.width.coerceAtLeast(1f)
                            val sy = d.height / anchor.height.coerceAtLeast(1f)
                            translate(d.left, d.top) {
                                scale(sx, sy, pivot = Offset.Zero) { drawLayer(mergeGroup.content) }
                            }
                        } else {
                            // 跟着面板的左上角走（展开开头面板还和组差不多大）
                            val p = frame().panel
                            translate(p.left, p.top) { drawLayer(mergeGroup.content) }
                        }
                    },
            )
        }

        if (contextStagePlacement != null && contextStageFrameState != null) {
            ContextMenuPreviewStage(
                anchor = button,
                placement = contextStagePlacement,
                stageFrame = { contextStageFrameState.value },
                maxPreviewSize = maxPreviewSize,
                style = style,
                buttonPadding = buttonPadding,
                overlayOrigin = o,
                isMoving = { progress.isRunning || contextMorphTickState.value.settled < 0.995f },
                controller = controller,
                callbacks = callbacks,
                confirmHaptic = confirmHaptic,
                rootActive = rootActive,
                preview = preview,
                onPreviewClick = onPreviewClick,
                onMeasurePreview = {
                    if (previewSize != it) previewSize = it
                    if (!previewMeasured) previewMeasured = true
                },
                buttonContent = buttonContent,
            )
            if (accessory != null) {
                ContextMenuAccessoryStage(
                    accessory = accessory,
                    placement = { contextStagePlacement },
                    container = containerSize,
                    margin = px.margin,
                    accessoryGapPx = accGapPx,
                    align = style.align,
                    tick = contextMorphTick,
                    onMeasure = {
                        if (accessorySize != it) accessorySize = it
                        if (!accessoryMeasured) accessoryMeasured = true
                    },
                )
            }
        } else {
            if (accessory != null) {
                AccessoryLayer(
                    accessory = accessory,
                    card = button,
                    panel = target,
                    upward = upward,
                    container = containerSize,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    margin = px.margin,
                    gap = px.gap,
                    align = style.align,
                    progress = progress,
                )
            }

            // 2) 按钮克隆：和真按钮同位置同手势，包裹模式下内容淡出
            val clonePad = if (buttonPadding === MochiDropdownDefaults.ButtonPadding) {
                DropdownElasticButtonPadding
            } else {
                Modifier.padding(buttonPadding)
            }
            with(density) {
                CompositionLocalProvider(
                    LocalContentColor provides style.onButtonColor,
                    LocalMochiSingleLineButtonText provides true,
                ) {
                    MochiButtonContentRow(
                        modifier = Modifier
                            .absoluteOffset { button.topLeft.round() }
                            .size(button.width.toDp(), button.height.toDp())
                            .then(
                                if (rootActive) {
                                    Modifier.mochiButtonGesture(trigger, controller, { button.topLeft + o }, callbacks)
                                } else {
                                    Modifier
                                },
                            )
                            .graphicsLayer {
                                val f = frame()
                                val m = morphFrame()
                                if (separated) {
                                    compositingStrategy = nestedLayerAlphaStrategy
                                    renderEffect = null
                                    translationX = 0f
                                    translationY = 0f
                                    scaleX = f.scale
                                    scaleY = f.scale
                                    alpha = if (ownsAnchor) 1f else 0f
                                    return@graphicsLayer
                                }
                                if (m != null) {
                                    // 按钮内容缩进水滴里：跟着水滴走、缩放，托盘长起来时带光学模糊淡出
                                    val a = if (mergeGroup != null) 0f else m.glyphAlpha
                                    val blur = if (mergeGroup != null) null else glyphBlurCache.get(m.glyphBlur * dens, visibleAlpha = a)
                                    compositingStrategy = if (blur != null) CompositingStrategy.Offscreen else nestedLayerAlphaStrategy
                                    renderEffect = blur
                                    translationX = m.droplet.center.x - button.center.x
                                    translationY = m.droplet.center.y - button.center.y
                                    scaleX = m.droplet.width / button.width.coerceAtLeast(1f)
                                    scaleY = m.droplet.height / button.height.coerceAtLeast(1f)
                                    alpha = a
                                    return@graphicsLayer
                                }
                                compositingStrategy = nestedLayerAlphaStrategy
                                renderEffect = null
                                scaleX = f.scale
                                scaleY = f.scale
                                // 从按钮组里脱出来时这一格的图标跟着组画（见上），克隆只留手势
                                alpha = if (mergeGroup != null) {
                                    0f
                                } else if (cover) {
                                    1f - smoothstep(0f, 0.25f, progress.value)
                                } else {
                                    1f
                                }
                            }
                            .then(clonePad),
                        horizontalSpacing = 0.dp,
                        centerContent = true,
                        content = buttonContent,
                    )
                }
            }
        }

        // 3) 菜单内容，裁剪到当前面板形状；整块面板接手指（按住滑动选择）
        val itemH = px.itemHeight

        // 弹出层（内容模式）：面板里可能有自己处理拖动的控件
        val hasContent = content != null || headerScrolls

        // 其余带玻璃的面板（弹出层）：玻璃放在裁剪盒外面，避免内容 clip = true 切掉液态玻璃外投影与 G2 超圆肩部高光
        if (glass != null && !liquidGlass) {
            with(density) {
                Box(Modifier.absoluteOffset { target.topLeft.round() }.size(target.width.toDp(), target.height.toDp())) {
                    PanelGlass(
                        glass,
                        target,
                        frame,
                        style.panelCornerRadius,
                        sweep = { sweep },
                        freezeBackdrop = { backdropFrozen },
                        alpha = panelGlassAlpha,
                    )
                }
            }
        }

        // 裁剪画布覆盖整个浮层，不能把动态轮廓塞进最终 target 大小的 layer：
        // 开合、过冲和橡皮筋会越过 target，固定 layer 边界会把末行文字横向切掉。
        // 动画期间仅量化尺寸以复用裁剪路径，始终保持 G2 连续圆角。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val f = frame()
                    val moving = progress.isRunning ||
                        progress.value < 0.995f ||
                        abs(rubber.pull.x) > 0.5f ||
                        abs(rubber.pull.y) > 0.5f ||
                        submenus.anyRunning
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
            // FlClash 开合或透镜生效时，内容平移/缩放由外层面板目标尺寸 Box 统一承担，内层不再重复平移
            val activeLens = if (distortContent) lens else null
            val innerFrame: () -> DropdownFrame = if (morphOn || activeLens != null) ({ targetFrame }) else frame
            val innerEffects: () -> Float = if (morphOn) ({ 1f }) else effects
            val currentTarget by rememberUpdatedState(target)
            with(density) {
                Box(
                    Modifier
                        .absoluteOffset { target.topLeft.round() }
                        .size(target.width.toDp(), target.height.toDp())
                        .then(
                            if (morphOn) {
                                Modifier.menuLensLayer(
                                    effect = {
                                        val m = morphFrame()
                                        if (m == null) null else contentBlurCache.get(m.blur * dens, visibleAlpha = m.reveal)
                                    },
                                ) {
                                    val m = morphFrame() ?: return@menuLensLayer
                                    val p = frame().panel
                                    val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat()
                                    val s = m.contentScale * retreatScale
                                    alpha = m.reveal
                                    scaleX = s
                                    scaleY = s
                                    translationX = p.center.x - target.center.x
                                    translationY = p.center.y - target.center.y
                                }
                            } else if (activeLens != null) {
                                // iOS 玻璃菜单透镜作用域收敛在 target 尺寸内（而非整屏），将 RenderEffect FBO 面积缩小 70%~85%
                                Modifier.menuLens(
                                    activeLens,
                                    frame,
                                    target,
                                    density,
                                    retreatScale = { if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat() },
                                )
                            } else {
                                Modifier.graphicsLayer {
                                    val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat()
                                    if (abs(retreatScale - 1f) > 0.002f) {
                                        val p = frame().panel
                                        compositingStrategy = CompositingStrategy.Offscreen
                                        scaleX = retreatScale
                                        scaleY = retreatScale
                                        translationX = p.center.x - target.center.x
                                        translationY = p.center.y - target.center.y
                                    } else {
                                        compositingStrategy = CompositingStrategy.Auto
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        translationY = 0f
                                    }
                                }
                            },
                        )
                        .then(
                            if (!submenus.hasActive) {
                                Modifier.semantics {
                                    paneTitle = menuPaneTitle
                                    isTraversalGroup = true
                                }
                            } else {
                                Modifier.clearAndSetSemantics { hideFromAccessibility() }
                            },
                        )
                        .menuWheelScroll(rootActive && !hasContent, controller, scroller)
                        .menuPointerInput(rootActive, controller, scroller, hasContent, o) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val origin2 = currentTarget.topLeft + o
                                // 放不下时竖着拖 = 滚动（越过触摸阈值后），否则按住滑动选择；
                                // 列表还在惯性滑动时这一按只是把它接住，不点选项
                                val canScroll = controller.maxScroll > 0f
                                val caught = scroller.stop()
                                var panelHeld = false
                                var scrolling = false
                                var contentOwns = false
                                var completed = false
                                val tracker = VelocityTracker()
                                try {
                                    if (!caught) {
                                        panelHeld = true
                                        callbacks.panelPressed(true)
                                        controller.track(origin2 + down.position)
                                    }
                                    down.consume()
                                    tracker.addPointerInputChange(down)
                                    val slop = viewConfiguration.touchSlop
                                    while (true) {
                                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                        if (!scrolling && !contentOwns && c.isConsumed) {
                                            // 内容里自己处理拖动的控件（滚筒、滑块、横向列表）接手了这次拖动：面板放手，不发光、不滚、不点选
                                            contentOwns = true
                                            if (panelHeld) {
                                                panelHeld = false
                                                callbacks.panelPressed(false)
                                            }
                                            controller.pointer = null
                                            controller.hover = -1
                                        }
                                        if (contentOwns) {
                                            if (!c.pressed) break
                                            continue
                                        }
                                        tracker.addPointerInputChange(c)
                                        if (canScroll && !scrolling && abs(c.position.y - down.position.y) > slop) {
                                            scrolling = true
                                            if (panelHeld) {
                                                panelHeld = false
                                                callbacks.panelPressed(false)
                                            }
                                            controller.pointer = null
                                            controller.hover = -1
                                        }
                                        if (scrolling) {
                                            scroller.dragBy(c.position.y - c.previousPosition.y)
                                        } else if (!caught) {
                                            controller.track(origin2 + c.position)
                                        }
                                        // 内容模式下没在滚就不消费移动：滚筒这类控件要等越过触摸阈值才接手，
                                        // 期间的移动被面板消费掉，它会以为「别人接手了」而放弃，结果划不动
                                        if (!hasContent || scrolling) c.consume()
                                        if (!c.pressed) break
                                    }
                                    completed = true
                                } finally {
                                    if (panelHeld) {
                                        panelHeld = false
                                        callbacks.panelPressed(false)
                                    }
                                    controller.pointer = null
                                    if (!completed) {
                                        controller.hover = -1
                                        scroller.settle()
                                    }
                                }
                                if (contentOwns) {
                                    scroller.settle()
                                    return@awaitEachGesture
                                }
                                if (scrolling) {
                                    scroller.fling(-tracker.calculateVelocity().y)
                                    return@awaitEachGesture
                                }
                                if (caught || scroller.isOverscrolled) {
                                    scroller.settle()
                                    if (caught) return@awaitEachGesture
                                }
                                val h = controller.hover
                                if (h >= 0) callbacks.select(h) else controller.hover = -1
                            }
                        },
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (content != null) {
                            PanelContent(
                                content,
                                contentPadding,
                                {
                                    contentHeight = it
                                    if (!contentMeasured) contentMeasured = true
                                },
                                innerFrame,
                                target,
                                innerEffects,
                                pivot,
                            )
                        } else {
                            if (header != null) {
                                Text(
                                    header,
                                    style = headerStyle,
                                    color = style.onPanelColor.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (headerScrolls) {
                                                Modifier.heightIn(max = (px.panelPadding + headerPx).toDp())
                                                    .verticalScroll(rememberScrollState())
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(
                                            start = px.panelPadding.toDp() + HeaderPadding,
                                            end = px.panelPadding.toDp() + HeaderPadding,
                                        )
                                        .padding(top = px.panelPadding.toDp() + HeaderTop)
                                        .then(
                                            if (morphOn) {
                                                Modifier
                                            } else {
                                                Modifier.graphicsLayer {
                                                    val f = innerFrame()
                                                    val ev = innerEffects().coerceIn(0f, 1f)
                                                    alpha = ev
                                                    compositingStrategy = nestedLayerAlphaStrategy
                                                    translationX = f.panel.center.x - target.center.x
                                                    translationY = f.panel.center.y - target.center.y
                                                }
                                            },
                                        ),
                                )
                            }
                            val levelViewport = target.height - px.panelPadding * 2f - headerPx
                            val levelMaxScroll = max(0f, itemsContentHeight - levelViewport)
                            val currentMaxScroll by rememberUpdatedState(levelMaxScroll)
                            val scrollFadeAmount = remember(controller) {
                                ScrollFadeAmount(
                                    state = controller,
                                    extentDp = MenuFadeExtent.value,
                                    vertical = true,
                                    before = { if (currentMaxScroll <= 1f) 0f else controller.scroll },
                                    after = {
                                        val maxS = currentMaxScroll
                                        if (maxS <= 1f) 0f else maxS - controller.scroll
                                    },
                                )
                            }
                            MochiList(
                                items = items,
                                selectedIndex = selectedIndex,
                                style = style,
                                px = px,
                                motion = motion,
                                upward = upward,
                                hover = { if (rootActive) controller.hover else -1 },
                                pointer = { if (rootActive) controller.pointer else null },
                                contentOrigin = {
                                    val f = if (morphOn) targetFrame else frame()
                                    o + target.topLeft + Offset(px.panelPadding, px.panelPadding + headerPx) +
                                        (f.panel.center - target.center)
                                },
                                effects = innerEffects,
                                onSelect = { if (rootActive) callbacks.select(it) },
                                scroll = { controller.scroll },
                                window = ((target.height + px.rubberMax) / itemH).toInt() + 2,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(style.panelPadding)
                                    .padding(top = headerPx.toDp())
                                    // morphOn 时外层已承担显影/缩放/平移，省掉一层恒等 graphicsLayer；
                                    // 非 morph 模式继续放在遮罩外层，在 Android 端用 ModulateAlpha 避免额外离屏 FBO。
                                    .then(
                                        if (morphOn) {
                                            Modifier
                                        } else {
                                            Modifier.graphicsLayer {
                                                val f = innerFrame()
                                                val ev = innerEffects().coerceIn(0f, 1f)
                                                val animActive = progress.isRunning || progress.value < 0.999f || ev < 0.999f
                                                alpha = ev
                                                // iOS 玻璃菜单不另外缩放（放大交给透镜）
                                                val s = if (liquidGlass) 1f else 0.94f + 0.06f * ev
                                                compositingStrategy = if (!liquidGlass && (animActive || abs(s - 1f) > 0.002f)) {
                                                    CompositingStrategy.Offscreen
                                                } else {
                                                    nestedLayerAlphaStrategy
                                                }
                                                scaleX = s
                                                scaleY = s
                                                transformOrigin = pivot
                                                translationX = f.panel.center.x - target.center.x
                                                translationY = f.panel.center.y - target.center.y
                                            }
                                        },
                                    )
                                    // 可滚动菜单在整个打开期间（含展开与收起过渡）保持上下边缘渐隐遮罩：滚到顶顶不淡、滚到底底不淡、中间两端都淡
                                    .mochiFadeMask(MochiFadeEdges.vertical(MenuFadeExtent), scrollFadeAmount),
                            ) {
                                // 滚动条：贴在右侧内边距里的细胶囊，越界时被压短（和 iOS 一样）
                                if (levelMaxScroll > 1f) {
                                    MenuScrollbar(controller, { barAlpha.value }, itemsContentHeight, px.panelPadding, style.onPanelColor)
                                }
                            }
                        }
                    }
                }
            }
            // 二级菜单打开时给一级菜单本体盖一层 5% 压暗（照 Cirro，不压暗外部阴影）
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val dim = if (reduceMotion) 0f else SubmenuParentDim * firstChildRetreat()
                        if (dim > 0.001f) drawRect(Color.Black, alpha = dim)
                    },
            )
        }

        // 4) 叠在父菜单之上的二级（及更深级）子菜单浮层：Cirro 样式 + 一级菜单水滴融球展开动画
        val topActiveIndex = submenus.pages.indexOfLast { !it.exiting }
        submenus.pages.forEachIndexed { idx, page ->
            key(page) {
                SubmenuSurface(
                    page = page,
                    depth = idx + 1,
                    child = submenus.pages.getOrNull(idx + 1),
                    rootItems = items,
                    rootExpanded = callbacks.isExpanded(),
                    rootTarget = target,
                    rootFrame = frame,
                    rootSettled = { morphFrame()?.settled ?: progress.value.coerceIn(0f, 1f) },
                    rootReveal = { morphFrame()?.reveal ?: effects().coerceIn(0f, 1f) },
                    overlayOrigin = o,
                    containerSize = containerSize,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    style = style,
                    px = px,
                    motion = motion,
                    elastic = elastic,
                    reduceMotion = reduceMotion,
                    glass = glass,
                    liquidGlass = liquidGlass,
                    interactive = interactive,
                    isTopActive = idx == topActiveIndex,
                    contentPadding = contentPadding,
                    onTickHaptic = tickHaptic,
                    onOpenChild = { d, childIdx, item, pTarget, rowRect ->
                        submenus.open(d, childIdx, item, pTarget, rowRect, allowSubmenuPanel)
                    },
                    onLeafSelect = selectSubmenuLeaf,
                    onRequestClosePage = { submenus.closeFrom(page) },
                    onCloseMenu = { callbacks.close() },
                    onRemove = { submenus.remove(page) },
                )
            }
        }
    }
}

@Composable
private fun MenuGlassMotion(progress: Animatable<Float, *>, submenus: SubmenuStack) {
    val active by remember(progress, submenus) {
        derivedStateOf { progress.value < 0.995f || progress.isRunning || submenus.anyRunning }
    }
    GlassMotionWhile(active)
}

internal var render46584e4cBaselineForTest: Boolean = false
internal var simulate53b67c5SeparatedGlassLagForTest: Boolean = false

internal fun overlayPanelGlassAlpha(
    hasGlass: Boolean,
    liquidGlass: Boolean,
    glassButton: Boolean,
    grow: Boolean,
    morph: MorphFrame?,
    progress: Float,
    separated: Boolean = false,
    closeFrom: Float? = null,
): Float {
    if (!hasGlass) return 0f
    if (simulate53b67c5SeparatedGlassLagForTest && !render46584e4cBaselineForTest) {
        val openedSettled = if (closeFrom != null) {
            if (closeFrom >= 1f) 1f else menuOpenSpring(closeFrom * MorphOpenSeconds).coerceIn(0f, 1f)
        } else {
            morph?.settled ?: 1f
        }
        return if (liquidGlass) {
            when {
                separated && morph != null -> (smoothstep(0.01f, 0.22f, openedSettled) * (1f - morph.absorbed)).coerceIn(0f, 1f)
                glassButton || grow -> 1f
                morph == null -> glassAlpha(progress)
                else -> (smoothstep(0.12f, 0.55f, morph.settled) * (1f - morph.absorbed)).coerceIn(0f, 1f)
            }
        } else {
            if (morph != null) {
                val base = if (separated) smoothstep(0.04f, 0.42f, openedSettled) else morph.settled
                (base * (1f - morph.absorbed)).coerceIn(0f, 1f)
            } else {
                smoothstep(0f, 0.6f, progress)
            }
        }
    }
    return if (liquidGlass) {
        when {
            separated && morph != null -> (smoothstep(0.04f, 0.42f, morph.settled) * (1f - morph.absorbed)).coerceIn(0f, 1f)
            glassButton || grow -> 1f
            morph == null -> glassAlpha(progress)
            else -> (smoothstep(0.12f, 0.55f, morph.settled) * (1f - morph.absorbed)).coerceIn(0f, 1f)
        }
    } else {
        if (morph != null) {
            val base = if (separated) smoothstep(0.04f, 0.42f, morph.settled) else morph.settled
            (base * (1f - morph.absorbed)).coerceIn(0f, 1f)
        } else {
            smoothstep(0f, 0.6f, progress)
        }
    }
}

internal fun shouldSkipSolidMetaballUnderGlass(
    hasGlass: Boolean,
    liquidGlass: Boolean,
    glassButton: Boolean,
    grow: Boolean,
    cover: Boolean,
    frameCover: Float,
    hasGroup: Boolean,
    glowIntensity: Float,
    buttonColorAlpha: Float,
    morph: MorphFrame?,
    glassAlpha: Float,
    separated: Boolean = false,
): Boolean {
    if (grow) return true
    if (!hasGlass) return false
    if (liquidGlass && (glassButton || separated)) return true
    val noButtonGlow = hasGroup || glowIntensity <= 0.001f
    if (morph != null && liquidGlass) {
        return (morph.settled >= 0.999f || buttonColorAlpha <= 0.001f) && noButtonGlow
    }
    if (glassAlpha < 0.999f) return false
    if (morph != null) return true
    val buttonCoveredOrTransparent = (cover && frameCover >= 1f) || buttonColorAlpha <= 0.001f
    return buttonCoveredOrTransparent && noButtonGlow
}

internal fun solidShadowVisibilityUnderGlass(
    hasGlass: Boolean,
    liquidGlass: Boolean,
    @Suppress("UNUSED_PARAMETER") glassButton: Boolean,
    baseVisibility: Float,
    glassAlpha: Float,
): Float {
    if (!hasGlass) return baseVisibility.coerceIn(0f, 1f)
    if (liquidGlass) return 0f
    return (baseVisibility * (1f - glassAlpha.coerceIn(0f, 1f))).coerceIn(0f, 1f)
}

/** 以中心为原点缩放（真按钮 graphicsLayer 的 scale 默认绕中心） */
private fun Rect.scaledAround(s: Float): Rect = if (s ==
    1f
) {
    this
} else {
    Rect(center.x - width * s / 2f, center.y - height * s / 2f, center.x + width * s / 2f, center.y + height * s / 2f)
}

/**
 * 长按预览的附件（iOS Telegram 气泡上方那一条表情回应）：摆在卡片没被面板占住的那一侧，优先在卡片上方，
 * 上方放不下时放到下方（面板往上开时）或贴着安全区顶；和卡片同侧对齐（[align]），宽度不超过屏幕减两边留白。
 * 跟着展开进度从靠卡片的那个角弹出来（缩放 0.5 → 1，透明度先到位），收起时反过来缩回去。
 */
@Composable
private fun AccessoryLayer(
    accessory: @Composable () -> Unit,
    card: Rect,
    panel: Rect,
    upward: Boolean,
    container: Size,
    safeTop: Float,
    safeBottom: Float,
    margin: Float,
    gap: Float,
    align: MochiAlign,
    progress: Animatable<Float, *>,
) {
    val below = remember { BooleanArray(1) }
    Box(
        Modifier
            .layout { measurable, constraints ->
                val maxW = (container.width - margin * 2f).roundToInt().coerceAtLeast(0)
                val p = measurable.measure(Constraints(maxWidth = maxW, maxHeight = constraints.maxHeight))
                val w = p.width.toFloat()
                val h = p.height.toFloat()
                val aboveY = card.top - gap - h
                val belowY = card.bottom + gap
                val panelBelow = !upward && panel.top >= card.center.y
                val y = when {
                    aboveY >= safeTop + margin -> aboveY
                    !panelBelow && belowY + h <= container.height - safeBottom - margin -> belowY
                    else -> safeTop + margin
                }
                below[0] = y > card.top
                val x = if (align == MochiAlign.End) card.right - w else card.left
                val cx = x.coerceIn(margin, max(margin, container.width - margin - w))
                layout(constraints.maxWidth, constraints.maxHeight) { p.place(cx.roundToInt(), y.roundToInt()) }
            }
            .graphicsLayer {
                val v = progress.value
                val k = v.coerceIn(0f, 1.2f)
                val s = 0.5f + 0.5f * k
                compositingStrategy = if (abs(s - 1f) > 0.002f) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
                scaleX = s
                scaleY = s
                alpha = smoothstep(0.05f, 0.45f, v)
                transformOrigin = TransformOrigin(if (align == MochiAlign.End) 0.9f else 0.1f, if (below[0]) 0f else 1f)
            },
    ) { accessory() }
}
