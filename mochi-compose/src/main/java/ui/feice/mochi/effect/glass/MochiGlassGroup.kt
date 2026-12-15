// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import ui.feice.mochi.anim.SpringAxis
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.glass.engine.GlassBody
import ui.feice.mochi.effect.glass.engine.GlassMergeBuffer
import ui.feice.mochi.effect.glass.engine.GlassMergeMax
import ui.feice.mochi.effect.glass.engine.LiquidMaxElements
import ui.feice.mochi.effect.glass.engine.LiquidPressSpec
import ui.feice.mochi.effect.glass.engine.LiquidTracks
import ui.feice.mochi.effect.glass.engine.at
import ui.feice.mochi.effect.glass.engine.fallbackOutline
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiTheme

/** 玻璃块位置或尺寸的弹簧：角频率 [omega]（rad/s）、阻尼比 [damping] */
@Immutable
public data class MochiGlassSpring(val omega: Float, val damping: Float) {
    public companion object {
        /** 网页版默认的位置弹簧 */
        public val Position: MochiGlassSpring = MochiGlassSpring(12.9f, 0.7f)

        /** 网页版默认的尺寸弹簧 */
        public val Size: MochiGlassSpring = MochiGlassSpring(11.9f, 0.7f)
    }
}

/**
 * 玻璃容器里的一块（SwiftUI 的一个 glassEffect）。位置、尺寸都有弹簧（位置 ω 12.9、尺寸 ω 11.9，阻尼 0.7），
 * 按压时放大 1.875%。坐标是容器里的 px，以块的中心为准。用 [MochiGlassGroupState.item] 创建
 */
@Stable
public class MochiGlassItem internal constructor(
    cornerRadius: Dp?,
    visible: Boolean,
    positionSpring: MochiGlassSpring,
    sizeSpring: MochiGlassSpring,
) {
    /** 圆角；null 是胶囊 */
    public var cornerRadius: Dp? by mutableStateOf(cornerRadius)

    /** 是否显示：长出来 / 收回去请用 [MochiGlassGroupState.bloom]、[MochiGlassGroupState.pop] */
    public var visible: Boolean by mutableStateOf(visible)
        internal set

    /** 内容的不透明度目标（0..1），按 14/s 逼近；玻璃本身不受影响 */
    public var dim: Float = 1f
        set(value) {
            if (field != value) {
                field = value
                owner?.let { it.wake++ }
            }
        }

    internal var owner: MochiGlassGroupState? = null

    internal var tx = 0f
    internal var ty = 0f
    internal var w by mutableFloatStateOf(44f)
    internal var h by mutableFloatStateOf(44f)
    internal val px = SpringAxis(positionSpring.omega, positionSpring.damping)
    internal val py = SpringAxis(positionSpring.omega, positionSpring.damping)
    internal val pw = SpringAxis(sizeSpring.omega, sizeSpring.damping)
    internal val ph = SpringAxis(sizeSpring.omega, sizeSpring.damping)
    internal val press = SpringAxis(LiquidPressSpec.DownOmega, LiquidPressSpec.DownZeta, 1f)
    internal var leaving = false
    internal var bloomSession: Any? = null
    internal var returningTo: MochiGlassItem? = null
    internal var blurT = -1f
    internal var blurS = 1f
    internal var op = -1f

    /** 这一帧画出来的位置、尺寸（px）、内容不透明度和内容模糊（pt） */
    internal var rw = 0f
    internal var rh = 0f
    internal var opacity = 0f
    internal var blur = 0f

    /** 这块现在的中心（px） */
    public val center: Offset get() = Offset(px.x, py.x)

    /** 这块现在的大小（px，含按压放大） */
    public val size: Size get() = Size(rw, rh)
}

/**
 * 一组会融在一起的玻璃（SwiftUI 的 GlassEffectContainer）：所有可见的块画成一块玻璃的光滑并集，
 * 间距小于材质的 [MochiGlass.spacing] 时开始连起来。块的出现、消失共享位置与尺寸弹簧
 * （[bloom]：新块从来源中心以 20% 大小长出、收回时重新汇入来源），中途折返保留速度。
 */
