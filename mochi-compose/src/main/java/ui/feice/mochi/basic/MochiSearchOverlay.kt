// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiBackdropBlur
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/**
 * 搜索浮层：展开时背景模糊，支持在空白处或列表顶部下拉收起。
 *
 * @param expanded 是否展开
 * @param onExpandedChange 展开状态变更回调
 * @param query 搜索词
 * @param onQueryChange 搜索词变更回调
 * @param modifier 外层修饰符
 * @param enabled 是否响应交互
 * @param placeholder 搜索框占位提示
 * @param backdrop 背景模糊来源
 * @param blurRadius 背景毛玻璃半径
 * @param onSearch 提交搜索回调
 * @param colors 浮层配色
 * @param progressOverride 外部展开进度覆盖（`0f..1f`），用于帧采样测试
 * @param content 搜索建议与结果插槽，传入下拉收起进度（`0f..1f`）
 */
@Composable
public fun MochiSearchOverlay(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "搜索",
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    blurRadius: Dp = MochiSearchOverlayDefaults.BlurRadius,
    onSearch: (String) -> Unit = {},
    colors: MochiSearchOverlayColors = MochiSearchOverlayDefaults.colors(),
    progressOverride: (() -> Float)? = null,
    content: @Composable ColumnScope.(pullDismissFraction: Float) -> Unit,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val focusManager = LocalFocusManager.current
    val feedback = MochiTheme.feedback
    val currentFeedback by rememberUpdatedState(feedback)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val openProgress = remember { Animatable(if (expanded) 1f else 0f) }
    val pullY = remember { Animatable(0f) }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var armed by remember { mutableStateOf(false) }

    val thresholdPx = with(density) { MochiSearchOverlayDefaults.PullDismissThreshold.toPx() }
    val maxPullBandPx = with(density) { 96.dp.toPx() }
    val controlPxSpec = remember { MochiMotionTokens.Control.forPixels() }

    LaunchedEffect(expanded, reduceMotion, progressOverride != null) {
        if (progressOverride != null) return@LaunchedEffect
        if (!expanded) {
            focusManager.clearFocus()
        }
        val goal = if (expanded) 1f else 0f
        if (reduceMotion) {
            pullY.snapTo(0f)
            rawPullPx = 0f
            openProgress.snapTo(goal)
        } else {
            if (expanded) {
                rawPullPx = 0f
                if (openProgress.value <= 0.002f) {
                    pullY.snapTo(0f)
                    openProgress.animateTo(1f, MochiMotionTokens.Present)
                } else {
                    kotlinx.coroutines.coroutineScope {
                        launch {
                            if (pullY.value != 0f) pullY.animateTo(0f, controlPxSpec)
                        }
                        launch { openProgress.animateTo(1f, MochiMotionTokens.Present) }
                    }
                }
            } else {
                openProgress.animateTo(0f, MochiMotionTokens.Settle)
                pullY.snapTo(0f)
                rawPullPx = 0f
            }
        }
    }

    fun updatePull(deltaY: Float) {
        rawPullPx = (rawPullPx + deltaY).coerceAtLeast(0f)
        val nowArmed = rawPullPx >= thresholdPx
        if (nowArmed != armed) {
            armed = nowArmed
            currentFeedback.threshold(nowArmed)
        }
        val shown = if (reduceMotion) rawPullPx * 0.4f else rubberBand(rawPullPx, maxPullBandPx * 3.5f, maxPullBandPx)
        scope.launch { pullY.snapTo(shown) }
    }

    fun settlePull(velocityY: Float) {
        val commit = rawPullPx >= thresholdPx || (rawPullPx > thresholdPx * 0.35f && velocityY > thresholdPx * 4.5f)
        rawPullPx = 0f
        armed = false
        if (commit) {
            focusManager.clearFocus()
            currentOnExpandedChange(false)
        } else {
            scope.launch { pullY.animateTo(0f, controlPxSpec, initialVelocity = velocityY) }
        }
    }

    val nestedPullConnection = remember(enabled, thresholdPx, reduceMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) return Offset.Zero
                // 已经处于下拉跟手状态时，向上推先消耗下拉偏移
                if (rawPullPx > 0f && available.y < 0f) {
                    val consumed = maxOf(available.y, -rawPullPx)
                    updatePull(consumed)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) return Offset.Zero
                // 内部结果列表已滚到顶部且继续下拉时，转为下拉收起搜索层
                if (available.y > 0f) {
                    updatePull(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPullPx > 0f) {
                    settlePull(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val curOpen = (progressOverride?.invoke() ?: openProgress.value).coerceIn(0f, 1f)
    if (!expanded && curOpen <= 0.001f) {
        return
    }

    val thresholdPullPx = if (reduceMotion) {
        (thresholdPx * 0.4f).coerceAtLeast(1f)
    } else {
        rubberBand(thresholdPx, maxPullBandPx * 3.5f, maxPullBandPx).coerceAtLeast(1f)
    }
    val pullFrac = (pullY.value / (thresholdPullPx * 1.85f) * 0.92f).coerceIn(0f, 0.92f)
    val vis = (curOpen * (1f - pullFrac)).coerceIn(0f, 1f)
    // 前景搜索内容先模糊淡出（vis 1.0->0.46），背景毛玻璃后消退（vis 0.46->0），防止前景建议与底层页面同时清晰重叠
    val backdropVis = smoothstep(0f, 0.46f, vis)
    val bodyVis = smoothstep(0.46f, 0.95f, vis)
    val backdropLayer = backdrop?.layer
    val canBlur = backdropLayer != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        MochiGraphics.blur &&
        blurRadius > 0.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(nestedPullConnection)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount > 0f || rawPullPx > 0f) {
                            change.consume()
                            updatePull(dragAmount)
                        }
                    },
                    onDragEnd = { settlePull(0f) },
                    onDragCancel = { settlePull(0f) },
                )
            },
    ) {
        if (canBlur) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = backdropVis
                        compositingStrategy = if (backdropVis in 0.001f..0.999f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .mochiBackdropBlur(
                        backdrop = backdropLayer,
                        sigma = blurRadius,
                        saturation = 1.28f,
                    ),
            )
        }

        Spacer(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = enabled && expanded,
                    role = Role.Button,
                ) {
                    focusManager.clearFocus()
                    currentOnExpandedChange(false)
                }
                .drawBehind {
                    val overlayColor = if (canBlur && backdropLayer.hasLiveSource()) {
                        colors.frostedOverlayColor
                    } else {
                        colors.fallbackOverlayColor
                    }
                    drawRect(overlayColor, alpha = backdropVis)
                },
        )

        fun bodyBlur(): Dp = if (bodyVis >= 0.99f) 0.dp else 12.dp * (1f - bodyVis)

        if (bodyVis > 0.005f) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .graphicsLayer {
                        val slideIn = (1f - curOpen) * (-18.dp.toPx())
                        val sc = lerp(0.96f, 1f, curOpen) * (1f - 0.04f * pullFrac)
                        mochiBlurAlpha(bodyVis, bodyBlur(), continuous = true)
                        translationY = slideIn + pullY.value
                        scaleX = sc
                        scaleY = sc
                    }
                    .mochiBlur(continuous = true, radius = ::bodyBlur),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(MochiCapsule)
                            .background(colors.secondaryColor.copy(alpha = 0.35f)),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MochiCapsule)
                            .background(colors.barContainerColor, MochiCapsule),
                    ) {
                        MochiSearchBar(
                            query = query,
                            onQueryChange = onQueryChange,
                            placeholder = placeholder,
                            onSearch = onSearch,
                            onCancel = {
                                onQueryChange("")
                                focusManager.clearFocus()
                                currentOnExpandedChange(false)
                            },
                            height = 44.dp,
                        )
                    }
                    MochiButton(
                        onClick = {
                            focusManager.clearFocus()
                            currentOnExpandedChange(false)
                        },
                        enabled = enabled,
                        style = MochiButtonStyle.Tonal,
                        minHeight = 44.dp,
                    ) {
                        Text("收起")
                    }
                }

                content((rawPullPx / thresholdPx.coerceAtLeast(1f)).coerceIn(0f, 1f))
            }
        }
    }
}
