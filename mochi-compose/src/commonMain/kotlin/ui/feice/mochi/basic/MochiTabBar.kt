// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.jellyCrossScale
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.resolved
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballRenderer
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.navigation.mochiNavOccluder
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiShadows
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.PlatformBackdropRaster
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.lerpRect
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders

/**
 * 底部标签栏：iOS 26 的浮起胶囊 + MD3E 的选中指示块。
 *
 * - 选中块滑到新标签时按速度拉长（果冻），后面一小滴水滴紧随；融球拖尾平滑限制在半个标签以内，追上后融回
 * - 按住任意位置：选中块放大、发光并跟手，底栏也发光，并被手指带着轻微挪动、鼓起；滑过标签时轻震，
 *   拖出两端选中块和底栏一起被橡皮筋拉长，松手吸附到最近的标签并带一点果冻回弹
 * - 底栏始终包住选中块，四角和选中块的圆角同心（底栏圆角 = 选中块圆角 + 内边距），怎么变形都对齐
 * - 经过的标签颜色连续过渡，不是一下跳过去
 * - 给了 [scrollBehavior] 时，内容往下滚收成只显示当前图标的小胶囊，往上滚或点它展开
 * - 投影是柔和的双层阴影（[drawMochiShadow]，和菜单同一套参数），按住浮起时更深更软
 *
 * [material] 不为 null（默认跟主题 [MochiTheme.materials]）时整条换成 iOS 26 的玻璃标签栏：
 * 玻璃胶囊、灰色选中块、按下鼓成放大图标的玻璃泡，没有投影、发光和水滴，详见文档。背景来源由 [backdrop] 给（[MochiBackdrop]）。
 * 下面的各种布局、滚动收起、搜索、附件条在玻璃标签栏里一样可用，搜索框和附件条也是玻璃。
 *
 * 三种布局（可以组合）：
 * - 只有图标：`behavior = MochiTabBarDefaults.iconOnlyBehavior()`
 * - [search]：右边独立的搜索圆钮；点开后标签栏收成小圆、圆钮展开成搜索框，途中两者之间拉出融球颈
 * - [accessory]：标签栏上方的附件条（iOS 的 bottomAccessory，比如迷你播放条）；
 *   滚动收起时它连续挪到小圆右边同一行，这时参数 inline = true，请给紧凑版内容（切换时自动模糊替换）
 *
 * 项少时整条按 [MochiTabBarBehavior.itemWidth] 变窄并居中；默认避开底部导航栏。
 *
 * @param onReselect 点已经选中的那个标签时调用（iOS：再点一次当前标签回到顶部）；null = 忽略
 */