@Stable
public class MochiGlassGroupState {
    internal val items = ArrayList<MochiGlassItem>()
    internal var membership by mutableIntStateOf(0)
        private set
    internal var tick by mutableIntStateOf(0)
    internal var wake by mutableIntStateOf(0)
    internal var attached by mutableStateOf(false)
    internal var pressed: MochiGlassItem? = null
    internal var pressAt = Offset.Zero
    internal var onPress: ((Offset) -> Unit)? = null
    internal var onRelease: (() -> Unit)? = null

    /** 新建一块，按添加顺序融合（第一块是主形状）；[positionSpring] / [sizeSpring] 换掉默认弹簧 */
    public fun item(
        cornerRadius: Dp? = null,
        visible: Boolean = true,
        positionSpring: MochiGlassSpring = MochiGlassSpring.Position,
        sizeSpring: MochiGlassSpring = MochiGlassSpring.Size,
    ): MochiGlassItem = MochiGlassItem(cornerRadius, visible, positionSpring, sizeSpring).also {
        it.owner = this
        items += it
        membership++
        wake++
    }

    /** 移走一块 */
    public fun remove(item: MochiGlassItem) {
        if (pressed === item) {
            item.press.target = 1f
            pressed = null
            onRelease?.invoke()
        }
        if (item.owner === this) {
            item.owner = null
        }
        if (items.remove(item)) membership++
        wake++
    }

    /** 把 [item] 放到中心 [center]、大小 [size]（px）；[snap] 为 true 时不走弹簧直接到位（拖动时用） */
    public fun place(item: MochiGlassItem, center: Offset, size: Size = Size(item.w, item.h), snap: Boolean = false) {
        val initialPlace = item.rw == 0f
        item.tx = center.x
        item.ty = center.y
        item.w = size.width
        item.h = size.height
        wake++
        // 收回中仍记录最新布局供下次展开，避免布局回调把子项拽回原位。
        if (item.returningTo != null) return
        item.px.target = center.x
        item.py.target = center.y
        item.pw.target = size.width
        item.ph.target = size.height
        if (snap || initialPlace) {
            item.px.snap(center.x)
            item.py.snap(center.y)
            item.pw.snap(size.width)
            item.ph.snap(size.height)
            syncItemVisual(item)
            tick++
        }
    }

    private fun syncItemVisual(e: MochiGlassItem) {
        e.rw = max(0f, e.pw.x * e.press.x)
        e.rh = max(0f, e.ph.x * e.press.x)
        val grow = if (e.w > 0f && e.h > 0f) min(e.pw.x / e.w, e.ph.x / e.h) else 0f
        if (e.op < 0f) e.op = e.dim
        e.opacity = if (e.visible) ((grow - 0.45f) / 0.45f).coerceIn(0f, 1f) * e.op else 0f
    }

    /** 按下 [item]（[at] 是容器里的 px）：放大 1.875%，玻璃里亮起矩阵层和光晕 */
    public fun press(item: MochiGlassItem, at: Offset) {
        item.press.omega = LiquidPressSpec.DownOmega
        item.press.zeta = LiquidPressSpec.DownZeta
        item.press.target = LiquidPressSpec.Scale
        pressed = item
        pressAt = at
        onPress?.invoke(at)
        wake++
    }

    /** 松开 */
    public fun release(item: MochiGlassItem) {
        item.press.omega = LiquidPressSpec.UpOmega
        item.press.zeta = LiquidPressSpec.UpZeta
        item.press.target = 1f
        if (pressed === item) {
            pressed = null
            onRelease?.invoke()
        }
        wake++
    }

