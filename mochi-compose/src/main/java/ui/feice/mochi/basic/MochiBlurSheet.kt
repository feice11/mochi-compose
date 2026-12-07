// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiBackdropBlur
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.theme.LocalMochiElevated
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp

/** 毛玻璃底部面板状态。 */
@Stable
public class MochiBlurSheetState internal constructor(initialDetent: MochiBlurSheetDetent) {
    /** 当前目标停靠档位。 */
    public var targetDetent: MochiBlurSheetDetent by mutableStateOf(initialDetent)
        private set

    /** 面板是否可见。 */
    public val isVisible: Boolean
        get() = targetDetent != MochiBlurSheetDetent.Hidden

    /** 切换停靠档位。 */
    public fun moveTo(detent: MochiBlurSheetDetent) {
        targetDetent = detent
    }

    /** 打开至半屏。 */
    public fun showHalf() {
        targetDetent = MochiBlurSheetDetent.Half
    }

    /** 展开至全屏。 */
    public fun expand() {
        targetDetent = MochiBlurSheetDetent.Expanded
    }

    /** 收起面板。 */
    public fun hide() {
        targetDetent = MochiBlurSheetDetent.Hidden
    }
}

/** 创建并记住 [MochiBlurSheetState]。 */
@Composable
public fun rememberMochiBlurSheetState(initialDetent: MochiBlurSheetDetent = MochiBlurSheetDetent.Hidden): MochiBlurSheetState =
    remember { MochiBlurSheetState(initialDetent) }

/**
 * 毛玻璃底部面板：后方背景模糊随面板高度变化，面板头部渐变模糊同时响应列表滚动深度与展开比例。
 *
 * @param state 面板状态
 * @param modifier 外层修饰符
 * @param enabled 是否响应拖拽与点击背景收起
 * @param listState 内部列表滚动状态
 * @param backdrop 后方页面背景来源
 * @param maxHeaderBlur 头部最大渐变模糊 sigma
 * @param maxBackdropBlur 后方背景毛玻璃半径
 * @param colors 面板配色
 * @param heightFractionOverride 外部高度比例覆盖（`0f..1f`），用于帧采样测试
 * @param header 面板头部插槽，传入 `(expandFraction, scrollFraction)`
 * @param content 面板列表内容
 */
