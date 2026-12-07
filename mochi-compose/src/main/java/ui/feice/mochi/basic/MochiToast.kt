// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.R
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.engine.GlassGlowState
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.haptic.MochiFeedbackKind
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.overlay.InWindowOverlay
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 单条顶部胶囊提示的数据快照。 */
@Immutable
public class MochiToastData internal constructor(
    public val title: String,
    public val subtitle: String?,
    public val icon: (@Composable (tint: Color) -> Unit)?,
    public val durationMillis: Long,
    public val onClick: (() -> Unit)?,
    internal val id: Long,
    public val feedback: MochiFeedbackKind = MochiFeedbackKind.Subtle,
)

/** 顶部胶囊提示状态控制器，通过 [show] 触发，由 [MochiToastHost] 渲染。 */
@Stable
public class MochiToastState internal constructor() {
    internal var current: MochiToastData? by mutableStateOf(null)
    private var seq = 0L

    /**
     * 显示顶部胶囊提示；已有提示显示时原地连续变形至新尺寸。
     *
     * @param icon 图标插槽；若依赖外部可变状态，请在调用时捕获不可变快照以供旧图标淡出
     * @param feedback 弹出时的语义触觉等级，默认 [MochiFeedbackKind.Subtle]
     * @param onClick 点击提示时执行的回调（执行后收起）；为 `null` 时点击仅收起
     */
    public fun show(
        title: String,
        subtitle: String? = null,
        icon: (@Composable (tint: Color) -> Unit)? = null,
        durationMillis: Long = 2200,
        feedback: MochiFeedbackKind = MochiFeedbackKind.Subtle,
        onClick: (() -> Unit)? = null,
    ) {
        current = MochiToastData(title, subtitle, icon, durationMillis, onClick, ++seq, feedback)
    }

    @Deprecated("Binary compatibility", level = DeprecationLevel.HIDDEN)
    public fun show(
        title: String,
        subtitle: String? = null,
        icon: (@Composable (tint: Color) -> Unit)? = null,
        durationMillis: Long = 2200,
        onClick: (() -> Unit)? = null,
    ) {
        show(
            title = title,
            subtitle = subtitle,
            icon = icon,
            durationMillis = durationMillis,
            feedback = MochiFeedbackKind.Subtle,
            onClick = onClick,
        )
    }

    /** 收起当前提示。 */
    public fun dismiss() {
        current = null
    }
}

/** 创建并记住 [MochiToastState] 实例。 */
@Composable
public fun rememberMochiToastState(): MochiToastState = remember { MochiToastState() }

/** 胶囊提示纯色模式配色。 */
@Immutable
public data class MochiToastColors(val container: Color, val content: Color, val secondary: Color, val glow: Color)

/** 顶部胶囊提示默认尺寸与配色。 */
public object MochiToastDefaults {
    /** 兼容保留的紧凑胶囊参考宽度 */
    public val IslandWidth: Dp = 120.dp

    /** 兼容保留的紧凑胶囊参考高度 */
    public val IslandHeight: Dp = 36.dp