    /** 从来源中心长出或收回。挂起至本次运动落定、被新目标接管或容器离开组合。 */
    public suspend fun bloom(source: MochiGlassItem, items: List<MochiGlassItem>, leaving: Boolean) {
        val session = startBloom(source, items, leaving)
        if (!attached || (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f) {
            for (item in items) {
                if (item.bloomSession === session) finishBloom(item)
            }
            if (attached) {
                source.px.snap(source.tx)
                source.py.snap(source.ty)
            }
            tick++
            return
        }
        snapshotFlow {
            tick
            wake
            !attached || items.none { it.owner === this && it.bloomSession === session }
        }.first { it }
    }

    internal fun startBloom(source: MochiGlassItem, items: List<MochiGlassItem>, leaving: Boolean): Any {
        val session = Any()
        var dx = 0f
        var dy = 0f
        for (e in items) {
            if (e === source || e.owner !== this || (leaving && !e.visible)) continue
            // 只有首次长出时设定起点。再次展开或反向收回只改目标，沿用四个轴的速度。
            if (!e.visible) {
                e.px.snap(source.px.x)
                e.py.snap(source.py.x)
                e.pw.snap(e.w * 0.2f)
                e.ph.snap(e.h * 0.2f)
                e.visible = true
                syncItemVisual(e)
            }
            e.bloomSession = session
            e.returningTo = if (leaving) source else null
            e.leaving = leaving
            e.px.target = if (leaving) source.tx else e.tx
            e.py.target = if (leaving) source.ty else e.ty
            e.pw.target = if (leaving) e.w * 0.2f else e.w
            e.ph.target = if (leaving) e.h * 0.2f else e.h
            dx += e.tx - source.tx
            dy += e.ty - source.ty
        }
        val distance = hypot(dx, dy)
        if (distance > 0f && attached) {
            val speed = min(source.w, source.h) * (if (leaving) -2f else 2f)
            source.px.v = dx / distance * speed
            source.py.v = dy / distance * speed
        }
        tick++
        wake++
        return session
    }

    private fun finishBloom(item: MochiGlassItem) {
        item.bloomSession = null
        item.returningTo = null
        if (item.leaving) item.visible = false
        item.leaving = false
        item.px.snap(item.tx)
        item.py.snap(item.ty)
        item.pw.snap(item.w)
        item.ph.snap(item.h)
        syncItemVisual(item)
    }

    /**
     * 直接出现在目标位置：从偏离 [offset]（px）、缩成 [scale] 的样子弹到位（网页版控制中心的模块：上移 10、97% 大小）。
     * [from] 给了就从这个大小（px）长过去，盖过 [scale]（网页版搜索结果面板从字下面一小团长出来）；
     * [contentBlur] 大于 0 时内容按融合时的模糊曲线走一遍，数值是曲线的时间倍率（越小越快）。配合 [MochiGlassGroup] 的 alpha 淡入
     */
    public fun appear(item: MochiGlassItem, offset: Offset = Offset.Zero, scale: Float = 1f, from: Size? = null, contentBlur: Float = 0f) {
        item.visible = true
        item.leaving = false
        item.bloomSession = null
        item.returningTo = null
        item.px.snap(item.tx)
        item.py.snap(item.ty)
        item.pw.snap(item.w)
        item.ph.snap(item.h)
        item.px.x += offset.x
        item.py.x += offset.y
        item.pw.x = from?.width ?: (item.w * scale)
        item.ph.x = from?.height ?: (item.h * scale)
        syncItemVisual(item)
        if (contentBlur > 0f) {
            item.blurT = 0f
            item.blurS = contentBlur
        }
        tick++
        wake++
    }

    /** 立刻藏起来（整组淡出结束时用） */
    public fun hide(item: MochiGlassItem) {
        if (pressed === item) {
            item.press.target = 1f
            pressed = null
            onRelease?.invoke()
        }
        item.visible = false
        item.bloomSession = null
        item.returningTo = null
        item.leaving = false
        item.opacity = 0f
        tick++
        wake++
    }

    /** 不带轨迹地出现（从 55% 弹到原大小）/ 消失（连续缩没后隐藏） */
    public fun pop(item: MochiGlassItem, show: Boolean) {
        item.bloomSession = null
        item.returningTo = null
        item.px.target = item.tx
        item.py.target = item.ty
        if (show) {
            if (!item.visible) {
                item.visible = true
                item.pw.x = item.w * 0.55f
                item.ph.x = item.h * 0.55f
                item.pw.v = 0f
                item.ph.v = 0f
                syncItemVisual(item)
                tick++
            } else {
                // pop 可以缩到零。从接近零的尺寸重新显示时，避免惯性继续把可见块压没。
                if (item.pw.v < 0f) item.pw.v = 0f
                if (item.ph.v < 0f) item.ph.v = 0f
            }
            item.leaving = false
            item.pw.target = item.w
            item.ph.target = item.h
        } else {
            item.leaving = true
            item.pw.target = 0f
            item.ph.target = 0f
        }
        wake++
    }

    /** 推进一帧；返回是否还在动 */
    internal fun step(dt: Float, instant: Boolean = false): Boolean {
        var moving = false
        val dimFraction = 1f - exp(-dt * 14f)
        for (idx in items.indices) {
            val e = items[idx]
            e.returningTo?.let { source ->
                e.px.target = source.tx
                e.py.target = source.ty
            }
            if (instant) {
                e.px.snap(e.px.target)
                e.py.snap(e.py.target)
                e.pw.snap(e.pw.target)
                e.ph.snap(e.ph.target)
                e.press.snap(1f)
                e.blurT = -1f
                e.op = e.dim
            }
            e.px.step(dt)
            e.py.step(dt)
            e.pw.step(dt)
            e.ph.step(dt)
            e.press.step(dt)
            if (!e.px.settled || !e.py.settled || !e.pw.settled || !e.ph.settled || !e.press.settled) {
                moving = true
            }
            if (e.bloomSession != null) {
                if (e.px.settled && e.py.settled && e.pw.settled && e.ph.settled) finishBloom(e)
            } else if (e.leaving && e.pw.x < min(1.5f, e.w * 0.04f).coerceAtLeast(1e-3f)) {
                e.visible = false
                e.leaving = false
                e.pw.snap(0f)
                e.ph.snap(0f)
            }
            e.blur = if (e.bloomSession == null) {
                0f
            } else {
                val speed = hypot(e.px.v, e.py.v) / min(e.w, e.h).coerceAtLeast(1f)
                min(3.8f, speed * 0.25f)
            }
            if (e.blurT >= 0f) {
                moving = true
                e.blurT += dt
                val u = e.blurT / max(e.blurS, 1e-3f)
                e.blur = LiquidTracks.ContentBlur.at(u)
                if (u > (LiquidTracks.ContentBlur.size - 1) / 60f) e.blurT = -1f
            }
            e.rw = max(0f, e.pw.x * e.press.x)
            e.rh = max(0f, e.ph.x * e.press.x)
            val grow = if (e.w > 0f && e.h > 0f) min(e.pw.x / e.w, e.ph.x / e.h) else 0f
            e.op = if (e.op < 0f) e.dim else e.op + (e.dim - e.op) * dimFraction
            if (abs(e.op - e.dim) > 1e-3f) moving = true
            e.opacity = if (e.visible) ((grow - 0.45f) / 0.45f).coerceIn(0f, 1f) * e.op else 0f
        }
        tick++
        return moving
    }

    private fun itemRadiusPx(e: MochiGlassItem, density: Float): Float {
        val safeW = max(e.w, 1e-3f)
        val safeH = max(e.h, 1e-3f)
        val base = e.cornerRadius?.let { it.value * density } ?: (min(safeW, safeH) / 2f)
        val scale = if (e.w > 0f && e.h > 0f) min(e.rw / safeW, e.rh / safeH) else 1f
        return min(base * scale, min(e.rw, e.rh) / 2f).coerceAtLeast(0f)
    }

    /** 零分配填充所有可见块到 [out]，无可见块时返回 false */
    internal fun fillMerge(density: Float, spacing: Float, out: GlassMergeBuffer): Boolean {
        var hasMain = false
        for (i in items.indices) {
            val item = items[i]
            if (!item.visible || item.rw <= 0.5f || item.rh <= 0.5f) continue
            val hw = item.rw * 0.5f
            val hh = item.rh * 0.5f
            val x = item.px.x
            val y = item.py.x
            val radius = itemRadiusPx(item, density)
            if (!hasMain) {
                out.setMain(x - hw, y - hh, x + hw, y + hh, radius)
                hasMain = true
            } else {
                out.addPartner(x - hw, y - hh, x + hw, y + hh, radius, spacing)
                if (out.partnerCount >= GlassMergeMax) break
            }
        }
        return hasMain
    }

    /** 基于可见块目标尺寸（而非 bloom/pop 动画中 20% 起步的临时尺寸）计算稳定配方短边（px），杜绝逐帧重建金字塔 */
    internal fun stableRecipeSidePx(): Float? {
        var minSide = Float.MAX_VALUE
        for (i in items.indices) {
            val item = items[i]
            if (item.visible && item.w > 0.5f && item.h > 0.5f) {
                val side = min(item.w, item.h)
                if (side < minSide) minSide = side
            }
        }
        return if (minSide < Float.MAX_VALUE) minSide else null
    }
}

@Composable
public fun rememberMochiGlassGroupState(): MochiGlassGroupState = remember { MochiGlassGroupState() }

/**
 * 画 [state] 里所有可见的块：一块玻璃（光滑并集），按 [material] 取样 [backdrop]；[content] 放在玻璃上面，
 * 每块的内容用 [mochiGlassItem] 摆到它的位置（跟着弹簧、按压、融合时的模糊和淡入淡出）。
 * 玻璃自适应翻转明暗时，[content] 里的 [ui.feice.mochi.theme.LocalContentColor] 跟着换成白 / 黑。
 * [alpha] 整组淡入淡出（投影跟着淡）。没有材质或背景时每块画成材质的纯色
 */
@Composable
public fun MochiGlassGroup(
    state: MochiGlassGroupState,
    modifier: Modifier = Modifier,
    material: MochiGlass? = MochiTheme.materials.controlGlass,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    alpha: () -> Float = { 1f },
    content: @Composable BoxScope.() -> Unit = {},
) {
    val density = LocalDensity.current.density
    val spacingPx = (material?.spacing?.value ?: 8f) * density
    val glow = rememberGlassGlowState()
    DisposableEffect(state, glow) {
        val pressHandler: (Offset) -> Unit = { glow.press(it) }
        val releaseHandler: () -> Unit = { glow.release() }
        state.attached = true
        state.onPress = pressHandler
        state.onRelease = releaseHandler
        onDispose {
            if (state.onPress === pressHandler) {
                state.attached = false
                state.onPress = null
            }
            if (state.onRelease === releaseHandler) state.onRelease = null
        }
    }
    val reduce = mochiReduceMotion()
    LaunchedEffect(state, reduce) {
        val durationScale = currentCoroutineContext()[MotionDurationScale]
        var last = -1L
        while (true) {
            val moving = withFrameNanos { now ->
                val dt = if (last < 0) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                last = now
                val scale = durationScale?.scaleFactor ?: 1f
                if (reduce || scale <= 0f) state.step(0f, instant = true) else state.step((dt / scale).coerceAtMost(1f))
            }
            if (!moving) {
                val w = state.wake
                snapshotFlow { state.wake }.first { it != w }
                last = -1L
            }
        }
    }
    val source = backdrop?.source
    Box(modifier) {
        if (material != null && source != null && MochiGraphics.level >= MochiGraphicsLevel.High) {
            GlassBody(
                backdrop = source.layer,
                glass = material,
                modifier = Modifier.fillMaxSize(),
                faceBackdrop = source.face,
                alpha = {
                    state.tick
                    var anyVisible = false
                    for (i in state.items.indices) {
                        if (state.items[i].visible) {
                            anyVisible = true
                            break
                        }
                    }
                    if (!anyVisible) 0f else alpha()
                },
                glow = glow,
                recipeSide = {
                    state.tick
                    state.stableRecipeSidePx()
                },
                fillMerge = { out ->
                    state.tick
                    state.fillMerge(density, spacingPx, out)
                },
                content = content,
            )
        } else {
            // 增删玻璃块才重组。拖拽、按压等也会唤醒弹簧，但只需更新图层。
            state.membership
            val color = material?.fallbackColor(MochiTheme.colorScheme.isDark) ?: MochiTheme.colorScheme.surfaceContainer
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        state.tick
                        var anyVisible = false
                        for (i in state.items.indices) {
                            if (state.items[i].visible) {
                                anyVisible = true
                                break
                            }
                        }
                        this.alpha = if (!anyVisible) 0f else alpha().coerceIn(0f, 1f)
                    },
            ) {
                if (Build.VERSION.SDK_INT in 31..32 && state.items.size in 2..(GlassMergeMax + 1)) {
                    // 关闭模糊或没有背景时，纯色底也要保留同一条融合轮廓。
                    val buffer = remember { GlassMergeBuffer() }
                    Spacer(
                        Modifier.fillMaxSize().drawBehind {
                            state.tick
                            if (state.fillMerge(density, spacingPx, buffer)) {
                                drawOutline(buffer.fallbackOutline(1f, 1f), color)
                            }
                        },
                    )
                } else {
                    for (item in state.items) {
                        key(item) {
                            Box(
                                Modifier
                                    .mochiGlassItem(state, item, contentOnly = false)
                                    .background(color, item.cornerRadius?.let { MochiRoundedRectangle(it) } ?: MochiCapsule),
                            )
                        }
                    }
                }
                content()
            }
        }
    }
}

