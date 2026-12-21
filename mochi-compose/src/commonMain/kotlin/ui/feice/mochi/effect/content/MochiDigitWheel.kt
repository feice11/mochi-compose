// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.utils.HalfPi
import ui.feice.mochi.utils.smoothstep

/*
 * 计数器的一位数字：一个 0..9 循环的滚轮。数字变化时滚轮真的转过去（6 变 1 依次经过 5、4、3、2），
 * 画成一段圆弧，越快越小、越淡、越糊；高位出现时整格从下面升上来，消失时沉下去。
 *
 * 所有量都在绘制阶段读，动画期间不重组。单位「格」= 相邻两个数字的间距（[DigitGlyphs.pitch]）。
 *
 * 滚轮动画（弧面滚轮、按速度的变焦 / 淡化 / 模糊、反向冻结、按剩余距离现算的弹簧）由 Bear
 * （https://github.com/mif9499）设计实现，这里改成用主题字阶排版、模糊走 [mochiBlur]。
 */

/** 弯曲滚轮：纵向 1 格对应 45° 圆弧，只是绘制时的映射 */
private val WheelRadiansPerCell: Float = (PI / 4).toFloat()
private val WheelRadiusCells: Float = 1f / WheelRadiansPerCell

/** 格距相对数字墨迹高度：小于 1，轮盘上相邻的数字在纵向互相压住一点 */
private const val WheelPitchPerInk = 0.8f

/** 变焦：满速时整格缩到 1 − 0.4。字号和间距同一个比例，多出来的数字是整体缩小挤进来的，没有挤压感 */
private const val WheelZoomAmount = 0.4f

/** 下沉：离中心一格缩到 1 − 0.5（滚面的深度感），按 smoothstep 走，滚过中心时没有折角 */
private const val WheelSinkAmount = 0.5f

/** 按屏幕位置淡出：0.5 格以内不透明，0.85 格外看不见。静止时相邻数字在 0.95 格，所以只看到一行 */
private const val WheelFadeStartCells = 0.5f
private const val WheelFadeEndCells = 0.85f

/** |偏移| 小于它的字算「中心那个」，最后画、压在上面 */
private const val CenterLiftCells = 0.5f

/** 到淡出带终点就完全透明了：高速时按它算可见的格数，不遍历一圈画不出来的数字 */
private val VisibleTurnRadians: Float = asin((WheelFadeEndCells / WheelRadiusCells).coerceAtMost(1f))

private val TurnSides = intArrayOf(-1, 1)
private val CenterTurn = intArrayOf(0)

/** 快到这个速度（格/秒）模糊满档；模糊上限锁在一格过渡的程度（峰值约 7 格/秒），滚得再快也不更糊 */
private const val MotionBlurVelocity = 12f
private const val SingleStepPeakVelocity = 7f
private val MaxBlurFraction: Float = smoothstep(0f, MotionBlurVelocity, SingleStepPeakVelocity)

/** 变焦满速（格/秒）：一格一格地变几乎不缩，连加、大跨度才明显缩小 */
private const val ZoomFullVelocity = 30f

/** 满速时透明度再乘 1 − 0.45 */
private const val MotionFade = 0.45f

/** 退场的格子往下沉多远（格）：走满 2 格时无论停在哪个相位都已离开本格。进场从 +1 升到 0 */
private const val RetireShift = 2f

/** 位数变化时宽度的过渡：380ms 临界阻尼，与数位滚轮升降节奏同步推拉相邻数字，不急跳不回弹 */
private val DigitSlideSpring = MochiSprings.smooth<Float>(380, visibilityThreshold = 0.005f)

/** 一种字体字号下的 0–9：排好版的字形和量出来的墨迹 */
internal class DigitGlyphs(
    val layouts: Array<TextLayoutResult>,
    /** 一格的大小 = 一个数字（等宽数字）排出来的大小，和同一行 Text 里的数字完全一样 */
    val width: Int,
    val height: Int,
    /** 数字墨迹的中心离格子顶边多远（px），滚动、缩放都绕着它 */
    val inkCenter: Float,
    val inkHalf: Float,
    /** 相邻两个数字的间距（px） */
    val pitch: Float,
)

private data class DigitGlyphKey(
    val style: TextStyle,
    val density: Float,
    val fontScale: Float,
    val layoutDirection: LayoutDirection,
    val fontFamilyResolver: FontFamily.Resolver,
)

private const val DigitGlyphCacheSize = 24