    /** 解析当前主题下的胶囊提示配色。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.inverseSurface,
        content: Color = toastContentColor(container, MochiTheme.colorScheme.inverseOnSurface),
        secondary: Color = content.copy(alpha = 0.86f),
        glow: Color = Color.White.copy(alpha = 0.22f),
    ): MochiToastColors = remember(container, content, secondary, glow) { MochiToastColors(container, content, secondary, glow) }
}

/**
 * 窗口级顶部胶囊提示宿主，使用 [MochiToastState.show] 弹出或原地替换。
 *
 * 材质跟随主题 [MochiTheme.materials]，未启用液态玻璃时回退为高对比纯色胶囊。
 * 按住暂停自动收起；向上拖动或轻甩收起，向下拖动受橡皮筋阻尼约束。
 */
@Composable
public fun MochiToastHost(state: MochiToastState, modifier: Modifier = Modifier, colors: MochiToastColors = MochiToastDefaults.colors()) {
    var shown by remember { mutableStateOf<MochiToastData?>(null) }
    var closing by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    val presence = remember { Animatable(0f) }
    val drag = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    var held by remember { mutableStateOf(false) }
    var boxWidthPx by remember { mutableFloatStateOf(0f) }
    var boxHeightPx by remember { mutableFloatStateOf(0f) }
    val feedback = rememberMochiFeedback()
    val reduceMotion = mochiReduceMotion()
    val framePeriod = rememberFramePeriodNanos()

    LaunchedEffect(state.current, reduceMotion) {
        val t = state.current
        if (t != null) {
            val fresh = shown == null || presence.value <= 0.01f
            shown = t
            closing = false
            settled = false
            feedback.arrival(kind = t.feedback, isBanner = false)
            if (reduceMotion) {
                drag.snapTo(0f)
                presence.snapTo(1f)
                settled = true
            } else {
                if (fresh) {
                    awaitFrameSettle(framePeriod)
                }
                coroutineScope {
                    launch { drag.animateTo(0f, TopBannerDragResetSpring) }
                    launch {
                        presence.animateTo(1f, TopBannerEnterSpring)
                        settled = true
                    }
                }
            }
            var left = t.durationMillis
            var done = false
            while (!done && left > 0L) {
                if (held) {
                    snapshotFlow { held }.first { !it }
                    left = left.coerceAtLeast(800L)
                }
                val startMs = SystemClock.uptimeMillis()
                val interrupted = withTimeoutOrNull(left) {
                    snapshotFlow { held }.first { it }
                }
                if (interrupted == null) {
                    done = true
                } else {
                    val elapsed = (SystemClock.uptimeMillis() - startMs).coerceAtLeast(0L)
                    left = (left - elapsed).coerceAtLeast(800L)
                }
            }
            if (state.current?.id == t.id) state.current = null
        } else if (shown != null) {
            closing = true
            settled = false
            if (reduceMotion) {
                presence.snapTo(0f)
            } else {
                presence.animateTo(0f, TopBannerExitSpec)
            }
            shown = null
            closing = false
            drag.snapTo(0f)
        }
    }

    val dismissLabel = stringResource(R.string.mochi_dismiss_toast)
    val toast = shown ?: return
    val currentFeedback by rememberUpdatedState(feedback)
    val currentToast by rememberUpdatedState(toast)
    val needsBackdrop = glassOn(GlassRole.Sheet)
    InWindowOverlay(leaving = { closing || state.current?.id != toast.id }, needsBackdrop = needsBackdrop) {
        DisposableEffect(toast.id) { onDispose { held = false } }
        val density = LocalDensity.current
        val dark = MochiTheme.colorScheme.isDark
        val topMargin = 8.dp
        val topInsetPx = WindowInsets.statusBars.getTop(density).toFloat() + with(density) { topMargin.toPx() }
        val holdReachPx = with(density) { 48.dp.toPx() }
        val minRecipeSidePx = with(density) { 76.dp.toPx() }

        val glass = rememberGlassFill(GlassRole.Sheet)
        if (glass != null) {
            GlassMotionWhile(active = !settled || drag.value != 0f)
        }

        val resolvedColors = if (glass != null) {
            val defaults = MochiToastDefaults.colors()
            if (colors == defaults) {
                val label = MochiGlassContent.label(dark)
                val secondary = MochiGlassContent.secondary(dark)
                remember(colors, label, secondary) {
                    colors.copy(content = label, secondary = secondary)
                }
            } else {
                colors
            }
        } else {
            colors
        }

        val shadowColor = MochiTheme.colorScheme.shadow
        val shadow = MochiTheme.shadows.lifted
        val snapDrag = remember { Channel<Float>(Channel.CONFLATED) }
        LaunchedEffect(snapDrag) {
            for (y in snapDrag) drag.snapTo(y)
        }
        val scope = rememberCoroutineScope()
        val glassGlow = remember(scope) { GlassGlowState(scope) }
        val solidGlow = rememberMochiGlowState(remember(resolvedColors.glow) { MochiGlowSpec(resolvedColors.glow) })
        val titleBase = MochiTheme.textStyles.labelLarge
        val titleStyle = remember(titleBase) { titleBase.copy(fontWeight = FontWeight.SemiBold) }

        fun scaleX(): Float = if (reduceMotion) 1f else (lerp(TopBannerStartScaleX, 1f, presence.value) * press.value).coerceAtLeast(0.2f)
        fun scaleY(): Float = if (reduceMotion) 1f else (lerp(TopBannerStartScaleY, 1f, presence.value) * press.value).coerceAtLeast(0.2f)
        fun translationY(): Float {
            val h = boxHeightPx
            if (reduceMotion || h <= 0f) return drag.value
            val startShiftY = -(topInsetPx + 0.5f * h * (1f + TopBannerStartScaleY))
            return drag.value + startShiftY * (1f - presence.value)
        }
        fun alpha(): Float {
            val p = presence.value.coerceIn(0f, 1f)
            return if (reduceMotion) p else smoothstep(0f, 0.30f, p)
        }

        Box(
            modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = topMargin, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .onSizeChanged {
                        boxWidthPx = it.width.toFloat()
                        boxHeightPx = it.height.toFloat()
                    }
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        val action = toast.onClick
                        if (action != null) {
                            role = Role.Button
                            onClick {
                                currentFeedback.tap()
                                action()
                                state.dismiss()
                                true
                            }
                        } else {
                            onClick(label = dismissLabel) {
                                state.dismiss()
                                true
                            }
                        }
                    }
                    .pointerInput(toast.id, reduceMotion, glass != null) {
                        val dismissPx = 24.dp.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            held = true
                            val ty0 = translationY()
                            if (glass != null) {
                                glassGlow.press(down.position + Offset(0f, ty0))
                            }
                            if (!reduceMotion) {
                                scope.launch { press.animateTo(1.04f, TopBannerPressDownSpring) }
                            }
                            val tracker = VelocityTracker()
                            var dy = 0f
                            var lastShownDy = 0f
                            var moved = false
                            var completed = false
                            try {
                                tracker.addPosition(down.uptimeMillis, down.position)
                                while (true) {
                                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    tracker.addPosition(c.uptimeMillis, c.position)
                                    dy += c.position.y - c.previousPosition.y
                                    if (!moved && abs(dy) > viewConfiguration.touchSlop) moved = true
                                    val shownDy = if (dy < 0f) {
                                        dy
                                    } else if (reduceMotion) {
                                        0f
                                    } else {
                                        rubberBand(dy, size.height.coerceAtLeast(1) * 3f, 14.dp.toPx())
                                    }
                                    lastShownDy = shownDy
                                    snapDrag.trySend(shownDy)
                                    if (glass != null) {
                                        glassGlow.drag(c.position + Offset(0f, translationY()))
                                    }
                                    c.consume()
                                    if (!c.pressed) break
                                }
                                completed = true
                            } finally {
                                held = false
                                glassGlow.release()
                                scope.launch { press.animateTo(1f, TopBannerPressReleaseSpring) }
                                if (!completed) {
                                    scope.launch { drag.snapTo(0f) }
                                }
                            }
                            val v = tracker.calculateVelocity().y
                            if (moved && (dy < -dismissPx || v < -600f)) {
                                if (!reduceMotion) {
                                    val away = lastShownDy - size.height * 1.5f
                                    scope.launch {
                                        drag.snapTo(lastShownDy)
                                        drag.animateTo(away, MochiMotionTokens.Settle, initialVelocity = v.coerceAtMost(0f))
                                    }
                                }
                                state.dismiss()
                            } else if (!moved) {
                                currentToast.onClick?.let { action ->
                                    currentFeedback.tap()
                                    action()
                                }
                                state.dismiss()
                            } else {
                                scope.launch {
                                    if (reduceMotion) {
                                        drag.snapTo(0f)
                                    } else {
                                        drag.snapTo(lastShownDy)
                                        drag.animateTo(0f, MochiMotionTokens.Control, initialVelocity = v)
                                    }
                                }
                            }
                        }
                    },
            ) {
                if (glass != null) {
                    GlassSurface(
                        fill = glass,
                        cornerRadius = null,
                        glow = glassGlow,
                        modifier = Modifier.matchParentSize(),
                        scaleX = ::scaleX,
                        scaleY = ::scaleY,
                        alpha = ::alpha,
                        recipeSide = {
                            val w = boxWidthPx
                            val h = boxHeightPx
                            max(min(w, h), minRecipeSidePx)
                        },
                        hold = {
                            val w = boxWidthPx
                            val h = boxHeightPx
                            if (w <= 0f || h <= 0f) null else Rect(0f, -topInsetPx - h, w, max(h + holdReachPx, h))
                        },
                        fillMerge = { buf ->
                            val w = boxWidthPx
                            val h = boxHeightPx
                            if (w <= 0f || h <= 0f) {
                                false
                            } else {
                                val ty = translationY()
                                buf.setMain(0f, ty, w, ty + h, min(w, h) * 0.5f)
                                true
                            }
                        },
                    )
                    ToastCapsuleContent(
                        toast = toast,
                        titleStyle = titleStyle,
                        colors = resolvedColors,
                        modifier = Modifier.graphicsLayer {
                            scaleX = scaleX()
                            scaleY = scaleY()
                            translationY = translationY()
                            alpha = alpha()
                            transformOrigin = TransformOrigin.Center
                        },
                    )
                } else {
                    Box(
                        Modifier
                            .graphicsLayer {
                                scaleX = scaleX()
                                scaleY = scaleY()
                                translationY = translationY()
                                alpha = alpha()
                                transformOrigin = TransformOrigin.Center
                            }
                            .drawBehind {
                                drawMochiShadow(
                                    size.toRect(),
                                    size.minDimension / 2f,
                                    shadow.resolve(density, dark, alpha()),
                                    shadowColor,
                                    opaqueInterior = resolvedColors.container.alpha >= 1f,
                                )
                            }
                            .clip(MochiCapsule)
                            .background(resolvedColors.container, MochiCapsule)
                            .mochiPressGlow(solidGlow, MochiCapsule),
                    ) {
                        ToastCapsuleContent(toast = toast, titleStyle = titleStyle, colors = resolvedColors)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastCapsuleContent(toast: MochiToastData, titleStyle: TextStyle, colors: MochiToastColors, modifier: Modifier = Modifier) {
    // 图标框与内容等高，距左、上、下各 10dp，与胶囊圆头保持同心
    Row(
        modifier
            .widthIn(max = 360.dp)
            .height(IntrinsicSize.Min)
            .padding(end = 20.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiBlurCrossfade(
            toast.icon,
            modifier = Modifier.fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) { icon ->
            if (icon != null) {
                Box(
                    Modifier
                        .padding(start = 10.dp, end = 12.dp)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 28.dp)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true),
                    contentAlignment = Alignment.Center,
                ) {
                    icon(colors.content)
                }
            } else {
                Box(Modifier.width(20.dp))
            }
        }
        Column {
            MochiBlurText(
                toast.title,
                style = titleStyle,
                color = colors.content,
                maxLines = 1,
            )
            MochiBlurCrossfade(toast.subtitle, contentAlignment = Alignment.CenterStart) { subtitle ->
                if (subtitle != null) {
                    Text(subtitle, style = MochiTheme.textStyles.bodySmall, color = colors.secondary, maxLines = 1)
                }
            }
        }
    }
}
