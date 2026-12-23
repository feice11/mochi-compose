// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 让位的方向：在一行里撑开宽度，还是在一列里撑开高度。 */
public enum class MochiRoomAxis {
    Horizontal,
    Vertical,
}

/** 移位、让位和滚动换字共用的曲线。三者一起出现时步调一致。 */
public object MochiDisplacementDefaults {
    /** 换到新位置：略微过冲，和控件位移同一套手感 */
    public val ShiftSpec: FiniteAnimationSpec<Offset> = spring(ShiftDamping, ShiftStiffness, Offset(0.5f, 0.5f))

    /** 撑开和收回空间 */
    public val RoomSpec: FiniteAnimationSpec<Float> = MochiMotionTokens.Control
}

/**
 * 移位：元素在父布局里换了位置时，从旧位置滑到新位置，不瞬移。
 * 适合折行变了、前面删掉一项、顺序调换。放在每个子项上，子项要用 `key` 保持身份。
 *
 * 首次出现直接就位。旁边的元素正在逐帧变宽时，本来就会被平滑推着走，这里不再叠加一层滞后。
 * 懒加载列表和网格请用自带的 `Modifier.animateItem()`。
 */
public fun Modifier.mochiShift(
    enabled: Boolean = true,
    animationSpec: AnimationSpec<Offset> = MochiDisplacementDefaults.ShiftSpec,
): Modifier = this then ShiftElement(enabled, animationSpec)

private data class ShiftElement(val enabled: Boolean, val spec: AnimationSpec<Offset>) : ModifierNodeElement<ShiftNode>() {
    override fun create(): ShiftNode = ShiftNode(enabled, spec)

    override fun update(node: ShiftNode) {
        node.enabled = enabled
        node.spec = spec
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiShift"
        properties["enabled"] = enabled
    }
}

private class ShiftNode(var enabled: Boolean, var spec: AnimationSpec<Offset>) :
    Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {
    private val offset = Animatable<Offset, AnimationVector2D>(Offset.Zero, Offset.VectorConverter)
    private var last: Offset? = null
    private var job: Job? = null

    override fun onDetach() {
        job?.cancel()
        job = null
        last = null
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val jump = ShiftThreshold.toPx()
        return layout(placeable.width, placeable.height) {
            val now = if (isLookingAhead) null else coordinates?.positionInParent()
            if (now != null) {
                val before = last
                last = now
                if (before != null && (before - now).getDistance() > jump) {
                    if (enabled && !isReduceMotion()) glideFrom(before - now) else stop()
                }
            }
            val shift = offset.value
            placeable.place(shift.x.roundToInt(), shift.y.roundToInt())
        }
    }

    /** 从此刻看到的位置接着走，动画途中再次换位也不跳。 */
    private fun glideFrom(delta: Offset) {
        val start = offset.value + delta
        val velocity = offset.velocity
        job?.cancel()
        job = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            offset.snapTo(start)
            offset.animateTo(Offset.Zero, spec, initialVelocity = velocity)
        }
    }

    private fun stop() {
        job?.cancel()
        job = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(Offset.Zero) }
    }
}

/**
 * 让位：出现时先把空间撑开、推走旁边的内容，内容随后进来；消失时内容先走，空间再合上。
 * 全程不模糊。放在 `Row` 里用 [MochiRoomAxis.Horizontal]，放在 `Column` 里用 [MochiRoomAxis.Vertical]。
 *
 * 间距写进 [content] 里（例如 `Modifier.padding(start = 8.dp)`），收起后才不会留下一道空隙。
 * 需要柔焦质感时改用 [MochiBlurVisibility]。
 */
@Composable
public fun MochiRoomVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    axis: MochiRoomAxis = MochiRoomAxis.Horizontal,
    animationSpec: FiniteAnimationSpec<Float> = MochiDisplacementDefaults.RoomSpec,
    content: @Composable () -> Unit,
) {
    val reduce = mochiReduceMotion()
    val room = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, reduce) {
        val target = if (visible) 1f else 0f
        if (room.value != target || room.isRunning) room.animateTo(target, if (reduce) snap() else animationSpec)
    }
    val present by remember { derivedStateOf { room.value > 0.001f } }
    val moving by remember { derivedStateOf { room.value < 0.999f } }
    if (!visible && !present) return
    Box(
        modifier
            .then(if (moving) Modifier.clipToBounds() else Modifier)
            .layout { measurable, constraints ->
                val horizontal = axis == MochiRoomAxis.Horizontal
                // 按自然大小测量。空间还没撑开时不能把文字挤到换行
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val open = room.value.coerceAtLeast(0f)
                val width = if (horizontal) (placeable.width * open).roundToInt() else placeable.width
                val height = if (horizontal) placeable.height else (placeable.height * open).roundToInt()
                layout(width, height) { placeable.placeRelative(0, 0) }
            }
            .graphicsLayer {
                val entered = smoothstep(EnterFrom, 1f, room.value)
                alpha = entered
                val scale = lerp(EnterScale, 1f, entered)
                scaleX = scale
                scaleY = scale
            },
    ) { content() }
}

/**
 * 滚动换字：旧字往上走，新字从下面跟上来，宽度同时过渡，旁边的内容跟着让位。
 * [forward] 为 false 时方向相反，适合「上一个」。整段文字才用它，数字用 [MochiCounterText]。
 */
@Composable
public fun MochiRollText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    forward: Boolean = true,
) {
    if (mochiReduceMotion()) {
        Text(text, modifier, color = color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            val sign = if (forward) 1 else -1
            (slideInVertically(RollSpec) { it * sign } + fadeIn(MochiMotionTokens.Fade))
                .togetherWith(slideOutVertically(RollSpec) { -it * sign } + fadeOut(MochiMotionTokens.FadeOut))
                .using(SizeTransform(clip = true) { _, _ -> RollSizeSpec })
        },
        label = "mochiRollText",
    ) {
        Text(it, color = color, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

// 与 MochiMotionTokens.Control 相同：response 0.34s，阻尼比 0.86
private const val ShiftDamping = 0.86f
private const val ShiftStiffness = 341.5f

/** 一次挪动超过这么多才算换位置；更小的是旁边元素逐帧变宽推过来的 */
private val ShiftThreshold = 12.dp

private const val EnterFrom = 0.35f
private const val EnterScale = 0.86f

private val RollSpec = spring(1f, ShiftStiffness, IntOffset(1, 1))
private val RollSizeSpec = spring(1f, ShiftStiffness, IntSize(1, 1))