@Composable
public fun MochiTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    items: ImmutableList<MochiTabItem>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollBehavior: MochiTabBarScrollBehavior? = null,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    windowInsets: WindowInsets = MochiTabBarDefaults.windowInsets,
    onReselect: ((Int) -> Unit)? = null,
    search: MochiTabBarSearch? = null,
    accessory: (@Composable (inline: Boolean) -> Unit)? = null,
    material: MochiGlass? = MochiTheme.materials.bar,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
) {
    val n = items.size
    if (n == 0) return
    val glass = material.resolved()
    if (glass != null) {
        MochiGlassTabBar(
            selectedIndex,
            onSelect,
            items,
            enabled,
            colors,
            behavior,
            windowInsets,
            onReselect,
            scrollBehavior,
            search,
            accessory,
            glass,
            backdrop,
            modifier,
        )
        return
    }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reduce = mochiReduceMotion()
    val dark = MochiTheme.colorScheme.isDark
    val shadows = MochiTheme.shadows
    val raisedShadow = remember(shadows.raised, density, dark) { shadows.raised.resolve(density, dark) }
    val liftedShadow = remember(shadows.lifted, density, dark) { shadows.lifted.resolve(density, dark) }
    val haptics = rememberMochiHaptics(behavior.hapticProfile)
    val currentHapticsState = rememberUpdatedState(haptics)
    val state = remember { TabBarState(selectedIndex.toFloat()) }
    state.reduceMotion = reduce
    val clampedSelected = selectedIndex.coerceIn(0, n - 1)
    val selectedState = rememberUpdatedState(clampedSelected)
    val inlineFocus = remember { TabInlineFocus(clampedSelected) }
    // 在 MochiTabScaffold 里：选中块等页面起步再出发、拖页面时跟手（见 TabBarLink）
    val link = LocalTabBarLink.current
    val currentOnSelectState = rememberUpdatedState(onSelect)
    val currentOnReselectState = rememberUpdatedState(onReselect)
    val currentSearchState = rememberUpdatedState(search)
    // 两处光：选中块上一处、底栏上一处（大小不同，半径各按自己算）
    val glow = rememberMochiGlowState()
    val barGlow = rememberMochiGlowState()
    val renderer = rememberMochiMetaballRenderer()
    val linkRenderer = rememberMochiMetaballRenderer()
    val barPath = remember { G2PathCache() }
    val frameCache = remember { TabBarFrameCache() }
    val cellsLayout = remember(n) { TabCellsLayoutCache(n) }
    val lift = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    // 搜索展开进度：和滚动收起同一种弹簧
    val searchActive = search?.active == true
    val searchProgress = remember { Animatable(if (searchActive) 1f else 0f) }
    if (search != null) BackHandler(enabled = searchActive) { search.onActiveChange(false) }

    val hPx = with(density) { behavior.height.toPx() }
    val padPx = with(density) { BarPadding.toPx() }
    val gapPx = with(density) { SideGap.toPx() }
    val accPx = with(density) { AccessoryHeight.toPx() }
    val searchSlot = if (search != null) gapPx + hPx else 0f
    // 只有选中项显示标签、且是只有图标的布局时：选中项的标签横排在图标右边，那一格按标签宽度变宽。
    // 每格多出的宽度 = 自己的标签宽 × 选中程度 t（相邻两格的 t 之和是 1），所以选中块滑动时整条宽度连续变化
    val inlineLabel = !behavior.showLabels && behavior.selectedLabelOnly
    val labelStyle = rememberTabLabelStyle(inline = inlineLabel)
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val measurer = if (inlineLabel) rememberTextMeasurer() else null
    val extras = remember(items, inlineLabel, density, fontFamilyResolver, labelStyle, measurer) {
        if (!inlineLabel || measurer == null) {
            FloatArray(n)
        } else {
            val gap = with(density) { InlineLabelGap.toPx() }
            FloatArray(n) {
                measurer.measure(items[it].label, labelStyle, maxLines = 1, softWrap = false, density = density).size.width + gap
            }
        }
    }
    val maxExtra = extras.maxOrNull() ?: 0f
    val maxBarWidthPx = with(density) { (behavior.itemWidth * n + BarPadding * 2).toPx() }
    val minBarWidthPx = padPx * 2f + n
    // 有附件条时，标签栏那一行在附件条下面
    val rowTop = if (accessory != null) accPx + gapPx else 0f
    val fusePx = with(density) { behavior.fuseRadius.toPx() }
    val linkFusePx = with(density) { LinkFuse.toPx() }
    val maxShift = with(density) { Offset(6.dp.toPx(), 3.dp.toPx()) }
    // 普通 Layout 在测量闭包写入最大宽度状态，彻底消除 BoxWithConstraints 的 Subcomposition 开销
    var maxPxState by remember { mutableFloatStateOf(0f) }

    fun isSwipingPages(): Boolean = link != null && link.swipe.isFinite()

    fun syncCells(): TabCellsLayoutCache = cellsLayout.sync(
        count = n,
        pos = state.pos,
        maxPx = maxPxState,
        searchSlot = searchSlot,
        maxExtra = maxExtra,
        maxBarWidthPx = maxBarWidthPx,
        minBarWidthPx = minBarWidthPx,
        padPx = padPx,
        inlineLabel = inlineLabel,
        swiping = isSwipingPages(),
        inlineFocus = inlineFocus,
        extras = extras,
    )

    fun fullPx(): Float = syncCells().fullPx
    fun tabW(): Float = syncCells().tabSpanPx
    fun selectedness(i: Int): Float = syncCells().selectedness(i)
    fun cellLeft(i: Int): Float = syncCells().left(i)
    fun cellWidth(i: Int): Float = syncCells().width(i)
    fun barWidth(): Float = syncCells().barWidth

    // 按住滑选期间单调锁定不高于按下时刻的收起比例，防止列表惯性触发收起将底栏裁窄或导致 RTL 索引跳变
    val holdMaxCollapse = remember { floatArrayOf(1f) }
    LaunchedEffect(state.held, scrollBehavior?.collapsed) {
        if (state.held && scrollBehavior?.collapsed == true) {
            scrollBehavior.expand()
        }
    }
    fun collapse(): Float {
        val raw = scrollBehavior?.fraction?.value ?: 0f
        if (!state.held) return raw
        val capped = min(raw, holdMaxCollapse[0])
        holdMaxCollapse[0] = capped
        return capped
    }

    // 标签栏收成小圆的程度：滚动收起、进入搜索都会收
    fun barCollapse(): Float = max(collapse(), searchProgress.value)

    // 这一帧三块的位置：展开 →（按 collapse）滚动收起 →（按搜索进度）搜索，逐段插值（同帧多次读取走缓存）
    fun frame(): TabBarFrame = frameCache.get(
        maxPx = maxPxState,
        barWidth = barWidth(),
        searchSlot = searchSlot,
        rowTop = rowTop,
        height = hPx,
        gap = gapPx,
        accessoryHeight = accPx,
        hasAccessory = accessory != null,
        hasSearch = search != null,
        collapse = collapse(),
        search = searchProgress.value,
    )

    LaunchedEffect(searchActive, reduce, search != null) {
        val target = if (searchActive) 1f else 0f
        if (reduce || search == null) {
            searchProgress.snapTo(target)
        } else if (abs(searchProgress.value - target) < 1e-4f && !searchProgress.isRunning) {
            searchProgress.snapTo(target)
        } else {
            searchProgress.animateTo(target, MochiMotionTokens.Present)
        }
    }

    val motionTarget = link?.let { if (it.pending in 0 until n) it.pending else it.shown(n) } ?: clampedSelected
    val swipingPages = isSwipingPages()
    LaunchedEffect(inlineFocus, motionTarget, swipingPages, n) {
        if (swipingPages) {
            inlineFocus.onPageSwipe(state.pos, n)
        } else if (!state.held) {
            inlineFocus.retarget(motionTarget, state.pos, n, swiping = false)
        }
    }
    LaunchedEffect(state, clampedSelected) { state.wake() }
    LaunchedEffect(state, n, hPx, link, haptics) {
        state.run(n, { link?.shown(n) ?: selectedState.value }, haptics, { Size(fullPx(), hPx) }, maxShift, link)
    }

    // 第 x 项的选中块位置（没变形；收起时过渡到那一个圆，RTL 下按底栏当前宽度镜像）
    fun slot(x: Float, c: Float, mainWidth: Float, isRtl: Boolean): Rect {
        val layout = syncCells()
        val tw = layout.tabSpanPx
        val r = if (inlineLabel) {
            // 落在两格之间时在两格之间按比例插值；拖出两端时按格宽往外延伸
            val k = if (x < 0f) 0 else x.toInt().coerceAtMost(n - 1)
            val f = x - k
            val l0 = layout.left(k)
            val w0 = layout.width(k)
            val a = Rect(l0, padPx, l0 + w0, hPx - padPx)
            if (k + 1 < n && f > 0f) {
                val l1 = layout.left(k + 1)
                val w1 = layout.width(k + 1)
                lerpRect(a, Rect(l1, padPx, l1 + w1, hPx - padPx), f)
            } else {
                a.translate(f * tw, 0f)
            }
        } else {
            Rect(padPx + x * tw, padPx, padPx + (x + 1f) * tw, hPx - padPx)
        }
        val logical = lerpRect(r, Rect(padPx, padPx, hPx - padPx, hPx - padPx), c)
        return if (isRtl) {
            Rect(mainWidth - logical.right, logical.top, mainWidth - logical.left, logical.bottom)
        } else {
            logical
        }
    }

    val containerMetaballColors = remember(colors.container) {
        MochiMetaballColors(colors.container, colors.container, Color.Transparent)
    }
    val plate = if (accessory != null || search != null) solidPlate(colors, dark) else null
    val fontCrossfade = LocalMochiFontCrossfade.current
    val selectednessFn: (Int) -> Float = ::selectedness
    val cellWidthFn: (Int) -> Float = ::cellWidth

    // 浮在内容上面的栏：从这一页的卡片打开时先盖在变形的容器上再淡掉（mochiNavOccluder）
    Layout(
        content = {
            Box(Modifier.fillMaxWidth().height(with(density) { (rowTop + hPx).toDp() })) {
                // 进入 / 退出搜索的途中，标签栏和搜索框之间拉出融球颈（画在两者下面；静止时没有）
                if (search != null) {
                    Spacer(
                        Modifier.matchParentSize().drawBehind {
                            val s = searchProgress.value.coerceIn(0f, 1f)
                            val envelope = 4f * s * (1f - s)
                            if (envelope > 0.01f && linkFusePx > 0f) {
                                val f = frame()
                                val isRtl = layoutDirection == LayoutDirection.Rtl
                                val mainRect = if (isRtl) {
                                    Rect(size.width - f.main.right, f.main.top, size.width - f.main.left, f.main.bottom)
                                } else {
                                    f.main
                                }
                                val searchRect = if (isRtl) {
                                    Rect(size.width - f.search.right, f.search.top, size.width - f.search.left, f.search.bottom)
                                } else {
                                    f.search
                                }
                                drawMochiMetaball(
                                    linkRenderer,
                                    MochiMetaballFrame(
                                        a = MochiBlob(mainRect, mainRect.height / 2f),
                                        b = MochiBlob(searchRect, searchRect.height / 2f),
                                        fuse = linkFusePx * envelope,
                                        blend = 0f,
                                    ),
                                    containerMetaballColors,
                                )
                            }
                        },
                    )
                }
                if (accessory != null && plate != null) {
                    val accessoryRect = remember(frameCache) { { frame().accessory } }
                    val accessoryAlpha = remember(frameCache) { { frame().accessoryAlpha } }
                    TabBarAccessory(
                        rect = accessoryRect,
                        alpha = accessoryAlpha,
                        inline = scrollBehavior?.collapsed == true,
                        blocked = searchActive,
                        colors = colors,
                        plate = plate,
                        content = accessory,
                    )
                }
                if (search != null && plate != null) {
                    val searchRect = remember(frameCache) { { frame().search } }
                    val searchProg = remember(searchProgress) { { searchProgress.value } }
                    TabBarSearchField(
                        search = search,
                        rect = searchRect,
                        progress = searchProg,
                        height = behavior.height,
                        colors = colors,
                        plate = plate,
                    )
                }
                val mainRectProvider = remember(frameCache, rowTop, hPx) {
                    {
                        val m = frame().main
                        Rect(m.left, rowTop, m.right, rowTop + hPx)
                    }
                }
                Box(
                    Modifier
                        // 单节点测量 + placeWithLayer：赋予主胶囊独立硬件显示列表边界，收起时仅更新布局不重组
                        .placedAt(mainRectProvider)
                        .solidMainBarBackground(
                            state = state,
                            lift = lift,
                            behavior = behavior,
                            colors = colors,
                            dark = dark,
                            shadows = shadows,
                            raisedShadow = raisedShadow,
                            liftedShadow = liftedShadow,
                            barPath = barPath,
                            barGlow = barGlow,
                            glow = glow,
                            renderer = renderer,
                            fusePx = fusePx,
                            hPx = hPx,
                            padPx = padPx,
                            barCollapse = ::barCollapse,
                            tabW = ::tabW,
                            slot = ::slot,
                        )
                        .pointerInput(enabled, n, padPx, inlineLabel, rtl) {
                            if (!enabled) return@pointerInput
                            fun indexAt(x: Float): Float {
                                val localX = if (rtl) size.width - x else x
                                val tw = tabW()
                                if (!inlineLabel) return (localX - padPx - tw / 2f) / tw
                                // 格子不等宽：找到手指所在的格子，按格内位置换算成小数的「第几项」
                                for (i in 0 until n) {
                                    val l = cellLeft(i)
                                    val w = cellWidth(i).coerceAtLeast(1f)
                                    if (localX < l + w || i == n - 1) return i + (localX - l) / w - 0.5f
                                }
                                return n - 1f
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (barCollapse() > 0.5f) {
                                    down.consume()
                                    if (waitForUpOrCancellation() != null) {
                                        // 搜索中点小圆：退出搜索；滚动收起时点它：展开
                                        val s = currentSearchState.value
                                        if (s != null && s.active) s.onActiveChange(false) else scrollBehavior?.expand()
                                    }
                                    return@awaitEachGesture
                                }
                                holdMaxCollapse[0] = scrollBehavior?.fraction?.value ?: 0f
                                scrollBehavior?.expand()
                                val indGlowR = MochiGlowDefaults.radius(Size(tabW(), hPx - padPx * 2f), this)
                                val barGlowR = MochiGlowDefaults.radius(Size(fullPx(), hPx), this)
                                val initialTab = snapPressTabIndex(indexAt(down.position.x), n)
                                inlineFocus.retarget(initialTab, state.pos, n, isSwipingPages())
                                state.finger = initialTab.toFloat()
                                state.drag = Offset.Zero
                                state.held = true
                                scope.launch { glow.press(down.position, indGlowR) }
                                scope.launch { barGlow.press(down.position, barGlowR) }
                                scope.launch { lift.animateTo(behavior.pressScale, MochiMotionTokens.PressDown) }
                                var released = false
                                var dragged = false
                                var target = initialTab
                                val touchSlop = viewConfiguration.touchSlop
                                try {
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) {
                                            released = true
                                            break
                                        }
                                        if (scrollBehavior?.collapsed == true) scrollBehavior.expand()
                                        if (!dragged && (ch.position - down.position).getDistance() > touchSlop) {
                                            dragged = true
                                            inlineFocus.beginScrub(state.pos, n, isSwipingPages())
                                        }
                                        if (dragged) {
                                            state.finger = indexAt(ch.position.x)
                                            state.drag = ch.position - down.position
                                        }
                                        glow.moveTo(ch.position)
                                        barGlow.moveTo(ch.position)
                                        ch.consume()
                                    }
                                    target = if (dragged) state.finger.roundToInt().coerceIn(0, n - 1) else initialTab
                                } finally {
                                    val settleTarget = if (released) target else null
                                    inlineFocus.endGesture(settleTarget ?: selectedState.value, state.pos, n, isSwipingPages())
                                    state.release(settleTarget)
                                    glow.markReleased()
                                    barGlow.markReleased()
                                    scope.launch { glow.release() }
                                    scope.launch { barGlow.release() }
                                    scope.launch { lift.animateTo(1f, MochiMotionTokens.PressRelease) }
                                }
                                val curSelected = selectedState.value
                                if (released && target != curSelected) {
                                    if (!dragged) currentHapticsState.value.tick()
                                    currentOnSelectState.value(target)
                                }
                                if (released && target == curSelected) {
                                    currentOnReselectState.value?.invoke(target)
                                }
                            }
                        },
                ) {
                    val showCollapsed by remember { derivedStateOf { barCollapse() > 0f } }
                    val activeIndex by remember(state, link, n) {
                        derivedStateOf {
                            val sel = selectedState.value
                            val shown = link?.shown(n) ?: sel
                            if (shown == sel || abs(state.pos - sel) < abs(state.pos - shown)) sel else shown
                        }
                    }
                    val rowSettled by remember(state, link, n) {
                        derivedStateOf {
                            val target = link?.shown(n) ?: selectedState.value
                            !state.held &&
                                (link == null || link.swipe.isNaN()) &&
                                abs(state.pos - target) < 0.001f &&
                                abs(state.tail - target) < 0.001f &&
                                abs(state.vel) < 0.01f &&
                                abs(state.offset.x) < 0.01f &&
                                abs(state.offset.y) < 0.01f
                        }
                    }
                    val onTabCellClick: (Int) -> Unit = remember {
                        { index ->
                            if (index != selectedState.value) {
                                currentHapticsState.value.tick()
                                currentOnSelectState.value(index)
                            } else {
                                currentOnReselectState.value?.invoke(index)
                            }
                        }
                    }
                    Row(
                        Modifier
                            .wrapContentWidth(Alignment.Start, unbounded = true)
                            .layout { measurable, constraints ->
                                val w = (fullPx() + maxExtra).roundToInt().coerceAtLeast(0)
                                val p = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                                layout(w, p.height) { p.place(0, 0) }
                            }
                            .fillMaxHeight()
                            .padding(start = BarPadding, end = if (inlineLabel) 0.dp else BarPadding)
                            .then(
                                if (rowSettled && !showCollapsed) {
                                    Modifier
                                } else {
                                    Modifier
                                        .graphicsLayer {
                                            alpha = 1f - smoothstep(0f, 0.6f, barCollapse())
                                            // 跟着底栏一起挪（只平移，不缩放，文字不变形）
                                            translationX = state.offset.x
                                            translationY = state.offset.y
                                        }
                                        .drawWithContent {
                                            if (barCollapse() > 0f) {
                                                val visibleW = frame().main.width
                                                if (layoutDirection == LayoutDirection.Rtl) {
                                                    clipRect(left = size.width - visibleW) { this@drawWithContent.drawContent() }
                                                } else {
                                                    clipRect(right = visibleW) { this@drawWithContent.drawContent() }
                                                }
                                            } else {
                                                drawContent()
                                            }
                                        }
                                },
                            ),
                    ) {
                        for (i in 0 until n) {
                            SolidTabBarItemCell(
                                index = i,
                                item = items[i],
                                isSelected = i == clampedSelected,
                                isBounceSelected = activeIndex == i,
                                enabled = enabled,
                                inlineLabel = inlineLabel,
                                extra = extras[i],
                                labelStyle = labelStyle,
                                fontCrossfade = fontCrossfade,
                                behavior = behavior,
                                colors = colors,
                                selectednessFn = selectednessFn,
                                cellWidthFn = cellWidthFn,
                                onCellClick = onTabCellClick,
                            )
                        }
                    }
                    if (showCollapsed) {
                        Box(
                            Modifier
                                .size(behavior.height)
                                .graphicsLayer { alpha = smoothstep(0.4f, 1f, barCollapse()) },
                            contentAlignment = Alignment.Center,
                        ) { (items[activeIndex].selectedIcon ?: items[activeIndex].icon)(colors.selectedContent) }
                    }
                }
            }
        },
        modifier = modifier.mochiNavOccluder().windowInsetsPadding(windowInsets).fillMaxWidth(),
    ) { measurables, constraints ->
        val w = constraints.maxWidth.toFloat()
        if (maxPxState != w) maxPxState = w
        val p = measurables[0].measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(max(constraints.minWidth, p.width), max(constraints.minHeight, p.height)) {
            p.place(0, 0)
        }
    }
}

