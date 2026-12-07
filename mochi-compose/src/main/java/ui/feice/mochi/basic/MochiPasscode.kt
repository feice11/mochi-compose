// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.haptic.MochiFeedback
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 密码输入的状态：[length] 位数字，已输入的是 [code]。用 [rememberMochiPasscodeState] 创建。
 *
 * - [append] 输入一位，输满时同步回调 `onComplete(code)`；输满后、抖动期间再输入都被忽略
 * - [deleteLast] 删一位，[clear] 清空
 * - 调用方判断密码不对时调用 [reject]：等最后一位填上后，圆点整体横向衰减抖动（约 4 次往复、0.5 秒，近似 iOS），
 *   同时一串错误触感，抖完清空。减弱动态效果时不抖，只有触感和清空
 *
 * 状态故意不进 saveable：进程被回收后不恢复已输入的密码。
 */
@Stable
public class MochiPasscodeState internal constructor(
    /** 密码位数 */
    public val length: Int,
    private val scope: CoroutineScope,
) {
    init {
        require(length > 0) { "密码位数要大于 0" }
    }

    /** 已输入的数字 */
    public var code: String by mutableStateOf("")
        private set

    /** 输满了 */
    public val isComplete: Boolean get() = code.length >= length

    /** 正在播放输错抖动（这期间输入被忽略） */
    public var isRejecting: Boolean by mutableStateOf(false)
        private set

    /** 抖动进度 0..1（时间进度，位移由 [shakeOffset] 算），只在图层阶段读 */
    internal var shakeProgress: Float by mutableFloatStateOf(0f)

    internal var onComplete: MochiPasscodeState.(String) -> Unit = {}
    internal var feedback: MochiFeedback? = null
    internal var reduceMotion: Boolean = false
    private var rejectJob: Job? = null

    /** 输入一位数字（0–9）。输满、抖动中或不是 0–9 时返回 false */
    public fun append(digit: Int): Boolean {
        if (digit !in 0..9 || isRejecting || isComplete) return false
        code += ('0' + digit)
        if (isComplete) onComplete(code)
        return true
    }

    /** 删掉最后一位。没有可删的或抖动中时返回 false */
    public fun deleteLast(): Boolean {
        if (isRejecting || code.isEmpty()) return false
        code = code.dropLast(1)
        return true
    }

    /** 清空（也会立刻停下正在播放的抖动） */
    public fun clear() {
        rejectJob?.cancel()
        rejectJob = null
        shakeProgress = 0f
        isRejecting = false
        code = ""
    }

    /** 密码不对：抖动 + 错误触感，结束后清空。已经在抖时不重复 */
    public fun reject() {
        if (isRejecting) return
        isRejecting = true
        rejectJob = scope.launch {
            val self = coroutineContext[Job]
            try {
                delay(MochiPasscodeDefaults.RejectDelayMillis)
                feedback?.perform(MochiSoundCue.Error)
                if (!reduceMotion) {
                    animate(0f, 1f, animationSpec = tween(MochiPasscodeDefaults.ShakeMillis, easing = LinearEasing)) { v, _ ->
                        shakeProgress = v
                    }
                }
            } finally {
                // clear() 已经接手时不再清一次，免得吞掉 clear() 之后刚输入的数字
                if (rejectJob === self) {
                    rejectJob = null
                    shakeProgress = 0f
                    code = ""
                    isRejecting = false
                }
            }
        }
    }
}

/**
 * 记住一个 [length] 位的密码状态。[onComplete] 在输满的那一下同步调用（接收者即当前 [MochiPasscodeState]），
 * 拿到完整的密码；不对就直接调 [MochiPasscodeState.reject]，对了自己处理（解锁、跳转、[MochiPasscodeState.clear]）。
 * [length] 变了会换一个新的空状态。
 */
@Composable
public fun rememberMochiPasscodeState(length: Int = 4, onComplete: MochiPasscodeState.(String) -> Unit = {}): MochiPasscodeState {
    val scope = rememberCoroutineScope()
    val feedback = rememberMochiFeedback()
    val reduce = mochiReduceMotion()
    val state = remember(length, scope) { MochiPasscodeState(length, scope) }
    SideEffect {
        state.onComplete = onComplete
        state.feedback = feedback
        state.reduceMotion = reduce
    }
    return state
}

/**
 * 密码圆点：[MochiPasscodeState.length] 个，没输入是空心描边，输入后从中心长成实心（带一点回弹），删除时原路收回。
 * 输错（[MochiPasscodeState.reject]）时整排横向衰减抖动，抖完一起清空。
 *
 * 硬件键盘：[enabled] 且 [hardwareKeyboard] 为 true 时圆点可以拿到焦点，数字键输入、退格删除；[autoFocus] 为 true 时进入页面就拿焦点
 * （整屏的密码页用；列表里默认不抢焦点，以免页面被滚到这里）。
 * 无障碍：读作「密码」，状态是已经输入了几位、一共几位。
 *
 * 圆点回弹和抖动都画在自己范围外面一点，外层不要裁它。
 */
