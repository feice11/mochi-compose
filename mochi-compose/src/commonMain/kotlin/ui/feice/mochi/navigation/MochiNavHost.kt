// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.anim.animateToSteady
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.anim.stopSteady
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.WindowBackdropDemand
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackEventCompat
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.PredictiveBackHandler

private val DefaultClipSpring: AnimationSpec<Float> = MochiSprings.smooth(350, visibilityThreshold = 0.0002f)

/**
 * 页面转场的手感。
 * @param open 打开（来源 → 整屏）的缩放弹簧
 * @param close 关闭（整屏 / 松手时的画面 → 来源）的缩放弹簧（默认带 0.1 微回弹）
 * @param cancel 预测性返回取消后弹回整屏的临界阻尼弹簧
 * @param push 侧推（没有来源的 push / pop）的弹簧：临界阻尼，不回弹
 * @param underScale 来源转场的背景比例，默认 1 保持原位；显式小于 1 可启用旧的景深缩放
 * @param backScale 外部测试直接改 back 时的预演缩放比
 * @param scrim 侧推时下层页面被压住盖上的暗色
 * @param sourceScrim 一镜到底（从来源打开）时下层页面盖上的暗色
 * @param backdrop 从来源打开的转场最底下的底色
 * @param pushBackdrop 侧推转场最底下的底色
 * @param openMove 打开（来源 → 整屏）的位移与显影弹簧
 * @param closeMove 关闭（整屏 → 来源）的位移弹簧（默认带 0.1 微回弹）
 */
@Immutable
public data class MochiNavSpec(
    val open: AnimationSpec<Float>,
    val close: AnimationSpec<Float>,
    val cancel: AnimationSpec<Float>,
    val underScale: Float = 1f,
    val backScale: Float = 0.86f,
    val scrim: Color = Color.Black.copy(alpha = 0.18f),
    val backdrop: Color = Color.Black,
    val push: AnimationSpec<Float> = MochiMotionTokens.Page,
    val pushBackdrop: Color = Color.Unspecified,
    val openMove: AnimationSpec<Float> = MochiSprings.smooth(375, visibilityThreshold = 0.0002f),
    val closeMove: AnimationSpec<Float> = MochiSprings.smooth(350, extraBounce = 0.1, visibilityThreshold = 0.00002f),
    val sourceScrim: Color = Color.Black.copy(alpha = 0.36f),
)

/** 页面打开、返回及手势取消时的转场参数。 */
public object MochiNavDefaults {
    /** 配置页面进出、取消返回的动画和前后页的缩放比例。 */
    @Composable
    public fun spec(
        open: AnimationSpec<Float> = MochiSprings.smooth(350, visibilityThreshold = 0.0002f),
        close: AnimationSpec<Float> = MochiSprings.smooth(350, extraBounce = 0.1, visibilityThreshold = 0.00002f),
        cancel: AnimationSpec<Float> = MochiMotions.responseSpring(0.35f, 1f),
        underScale: Float = 1f,
        backScale: Float = 0.86f,
        scrim: Color = Color.Black.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.4f else 0.18f),
        backdrop: Color = Color.Black,
        push: AnimationSpec<Float> = MochiMotionTokens.Page,
        pushBackdrop: Color = MochiDefaults.groupedBackground(),
        openMove: AnimationSpec<Float> = MochiSprings.smooth(375, visibilityThreshold = 0.0002f),
        closeMove: AnimationSpec<Float> = MochiSprings.smooth(350, extraBounce = 0.1, visibilityThreshold = 0.00002f),
        sourceScrim: Color = Color.Black.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.6f else 0.36f),
    ): MochiNavSpec = remember(
        open, close, cancel, underScale, backScale, scrim, backdrop, push, pushBackdrop, openMove, closeMove, sourceScrim,
    ) {
        MochiNavSpec(open, close, cancel, underScale, backScale, scrim, backdrop, push, pushBackdrop, openMove, closeMove, sourceScrim)
    }

    /** 当前运行平台的默认页面转场预设（Android 为 [MochiPageTransition.IosPush]，Desktop 为 [MochiPageTransition.DesktopVertical]）。 */
    public fun defaultTransition(): MochiPageTransition = MochiPageTransition.PlatformDefault
}

/**
 * 页面容器：显示 [navigator] 栈顶的页面，处理 Cirro 连续容器变形转场、共享元素飞行和 1:1 跟手预测性返回。
 */
@Composable
public fun MochiNavHost(
    navigator: MochiNavigator,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    content: @Composable (route: String) -> Unit,
) {
    MochiNavHostImpl(
        navigator = navigator,
        defaultTransition = MochiNavDefaults.defaultTransition(),
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = 1f,
        pageTransition = null,
        content = content,
    )
}

/**
 * 按路由动态指定 [MochiPageTransition] 预设的 [MochiNavHost] 重载。
 * 当 [pageTransition] 返回 `null` 时回退至 [defaultTransition]（平台默认值）。
 */
@Composable
public fun MochiNavHost(
    navigator: MochiNavigator,
    pageTransition: (route: String) -> MochiPageTransition?,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    defaultTransition: MochiPageTransition = MochiNavDefaults.defaultTransition(),
    durationScale: Float = 1f,
    content: @Composable (route: String) -> Unit,
) {
    MochiNavHostImpl(
        navigator = navigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = durationScale,
        pageTransition = pageTransition,
        content = content,
    )
}

/**
 * 支持显式指定宿主默认转场 [defaultTransition]、按路由映射 [pageTransition] 与动画时长倍率 [durationScale] 的 [MochiNavHost] 重载。
 */
@Composable
public fun MochiNavHost(
    navigator: MochiNavigator,
    defaultTransition: MochiPageTransition,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    durationScale: Float = 1f,
    pageTransition: ((route: String) -> MochiPageTransition?)? = null,
    content: @Composable (route: String) -> Unit,
) {
    MochiNavHostImpl(
        navigator = navigator,
        defaultTransition = defaultTransition,
        modifier = modifier,
        spec = spec,
        corners = corners,
        predictiveBack = predictiveBack,
        windowGlass = windowGlass,
        durationScale = durationScale,
        pageTransition = pageTransition,
        content = content,
    )
}