/**
 * 把内容摆到 [item] 上：大小是它的目标尺寸，按当前弹簧位置平移、按当前大小缩放，跟着出现的进度淡入，
 * 融合时按原生曲线模糊（Android 12+）
 */
public fun Modifier.mochiGlassItem(state: MochiGlassGroupState, item: MochiGlassItem): Modifier = mochiGlassItem(state, item, true)

private fun Modifier.mochiGlassItem(state: MochiGlassGroupState, item: MochiGlassItem, contentOnly: Boolean): Modifier =
    this then GlassItemElement(state, item, contentOnly)

private data class GlassItemElement(val state: MochiGlassGroupState, val item: MochiGlassItem, val contentOnly: Boolean) :
    ModifierNodeElement<GlassItemNode>() {
    override fun create(): GlassItemNode = GlassItemNode(state, item, contentOnly)

    override fun update(node: GlassItemNode) {
        if (node.state !== state || node.item !== item || node.contentOnly != contentOnly) {
            node.state = state
            node.item = item
            node.contentOnly = contentOnly
            node.invalidateMeasurement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiGlassItem"
    }
}

private class GlassItemNode(var state: MochiGlassGroupState, var item: MochiGlassItem, var contentOnly: Boolean) :
    Modifier.Node(),
    LayoutModifierNode {
    private var lastSigma = 0f
    private var cachedBlur: androidx.compose.ui.graphics.RenderEffect? = null

    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        state.tick
        val e = item
        translationX = e.px.x - e.w / 2f
        translationY = e.py.x - e.h / 2f
        scaleX = if (e.w > 0f) e.rw / e.w else 1f
        scaleY = if (e.h > 0f) e.rh / e.h else 1f
        alpha = if (contentOnly) {
            e.opacity
        } else if (e.visible) {
            1f
        } else {
            0f
        }
        transformOrigin = TransformOrigin.Center
        val sigma = e.blur * density * MochiGraphics.blurScale
        renderEffect = if (contentOnly && sigma >= 0.3f && MochiGraphics.blur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (cachedBlur != null && abs(sigma - lastSigma) < 0.5f) {
                cachedBlur
            } else {
                val quantized = (sigma * 2f).roundToInt() * 0.5f
                lastSigma = quantized
                Api31GlassItemBlur.create(quantized.coerceAtLeast(0.5f)).also { cachedBlur = it }
            }
        } else {
            null
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        // 只读目标宽高 item.w / item.h，不读每帧递增的 state.tick：弹簧按压和轨迹动画全程留在图层阶段，不再触发子树重测
        val w = item.w.roundToInt().coerceAtLeast(0)
        val h = item.h.roundToInt().coerceAtLeast(0)
        val p = measurable.measure(Constraints.fixed(w, h))
        return layout(w, h) { p.placeWithLayer(0, 0, layerBlock = layerBlock) }
    }

    override fun onDetach() {
        cachedBlur = null
        lastSigma = 0f
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private object Api31GlassItemBlur {
    fun create(sigma: Float): androidx.compose.ui.graphics.RenderEffect =
        RenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.DECAL).asComposeRenderEffect()
}