private val DigitGlyphCache = object : LinkedHashMap<DigitGlyphKey, DigitGlyphs>(DigitGlyphCacheSize, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<DigitGlyphKey, DigitGlyphs>?): Boolean = size > DigitGlyphCacheSize
}

@Composable
internal fun rememberDigitGlyphs(style: TextStyle): DigitGlyphs {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val resolver = LocalFontFamilyResolver.current
    return remember(style, density.density, density.fontScale, layoutDirection, resolver) {
        val key = DigitGlyphKey(style, density.density, density.fontScale, layoutDirection, resolver)
        synchronized(DigitGlyphCache) { DigitGlyphCache[key] } ?: run {
            val measurer = TextMeasurer(resolver, density, layoutDirection, cacheSize = 0)
            val layouts = Array(10) { measurer.measure(it.toString(), style, maxLines = 1) }
            var top = Float.MAX_VALUE
            var bottom = -Float.MAX_VALUE
            for (l in layouts) {
                val b = l.getPathForRange(0, 1).getBounds()
                if (b.height > 0f) {
                    top = minOf(top, b.top)
                    bottom = maxOf(bottom, b.bottom)
                }
            }
            val height = layouts[0].size.height
            if (top > bottom) {
                top = height * 0.25f
                bottom = height * 0.75f
            }
            DigitGlyphs(
                layouts = layouts,
                width = layouts.maxOf { it.size.width },
                height = height,
                inkCenter = (top + bottom) / 2f,
                inkHalf = (bottom - top) / 2f,
                pitch = (bottom - top) * WheelPitchPerInk,
            ).also { synchronized(DigitGlyphCache) { DigitGlyphCache[key] = it } }
        }
    }
}

/** 滚轮位置 [index] 和这个位置上的数字；相邻位置差一个数字，数字按位置循环推出来 */
private class WheelTrack(var digit: Int) {
    var index = 0

    /**
     * 换成数字 [d]：[direction] > 0 往前滚（新数字从下面上来）、< 0 往回滚、0 走近的那边。
     * 同一个数字再推一次不动（组合阶段可能重复调用）
     */
    fun push(d: Int?, direction: Int): Int {
        if (d == null || d == digit) return index
        index += when {
            direction > 0 -> (d - digit + 10) % 10
            direction < 0 -> -((digit - d + 10) % 10)
            else -> ((d - digit + 15) % 10) - 5
        }
        digit = d
        return index
    }

    fun digitAt(turn: Int): Int = ((digit + turn - index) % 10 + 10) % 10
}

private class WheelVisualState(
    val track: WheelTrack,
    val roll: Animatable<Float, AnimationVector1D>,
    val shift: Animatable<Float, AnimationVector1D>,
    val presence: Animatable<Float, AnimationVector1D>,
    val hold: MotionHold,
    initialGlyphs: DigitGlyphs,
    initialColor: Color,
    initialDensity: Float,
) {
    var glyphs: DigitGlyphs = initialGlyphs
    var color: Color = initialColor
    var densityScalar: Float = initialDensity
    var target: Int = 0
    var approachDir: Int = 1
    var retiring: Boolean = false
    var w: Int = 0
    var h: Int = 0
    var pitch: Float = 0f
    var maxBlurPx: Float = 0f
    var padX: Int = 0
    var padY: Int = 0
    var callerBrush: Brush? = null
    var baseBrushAlpha: Float = 1f
    val centerTurns = IntArray(20)

    init {
        syncGlyphMetrics(initialGlyphs)
    }

    fun syncGlyphMetrics(g: DigitGlyphs) {
        glyphs = g
        val style = g.layouts[0].layoutInput.style
        val brush = style.brush
        callerBrush = brush
        baseBrushAlpha = if (brush != null) {
            val sa = style.alpha
            if (sa.isNaN()) 1f else sa.coerceIn(0f, 1f)
        } else {
            1f
        }
        w = g.width
        h = g.height
        pitch = g.pitch
        maxBlurPx = w / 4f
        val reach = 2f * WheelFadeEndCells * pitch + g.inkHalf + maxBlurPx
        padY = ceil(maxOf(reach - g.inkCenter, g.inkCenter + reach - h, 0f)).toInt()
        padX = ceil(maxBlurPx).toInt()
    }

    fun speed(): Float {
        roll.value
        shift.value
        val v = abs(roll.velocity) + abs(shift.velocity)
        return if (v.isFinite()) maxOf(v, hold.speed) else hold.speed
    }

    val blurRadiusProvider: () -> Dp = {
        val f = smoothstep(0f, MotionBlurVelocity, speed()).coerceAtMost(MaxBlurFraction)
        ((f * maxBlurPx) / densityScalar).dp
    }
}

