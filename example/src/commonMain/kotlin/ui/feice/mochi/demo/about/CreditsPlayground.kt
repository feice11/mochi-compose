// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.pages.vibrancy.rememberPhotoDecoder
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.rememberMochiHaptics

private class Credit(val name: String, val login: String, val avatar: Int, val about: String)

private val Credits = listOf(
    Credit("Kyant0", "Kyant0", R.drawable.credit_kyant0, "在图形效果上给了 Mochi 很多帮助。"),
    Credit("MovTery", "MovTery", R.drawable.credit_movtery, "参与了组件库的开发。"),
    Credit("Xenith", "xenith198", R.drawable.credit_xenith, "参与了组件库和示例的开发与打磨。"),
    Credit("Bear", "mif9499", R.drawable.credit_bear, "在动画细节上给了 Mochi 很多帮助。"),
    Credit("Nevoit", "Nevodev", R.drawable.credit_nevoit, "在交互手感上给了 Mochi 很多帮助。"),
    Credit("N.F", "aliencodingjava", R.drawable.credit_nf, "参与了示例应用的开发和翻译。"),
)

/** 鸣谢互动区的状态。放在页面一级，滑出屏幕再回来时麻薯还在原处。 */
@Stable
internal class CreditsState {
    val pile = MochiPile(Credits.size)
    val avatars = mutableStateListOf<ImageBitmap>()
    var frame by mutableLongStateOf(0L)
    var running by mutableStateOf(true)
    var selected by mutableStateOf<Int?>(null)
    var introduced by mutableStateOf(false)

    /** 刚串满的那一串，拎起别的麻薯后清空 */
    var served by mutableStateOf<List<Int>?>(null)

    fun wake() {
        pile.wake()
        running = true
    }
}

/**
 * 个人鸣谢：每人一颗软麻薯。拎起来看名字，按住不放看介绍，拖到竹签上能串成团子。
 */