@Composable
private fun MochiNavHostImpl(
    navigator: MochiNavigator,
    defaultTransition: MochiPageTransition,
    modifier: Modifier = Modifier,
    spec: MochiNavSpec = MochiNavDefaults.spec(),
    corners: MochiScreenCorners? = null,
    predictiveBack: Boolean = LocalMochiPredictiveBack.current,
    windowGlass: Boolean = true,
    durationScale: Float = 1f,
    pageTransition: ((route: String) -> MochiPageTransition?)? = null,
    content: @Composable (route: String) -> Unit,
) {
    val holder = rememberSaveableStateHolder()
    val screenCorners = rememberMochiScreenCorners()
    val surface = LocalMochiNavSurface.current
    val scope = rememberCoroutineScope()
    val graphicsContext = LocalGraphicsContext.current
    val geo = remember(navigator) { NavGeometry(navigator) }
    geo.spec = spec
    geo.isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    navigator.hostDefaultTransition = defaultTransition
    navigator.hostPageTransition = pageTransition
    SideEffect {
        navigator.hostDefaultTransition = defaultTransition
        navigator.hostPageTransition = pageTransition
    }
    val effectiveDurationScale by rememberUpdatedState(
        (if (durationScale.isFinite()) durationScale.coerceAtLeast(0f) else 1f) * navigator.durationScale,
    )
    val framePeriod = rememberFramePeriodNanos()
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val isDarkTheme = MochiTheme.colorScheme.isDark
    val pushBackdrop = spec.pushBackdrop.takeOrElse { MochiDefaults.groupedBackground() }
    val density = LocalDensity.current
    val contentBlurPx = with(density) { ContentBlur.toPx() }
    geo.defaultCorners = corners ?: screenCorners
    geo.enclosingCorners = if (corners == null) surface?.corners else null
    geo.glassOpaque = surface?.takeIf { it.glass != null }?.opaque
    geo.inPanel = surface != null
    geo.fallbackCorner = if (corners == null && surface == null && platformUsesSlideFallbackCorner) {
        with(density) { SlideFallbackCorner.toPx() }
    } else {
        0f
    }

    DisposableEffect(navigator, graphicsContext) {
        onDispose {
            navigator.entries.forEach { it.callerSnapshot?.dispose(graphicsContext) }
            geo.hostCoords = null
        }
    }

    val predictiveBackEntry = remember { arrayOfNulls<MochiNavEntry>(1) }
    NavOrphanStateCleaner(navigator, holder)
    BackHandler(enabled = !predictiveBack && navigator.canPop) { navigator.pop() }
    PredictiveBackHandler(enabled = predictiveBack && navigator.canPop) { events ->
        val e = navigator.entries.lastOrNull { !it.closing }
        if (e == null || navigator.under(e) == null) {
            events.collect { }
            return@PredictiveBackHandler
        }
        val hasSource = e.source != null
        var initialized = false
        var ignorePreview = false
        var useSideExit = false
        var touchXMoved = false
        var startX = 0f
        var startY = 0f
        var startP = 1f
        var startM = 1f
        var startC = 1f
        var startSide = 0f
        var targetDrag = 0f
        var prevU = 0f
        var rawVelU = 0f
        var lastEventNanos = 0L
        val springState = FloatArray(2) // [0] = curDrag, [1] = velDrag
        val dragSignal = Channel<Unit>(Channel.CONFLATED)
        var driverJob: Job? = null

        try {
            coroutineScope {
                events.collect { ev ->
                    if (!initialized) {
                        initialized = true
                        if (ev.swipeEdge == BackEventCompat.EDGE_RIGHT) {
                            // 右边缘滑动完全不触发预测性返回预览：页面保持静止、零离屏开销，仅在完成手势后执行标准 pop()
                            ignorePreview = true
                            return@collect
                        }
                        startX = ev.touchX
                        startY = ev.touchY
                        startP = e.progress.value.coerceIn(0f, 1f)
                        startM = e.move.value.coerceAtLeast(0f)
                        startC = effectiveClip(e).coerceIn(0f, 1f)
                        e.beginBarMotion(returning = true)
                        e.backEdge = ev.swipeEdge
                        e.started = true
                        e.backActive = true
                        e.steadyVel.fill(0f)
                        predictiveBackEntry[0] = e

                        if (hasSource) {
                            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
                            if (snap != null && snap.hasVisibleCaller(geo.size)) {
                                snap.beginReturn(startM, geo.currentVisualTopLeft(e))
                                e.callerReturnStarted = true
                                e.clipIndependent = true
                            } else {
                                useSideExit = true
                                snap?.resumeOpen(startM)
                                e.clipIndependent = true
                                val sideExit = e.callerSideExit ?: CallerSideExit(startM, startP, startC).also {
                                    e.callerSideExit = it
                                }
                                startSide = sideExit.progress.value.coerceIn(0f, 1f)
                            }
                        }

                        val sideMode = useSideExit
                        val clampedStartM = startM.coerceIn(0f, 1f)
                        val sharedBarSlide = !hasSource && navigator.effectiveTransition(e).usesHorizontalSharedBar
                        driverJob = launch(start = CoroutineStart.UNDISPATCHED) {
                            if (!hasSource) {
                                e.progress.stopSteady()
                                if (sharedBarSlide) e.barMotion.takeOver(startP)
                            } else {
                                e.progress.stopSteady()
                                e.move.stopSteady()
                                e.clip.stopSteady()
                                if (sideMode) e.callerSideExit?.progress?.stopSteady()
                            }
                            val defaultDt = framePeriod.coerceIn(4_000_000L, 16_666_667L) / 1e9f
                            var lastFrameNanos = 0L
                            while (true) {
                                if (abs(targetDrag - springState[0]) <= 1e-4f && abs(springState[1]) <= 1e-3f) {
                                    springState[0] = targetDrag
                                    springState[1] = 0f
                                    lastFrameNanos = 0L
                                    dragSignal.receive()
                                }
                                val instant = reduceMotion ||
                                    (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f
                                val frameNanos = withFrameNanos { it }
                                if (instant) {
                                    springState[0] = targetDrag
                                    springState[1] = 0f
                                    lastFrameNanos = frameNanos
                                } else {
                                    val dt = if (lastFrameNanos == 0L) {
                                        defaultDt
                                    } else {
                                        ((frameNanos - lastFrameNanos) / 1e9f).coerceIn(1e-4f, 0.05f)
                                    }
                                    lastFrameNanos = frameNanos
                                    stepBackFollowSpring(springState, targetDrag, dt)
                                }
                                val cur = springState[0]
                                if (!hasSource) {
                                    val nextP = (startP - cur).coerceIn(0f, 1f)
                                    e.progress.snapTo(nextP)
                                    if (sharedBarSlide) e.barMotion.dragTo(nextP)
                                } else if (sideMode) {
                                    e.callerSideExit?.progress?.snapTo((startSide + cur).coerceIn(0f, 1f))
                                } else {
                                    e.progress.snapTo((startP - cur).coerceIn(0f, 1f))
                                    e.move.snapTo((clampedStartM - cur).coerceIn(0f, 1f))
                                    e.clip.snapTo((startC - cur).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    if (ignorePreview) return@collect

                    val w = geo.size.width.coerceAtLeast(1f)
                    val rawDx = ev.touchX - startX
                    if (abs(rawDx) > 0.5f) touchXMoved = true
                    e.backEdge = ev.swipeEdge
                    if (e.back.value != 0f) e.backDy = ev.touchY - startY

                    val sourceMorph = hasSource && !useSideExit
                    val span = if (sourceMorph) (w - startX).coerceAtLeast(1f) else w
                    val u = if (touchXMoved) {
                        rawDx.coerceAtLeast(0f) / span
                    } else {
                        ev.progress.coerceAtLeast(0f)
                    }

                    val now = System.nanoTime()
                    if (lastEventNanos != 0L) {
                        val dt = (now - lastEventNanos) / 1e9f
                        if (dt in 1e-3f..0.2f) {
                            val instVel = ((u - prevU) / dt).coerceIn(-12f, 12f)
                            rawVelU = rawVelU * 0.5f + instVel * 0.5f
                        } else if (dt > 0.2f) {
                            rawVelU = 0f
                        }
                    }
                    lastEventNanos = now
                    prevU = u

                    targetDrag = dampedBackDrag(u, sourceMorph = sourceMorph)
                    dragSignal.trySend(Unit)
                }
                driverJob?.cancel()
                driverJob = null
                dragSignal.close()
            }

            if (e in navigator.entries && !e.closing) {
                val isTop = navigator.entries.lastOrNull { !it.closing } === e
                if (ignorePreview) {
                    if (isTop) navigator.pop()
                } else if (isTop) {
                    val springVelP = -springState[1]
                    val activeRawVelU = if (lastEventNanos != 0L && (System.nanoTime() - lastEventNanos) <= 80_000_000L) {
                        rawVelU.coerceAtLeast(0f)
                    } else {
                        0f
                    }
                    val releaseVelP = min(springVelP, -activeRawVelU * 0.75f).coerceIn(-8f, 0f)
                    if (!hasSource) {
                        e.releaseVelocity = releaseVelP
                        navigator.pop()
                    } else if (useSideExit) {
                        navigator.pop()
                        e.sideExitVelocity = max(springState[1], activeRawVelU * 0.75f).coerceIn(0f, 8f)
                    } else {
                        navigator.pop()
                        e.turnVelocity = releaseVelP
                        e.turnMoveVelocity = releaseVelP
                        e.turnClipVelocity = releaseVelP
                    }
                } else {
                    restoreCancelledBack(
                        scope = scope,
                        e = e,
                        geo = geo,
                        useSideExit = useSideExit,
                        velP = 0f,
                        velM = 0f,
                        velC = 0f,
                        velSide = 0f,
                        framePeriod = framePeriod,
                        durationScale = effectiveDurationScale,
                    )
                }
            }
        } catch (c: CancellationException) {
            driverJob?.cancel()
            driverJob = null
            dragSignal.close()
            if (predictiveBackEntry[0] === e) predictiveBackEntry[0] = null
            if (initialized && !ignorePreview) {
                e.backActive = false
                if (e in navigator.entries && !e.closing) {
                    val cancelVelP = (-springState[1]).coerceAtLeast(0f)
                    val cancelVelSide = springState[1].coerceAtMost(0f)
                    restoreCancelledBack(
                        scope = scope,
                        e = e,
                        geo = geo,
                        useSideExit = useSideExit,
                        velP = cancelVelP,
                        velM = cancelVelP,
                        velC = cancelVelP,
                        velSide = cancelVelSide,
                        framePeriod = framePeriod,
                        durationScale = effectiveDurationScale,
                    )
                }
            }
            throw c
        } finally {
            driverJob?.cancel()
            dragSignal.close()
            if (predictiveBackEntry[0] === e) predictiveBackEntry[0] = null
            if (initialized && !ignorePreview) {
                e.backActive = false
            }
        }
    }

    val windowBackdrop = if (windowGlass && surface == null && LocalGlassSources.current.window == null && MochiTheme.materials.anyGlass) {
        rememberMochiBackdrop(MochiDefaults.groupedBackground())
    } else {
        null
    }
    val demand = remember(windowBackdrop) { WindowBackdropDemand() }
    val windowSource = remember(windowBackdrop, demand) { windowBackdrop?.let { GlassSource(it.layer, it.face, demand) } }
    val currentGlassSources = LocalGlassSources.current
    val providedGlassSources = remember(currentGlassSources, windowSource) {
        currentGlassSources.copy(window = windowSource ?: currentGlassSources.window)
    }
    val barScratch = remember(navigator) { SharedBarScratch() }
    val barFrameState = remember(navigator, contentBlurPx, barScratch) {
        derivedStateOf {
            val w = geo.size.width
            if (w <= 0f || !navigator.hasSlideTransition) null else sharedBarFrame(navigator, w, contentBlurPx, barScratch)
        }
    }

    CompositionLocalProvider(
        LocalMochiNavigator provides navigator,
        LocalMochiNavSurface provides null,
        LocalMochiPredictiveBack provides predictiveBack,
        LocalGlassSources provides providedGlassSources,
    ) {
        Box(
            modifier
                .fillMaxSize()
                .onGloballyPositioned { geo.hostCoords = it }
                .then(
                    if (surface == null) {
                        Modifier.drawWithContent {
                            if (navigator.isTransitioning) {
                                clipRect { this@drawWithContent.drawContent() }
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                            .layout { measurable, constraints ->
                                val h = if (navigator.isTransitioning) surface.height() else constraints.maxHeight
                                val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                                layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                            }
                            .drawWithContent {
                                if (!navigator.isTransitioning) {
                                    drawContent()
                                    return@drawWithContent
                                }
                                val visibleH = surface.height().toFloat()
                                if (visibleH < size.height - 0.5f) {
                                    clipRect(bottom = visibleH) { this@drawWithContent.drawContent() }
                                } else {
                                    drawContent()
                                }
                            }
                    },
                )
                .onSizeChanged { geo.size = it.toSize() }
                .drawBehind {
                    val hasStackedSheet = navigator.entries.any {
                        it.source == null && navigator.under(it) != null && !navigator.effectiveTransition(it).hidesUnderlyingAtRest
                    }
                    if (!navigator.isTransitioning && !hasStackedSheet) return@drawBehind
                    drawRect(
                        resolveNavCanvasColor(
                            navigator = navigator,
                            geo = geo,
                            pushBackdrop = pushBackdrop,
                            isDarkTheme = isDarkTheme,
                            hasStackedSheet = hasStackedSheet,
                        ),
                    )
                },
        ) {
            WindowBackdropHost(
                backdrop = windowBackdrop,
                demand = demand,
                navigator = navigator,
                geo = geo,
                pushBackdrop = pushBackdrop,
                isDarkTheme = isDarkTheme,
            ) {
                val entries = navigator.entries
                val n = entries.size
                var first = (n - 2).coerceAtLeast(0)
                while (first > 0 &&
                    (entries[first + 1].inTransition || !navigator.effectiveTransition(entries[first + 1]).hidesUnderlyingAtRest)
                ) {
                    first--
                }
                for (i in 0 until n) {
                    val e = entries[i]
                    key(e.id) {
                        val steadyVel = e.steadyVel
                        LaunchedEffect(e) {
                            snapshotFlow { e.backActive }.collect { active ->
                                if (active) steadyVel.fill(0f)
                            }
                        }
                        if (i >= first) {
                            if (e.source != null) {
                                val showSourceScrim by remember(e, geo) {
                                    derivedStateOf { !e.callerTargetLost && !geo.isHidden(e) && geo.nav.under(e) != null }
                                }
                                if (showSourceScrim) {
                                    Spacer(
                                        Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {}
                                            .drawBehind { geo.drawSourceScrimUnder(e, this) },
                                    )
                                }
                            }
                            EntryLayer(e, geo, surface, framePeriod, pushBackdrop) {
                                holder.SaveableStateProvider(e.id) {
                                    CompositionLocalProvider(LocalMochiNavEntry provides e) { content(e.route) }
                                }
                            }
                            val showSlideScrim by remember(e, geo) {
                                derivedStateOf { !geo.inPanel && !geo.isHidden(e) && geo.hasActiveSlideScrimOver(e) }
                            }
                            if (showSlideScrim) {
                                Spacer(
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { geo.applySlideScrimLayer(e, this) }
                                        .drawBehind { geo.drawSlideScrimOverlay(e, this) },
                                )
                            }
                        }
                        LaunchedEffect(e, e.closing, e.callerTargetLost) {
                            val slide = e.source == null
                            val tr = navigator.effectiveTransition(e)
                            val useSharedBar = slide && tr.usesHorizontalSharedBar
                            val isMaterialMorph = !slide && tr == MochiPageTransition.MaterialContainerTransform
                            val isCardLiftMorph = !slide && tr == MochiPageTransition.MochiCardLift
                            val openScaleSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Present
                                else -> geo.spec.open
                            }
                            val closeScaleSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                else -> geo.spec.close
                            }
                            val openMoveSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Present
                                else -> geo.spec.openMove
                            }
                            val closeMoveSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                else -> geo.spec.closeMove
                            }
                            val turnV = if (e.turnVelocity != 0f) e.turnVelocity else steadyVel[0]
                            val turnMoveV = if (e.turnMoveVelocity != 0f) e.turnMoveVelocity else steadyVel[1]
                            val turnClipV = if (e.turnClipVelocity != 0f) e.turnClipVelocity else steadyVel[2]
                            e.turnVelocity = 0f
                            e.turnMoveVelocity = 0f
                            e.turnClipVelocity = 0f
                            val openClipSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                geo.spec.open is SpringSpec<*> -> DefaultClipSpring
                                else -> geo.spec.open
                            }
                            val closeClipSpec = when {
                                isMaterialMorph -> MaterialContainerMorphSpring
                                isCardLiftMorph -> MochiMotionTokens.Page
                                geo.spec.close is SpringSpec<*> -> DefaultClipSpring
                                else -> geo.spec.close
                            }

                            if (!e.closing) {
                                if (e.progress.value == 0f && !e.started && !reduceMotion) awaitFrameSettle(framePeriod)
                                if (e.closing) return@LaunchedEffect
                                if (useSharedBar) {
                                    e.beginBarMotion(returning = false)
                                } else if (slide) {
                                    e.barMotion.snapTo(1f)
                                }
                                e.started = true
                                if (!slide) geo.ensureCallerSnapshot(e)
                                val mult = effectiveDurationScale
                                if (reduceMotion || mult <= 0f) {
                                    steadyVel.fill(0f)
                                    e.move.snapTo(1f)
                                    e.clip.snapTo(1f)
                                    e.progress.snapTo(1f)
                                    if (slide) e.barMotion.snapTo(1f)
                                    e.clipIndependent = false
                                    return@LaunchedEffect
                                }
                                e.beginAnimating()
                                try {
                                    if (slide) {
                                        val enterSpec = tr.enterSpring(geo.spec)
                                        if (e.progress.value != 1f || (useSharedBar && !e.barMotion.atRest(1f)) || turnV != 0f) {
                                            coroutineScope {
                                                val barJob = if (useSharedBar) {
                                                    launch {
                                                        e.barMotion.animateTo(1f, framePeriod, durationMultiplier = mult)
                                                    }
                                                } else {
                                                    null
                                                }
                                                val animJob = launch {
                                                    e.progress.animateToSteady(
                                                        target = 1f,
                                                        spec = enterSpec,
                                                        initialVelocity = turnV,
                                                        framePeriodNanos = framePeriod,
                                                        durationMultiplier = mult,
                                                    ) {
                                                        steadyVel[0] = it
                                                    }
                                                }
                                                val watchJob = launch {
                                                    snapshotFlow { e.backActive }.first { it }
                                                    steadyVel.fill(0f)
                                                    barJob?.cancel()
                                                    animJob.cancel()
                                                }
                                                animJob.join()
                                                barJob?.join()
                                                watchJob.cancel()
                                            }
                                        }
                                        if (!e.closing && !e.backActive && e.progress.value == 1f &&
                                            (!useSharedBar || e.barMotion.atRest(1f))
                                        ) {
                                            steadyVel.fill(0f)
                                        }
                                    } else {
                                        if (!e.clipIndependent) {
                                            e.clip.snapTo(effectiveClip(e))
                                            e.clipIndependent = true
                                        }
                                        coroutineScope {
                                            val animJob = launch {
                                                coroutineScope {
                                                    if (e.move.value != 1f || turnMoveV != 0f) {
                                                        launch {
                                                            e.move.animateToSteady(
                                                                target = 1f,
                                                                spec = openMoveSpec,
                                                                initialVelocity = turnMoveV,
                                                                framePeriodNanos = framePeriod,
                                                                durationMultiplier = mult,
                                                            ) {
                                                                steadyVel[1] = it
                                                            }
                                                        }
                                                    }
                                                    if (e.clip.value != 1f || turnClipV != 0f) {
                                                        launch {
                                                            e.clip.animateToSteady(
                                                                target = 1f,
                                                                spec = openClipSpec,
                                                                initialVelocity = turnClipV,
                                                                framePeriodNanos = framePeriod,
                                                                durationMultiplier = mult,
                                                            ) {
                                                                steadyVel[2] = it
                                                            }
                                                        }
                                                    }
                                                    if (e.progress.value != 1f || turnV != 0f) {
                                                        launch {
                                                            e.progress.animateToSteady(
                                                                target = 1f,
                                                                spec = openScaleSpec,
                                                                initialVelocity = turnV,
                                                                framePeriodNanos = framePeriod,
                                                                durationMultiplier = mult,
                                                            ) {
                                                                steadyVel[0] = it
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            val watchJob = launch {
                                                snapshotFlow { e.backActive }.first { it }
                                                steadyVel.fill(0f)
                                                animJob.cancel()
                                            }
                                            animJob.join()
                                            watchJob.cancel()
                                        }
                                        if (!e.closing && !e.backActive &&
                                            e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f
                                        ) {
                                            steadyVel.fill(0f)
                                            e.clipIndependent = false
                                        }
                                    }
                                } finally {
                                    if (e.backActive) steadyVel.fill(0f)
                                    e.endAnimating()
                                }
                                return@LaunchedEffect
                            }

                            val mult = effectiveDurationScale
                            if (reduceMotion || mult <= 0f) {
                                steadyVel.fill(0f)
                                e.progress.snapTo(0f)
                                if (slide) e.barMotion.snapTo(0f)
                                e.move.snapTo(0f)
                                e.clip.snapTo(0f)
                                e.back.snapTo(0f)
                                if (!e.closing) return@LaunchedEffect
                                navigator.remove(e)
                                holder.removeState(e.id)
                                navigator.onClosed()
                                return@LaunchedEffect
                            }
                            if (slide) {
                                val v = e.releaseVelocity
                                e.releaseVelocity = 0f
                                val initV = if (v != 0f) v else turnV
                                val exitSpec = tr.exitSpring(geo.spec)
                                e.beginAnimating()
                                try {
                                    coroutineScope {
                                        if (useSharedBar) {
                                            launch {
                                                e.barMotion.animateTo(0f, framePeriod, v, durationMultiplier = mult)
                                            }
                                        } else {
                                            e.barMotion.snapTo(0f)
                                        }
                                        e.progress.animateToSteady(
                                            target = 0f,
                                            spec = exitSpec,
                                            initialVelocity = initV,
                                            framePeriodNanos = framePeriod,
                                            durationMultiplier = mult,
                                        ) { steadyVel[0] = it }
                                    }
                                } finally {
                                    e.endAnimating()
                                }
                                if (!e.closing) return@LaunchedEffect
                                navigator.remove(e)
                                holder.removeState(e.id)
                                navigator.onClosed()
                                return@LaunchedEffect
                            }

                            if (e.callerTargetLost) {
                                steadyVel.fill(0f)
                                e.progress.snapTo(0f)
                                e.move.snapTo(0f)
                                e.clip.snapTo(0f)
                                e.back.snapTo(0f)
                                e.callerReturnStarted = false
                                snapshotFlow { !e.callerGestureActive || !e.closing }.first { it }
                                if (!e.closing) return@LaunchedEffect
                                navigator.remove(e)
                                holder.removeState(e.id)
                                navigator.onClosed()
                                return@LaunchedEffect
                            }

                            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
                            var side = e.callerSideExit
                            if (side == null && !e.callerReturnStarted) {
                                if (snap != null) {
                                    if (!snap.hasVisibleCaller(geo.size)) {
                                        withFrameNanos { }
                                    }
                                    if (!e.closing) return@LaunchedEffect
                                    if (!snap.hasVisibleCaller(geo.size)) {
                                        side = CallerSideExit(e.move.value, e.progress.value, effectiveClip(e)).also {
                                            e.callerSideExit = it
                                        }
                                    } else {
                                        snap.beginReturn(e.move.value, geo.currentVisualTopLeft(e))
                                        e.callerReturnStarted = true
                                    }
                                } else {
                                    side = CallerSideExit(e.move.value, e.progress.value, effectiveClip(e)).also {
                                        e.callerSideExit = it
                                    }
                                }
                            }

                            e.beginAnimating()
                            try {
                                if (side != null) {
                                    val sv = e.sideExitVelocity
                                    e.sideExitVelocity = 0f
                                    side.progress.animateToSteady(
                                        target = 1f,
                                        spec = geo.spec.push,
                                        initialVelocity = sv,
                                        framePeriodNanos = framePeriod,
                                        durationMultiplier = mult,
                                    ) { }
                                } else {
                                    if (!e.clipIndependent) {
                                        e.clip.snapTo(effectiveClip(e))
                                        e.clipIndependent = true
                                    }
                                    coroutineScope {
                                        if (e.back.value != 0f) launch { e.back.animateTo(0f, closeScaleSpec) }
                                        launch {
                                            e.move.animateToSteady(
                                                target = 0f,
                                                spec = closeMoveSpec,
                                                initialVelocity = turnMoveV,
                                                framePeriodNanos = framePeriod,
                                                durationMultiplier = mult,
                                            ) {
                                                steadyVel[1] = it
                                            }
                                        }
                                        launch {
                                            e.clip.animateToSteady(
                                                target = 0f,
                                                spec = closeClipSpec,
                                                initialVelocity = turnClipV,
                                                framePeriodNanos = framePeriod,
                                                durationMultiplier = mult,
                                            ) {
                                                steadyVel[2] = it
                                            }
                                        }
                                        launch {
                                            e.progress.animateToSteady(
                                                target = 0f,
                                                spec = closeScaleSpec,
                                                initialVelocity = turnV,
                                                framePeriodNanos = framePeriod,
                                                durationMultiplier = mult,
                                            ) {
                                                steadyVel[0] = it
                                            }
                                        }
                                    }
                                }
                            } finally {
                                e.endAnimating()
                            }

                            snapshotFlow { !e.callerGestureActive || !e.closing }.first { it }
                            if (!e.closing) return@LaunchedEffect
                            navigator.remove(e)
                            holder.removeState(e.id)
                            navigator.onClosed()
                        }
                    }
                }
            }
            val barGlass = rememberGlassFill(GlassRole.Control, windowSource)
            val barFrameProvider = remember(barFrameState) { { barFrameState.value } }
            NavGlassMotionObserver(navigator)
            NavSharedBarGlassHost(barFrameProvider, barGlass)
            val barPaths = remember { BarPathCache() }
            Spacer(
                Modifier.fillMaxSize().drawBehind {
                    geo.drawShared(this)
                    geo.drawOccluders(this)
                    drawSharedBarFrame(barFrameState.value, barPaths, glass = true)
                },
            )
        }
    }
}

private fun restoreCancelledBack(
    scope: CoroutineScope,
    e: MochiNavEntry,
    geo: NavGeometry,
    useSideExit: Boolean,
    velP: Float,
    velM: Float,
    velC: Float,
    velSide: Float,
    framePeriod: Long,
    durationScale: Float = 1f,
) {
    val steadyVel = e.steadyVel
    steadyVel.fill(0f)
    val tr = geo.nav.effectiveTransition(e)
    val useSharedBar = e.source == null && tr.usesHorizontalSharedBar
    if (e.source == null) {
        scope.launch {
            e.beginAnimating()
            try {
                coroutineScope {
                    val barJob = if (useSharedBar) {
                        launch {
                            e.barMotion.animateTo(1f, framePeriod, velP, durationMultiplier = durationScale)
                        }
                    } else {
                        null
                    }
                    val restoreJob = launch {
                        e.progress.animateToSteady(
                            target = 1f,
                            spec = tr.enterSpring(geo.spec),
                            initialVelocity = velP,
                            framePeriodNanos = framePeriod,
                            durationMultiplier = durationScale,
                        ) { steadyVel[0] = it }
                    }
                    val watchJob = launch {
                        snapshotFlow { e.backActive || e.closing }.first { it }
                        if (e.backActive) steadyVel.fill(0f)
                        barJob?.cancel()
                        restoreJob.cancel()
                    }
                    restoreJob.join()
                    barJob?.join()
                    watchJob.cancel()
                }
                if (!e.closing && !e.backActive && e.progress.value == 1f && (!useSharedBar || e.barMotion.atRest(1f))) {
                    steadyVel.fill(0f)
                }
            } finally {
                if (e.backActive) steadyVel.fill(0f)
                e.endAnimating()
            }
        }
    } else if (useSideExit) {
        scope.launch {
            e.beginAnimating()
            try {
                val sideExit = e.callerSideExit
                if (sideExit != null) {
                    sideExit.progress.animateToSteady(
                        target = 0f,
                        spec = geo.spec.cancel,
                        initialVelocity = velSide,
                        framePeriodNanos = framePeriod,
                        durationMultiplier = durationScale,
                    ) { }
                    if (!e.closing && !e.backActive && e.callerSideExit === sideExit) {
                        e.callerSideExit = null
                        steadyVel.fill(0f)
                        if (e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f) {
                            e.clipIndependent = false
                        }
                    }
                }
            } finally {
                e.endAnimating()
            }
        }
    } else {
        e.callerSnapshot?.resumeOpen(e.move.value)
        e.callerReturnStarted = false
        scope.launch {
            e.beginAnimating()
            try {
                coroutineScope {
                    val restoreJob = launch {
                        coroutineScope {
                            launch {
                                e.move.animateToSteady(
                                    target = 1f,
                                    spec = geo.spec.cancel,
                                    initialVelocity = velM,
                                    framePeriodNanos = framePeriod,
                                    durationMultiplier = durationScale,
                                ) { steadyVel[1] = it }
                            }
                            launch {
                                e.clip.animateToSteady(
                                    target = 1f,
                                    spec = geo.spec.cancel,
                                    initialVelocity = velC,
                                    framePeriodNanos = framePeriod,
                                    durationMultiplier = durationScale,
                                ) { steadyVel[2] = it }
                            }
                            launch {
                                e.progress.animateToSteady(
                                    target = 1f,
                                    spec = geo.spec.cancel,
                                    initialVelocity = velP,
                                    framePeriodNanos = framePeriod,
                                    durationMultiplier = durationScale,
                                ) { steadyVel[0] = it }
                            }
                        }
                    }
                    val watchJob = launch {
                        snapshotFlow { e.backActive || e.closing }.first { it }
                        if (e.backActive) steadyVel.fill(0f)
                        restoreJob.cancel()
                    }
                    restoreJob.join()
                    watchJob.cancel()
                }
                if (!e.closing && !e.backActive && e.progress.value == 1f && e.move.value == 1f && e.clip.value == 1f) {
                    steadyVel.fill(0f)
                    e.clipIndependent = false
                }
            } finally {
                if (e.backActive) steadyVel.fill(0f)
                e.endAnimating()
            }
        }
    }
}

@Composable
private fun NavOrphanStateCleaner(navigator: MochiNavigator, holder: SaveableStateHolder) {
    LaunchedEffect(navigator, holder) {
        snapshotFlow { navigator.orphanedIds.size }.collect { count ->
            if (count > 0) {
                val ids = navigator.orphanedIds.toList()
                navigator.orphanedIds.clear()
                for (id in ids) holder.removeState(id)
            }
        }
    }
}

@Composable
private fun NavGlassMotionObserver(navigator: MochiNavigator) {
    GlassMotionWhile(navigator.isTransitioning)
}

@Composable
private fun NavSharedBarGlassHost(barFrame: () -> SharedBarFrame?, barGlass: GlassFill?) {
    if (glassOn(GlassRole.Control)) SharedBarGlass(barFrame, barGlass)
}

private fun resolveNavCanvasColor(
    navigator: MochiNavigator,
    geo: NavGeometry,
    pushBackdrop: Color,
    isDarkTheme: Boolean,
    hasStackedSheet: Boolean,
): Color {
    val entries = navigator.entries
    val topEntry = entries.lastOrNull()
    val topTr = topEntry?.let { navigator.effectiveTransition(it) }
    val useBlackRecess = hasStackedSheet ||
        (
            entries.any { it.source != null && it.inTransition } &&
                (geo.spec.underScale < 0.999f || topTr == MochiPageTransition.IosZoom)
            )
    if (useBlackRecess) return geo.spec.backdrop
    if (topEntry == null || topTr == null) return pushBackdrop
    if (topEntry.source == null && (
            topTr == MochiPageTransition.IosPush ||
                topTr == MochiPageTransition.DesktopVertical ||
                topTr == MochiPageTransition.IosCover ||
                topTr == MochiPageTransition.IosZoom
            )
    ) {
        return pushBackdrop
    }
    val underEntry = navigator.under(topEntry)
    val underBg = underEntry?.pageBackground?.takeOrElse { pushBackdrop } ?: pushBackdrop
    val topBg = topEntry.pageBackground.takeOrElse { pushBackdrop }
    if (topEntry.source == null && underEntry != null && topTr.recessesUnderlyingInDepth) {
        return lerp(underBg, Color.Black, if (isDarkTheme) 0.42f else 0.14f)
    }
    val cover = if (underEntry != null) slideProgress(topEntry).coerceIn(0f, 1f) else 1f
    return lerp(underBg, topBg, cover)
}

@Composable
private fun WindowBackdropHost(
    backdrop: MochiBackdrop?,
    demand: WindowBackdropDemand,
    navigator: MochiNavigator,
    geo: NavGeometry,
    pushBackdrop: Color,
    isDarkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val capture = backdrop != null && (
        demand.hasReaders ||
            (navigator.hasSlideTransition && glassOn(GlassRole.Control) && navigator.hasSharedBarGlassInSlideChain())
        )
    val density = LocalDensity.current
    val statusBars = WindowInsets.statusBars
    val extraBarStripPx = with(density) { 148.dp.roundToPx() }
    val captureMaxHeightPx = remember(demand, density, statusBars, extraBarStripPx) {
        {
            if (demand.hasReaders) Int.MAX_VALUE else statusBars.getTop(density) + extraBarStripPx
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .mochiWindowBackdropSource(backdrop, capture, captureMaxHeightPx)
            .drawBehind {
                if (!capture || !navigator.isTransitioning) return@drawBehind
                val topEntry = navigator.entries.lastOrNull() ?: return@drawBehind
                val topTr = navigator.effectiveTransition(topEntry)
                val needsCanvasInBackdrop = topEntry.source == null && (
                    topTr == MochiPageTransition.MaterialFadeThrough ||
                        topTr == MochiPageTransition.MaterialSharedAxisX ||
                        topTr == MochiPageTransition.MaterialSharedAxisY ||
                        topTr == MochiPageTransition.MaterialSharedAxisZ
                    )
                if (!needsCanvasInBackdrop) return@drawBehind
                drawRect(
                    resolveNavCanvasColor(
                        navigator = navigator,
                        geo = geo,
                        pushBackdrop = pushBackdrop,
                        isDarkTheme = isDarkTheme,
                        hasStackedSheet = false,
                    ),
                )
            },
    ) {
        content()
    }
}

@Composable
private fun EntryLayer(
    e: MochiNavEntry,
    geo: NavGeometry,
    surface: MochiNavSurface?,
    framePeriod: Long,
    pushBackdrop: Color,
    content: @Composable () -> Unit,
) {
    val graphicsContext = LocalGraphicsContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val defaultPageBackdrop = MochiDefaults.groupedBackground()
    val revealShapePair = remember { RevealBoundsShapePair() }

    val hasCoverReaders by remember(e, geo) {
        derivedStateOf {
            e.source != null && e.inTransition &&
                !e.callerTargetLost && e.callerSideExit == null &&
                (geo.nav.under(e)?.coverReaderCount ?: 0) > 0 &&
                geo.needsCover(e)
        }
    }
    val cover = if (hasCoverReaders && glassOn(GlassRole.Bar)) rememberGraphicsLayer() else null
    val hasHiddenBars by remember(e, geo) { derivedStateOf { geo.nav.hasHiddenHandlesFor(e) } }
    val showOverLayer by remember(e, geo) {
        derivedStateOf {
            e.inTransition ||
                geo.nav.above(e)?.let { it.inTransition || !geo.nav.effectiveTransition(it).hidesUnderlyingAtRest } == true ||
                (e.source == null && geo.nav.under(e) != null && !geo.nav.effectiveTransition(e).hidesUnderlyingAtRest)
        }
    }

    if (e.source != null && geo.nav.under(e) != null) {
        LaunchedEffect(e, e.source) {
            var snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
            if (snap == null) {
                withFrameNanos { }
                snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
            }
            val resolved = snap ?: return@LaunchedEffect
            val h = resolved.liveHandle ?: return@LaunchedEffect
            h.layerRecorded.await()
            withFrameNanos { }
            resolved.freezeBitmap(graphicsContext, density, layoutDirection)
        }

        LaunchedEffect(e, e.closing, e.callerSideExit, e.callerGestureActive) {
            if (!e.closing || e.callerSideExit != null || e.callerGestureActive) return@LaunchedEffect
            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e) ?: return@LaunchedEffect
            if (snap.followsCaller) return@LaunchedEffect
            snapshotFlow {
                val target = snap.targetBounds()
                geo.size.width > 0f &&
                    target != null &&
                    snap.hasVisibleCaller(geo.size) &&
                    navCallerWithinFollowDistance(
                        snap.revealFrame(geo.size, e.move.value, e.progress.value, effectiveClip(e)),
                        target,
                        CallerDefaultFollowDistance,
                    )
            }.first { it }
            snap.followCaller(e.progress.value, effectiveClip(e).coerceIn(0f, 1f), geo.size)
        }

        LaunchedEffect(e, e.closing, e.callerSideExit, e.callerReturnStarted) {
            if (!e.closing || e.callerSideExit != null || !e.callerReturnStarted) return@LaunchedEffect
            val snap = e.callerSnapshot ?: return@LaunchedEffect
            snapshotFlow { snap.hasVisibleCaller(geo.size) }.first { !it }
            if (e.closing && e.callerSideExit == null) {
                e.callerTargetLost = true
            }
        }
    }

    DisposableEffect(e) {
        onDispose {
            e.coverLayer = null
            e.coverCoords = null
            e.contentCoords = null
            e.callerGestureActive = false
        }
    }
    DisposableEffect(e, cover) {
        onDispose {
            if (e.coverLayer === cover) e.coverLayer = null
        }
    }

    val returnInputModifier = if (e.source != null && e.closing && e.callerSideExit == null) {
        Modifier.navCallerReturnInput(
            onGestureActiveChanged = { e.callerGestureActive = it },
            onReopen = {
                if (e.closing) {
                    val explicit = e.explicitTransition
                    if (explicit != null) geo.nav.push(e.route, explicit, e.source) else geo.nav.push(e.route, e.source)
                }
            },
        )
    } else {
        Modifier
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPlaced { e.coverCoords = it }
            .drawWithContent {
                val shouldRecordCover = cover != null && e.source != null && e.inTransition &&
                    !e.callerTargetLost && e.callerSideExit == null &&
                    (geo.nav.under(e)?.coverReaderCount ?: 0) > 0 && geo.needsCover(e) &&
                    size.width >= 1f && size.height >= 1f
                if (shouldRecordCover) {
                    cover.record {
                        this@drawWithContent.drawContent()
                    }
                    if (e.coverLayer !== cover) e.coverLayer = cover
                    drawLayer(cover)
                } else {
                    if (e.coverLayer != null) e.coverLayer = null
                    drawContent()
                }
            }
            .graphicsLayer {
                if (geo.isSourceMorphing(e)) {
                    val f = geo.frame(e)
                    val snap = e.callerSnapshot
                    val sideX = e.callerSideExit?.let { geo.size.width * it.progress.value } ?: 0f
                    val pres = if (e.callerSideExit == null) snap?.presentation(f.rect.topLeft) else null
                    alpha = if (e.callerTargetLost) 0f else f.alpha
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = (pres?.position?.x ?: f.rect.left) + sideX
                    translationY = pres?.position?.y ?: f.rect.top
                    scaleX = pres?.scaleX ?: 1f
                    scaleY = pres?.scaleY ?: 1f
                    rotationZ = pres?.rotationZ ?: 0f
                    compositingStrategy = CompositingStrategy.Offscreen
                    clip = true
                    shape = revealShapePair.shapeFor(f.rect.size)
                } else {
                    compositingStrategy = CompositingStrategy.Auto
                    geo.applyLayer(e, this)
                }
            }
            .drawWithContent {
                if (geo.isHidden(e)) return@drawWithContent
                if (geo.isSourceMorphing(e)) {
                    val f = geo.frame(e)
                    val localBounds = Rect(Offset.Zero, f.rect.size)
                    if (localBounds.width <= 0f || localBounds.height <= 0f) return@drawWithContent
                    val sourceAlpha = f.sourceAlpha.coerceIn(0f, 1f)
                    val pageAlpha = f.pageAlpha.coerceIn(0f, 1f)
                    clipRect(0f, 0f, localBounds.width, localBounds.height) {
                        // M3 fadeMode=THROUGH：底层始终铺实心过渡背景色（源卡片底色平滑过渡到目标页底色），
                        // 前 30% 源卡片内容先行淡出至 0，30% 之后目标页内容再淡入，任意一帧两套文字零重叠、零双重曝光。
                        val destFillColor: Color
                        val destBaseAlpha: Float
                        if (surface != null) {
                            destFillColor = surface.color
                            destBaseAlpha = if (surface.glass == null) 1f else surface.opaque()
                        } else {
                            destFillColor = e.pageBackground.takeOrElse {
                                geo.spec.pushBackdrop.takeOrElse { defaultPageBackdrop }
                            }
                            destBaseAlpha = 1f
                        }
                        val destSolid = destFillColor.copy(alpha = (destFillColor.alpha * destBaseAlpha).coerceIn(0f, 1f))
                        val srcSolid = if (f.srcColor.alpha > 0f) f.srcColor else destSolid
                        val containerBg = lerp(srcSolid, destSolid, f.bgMix.coerceIn(0f, 1f))
                        if (containerBg.alpha > 0f) {
                            drawRect(containerBg, size = localBounds.size)
                        }

                        if (sourceAlpha > 0.004f) {
                            val snap = e.callerSnapshot ?: geo.ensureCallerSnapshot(e)
                            val srcLayer = snap?.activeLayer ?: e.source?.let { geo.nav.source(it)?.layer }
                            val srcSize = snap?.activeLayerSize ?: e.source?.let { geo.nav.source(it)?.size } ?: Size.Zero
                            if (srcLayer == null) {
                                geo.nav.overlayLayerVersion
                            } else if (srcSize.width > 0f && srcSize.height > 0f) {
                                val kCard = localBounds.width / srcSize.width
                                srcLayer.alpha = sourceAlpha
                                scale(kCard, kCard, pivot = Offset.Zero) {
                                    drawLayer(srcLayer)
                                }
                            }
                        }

                        if (pageAlpha > 0.004f) {
                            this@drawWithContent.drawContent()
                        }
                        if (!f.outline.isRectangular) {
                            drawG2CornerMasks(localBounds, f.tl, f.tr, f.br, f.bl)
                        }
                    }
                } else if (geo.clipsSlide(e)) {
                    clipRect {
                        if (surface != null && showOverLayer) {
                            val a = if (surface.glass == null) 1f else surface.opaque()
                            if (a > 0f) drawRect(surface.color, alpha = a)
                        } else if (surface == null && showOverLayer) {
                            val bg = e.pageBackground.takeOrElse { pushBackdrop }
                            if (bg.alpha > 0f) drawRect(bg)
                        }
                        this@drawWithContent.drawContent()
                        val maskOutline = geo.slideG2CornerOutline(e, this@drawWithContent)
                        if (maskOutline != null) {
                            drawG2CornerMasks(maskOutline.rect, maskOutline.tl, maskOutline.tr, maskOutline.br, maskOutline.bl)
                        }
                    }
                } else {
                    if (surface != null && showOverLayer) {
                        val a = if (surface.glass == null) 1f else surface.opaque()
                        if (a > 0f) drawRect(surface.color, alpha = a)
                    } else if (surface == null && showOverLayer) {
                        val bg = e.pageBackground.takeOrElse { pushBackdrop }
                        if (bg.alpha > 0f) drawRect(bg)
                    }
                    drawContent()
                    val maskOutline = geo.slideG2CornerOutline(e, this)
                    if (maskOutline != null) {
                        drawG2CornerMasks(maskOutline.rect, maskOutline.tl, maskOutline.tr, maskOutline.br, maskOutline.bl)
                    }
                }
            }
            .then(returnInputModifier),
    ) {
        val scope = rememberCoroutineScope()
        val isModalSheetPage = e.source == null &&
            geo.nav.under(e) != null &&
            geo.nav.effectiveTransition(e) == MochiPageTransition.IosModal
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (geo.isSourceMorphing(e) && size.width > 0f) {
                        val f = geo.frame(e)
                        val k = (f.rect.width / size.width).coerceAtLeast(1e-3f)
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = k
                        scaleY = k
                    } else {
                        val cs = geo.slideContentScale(e)
                        if (cs != 1f) transformOrigin = TransformOrigin.Center
                        scaleX = cs
                        scaleY = cs
                    }
                }
                .graphicsLayer {
                    val morphing = geo.isSourceMorphing(e)
                    val above = geo.nav.above(e)
                    val slideContentAlpha = if (morphing) 1f else geo.slideContentAlpha(e)
                    val needOffscreen = morphing ||
                        slideContentAlpha < 0.999f ||
                        (above != null && above.source != null && above.inTransition)
                    compositingStrategy = if (needOffscreen) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    alpha = if (morphing) geo.frame(e).pageAlpha else slideContentAlpha
                }
                .drawWithContent {
                    if (surface != null && geo.isSourceMorphing(e)) {
                        val a = if (surface.glass == null) 1f else surface.opaque()
                        if (a > 0f) drawRect(surface.color, alpha = a)
                    }
                    drawContent()
                }
                .then(
                    if (surface != null) {
                        Modifier.layout { measurable, constraints ->
                            val h = surface.contentHeight()
                            val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                        }
                    } else if (isModalSheetPage) {
                        Modifier.layout { measurable, constraints ->
                            val gap = min(ModalTopRestGap.roundToPx(), (constraints.maxHeight * 0.08f).roundToInt())
                            val h = (constraints.maxHeight - gap).coerceAtLeast(0)
                            val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                            layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                        }
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (!e.closing) {
                        Modifier
                            .pointerInput(e) { fullSwipeBack(e, geo, scope, framePeriod) { reduceMotion } }
                            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    } else {
                        Modifier
                    },
                )
                .onPlaced { e.contentCoords = it },
        ) { content() }

        // 常驻挂载隐藏底栏代画层（在 drawBehind 内判断 isCarriedUnderSource），消除转场起止瞬间的 1 帧组合滞后真空
        if (hasHiddenBars) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {}
                    .drawBehind {
                        if (geo.nav.isCarriedUnderSource(e)) {
                            geo.drawCarriedBars(e, this)
                        }
                    },
            )
        }

        // 侧推页正在退出时拦截该页仍可见区域的触摸防止误触按钮；来源页退出由根 Box 的 navCallerReturnInput 接管共享
        if (e.closing && (e.source == null || e.callerSideExit != null)) {
            val hit = if (e.source != null) Modifier.visibleHitArea(e, geo) else Modifier
            Spacer(
                hit
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                for (ch in ev.changes) ch.consume()
                            }
                        }
                    },
            )
        }
    }
}

private class MutableRevealBoundsShape : Shape {
    var revealSize: Size = Size.Unspecified
    private var cachedOutline: Outline.Rectangle = Outline.Rectangle(Rect.Zero)

    fun update(newSize: Size) {
        if (revealSize != newSize) {
            revealSize = newSize
            cachedOutline = Outline.Rectangle(Rect(Offset.Zero, newSize))
        }
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = cachedOutline
}

/** 双缓冲乒乓 Shape：尺寸不变时零重算，尺寸变化时切换实例使 OutlineResolver 100% 感知更新且零每帧 Shape 分配 */
private class RevealBoundsShapePair {
    private val first = MutableRevealBoundsShape()
    private val second = MutableRevealBoundsShape()
    private var useSecond = false

    fun shapeFor(revealSize: Size): Shape {
        val current = if (useSecond) second else first
        if (current.revealSize == revealSize) return current
        useSecond = !useSecond
        val next = if (useSecond) second else first
        next.update(revealSize)
        return next
    }
}

private fun Modifier.visibleHitArea(e: MochiNavEntry, geo: NavGeometry): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val h = ceil(geo.visibleHeight(e)).toInt().coerceIn(constraints.minHeight, p.height)
    layout(p.width, h) { p.place(0, 0) }
}

/** 侧推时下层页往左退多少（屏宽的比例，iOS 约 0.3） */
internal const val SlideUnderShift = 0.3f

/** 兼容外部测试直接改 e.back 时的折扣比例 */
private const val SlideBackFollow = 0.9f

/** 屏幕没有物理圆角时侧推用的圆角 */
internal val SlideFallbackCorner = 28.dp

/** 侧推页此刻的可见打开程度 */
internal fun slideProgress(e: MochiNavEntry): Float =
    if (e.back.value == 0f) e.progress.value else 1f - max(1f - e.progress.value, SlideBackFollow * e.back.value)