/**
 * 一位数字的滚轮。[digit] = null 时这一位正在消失（沉下去、宽度收回 0）；从 null 变回数字就从半路升回来。
 * [born] = 这一位是后来才出现的（从下面升上来、宽度从 0 长出来），否则一开始就停在位上
 */
@Composable
internal fun CounterWheel(digit: Int?, direction: Int, born: Boolean, glyphs: DigitGlyphs, color: Color, onRetire: () -> Unit = {}) {
    val track = remember { WheelTrack(digit ?: 0) }
    val target = track.push(digit, direction)
    val absent = digit == null
    val reduceMotion = mochiReduceMotion()
    val currentReduce by rememberUpdatedState(reduceMotion)
    val currentOnRetire by rememberUpdatedState(onRetire)
    val roll = remember { Animatable(target.toFloat()) }
    val shift = remember { Animatable(if (born || absent) 1f else 0f) }
    val presence = remember { Animatable(if (born || absent) 0f else 1f) }
    // 这一格正从哪一侧接近目标（+1 从下往上）。越过目标点后按它剔掉目标背后的字；
    // 必须在组合阶段跟目标一起换，否则新目标的第一帧拿旧方向剔除，整格会空一帧
    val approachDir = remember { mutableIntStateOf(1) }
    val approachTarget = remember { mutableIntStateOf(target) }
    val hold = rememberMotionHold(
        position = { roll.value + shift.value },
        speed = { abs(roll.velocity) + abs(shift.velocity) },
    )
    val densityScalar = LocalDensity.current.density
    val visualState = remember {
        WheelVisualState(track, roll, shift, presence, hold, glyphs, color, densityScalar).also {
            it.target = target
            it.retiring = absent
        }
    }
    visualState.target = target
    visualState.retiring = absent
    visualState.densityScalar = densityScalar
    SideEffect {
        if (approachTarget.intValue != target) {
            approachTarget.intValue = target
            val dir = if (target - roll.value >= 0f) 1 else -1
            approachDir.intValue = dir
            visualState.approachDir = dir
        } else {
            visualState.approachDir = approachDir.intValue
        }
    }
    val retiring by rememberUpdatedState(absent)

    // 弹簧按「还剩几格 + 现在多快」现算：滚一格和滚九格回弹一样大，连按时动量接着走
    LaunchedEffectTarget(target.toFloat(), reduceMotion) { t ->
        if (currentReduce) {
            hold.clear()
            roll.snapTo(t)
            return@LaunchedEffectTarget
        }
        // 格子在视口外（新生 / 退场途中）：轮盘直接落到目标，免得升上来的时候当着人转
        if (abs(shift.value) > WheelFadeEndCells) roll.snapTo(t)
        // 新目标要倒着走：速度必然过零，先冻住当前的运动量，模糊不会在那一瞬间闪回清晰
        if ((t - roll.value) * roll.velocity < 0f) hold.freeze(abs(roll.velocity) + abs(shift.velocity))
        roll.animateTo(t, retargetSpring(t - roll.value, roll.velocity))
    }
    LaunchedEffectTarget(if (absent) RetireShift else 0f, reduceMotion) { t ->
        if (currentReduce) {
            hold.clear()
            shift.snapTo(t)
            return@LaunchedEffectTarget
        }
        if ((t - shift.value) * shift.velocity < 0f) hold.freeze(abs(roll.velocity) + abs(shift.velocity))
        shift.animateTo(t, retargetSpring(t - shift.value, shift.velocity))
    }
    val presenceGen = remember { mutableIntStateOf(0) }
    LaunchedEffectTarget(if (absent) 0f else 1f, reduceMotion) { t ->
        val gen = ++presenceGen.intValue
        if (currentReduce) {
            presence.snapTo(t)
        } else {
            presence.animateTo(t, DigitSlideSpring)
        }
        if (t == 0f && retiring && gen == presenceGen.intValue) {
            if (!currentReduce) {
                snapshotFlow {
                    gen != presenceGen.intValue ||
                        !retiring ||
                        abs(shift.value) >= WheelFadeEndCells - 0.02f ||
                        (!shift.isRunning && shift.targetValue == RetireShift)
                }.first { it }
            }
            if (retiring && gen == presenceGen.intValue) {
                currentOnRetire()
            }
        }
    }

    Spacer(
        Modifier
            .then(WheelLayoutElement(visualState, glyphs))
            .mochiBlur(continuous = true, radius = visualState.blurRadiusProvider)
            .then(WheelDrawElement(visualState, glyphs, color)),
    )
}