@Composable
internal fun CreditsPlayground(state: CreditsState, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val pile = state.pile
    val haptics = rememberMochiHaptics()
    val calm = mochiReduceMotion()
    val decoder = rememberPhotoDecoder()
    val density = LocalDensity.current.density
    val brushes = remember(state.avatars.size) {
        state.avatars.map { ShaderBrush(ImageShader(it, TileMode.Mirror, TileMode.Mirror)) }
    }
    val path = remember { Path() }

    SideEffect {
        pile.calm = calm
        pile.onBump = haptics::tick
        pile.onPop = haptics::threshold
        pile.onIntroduce = {
            haptics.longPress()
            state.introduced = true
        }
        pile.onSkewer = { full ->
            if (full) haptics.confirm() else haptics.tapOpen()
            state.served = if (full) pile.skewer.sortedByDescending { it.y }.map { it.index } else null
        }
    }
    LaunchedEffect(state) {
        if (state.avatars.isEmpty()) {
            val loaded = withContext(Dispatchers.Default) { Credits.map { decoder.decode(it.avatar) } }
            state.avatars.addAll(loaded)
        }
    }
    LaunchedEffect(state, state.running) {
        if (!state.running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (pile.awake) {
            withFrameNanos { now ->
                pile.step((now - last) / 1e9f)
                last = now
                state.frame = now
            }
        }
        state.running = false
    }

    val served = state.served
    val person = state.selected?.let { Credits[it] }
    val title = when {
        served != null -> tr("串好一串")
        person != null -> person.name
        else -> tr("拎一颗看看是谁")
    }
    val detail = when {
        served != null -> served.joinToString(tr("、")) { Credits[it].name }
        person != null && state.introduced -> tr(person.about)
        person != null -> tr("按住不放看介绍")
        else -> tr("拖到竹签上，三颗串成一串")
    }
    val stick = if (cs.isDark) Dango.Stick.copy(alpha = 0.85f) else Dango.Stick
    val dough = cs.secondaryContainer
    val names = Credits.joinToString(tr("、")) { it.name }
    val actions = Credits.map { credit ->
        CustomAccessibilityAction(tr("打开 GitHub") + " " + credit.name) {
            onOpen("https://github.com/${credit.login}")
            true
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(StageHeight)
            .clip(MochiRoundedRectangle(26.dp))
            .background(MochiDefaults.groupedContainer()),
    ) {
        // 右边留出 GitHub 按钮的位置
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 68.dp)) {
            MochiBlurText(title, style = ts.titleLarge.emphasized(), color = cs.onSurface, maxLines = 1)
            MochiBlurText(
                detail,
                style = ts.subhead,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged {
                    pile.resize(it.width / density, it.height / density)
                    state.wake()
                }
                .semantics {
                    contentDescription = names
                    customActions = actions
                }
                .pointerInput(state, density) {
                    val held = mutableMapOf<PointerId, MochiBall>()
                    awaitPointerEventScope {
                        try {
                            while (true) {
                                for (change in awaitPointerEvent().changes) {
                                    val x = change.position.x / density
                                    val y = change.position.y / density
                                    if (change.changedToDown()) {
                                        // 没碰到麻薯就不接，页面照常滚动
                                        val ball = pile.ballAt(x, y) ?: continue
                                        held[change.id] = ball
                                        pile.grab(ball, x, y)
                                        haptics.tapOpen()
                                        state.selected = ball.index
                                        state.introduced = false
                                        state.served = null
                                        state.wake()
                                        change.consume()
                                    }
                                    val ball = held[change.id] ?: continue
                                    if (change.pressed) {
                                        pile.moveTo(ball, x, y)
                                    } else {
                                        held.remove(change.id)
                                        pile.release(ball)
                                    }
                                    change.consume()
                                    state.wake()
                                }
                            }
                        } finally {
                            held.values.forEach(pile::release)
                        }
                    }
                },
        ) {
            state.frame
            drawStick(pile, stick)
            // 拎着的画在最上面
            for (ball in pile.balls) if (!ball.held) drawBall(ball, pile, path, brushes.getOrNull(ball.index), dough)
            for (ball in pile.balls) if (ball.held) drawBall(ball, pile, path, brushes.getOrNull(ball.index), dough)
        }
        MochiBlurVisibility(
            visible = person != null && served == null,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
        ) {
            // 退场动画期间 person 可能已经清空
            val target = person ?: return@MochiBlurVisibility
            MochiIconButton(
                onClick = { onOpen("https://github.com/${target.login}") },
                modifier = Modifier.semantics { contentDescription = tr("打开 GitHub") },
                size = 44.dp,
            ) {
                Glyph(DemoIcons.GITHUB, LocalContentColor.current, size = 20)
            }
        }
    }
}

private val StageHeight = 340.dp

/** 头像离麻薯边缘的距离，露出一圈面皮 */
private const val DoughRim = 3.5f

private fun DrawScope.drawStick(pile: MochiPile, color: Color) {
    if (pile.width == 0f) return
    val k = density
    val path = Path().apply {
        moveTo(pile.stickX * k, pile.height * k)
        quadraticTo(
            pile.stickX * k,
            (pile.height + pile.stickTop) / 2f * k,
            (pile.stickX + pile.sway) * k,
            pile.stickTop * k,
        )
    }
    drawPath(
        path,
        color,
        style = Stroke(MochiPile.StickWidth * k, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawBall(ball: MochiBall, pile: MochiPile, path: Path, avatar: ShaderBrush?, dough: Color) {
    val k = density
    // 串在签上的跟着签子一起弯
    val up = ((pile.height - ball.y) / MochiPile.StickHeight).coerceIn(0f, 1f)
    val bend = if (ball.skewered) pile.sway * up * up else 0f
    val center = Offset((ball.x + bend) * k, ball.y * k)
    withTransform({ translate(center.x, center.y) }) {
        path.outline(ball, inset = 0f, scale = k, turn = 0f, origin = 0f)
        drawPath(path, dough)
    }
    if (avatar == null) return
    // 在头像自己的坐标里描轮廓，这样头像会跟着转，边缘仍有抗锯齿
    val scale = ball.radius * 2f * k / AvatarPixels
    withTransform({
        translate(center.x, center.y)
        rotate(ball.tilt * 180f / PI.toFloat(), Offset.Zero)
        scale(scale, scale, Offset.Zero)
        translate(-AvatarPixels / 2f, -AvatarPixels / 2f)
    }) {
        path.outline(ball, inset = DoughRim, scale = k / scale, turn = -ball.tilt, origin = AvatarPixels / 2f)
        drawPath(path, avatar)
    }
}

private const val AvatarPixels = 256f

/** 采样点之间用中点二次曲线连起来，得到一圈光滑的轮廓。 */
private fun Path.outline(ball: MochiBall, inset: Float, scale: Float, turn: Float, origin: Float) {
    rewind()
    val n = MochiBall.Samples
    fun x(i: Int) = origin + (ball.shape[i % n] - inset) * scale * cos(2f * PI.toFloat() * (i % n) / n + turn)
    fun y(i: Int) = origin + (ball.shape[i % n] - inset) * scale * sin(2f * PI.toFloat() * (i % n) / n + turn)
    moveTo((x(n - 1) + x(0)) / 2f, (y(n - 1) + y(0)) / 2f)
    for (i in 0 until n) quadraticTo(x(i), y(i), (x(i) + x(i + 1)) / 2f, (y(i) + y(i + 1)) / 2f)
    close()
}