/**
 * 独立可跳过标签格：图标交叉淡变、竖排/横排文字位移与模糊淡入全部下沉至布局放置阶段（`place` / `placeWithLayer`）
 * 与绘制阶段（`ColorProducer`），默认非字重淡变路径在切页收敛与按住连续滑选全程零 `derivedStateOf` 重组、零子树拆卸。
 */
@Composable
private fun RowScope.SolidTabBarItemCell(
    index: Int,
    item: MochiTabItem,
    isSelected: Boolean,
    isBounceSelected: Boolean,
    enabled: Boolean,
    inlineLabel: Boolean,
    extra: Float,
    labelStyle: TextStyle,
    fontCrossfade: Boolean,
    behavior: MochiTabBarBehavior,
    colors: MochiTabBarColors,
    selectednessFn: (Int) -> Float,
    cellWidthFn: (Int) -> Float,
    onCellClick: (Int) -> Unit,
) {
    val selectednessState = rememberUpdatedState(selectednessFn)
    val cellWidthState = rememberUpdatedState(cellWidthFn)
    val onCellClickState = rememberUpdatedState(onCellClick)
    val readSelectedness = remember(index) { { selectednessState.value(index) } }
    val readWidth = remember(index) { { cellWidthState.value(index) } }
    val onClick: () -> Unit = remember(index) { { onCellClickState.value(index) } }
    val icon = @Composable {
        Box(
            Modifier.size(24.dp).mochiBounce(isBounceSelected, depth = 0.16f),
            contentAlignment = Alignment.Center,
        ) {
            val sel = item.selectedIcon
            if (sel != null) {
                CrossfadeTabIcon(
                    selectedness = readSelectedness,
                    unselected = { item.icon(colors.content) },
                    selected = { sel(colors.selectedContent) },
                )
            } else {
                item.icon(lerp(colors.content, colors.selectedContent, readSelectedness()))
            }
            MochiBadge(item.badge, badgeAnchor(item.badge), colors.badge, colors.onBadge)
        }
    }
    val contentColorState = rememberUpdatedState(colors.content)
    val selectedColorState = rememberUpdatedState(colors.selectedContent)
    val colorProducer = remember(index) {
        ColorProducer {
            val s = readSelectedness()
            when {
                s <= 0.001f -> contentColorState.value
                s >= 0.999f -> selectedColorState.value
                else -> lerp(contentColorState.value, selectedColorState.value, s)
            }
        }
    }
    val labelContent = @Composable {
        if (fontCrossfade) {
            val settledMode = remember(index) {
                derivedStateOf {
                    val s = readSelectedness()
                    when {
                        s <= 0.001f -> 0
                        s >= 0.999f -> 2
                        else -> 1
                    }
                }
            }.value
            if (settledMode != 1) {
                Text(
                    item.label,
                    color = if (settledMode == 2) colors.selectedContent else colors.content,
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            } else {
                BasicText(
                    item.label,
                    style = labelStyle,
                    color = colorProducer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        } else {
            BasicText(
                item.label,
                style = labelStyle,
                color = colorProducer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
    }
    if (inlineLabel) {
        InlineTabCell(
            width = readWidth,
            selectedness = readSelectedness,
            extra = extra,
            icon = icon,
            modifier = Modifier.tabSemantics(item.label, isSelected, enabled, onClick),
            label = labelContent,
        )
    } else {
        VerticalTabCell(
            selectedness = readSelectedness,
            showLabels = behavior.showLabels,
            selectedLabelOnly = behavior.selectedLabelOnly,
            icon = icon,
            modifier = Modifier.weight(1f).fillMaxHeight().tabSemantics(item.label, isSelected, enabled, onClick),
            label = labelContent,
        )
    }
}

@Composable
private fun CrossfadeTabIcon(selectedness: () -> Float, unselected: @Composable () -> Unit, selected: @Composable () -> Unit) {
    val selectednessState = rememberUpdatedState(selectedness)
    Layout(
        content = {
            Box(contentAlignment = Alignment.Center) { unselected() }
            Box(contentAlignment = Alignment.Center) { selected() }
        },
    ) { measurables, constraints ->
        val p0 = measurables[0].measure(constraints)
        val p1 = measurables[1].measure(constraints)
        val w = max(p0.width, p1.width)
        val h = max(p0.height, p1.height)
        val x0 = ((w - p0.width) / 2f).roundToInt()
        val y0 = ((h - p0.height) / 2f).roundToInt()
        val x1 = ((w - p1.width) / 2f).roundToInt()
        val y1 = ((h - p1.height) / 2f).roundToInt()
        layout(w, h) {
            val s = selectednessState.value()
            when {
                s <= 0.001f -> p0.place(x0, y0)

                s >= 0.999f -> p1.place(x1, y1)

                else -> {
                    p0.placeWithLayer(x0, y0) { alpha = 1f - s }
                    p1.placeWithLayer(x1, y1) { alpha = s }
                }
            }
        }
    }
}

private fun Modifier.solidMainBarBackground(
    state: TabBarState,
    lift: Animatable<Float, *>,
    behavior: MochiTabBarBehavior,
    colors: MochiTabBarColors,
    dark: Boolean,
    shadows: MochiShadows,
    raisedShadow: MochiMetaballShadow,
    liftedShadow: MochiMetaballShadow,
    barPath: G2PathCache,
    barGlow: MochiGlowState,
    glow: MochiGlowState,
    renderer: MochiMetaballRenderer,
    fusePx: Float,
    hPx: Float,
    padPx: Float,
    barCollapse: () -> Float,
    tabW: () -> Float,
    slot: (Float, Float, Float, Boolean) -> Rect,
): Modifier = this then SolidMainBarDrawElement(
    state = state,
    lift = lift,
    behavior = behavior,
    colors = colors,
    dark = dark,
    shadows = shadows,
    raisedShadow = raisedShadow,
    liftedShadow = liftedShadow,
    barPath = barPath,
    barGlow = barGlow,
    glow = glow,
    renderer = renderer,
    fusePx = fusePx,
    hPx = hPx,
    padPx = padPx,
    barCollapse = barCollapse,
    tabW = tabW,
    slot = slot,
)

private data class SolidMainBarDrawElement(
    val state: TabBarState,
    val lift: Animatable<Float, *>,
    val behavior: MochiTabBarBehavior,
    val colors: MochiTabBarColors,
    val dark: Boolean,
    val shadows: MochiShadows,
    val raisedShadow: MochiMetaballShadow,
    val liftedShadow: MochiMetaballShadow,
    val barPath: G2PathCache,
    val barGlow: MochiGlowState,
    val glow: MochiGlowState,
    val renderer: MochiMetaballRenderer,
    val fusePx: Float,
    val hPx: Float,
    val padPx: Float,
    val barCollapse: () -> Float,
    val tabW: () -> Float,
    val slot: (Float, Float, Float, Boolean) -> Rect,
) : ModifierNodeElement<SolidMainBarDrawNode>() {
    override fun create(): SolidMainBarDrawNode = SolidMainBarDrawNode(
        state = state,
        lift = lift,
        behavior = behavior,
        colors = colors,
        dark = dark,
        shadows = shadows,
        raisedShadow = raisedShadow,
        liftedShadow = liftedShadow,
        barPath = barPath,
        barGlow = barGlow,
        glow = glow,
        renderer = renderer,
        fusePx = fusePx,
        hPx = hPx,
        padPx = padPx,
        barCollapse = barCollapse,
        tabW = tabW,
        slot = slot,
    )

    override fun update(node: SolidMainBarDrawNode) {
        node.state = state
        node.lift = lift
        node.behavior = behavior
        node.colors = colors
        node.dark = dark
        node.shadows = shadows
        node.raisedShadow = raisedShadow
        node.liftedShadow = liftedShadow
        node.barPath = barPath
        node.barGlow = barGlow
        node.glow = glow
        node.renderer = renderer
        node.fusePx = fusePx
        node.hPx = hPx
        node.padPx = padPx
        node.barCollapse = barCollapse
        node.tabW = tabW
        node.slot = slot
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "solidMainBarBackground"
    }
}

private class SolidMainBarDrawNode(
    var state: TabBarState,
    var lift: Animatable<Float, *>,
    var behavior: MochiTabBarBehavior,
    var colors: MochiTabBarColors,
    var dark: Boolean,
    var shadows: MochiShadows,
    var raisedShadow: MochiMetaballShadow,
    var liftedShadow: MochiMetaballShadow,
    var barPath: G2PathCache,
    var barGlow: MochiGlowState,
    var glow: MochiGlowState,
    var renderer: MochiMetaballRenderer,
    var fusePx: Float,
    var hPx: Float,
    var padPx: Float,
    var barCollapse: () -> Float,
    var tabW: () -> Float,
    var slot: (Float, Float, Float, Boolean) -> Rect,
) : Modifier.Node(),
    DrawModifierNode {
    private val bakedPathCache = G2PathCache()
    private var plateLayer: GraphicsLayer? = null
    private var plateRaster: PlatformBackdropRaster? = null
    private var hasBakedRaster = false
    private var bakedLayerW = 0f
    private var bakedLayerH = 0f
    private var prevBar = Rect.Zero
    private var prevShadow: MochiMetaballShadow? = null
    private var bakedBar = Rect.Zero
    private var bakedShadow: MochiMetaballShadow? = null
    private var bakedContainer = Color.Unspecified
    private var bakedShadowColor = Color.Unspecified
    private var bakedDensity = Float.NaN
    private var bakedDir: LayoutDirection? = null
    private var bakedOriginX = 0f
    private var bakedOriginY = 0f
    private var bakedValid = false

    private var lastRaisedFraction = Float.NaN
    private var cachedLerpShadow: MochiMetaballShadow? = null
    private var cachedBarOutlinePath: Path? = null
    private var cachedBarOutline: Outline.Generic? = null
    private var cachedSafeDensity: Density = Density(1f, 1f)

    private fun obtainSafeDensity(d: Float, fs: Float): Density {
        val cur = cachedSafeDensity
        if (cur.density == d && cur.fontScale == fs) return cur
        return Density(d, fs).also { cachedSafeDensity = it }
    }

    override fun ContentDrawScope.draw() {
        val safeDensity = obtainSafeDensity(density, fontScale)
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val s = jellyStretch(state.vel) * behavior.gel
        val lv = lift.value
        val sy = 1f + (lv - 1f) * 0.35f
        val c = barCollapse()
        val ind = slot(state.pos, c, size.width, isRtl)
            .scaleAround((1f + s) * lv, jellyCrossScale(s) * sy)
            .translate(state.offset)
        val grow = max(0f, (ind.height - (hPx - padPx * 2f)) / 2f)
        val base = Rect(-grow, 0f, size.width + grow, hPx).translate(state.offset)
        val bar = Rect(
            min(base.left, ind.left - padPx),
            ind.top - padPx,
            max(base.right, ind.right + padPx),
            ind.bottom + padPx,
        )
        val raised = if (behavior.pressScale > 1f) {
            ((lv - 1f) / (behavior.pressScale - 1f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val tabShadow = when {
            raised <= 0f -> raisedShadow

            raised >= 1f -> liftedShadow

            raised == lastRaisedFraction && cachedLerpShadow != null -> cachedLerpShadow!!

            else -> lerp(shadows.raised, shadows.lifted, raised).resolve(safeDensity, dark).also {
                lastRaisedFraction = raised
                cachedLerpShadow = it
            }
        }

        if (
            bakedValid &&
            bar == bakedBar &&
            tabShadow == bakedShadow &&
            colors.container == bakedContainer &&
            colors.shadow == bakedShadowColor &&
            density == bakedDensity &&
            layoutDirection == bakedDir &&
            plateLayer != null
        ) {
            translate(bakedOriginX, bakedOriginY) {
                if (!hasBakedRaster || plateRaster?.draw(this, bakedLayerW, bakedLayerH) != true) {
                    drawLayer(plateLayer!!)
                }
            }
        } else {
            val stable = bar == prevBar && tabShadow == prevShadow && bar.width > 0f && bar.height > 0f
            prevBar = bar
            prevShadow = tabShadow
            if (!stable) {
                bakedValid = false
                hasBakedRaster = false
                val barP = barPath.get(bar, bar.height / 2f, 1f)
                drawMochiShadow(
                    bar,
                    bar.height / 2f,
                    tabShadow,
                    colors.shadow,
                    opaqueInterior = colors.container.alpha >= 1f,
                )
                drawPath(barP, colors.container)
            } else {
                val bw = bar.width
                val bh = bar.height
                val maxInset = (min(bw, bh) / 2f - 0.5f).coerceAtLeast(0f)
                val inset = tabShadow.ambientInset.coerceIn(0f, maxInset)
                val aReach = max(tabShadow.ambientSigma, 0.5f) * 3f
                val kReach = max(tabShadow.keySigma, 0.5f) * 3f
                val sideReach = max(aReach - inset, kReach).coerceAtLeast(0f)
                val topReach = max(0f, max(aReach - inset - tabShadow.ambientOffset, kReach - tabShadow.keyOffset))
                val bottomReach = max(0f, max(aReach - inset + tabShadow.ambientOffset, kReach + tabShadow.keyOffset))
                val originX = kotlin.math.floor(bar.left - sideReach) - 4f
                val originY = kotlin.math.floor(bar.top - topReach) - 4f
                val endX = ceil(bar.right + sideReach) + 4f
                val endY = ceil(bar.bottom + bottomReach) + 4f
                val layerW = (endX - originX).toInt().coerceAtLeast(1)
                val layerH = (endY - originY).toInt().coerceAtLeast(1)
                val target = plateLayer ?: requireGraphicsContext().createGraphicsLayer().also {
                    it.compositingStrategy = CompositingStrategy.Offscreen
                    plateLayer = it
                }
                target.record(safeDensity, layoutDirection, IntSize(layerW, layerH)) {
                    val localBar = bar.translate(-originX, -originY)
                    val p = bakedPathCache.get(localBar, localBar.height / 2f, 1f)
                    drawMochiShadow(
                        localBar,
                        localBar.height / 2f,
                        tabShadow,
                        colors.shadow,
                        opaqueInterior = colors.container.alpha >= 1f,
                    )
                    drawPath(p, colors.container)
                }
                val raster = plateRaster ?: PlatformBackdropRaster().also { plateRaster = it }
                hasBakedRaster = raster.record(this, target, layerW, layerH)
                bakedLayerW = layerW.toFloat()
                bakedLayerH = layerH.toFloat()
                bakedBar = bar
                bakedShadow = tabShadow
                bakedContainer = colors.container
                bakedShadowColor = colors.shadow
                bakedDensity = density
                bakedDir = layoutDirection
                bakedOriginX = originX
                bakedOriginY = originY
                bakedValid = true
                translate(originX, originY) {
                    if (!hasBakedRaster || raster.draw(this, bakedLayerW, bakedLayerH) != true) {
                        drawLayer(target)
                    }
                }
            }
        }

        if (barGlow.intensity > 0.01f) {
            val barP = barPath.get(bar, bar.height / 2f, 1f)
            val outline = if (cachedBarOutlinePath === barP && cachedBarOutline != null) {
                cachedBarOutline!!
            } else {
                Outline.Generic(barP).also {
                    cachedBarOutlinePath = barP
                    cachedBarOutline = it
                }
            }
            drawGlow(barGlow, outline, barGlow.center, intensityScale = 0.6f, base = colors.container)
        }
        drawTabIndicator(state, ind, tabW(), renderer, colors, glow, fusePx, vertical = false) {
            slot(it, c, size.width, isRtl).translate(state.offset)
        }
        drawContent()
    }

    override fun onDetach() {
        bakedValid = false
        hasBakedRaster = false
        prevBar = Rect.Zero
        prevShadow = null
        plateRaster?.release()
        plateRaster = null
        plateLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        plateLayer = null
    }
}

/** 一帧里标签栏、搜索圆钮 / 搜索框、附件条各自的位置（px，相对整个标签栏区域） */
@Immutable
internal class TabBarFrame(val main: Rect, val search: Rect, val accessory: Rect, val accessoryAlpha: Float)

/**
 * 纯色、玻璃标签栏共用的排布：展开 →（按 [collapse]）滚动收起 →（按 [search] 进度）搜索，逐段插值。
 * 标签栏和搜索圆钮之间始终隔 [gap]，所以途中的融球颈长度不变
 */
internal fun tabBarFrame(
    maxPx: Float,
    barWidth: Float,
    searchSlot: Float,
    rowTop: Float,
    height: Float,
    gap: Float,
    accessoryHeight: Float,
    hasAccessory: Boolean,
    hasSearch: Boolean,
    collapse: Float,
    search: Float,
): TabBarFrame {
    val rowW = barWidth + searchSlot
    val left = (maxPx - rowW) / 2f
    val y1 = rowTop + height
    val eMain = Rect(left, rowTop, left + barWidth, y1)
    val eSearch = Rect(eMain.right + gap, rowTop, eMain.right + gap + height, y1)
    val eAcc = Rect(left, 0f, left + rowW, accessoryHeight)
    // 收起：有附件条时小圆贴左、搜索贴右、附件条填满中间；没有附件条时小圆留在原来的左端
    val cLeft = if (hasAccessory) 0f else left
    val cMain = Rect(cLeft, rowTop, cLeft + height, y1)
    val cSearch = if (hasAccessory) {
        Rect(maxPx - height, rowTop, maxPx, y1)
    } else {
        Rect(cMain.right + gap, rowTop, cMain.right + gap + height, y1)
    }
    val cAcc = Rect(cMain.right + gap, rowTop, if (hasSearch) cSearch.left - gap else maxPx, y1)
    val sMain = Rect(0f, rowTop, height, y1)
    val sSearch = Rect(height + gap, rowTop, maxPx, y1)
    return TabBarFrame(
        main = lerpRect(lerpRect(eMain, cMain, collapse), sMain, search),
        search = lerpRect(lerpRect(eSearch, cSearch, collapse), sSearch, search),
        accessory = lerpRect(eAcc, cAcc, collapse),
        accessoryAlpha = (1f - search).coerceIn(0f, 1f),
    )
}

/** 放在 [rect] 给的位置、大小（单节点测量 + `placeWithLayer` 独立显示列表边界，每帧只重新布局，不重组） */
internal fun Modifier.placedAt(rect: () -> Rect): Modifier = this then PlacedAtElement(rect)

private data class PlacedAtElement(val rect: () -> Rect) : ModifierNodeElement<PlacedAtNode>() {
    override fun create(): PlacedAtNode = PlacedAtNode(rect)

    override fun update(node: PlacedAtNode) {
        node.rect = rect
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "placedAt"
    }
}

private class PlacedAtNode(var rect: () -> Rect) :
    Modifier.Node(),
    LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val r = rect()
        val w = r.width.roundToInt().coerceAtLeast(0)
        val h = r.height.roundToInt().coerceAtLeast(0)
        val p = measurable.measure(Constraints.fixed(w, h))
        return layout(w, h) {
            val cur = rect()
            p.placeWithLayer(cur.left.roundToInt(), cur.top.roundToInt())
        }
    }
}

/** 标签栏和搜索圆钮 / 附件条之间的间距 */
internal val SideGap = 8.dp

/** 附件条展开时的高度 */
internal val AccessoryHeight = 48.dp

/** 进入 / 退出搜索途中，标签栏和搜索框之间融球颈的最大半径 */
private val LinkFuse = 14.dp

private val BarPadding = 4.dp

/** 两种导航共用尾滴比例与融合上限。沿运动方向取步长，沿短轴限制融球颈。 */
internal inline fun DrawScope.drawTabIndicator(
    state: TabBarState,
    ind: Rect,
    step: Float,
    renderer: MochiMetaballRenderer,
    colors: MochiTabBarColors,
    glow: MochiGlowState,
    fusePx: Float,
    vertical: Boolean,
    cornerRadiusPx: Float = Float.NaN,
    tailCell: (Float) -> Rect,
) {
    // 选中块后面拖着的水滴：一开始就比选中块小一圈（藏在选中块里面，探出来时已经是一滴），
    // 离得越远越小，和选中块之间拉出融球颈。
    // smin(a, b, k) 在 |a-b| < k 的地方都会往外胀 (k-|a-b|)²/4k。选中块平直的上下沿外面 |a-b| 恰好是
    // 两者半高差 hd，所以只有 k ≤ hd 才完全不胀（以前按「最多胀 k/4」封顶是错的，点快了交界处会鼓起来）。
    // 水滴高度按这一帧选中块的实际高度算（果冻压扁时也跟着变矮），hd 始终够大，颈不会太细
    if (colors.indicator.alpha <= 0.001f) return
    val tailPosition = state.dropletPosition
    val gap = abs(state.pos - tailPosition)
    val activeGlow = glow.intensity > 0.01f
    val maxIndRadius = min(ind.width, ind.height) / 2f
    val indRadius = if (cornerRadiusPx.isNaN()) maxIndRadius else cornerRadiusPx.coerceIn(0f, maxIndRadius)
    val useMetaball = fusePx > 0f &&
        (gap > 0.03f || (activeGlow && supportsShaders && MochiGraphics.shaders))
    if (useMetaball) {
        val k = lerp(0.66f, 0.45f, smoothstep(0.3f, 1.4f, gap))
        val cell = tailCell(tailPosition)
        val hw = (if (vertical) ind.width else cell.width) * k / 2f
        val hh = (if (vertical) cell.height else ind.height) * k / 2f
        val drop = Rect(cell.center.x - hw, cell.center.y - hh, cell.center.x + hw, cell.center.y + hh)
        val maxDropRadius = min(drop.width, drop.height) / 2f
        val dropRadius = if (cornerRadiusPx.isNaN()) maxDropRadius else (indRadius * k).coerceIn(0f, maxDropRadius)
        val fuseCap = max(0f, if (vertical) ind.width - drop.width else ind.height - drop.height) / 2f * 0.95f
        val fuse = fusePx * proximityFuse(drop, ind, step * 1.1f) * smoothstep(0.03f, 0.2f, gap)
        drawMochiMetaball(
            renderer,
            MochiMetaballFrame(
                a = MochiBlob(drop, dropRadius),
                b = MochiBlob(ind, indRadius),
                fuse = min(fuse, fuseCap),
                blend = 0f,
            ),
            obtainIndicatorMetaballColors(colors.indicator),
            glow = glow,
        )
    } else {
        val path = renderer.pathB.get(ind, indRadius, 1f)
        drawPath(path, colors.indicator)
        if (activeGlow) {
            drawGlow(glow, obtainIndicatorOutline(path), glow.center, base = colors.indicator)
        }
    }
}

private class IndicatorDrawScratch {
    var lastColor: Color = Color.Unspecified
    var metaballColors: MochiMetaballColors = MochiMetaballColors(Color.Unspecified, Color.Unspecified, Color.Transparent)
    var lastPath: Path? = null
    var outline: Outline.Generic? = null
}

private val indicatorScratchLocal = object : ThreadLocal<IndicatorDrawScratch>() {
    override fun initialValue(): IndicatorDrawScratch = IndicatorDrawScratch()
}

internal fun obtainIndicatorMetaballColors(indicator: Color): MochiMetaballColors {
    val s = indicatorScratchLocal.get()!!
    if (s.lastColor == indicator && s.metaballColors.a == indicator) return s.metaballColors
    return MochiMetaballColors(indicator, indicator, Color.Transparent).also {
        s.lastColor = indicator
        s.metaballColors = it
    }
}

internal fun obtainIndicatorOutline(path: Path): Outline.Generic {
    val s = indicatorScratchLocal.get()!!
    val existing = s.outline
    if (existing != null && s.lastPath === path) return existing
    return Outline.Generic(path).also {
        s.lastPath = path
        s.outline = it
    }
}