private class WheelLayoutElement(val state: WheelVisualState, val glyphs: DigitGlyphs) : ModifierNodeElement<WheelLayoutNode>() {
    override fun create(): WheelLayoutNode = WheelLayoutNode(state)

    override fun update(node: WheelLayoutNode) {
        val glyphsChanged = state.glyphs !== glyphs
        node.state = state
        if (glyphsChanged) {
            state.syncGlyphMetrics(glyphs)
            node.invalidateMeasurement()
        }
    }

    override fun equals(other: Any?): Boolean = other is WheelLayoutElement && other.state === state && other.glyphs === glyphs

    override fun hashCode(): Int = state.hashCode() * 31 + glyphs.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiCounterWheelLayout"
    }
}

private class WheelLayoutNode(var state: WheelVisualState) :
    Modifier.Node(),
    LayoutModifierNode {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val st = state
        val w = st.w
        val h = st.h
        val padX = st.padX
        val padY = st.padY
        val p = measurable.measure(Constraints.fixed(w + padX * 2, h + padY * 2))
        val slot = (w * st.presence.value.coerceAtLeast(0f)).roundToInt()
        return layout(slot, h) { p.place((slot - w) / 2 - padX, -padY) }
    }
}

private class WheelDrawElement(val state: WheelVisualState, val glyphs: DigitGlyphs, val color: Color) :
    ModifierNodeElement<WheelDrawNode>() {
    override fun create(): WheelDrawNode = WheelDrawNode(state)

    override fun update(node: WheelDrawNode) {
        val changed = state.glyphs !== glyphs || state.color != color
        node.state = state
        if (state.glyphs !== glyphs) state.syncGlyphMetrics(glyphs)
        state.color = color
        if (changed) node.invalidateDraw()
    }

    override fun equals(other: Any?): Boolean =
        other is WheelDrawElement && other.state === state && other.glyphs === glyphs && other.color == color

    override fun hashCode(): Int = (state.hashCode() * 31 + glyphs.hashCode()) * 31 + color.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiCounterWheelDraw"
    }
}

private class WheelDrawNode(var state: WheelVisualState) :
    Modifier.Node(),
    DrawModifierNode {
    override fun ContentDrawScope.draw() {
        val st = state
        val shiftCells = st.shift.value
        if (abs(shiftCells) >= WheelFadeEndCells) {
            drawContent()
            return
        }
        val position = st.roll.value
        val s = st.speed()
        val zoom = 1f - WheelZoomAmount * (s / ZoomFullVelocity).coerceIn(0f, 1f)
        val alphaScale = 1f - MotionFade * smoothstep(0f, MotionBlurVelocity, s)
        val shiftFade = 1f - smoothstep(WheelFadeStartCells, WheelFadeEndCells, abs(shiftCells))
        val glyphs = st.glyphs
        val w = st.w
        val pitch = st.pitch
        val cx = st.padX + w / 2f
        val cy = st.padY + glyphs.inkCenter
        val topLeft = Offset(-w / 2f, -glyphs.inkCenter)
        val travel = st.approachDir
        val target = st.target
        val retiring = st.retiring
        val passedTarget = (position - target) * travel > 0
        val base = floor(position).toInt()
        val turns = ceil(VisibleTurnRadians / (WheelRadiansPerCell * zoom)).toInt().coerceIn(1, 8)
        val callerBrush = st.callerBrush
        val baseBrushAlpha = st.baseBrushAlpha
        val color = st.color
        val track = st.track
        val canvas = drawContext.canvas
        val centerTurns = st.centerTurns
        var centerCount = 0

        fun drawTurn(turn: Int, u: Float, angle: Float, arc: Float, screen: Float) {
            val rollFade = 1f - smoothstep(WheelFadeStartCells, WheelFadeEndCells, abs(arc))
            val alpha = rollFade * shiftFade * alphaScale
            if (alpha <= 0.01f) return
            val sink = (1f - WheelSinkAmount * smoothstep(0f, 1f, abs(u))).coerceAtLeast(0.1f)
            val sx = zoom * sink
            val sy = sx * cos(angle)
            canvas.save()
            canvas.translate(cx, cy + screen * pitch)
            canvas.scale(sx, sy)
            val layoutResult = glyphs.layouts[track.digitAt(turn)]
            if (callerBrush != null) {
                drawText(
                    textLayoutResult = layoutResult,
                    brush = callerBrush,
                    topLeft = topLeft,
                    alpha = (alpha * baseBrushAlpha).coerceIn(0f, 1f),
                )
            } else {
                drawText(
                    textLayoutResult = layoutResult,
                    color = color,
                    topLeft = topLeft,
                    alpha = alpha,
                )
            }
            canvas.restore()
        }

        // 单趟先画靠外的数字并收集中心数字，随后补画中心数字压在最上面（零 withTransform 闭包分配）
        for (d in turns downTo 0) {
            for (side in if (d == 0) CenterTurn else TurnSides) {
                val turn = base + side * d
                if (passedTarget && !retiring && (turn - target) * travel > 0) continue
                val u = turn - position
                val angle = u * WheelRadiansPerCell * zoom
                if (angle <= -HalfPi || angle >= HalfPi) continue
                val arc = WheelRadiusCells * sin(angle)
                if (abs(arc) >= WheelFadeEndCells) continue
                val screen = arc + shiftCells
                if (abs(screen) < CenterLiftCells) {
                    if (centerCount < centerTurns.size) {
                        centerTurns[centerCount++] = turn
                    }
                    continue
                }
                drawTurn(turn, u, angle, arc, screen)
            }
        }
        for (i in 0 until centerCount) {
            val turn = centerTurns[i]
            val u = turn - position
            val angle = u * WheelRadiansPerCell * zoom
            val arc = WheelRadiusCells * sin(angle)
            drawTurn(turn, u, angle, arc, arc + shiftCells)
        }
        drawContent()
    }
}