@Composable
public fun MochiPasscodeField(
    state: MochiPasscodeState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiPasscodeColors = MochiPasscodeDefaults.colors(),
    dotSize: Dp = MochiPasscodeDefaults.DotSize,
    spacing: Dp = MochiPasscodeDefaults.DotSpacing,
    hardwareKeyboard: Boolean = true,
    autoFocus: Boolean = false,
) {
    val length = state.length
    val entered = state.code.length
    val reduce = mochiReduceMotion()
    val scope = rememberCoroutineScope()
    val fills = remember(state) { List(length) { i -> Animatable(if (i < state.code.length) 1f else 0f) } }
    // 动画放进不随按键重启的作用域：连续快速输入时，上一位还没长满也不会被打断在半路
    LaunchedEffect(fills, entered, reduce) {
        for (i in fills.indices) {
            val a = fills[i]
            val target = if (i < entered) 1f else 0f
            if (a.targetValue == target && (a.value == target || a.isRunning)) continue
            scope.launch {
                if (reduce) {
                    a.snapTo(target)
                } else {
                    a.animateTo(target, if (target > 0f) MochiMotionTokens.Bounce else MochiMotionTokens.Settle)
                }
            }
        }
    }
    val focus = remember { FocusRequester() }
    val keyboardEnabled = enabled && hardwareKeyboard
    if (keyboardEnabled && autoFocus) {
        LaunchedEffect(focus) { runCatching { focus.requestFocus() } }
    }
    val keyboard = if (keyboardEnabled) {
        Modifier
            .focusRequester(focus)
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                if (e.key == Key.Backspace || e.key == Key.Delete) {
                    return@onKeyEvent state.deleteLast()
                }
                val ch = e.utf16CodePoint
                if (ch in '0'.code..'9'.code) {
                    state.append(ch - '0'.code)
                } else {
                    false
                }
            }
            .focusable()
    } else {
        Modifier
    }
    val contentAlpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val fillColor = colors.fill.copy(alpha = colors.fill.alpha * contentAlpha)
    val outlineColor = colors.outline.copy(alpha = colors.outline.alpha * contentAlpha)
    Spacer(
        modifier
            .semantics {
                contentDescription = "密码"
                stateDescription = "已输入 $entered 位，共 $length 位"
                if (!enabled) disabled()
            }
            .then(keyboard)
            .size(width = dotSize * length + spacing * (length - 1), height = dotSize)
            .graphicsLayer {
                translationX = shakeOffset(state.shakeProgress) * MochiPasscodeDefaults.ShakeAmplitude.toPx()
            }
            .drawWithCache {
                val r = dotSize.toPx() / 2f
                val step = (dotSize + spacing).toPx()
                val strokePx = MochiPasscodeDefaults.OutlineWidth.toPx()
                val stroke = Stroke(strokePx)
                val cy = size.height / 2f
                onDrawBehind {
                    for (i in 0 until length) {
                        val p = fills[i].value
                        val center = Offset(r + i * step, cy)
                        // 回弹过冲时整个圆略微胀大再落回，描边被实心盖住
                        val swell = max(1f, p)
                        if (p < 1f) drawCircle(outlineColor, (r * swell - strokePx / 2f).coerceAtLeast(0f), center, style = stroke)
                        if (p > 0f) drawCircle(fillColor, r * p, center)
                    }
                }
            },
    )
}

/**
 * 锁屏式密码输入的组合：标题（[title]，比如「输入密码」）+ 圆点 + 数字键盘，左下 / 右下两格交给调用方
 * （「紧急」「取消」「删除」）。键盘输入接到 [state]；判错、解锁照常在 [rememberMochiPasscodeState] 的回调里做。
 *
 * 只是把三样东西按 iOS 锁屏的间距排好（近似值，见 [MochiPasscodeDefaults]），不带任何业务；
 * 版式不同时直接组合 [MochiPasscodeField] 和 [MochiKeypad]。标题拿到 `titleLarge` 字阶和键盘的数字色。
 */
@Composable
public fun MochiPasscodePad(
    state: MochiPasscodeState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keypadColors: MochiKeypadColors = MochiKeypadDefaults.colors(),
    fieldColors: MochiPasscodeColors = MochiPasscodeDefaults.colors(),
    vibrancy: MochiKeypadVibrancy? = null,
    showLetters: Boolean = true,
    autoFocus: Boolean = false,
    title: (@Composable () -> Unit)? = null,
    bottomStart: (@Composable BoxScope.() -> Unit)? = null,
    bottomEnd: (@Composable BoxScope.() -> Unit)? = null,
) {
    val contentAlpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val titleColor = keypadColors.content.copy(alpha = keypadColors.content.alpha * contentAlpha)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (title != null) {
            CompositionLocalProvider(
                LocalContentColor provides titleColor,
                LocalTextStyle provides MochiTheme.textStyles.titleLarge,
                content = title,
            )
            Spacer(Modifier.height(MochiPasscodeDefaults.TitleSpacing))
        }
        MochiPasscodeField(state, enabled = enabled, colors = fieldColors, autoFocus = autoFocus)
        Spacer(Modifier.height(MochiPasscodeDefaults.KeypadSpacing))
        MochiKeypad(
            onDigit = { state.append(it) },
            enabled = enabled,
            colors = keypadColors,
            showLetters = showLetters,
            vibrancy = vibrancy,
            bottomStart = bottomStart,
            bottomEnd = bottomEnd,
        )
    }
}

/**
 * 抖动位移（-1..1，乘振幅）：[MochiPasscodeDefaults.ShakeCycles] 次往复的正弦，振幅按指数 × 线性收尾衰减，
 * 首尾都是 0，结束时不会跳一下。
 */
internal fun shakeOffset(t: Float): Float {
    if (t <= 0f || t >= 1f) return 0f
    val envelope = exp(-ShakeDecay * t) * (1f - t)
    return sin(t * MochiPasscodeDefaults.ShakeCycles * 2f * PI.toFloat()) * envelope
}

/** 抖动振幅的指数衰减速度 */
private const val ShakeDecay = 2.5f