@Composable
public fun MochiBlurSheet(
    state: MochiBlurSheetState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    maxHeaderBlur: Dp = MochiBlurSheetDefaults.MaxHeaderBlurSigma,
    maxBackdropBlur: Dp = MochiBlurSheetDefaults.MaxBackdropBlurRadius,
    colors: MochiBlurSheetColors = MochiBlurSheetDefaults.colors(),
    heightFractionOverride: (() -> Float)? = null,
    header: (@Composable (expandFraction: Float, scrollFraction: Float) -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val currentOverride by rememberUpdatedState(heightFractionOverride)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)

    fun fractionOf(detent: MochiBlurSheetDetent): Float = when (detent) {
        MochiBlurSheetDetent.Hidden -> 0f
        MochiBlurSheetDetent.Half -> MochiBlurSheetDefaults.HalfFraction
        MochiBlurSheetDetent.Expanded -> MochiBlurSheetDefaults.ExpandedFraction
    }

    val sheetFrac = remember { Animatable(fractionOf(state.targetDetent)) }
    var containerHeightPx by remember { mutableFloatStateOf(1f) }
    var headerHeightPx by remember { mutableFloatStateOf(with(density) { 68.dp.toPx() }) }

    BackHandler(enabled = state.isVisible && enabled) {
        if (state.targetDetent == MochiBlurSheetDetent.Expanded) {
            state.moveTo(MochiBlurSheetDetent.Half)
        } else {
            state.hide()
        }
    }

    LaunchedEffect(state.targetDetent, reduceMotion, heightFractionOverride != null) {
        if (heightFractionOverride != null) return@LaunchedEffect
        val goal = fractionOf(state.targetDetent)
        if (reduceMotion) {
            sheetFrac.snapTo(goal)
        } else {
            val spec = if (goal == 0f) MochiMotionTokens.Settle else MochiMotionTokens.Present
            sheetFrac.animateTo(goal, spec)
        }
    }

    fun dragSheetByPx(dyPx: Float): Float {
        val h = containerHeightPx.coerceAtLeast(1f)
        val cur = sheetFrac.value
        val next = (cur - dyPx / h).coerceIn(0f, MochiBlurSheetDefaults.ExpandedFraction + 0.04f)
        val consumedFrac = cur - next
        if (abs(consumedFrac) > 1e-5f) {
            scope.launch { sheetFrac.snapTo(next) }
        }
        return consumedFrac * h
    }

    fun settleSheet(velocityPxPerSec: Float) {
        val cur = sheetFrac.value
        val vFrac = -velocityPxPerSec / containerHeightPx.coerceAtLeast(1f)
        val projected = cur + vFrac * 0.18f
        val nextDetent = when {
            projected < MochiBlurSheetDefaults.HalfFraction * 0.48f || velocityPxPerSec > 1800f -> MochiBlurSheetDetent.Hidden

            projected > (MochiBlurSheetDefaults.HalfFraction + MochiBlurSheetDefaults.ExpandedFraction) * 0.5f ||
                velocityPxPerSec < -1400f -> MochiBlurSheetDetent.Expanded

            else -> MochiBlurSheetDetent.Half
        }
        if (nextDetent != state.targetDetent) {
            currentFeedback.perform(ui.feice.mochi.sound.MochiSoundCue.Snap)
            state.moveTo(nextDetent)
        } else {
            val goal = fractionOf(nextDetent)
            scope.launch {
                if (reduceMotion) {
                    sheetFrac.snapTo(goal)
                } else {
                    val spec = if (goal == 0f) MochiMotionTokens.Settle else MochiMotionTokens.Present
                    sheetFrac.animateTo(goal, spec, initialVelocity = vFrac)
                }
            }
        }
    }

    val nestedConnection = remember(enabled, listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) return Offset.Zero
                // 向上推且面板尚未到达全屏时，优先把面板推高至全屏档位
                if (available.y < 0f && sheetFrac.value < MochiBlurSheetDefaults.ExpandedFraction - 0.002f) {
                    val used = dragSheetByPx(available.y)
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) return Offset.Zero
                // 列表已在顶部且继续向下拖时，无缝接管为下拉面板
                if (available.y > 0f) {
                    val used = dragSheetByPx(available.y)
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val f = sheetFrac.value
                val inBetween = abs(f - MochiBlurSheetDefaults.ExpandedFraction) > 0.01f &&
                    abs(f - MochiBlurSheetDefaults.HalfFraction) > 0.01f &&
                    f > 0.005f
                val atListTopPullingDown = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0 &&
                    available.y > 0f
                if (inBetween || atListTopPullingDown) {
                    settleSheet(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // 高度与展开度全部下沉至布局/绘制阶段读取，避免拖拽与滚动期间触发整棵面板与 LazyColumn 重组
    val readFrac = remember {
        { (currentOverride?.invoke() ?: sheetFrac.value).coerceIn(0f, 1f) }
    }
    val isMounted by remember(state) {
        derivedStateOf { state.isVisible || readFrac() > 0.002f }
    }
    if (!isMounted) {
        return
    }

    val readExpand = remember {
        {
            val span = (MochiBlurSheetDefaults.ExpandedFraction - MochiBlurSheetDefaults.HalfFraction).coerceAtLeast(0.05f)
            ((readFrac() - MochiBlurSheetDefaults.HalfFraction) / span).coerceIn(0f, 1f)
        }
    }
    val scrollRangePx = with(density) { 56.dp.toPx() }.coerceAtLeast(1f)
    val scrollFractionState = remember(listState, scrollRangePx) {
        derivedStateOf {
            val px = if (listState.firstVisibleItemIndex > 0) {
                scrollRangePx
            } else {
                listState.firstVisibleItemScrollOffset.toFloat()
            }
            (px / scrollRangePx).coerceIn(0f, 1f)
        }
    }
    val readScroll = remember(scrollFractionState) { { scrollFractionState.value } }
    val readHeaderH = remember { { headerHeightPx } }

    fun currentBackdropAlpha(): Float {
        val f = readFrac()
        return if (f <= MochiBlurSheetDefaults.HalfFraction) {
            (f / MochiBlurSheetDefaults.HalfFraction.coerceAtLeast(0.05f)) * 0.48f
        } else {
            lerp(0.48f, 1f, readExpand())
        }.coerceIn(0f, 1f)
    }

    val backdropLayer = backdrop?.layer
    val canBlur = backdropLayer != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        MochiGraphics.blur &&
        maxBackdropBlur > 0.dp
    val dark = MochiTheme.colorScheme.isDark
    val shadowColor = MochiTheme.colorScheme.shadow
    val floatingSpec = MochiTheme.shadows.floating
    val floatingShadow = remember(floatingSpec, density, dark) { floatingSpec.resolve(density, dark) }
    val corner = MochiBlurSheetDefaults.TopCornerRadius
    val cornerPx = with(density) { corner.toPx() }
    val sheetShape = remember(corner) {
        ContinuousRoundedRectangle(
            topStart = corner,
            topEnd = corner,
            bottomEnd = 0.dp,
            bottomStart = 0.dp,
            continuity = MochiContinuity,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat().coerceAtLeast(1f) },
    ) {
        // 1. 后方页面毛玻璃与遮罩层
        if (canBlur) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val a = currentBackdropAlpha()
                        alpha = a
                        compositingStrategy = if (a in 0.001f..0.999f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .mochiBackdropBlur(
                        backdrop = backdropLayer,
                        sigma = maxBackdropBlur,
                        saturation = 1.25f,
                    ),
            )
        }

        Spacer(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = enabled && state.isVisible,
                    role = Role.Button,
                ) { state.hide() }
                .drawBehind {
                    val a = currentBackdropAlpha()
                    if (a > 0.002f) {
                        val c = if (canBlur && backdropLayer.hasLiveSource()) colors.frostedScrimColor else colors.fallbackScrimColor
                        drawRect(c, alpha = a)
                    }
                },
        )

        // 2. 面板主体表面（固定最大容器高度，仅在布局放置阶段偏移 Y，避免每帧重测 LazyColumn）
        val sheetHeightDp = with(density) {
            (containerHeightPx * (MochiBlurSheetDefaults.ExpandedFraction + 0.05f).coerceAtMost(1f)).toDp()
        }

        CompositionLocalProvider(LocalMochiElevated provides true) {
            val resolvedSheetBg = MochiDefaults.sheetBackground()
            val resolvedHeaderTint = if (dark) {
                resolvedSheetBg.copy(alpha = colors.headerTintColor.alpha)
            } else {
                androidx.compose.ui.graphics.lerp(resolvedSheetBg, androidx.compose.ui.graphics.Color.White, 0.72f)
                    .copy(alpha = colors.headerTintColor.alpha)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sheetHeightDp)
                    .offset { IntOffset(0, ((1f - readFrac()) * containerHeightPx).roundToInt()) }
                    .drawBehind {
                        val vis = (readFrac() * 1.5f).coerceIn(0f, 1f)
                        if (vis > 0.005f) {
                            drawMochiShadow(
                                rect = size.toRect(),
                                cornerRadius = cornerPx,
                                shadow = floatingShadow,
                                color = shadowColor.copy(alpha = shadowColor.alpha * vis),
                                opaqueInterior = true,
                            )
                        }
                    }
                    .clip(sheetShape)
                    .background(resolvedSheetBg, sheetShape)
                    .nestedScroll(nestedConnection),
            ) {
                val topPadDp = with(density) { headerHeightPx.toDp() }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = topPadDp + 8.dp, start = 16.dp, end = 16.dp, bottom = 32.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            SheetHeaderEdgeBlurElement(
                                headerHeightPx = readHeaderH,
                                expandFraction = readExpand,
                                scrollFraction = readScroll,
                                maxSigma = maxHeaderBlur,
                                fallbackColor = resolvedSheetBg,
                            ),
                        ),
                    content = content,
                )

                // 头部整体保持均匀衬底，下沿外再渐隐至透明，保证标题与副标题不与滚动列表叠字
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                        .drawBehind {
                            val tintAlpha = readScroll() * (0.90f + 0.08f * readExpand())
                            if (tintAlpha > 0.005f) {
                                val headH = size.height
                                val tailPx = 30.dp.toPx()
                                val solidTint = resolvedHeaderTint.copy(
                                    alpha = (resolvedHeaderTint.alpha * tintAlpha).coerceIn(0f, 0.94f),
                                )
                                drawRect(color = solidTint, size = Size(size.width, headH))
                                drawRect(
                                    brush = MochiSmoothGradient.vertical(
                                        solidTint,
                                        resolvedHeaderTint.copy(alpha = 0f),
                                        startY = headH,
                                        endY = headH + tailPx,
                                    ),
                                    topLeft = Offset(0f, headH),
                                    size = Size(size.width, tailPx),
                                )
                            }
                        }
                        .pointerInput(enabled) {
                            if (!enabled) return@pointerInput
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragSheetByPx(dragAmount)
                                },
                                onDragEnd = { settleSheet(0f) },
                                onDragCancel = { settleSheet(0f) },
                            )
                        }
                        .padding(top = 10.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(MochiCapsule)
                            .background(colors.handleColor),
                    )
                    if (header != null) {
                        Spacer(Modifier.height(8.dp))
                        BlurSheetHeaderSlot(readExpand, readScroll, header)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlurSheetHeaderSlot(
    readExpand: () -> Float,
    readScroll: () -> Float,
    header: @Composable (expandFraction: Float, scrollFraction: Float) -> Unit,
) {
    val qExpand by remember(readExpand) { derivedStateOf { (readExpand() * 100f).roundToInt() / 100f } }
    val qScroll by remember(readScroll) { derivedStateOf { (readScroll() * 100f).roundToInt() / 100f } }
    header(qExpand, qScroll)
}