/*
 * —— 弹簧：重定向时按「还剩几格 + 现在多快」现算 ——
 * 过冲锁死在 OvershootCells（和离多近、冲多快无关）；峰值速度按 7.05·距离^0.75 走，各距离手感接近、长距离不拖；
 * 带进来的初速已经比这个快时不再加速，而是加刚度刹车。最后用真实初速反解阻尼，让带初速的过冲也落在 OvershootCells。
 * 刻意不锁到位时间：远的格子走得久一点，各位错开落定，比齐刷刷同时收住自然。
 */

/** 落地时的过冲（格）：要小于 1 − 淡出带，背后的数字才永远露不出来 */
private const val OvershootCells = 0.0948f
private const val PeakVelocityAnchor = 7.05f
private const val PeakVelocityExponent = 0.75f
private const val MinDistance = 0.35f
private const val MinDamping = 0.40f
private const val MaxDamping = 0.93f
private const val MinStiffness = 8f
private const val MaxStiffness = 8000f
private const val DampingSolverSteps = 12
private const val VisibilityThreshold = 0.002f
private val TwoPi = (2.0 * PI).toFloat()

/** [remaining] = 目标 − 当前位置（格，有符号），[velocity] = 当前速度（格/秒）。都要在 animateTo 之前读 */
private fun retargetSpring(remaining: Float, velocity: Float): SpringSpec<Float> {
    val distance = abs(remaining).coerceAtLeast(MinDistance)
    val toward = if (remaining >= 0f) velocity else -velocity
    val targetPeak = PeakVelocityAnchor * distance.pow(PeakVelocityExponent)
    val damping = dampingForDistance(distance)
    val base = stiffnessForPeak(distance, damping, targetPeak)
    val carry = (toward / targetPeak).coerceAtLeast(0f)
    val stiffness = if (carry > 1f) (base * carry * carry).coerceAtMost(MaxStiffness) else base
    return spring(
        dampingRatio = dampingForOvershoot(distance, toward, stiffness),
        stiffness = stiffness,
        visibilityThreshold = VisibilityThreshold,
    )
}

/** 静止起步：过冲率只由阻尼定，闭式反解让它正好等于 OvershootCells / 距离 */
private fun dampingForDistance(distance: Float): Float {
    val c = ln(distance / OvershootCells) / PI.toFloat()
    return (c / sqrt(1f + c * c)).coerceIn(MinDamping, 0.92f)
}

/**
 * 静止起步峰值速度精确闭式解：v_peak = D·ω·exp(−ζ·arccos(ζ)/√(1−ζ²)) 与 √stiffness 严格成正比，
 * 直接反解 stiffness 仅需 1 次 exp() + 1 次 acos()，替代原来的 32×6 = 192 次 exp() 二分搜索。
 */
private fun stiffnessForPeak(distance: Float, damping: Float, target: Float): Float {
    val z = damping.coerceIn(0f, 0.9999f)
    val sinTheta = sqrt((1f - z * z).coerceAtLeast(1e-4f))
    val factor = exp(-z * acos(z) / sinTheta)
    val omega = target / (distance * factor)
    return (omega * omega).coerceIn(MinStiffness, MaxStiffness)
}

/** 首个正向过冲峰值：单次 exp()（指数包络严格递减，最小正极值点即为全局最大过冲），零对象分配 */
private fun overshoot(distance: Float, velocity: Float, damping: Float, stiffness: Float): Float {
    val omega = sqrt(stiffness)
    val sinTheta = sqrt((1f - damping * damping).coerceAtLeast(1e-4f))
    val omegaD = omega * sinTheta
    val x0 = -distance
    val b = (velocity + damping * omega * x0) / omegaD
    var phi = atan2(b, x0)
    if (phi > 0f) phi -= TwoPi
    val decay = damping * omega
    val amplitude = sqrt(x0 * x0 + b * b) * sinTheta
    val turn = -atan(decay / omegaD)
    val period = TwoPi / omegaD
    var t = (turn + phi) / omegaD
    while (t <= 0f) t += period
    return amplitude * exp(-decay * t)
}

private fun dampingForOvershoot(distance: Float, velocity: Float, stiffness: Float): Float {
    if (abs(velocity) < 1e-4f) {
        val c = ln(distance / OvershootCells) / PI.toFloat()
        return (c / sqrt(1f + c * c)).coerceIn(MinDamping, MaxDamping)
    }
    var lo = 0.02f
    var hi = 0.99f
    repeat(DampingSolverSteps) {
        val mid = (lo + hi) * 0.5f
        if (overshoot(distance, velocity, mid, stiffness) > OvershootCells) lo = mid else hi = mid
    }
    return ((lo + hi) * 0.5f).coerceIn(MinDamping, MaxDamping)
}

/*
 * —— 反向冻结 ——
 * 换目标要求轮盘倒着走时，速度会先减到 0 再反向加速，效果直接读速度会在那一瞬间闪回清晰。
 * 冻住当时的运动量，等反过来的速度追上它再放开；正常减速到停、弹簧自带的过冲都不冻结。
 */

/** 反向速度一直追不上（目标很近）时靠它放掉（秒） */
private const val ReleaseSeconds = 0.2f
private const val IdleSpeed = 0.5f
private const val MaxFrameSeconds = 0.05f

private class MotionHold {
    var speed by mutableFloatStateOf(0f)
        private set

    fun freeze(atSpeed: Float) {
        if (atSpeed > speed) speed = atSpeed
    }

    fun clear() {
        speed = 0f
    }

    fun decay(seconds: Float) {
        speed *= exp(-seconds / ReleaseSeconds)
    }
}

/** 位置第一次变化才开始逐帧推进，停住且冻结值放完就停，不动时不空转 */
@Composable
private fun rememberMotionHold(position: () -> Float, speed: () -> Float): MotionHold {
    val hold = remember { MotionHold() }
    val latestPosition by rememberUpdatedState(position)
    val latestSpeed by rememberUpdatedState(speed)
    LaunchedEffect(hold) {
        while (true) {
            snapshotFlow { latestPosition() }.drop(1).first()
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                val seconds = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(MaxFrameSeconds)
                last = now
                val current = latestSpeed().let { if (it.isFinite()) it else 0f }
                if (current >= hold.speed) hold.clear() else hold.decay(seconds)
                if (current <= IdleSpeed && hold.speed <= IdleSpeed) {
                    hold.clear()
                    break
                }
            }
        }
    }
    return hold
}

/**
 * 目标变了只把新目标交给 [onTarget]，不重启协程：重启会先取消上一次 animateTo，取消时速度被清零；
 * 在上一次还在跑时发起新的一次，新动画在调用点读到的是活的速度，连按的动量才接得上
 */
@Composable
private fun LaunchedEffectTarget(target: Float, reduceMotion: Boolean, onTarget: suspend (Float) -> Unit) {
    val latestTarget by rememberUpdatedState(target)
    val latestOnTarget by rememberUpdatedState(onTarget)
    LaunchedEffect(reduceMotion) {
        val scope = CoroutineScope(coroutineContext)
        snapshotFlow { latestTarget }.collect { value -> scope.launch { latestOnTarget(value) } }
    }
}
