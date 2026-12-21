// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.effect.content.glContentEffect
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.engine.GlassMerge
import ui.feice.mochi.effect.glass.engine.GlassMergePartner
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesGlsl

/** 玻璃菜单扫过范围放大时的取整步长（px）：面板越出一点就整块放大，之后的过冲、回弹不再每帧变 */
private const val SweepStep = 32f

/** 扫过范围额外预留的弹性过冲余量（px），避免弹簧微幅越界反复触发金字塔与 finishLayer 扩张重建 */
private const val SweepOvershootPad = 16f

/** 浮层玻璃在打开生命周期内始终冻结底层静态页面背景，避免展开停稳↔关闭起手来回解冻重建金字塔 */
internal val AlwaysFreezeBackdrop: () -> Boolean = { true }

private fun snapSweep(u: Rect): Rect = Rect(
    floor(u.left / SweepStep) * SweepStep,
    floor(u.top / SweepStep) * SweepStep,
    ceil(u.right / SweepStep) * SweepStep,
    ceil(u.bottom / SweepStep) * SweepStep,
)

/** 两个矩形的外包框 */
internal fun Rect.unionWith(other: Rect): Rect =
    Rect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))

/**
 * 弹出层（内容模式）的面板内容：按自然高度测量（放不下时可以滚），显影和菜单项一样跟着面板走。
 */
@Composable
internal fun PanelContent(
    body: @Composable ColumnScope.() -> Unit,
    contentPadding: PaddingValues,
    onHeight: (Float) -> Unit,
    frame: () -> DropdownFrame,
    target: Rect,
    effects: () -> Float,
    pivot: TransformOrigin,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .onSizeChanged { onHeight(it.height.toFloat()) }
            .padding(contentPadding)
            .graphicsLayer {
                val f = frame()
                val ev = effects().coerceIn(0f, 1f)
                alpha = ev
                val s = 0.94f + 0.06f * ev
                compositingStrategy = when {
                    ev <= 0.0005f -> CompositingStrategy.Auto
                    ev < 0.999f || abs(s - 1f) > 0.002f -> CompositingStrategy.Offscreen
                    else -> nestedLayerAlphaStrategy
                }
                scaleX = s
                scaleY = s
                transformOrigin = pivot
                translationX = f.panel.center.x - target.center.x
                translationY = f.panel.center.y - target.center.y
            },
        content = body,
    )
}

/** 标题（操作确认的说明）左右离面板内边的距离 */
internal val HeaderPadding = 12.dp
internal val HeaderTop = 8.dp
internal val HeaderBottom = 6.dp

/** 菜单上下边渐隐的长度 */
internal val MenuFadeExtent = 20.dp

/** 自动滚动速度：手指贴边一个选项高时每秒滚过几个选项 */
internal const val AutoScrollSpeed = 6f

/** 玻璃的透明度：按钮的纯色在展开头 1/4 换成玻璃（Mochi 的衔接；iOS 的按钮本来就是玻璃） */
internal fun glassAlpha(p: Float): Float = (4f * p).coerceIn(0f, 1f)

/** 内容图层套上 [MenuLens]：作用域收窄到面板目标尺寸（target）内，平移并绕面板中心放大，把 RenderEffect FBO 面积缩小 70%~85%。 */
internal fun Modifier.menuLens(
    lens: MenuLens,
    frame: () -> DropdownFrame,
    target: Rect,
    density: Density,
    retreatScale: () -> Float = { 1f },
): Modifier {
    fun totalScale(): Float = (lens.scale(density, target.height) * retreatScale()).coerceAtLeast(1e-3f)

    return menuLensLayer(
        effect = { size ->
            if (size.width <= 0f || size.height <= 0f || (lens.lens.value <= 0.03f && lens.blur.value <= 0.03f)) {
                null
            } else {
                val f = frame()
                val scale = totalScale()
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val hw = f.panel.width * 0.5f / scale
                val hh = f.panel.height * 0.5f / scale
                lens.effect(density, Rect(cx - hw, cy - hh, cx + hw, cy + hh), f.panelRadius, scale)
            }
        },
    ) {
        val f = frame()
        val scale = totalScale()
        scaleX = scale
        scaleY = scale
        transformOrigin = TransformOrigin.Center
        translationX = f.panel.center.x - target.center.x
        translationY = f.panel.center.y - target.center.y
    }
}

/** 两种菜单共用。GL 路径只录制变换前的内容，外层保留原有的缩放和 G2 裁剪。 */
internal fun Modifier.menuLensLayer(effect: (Size) -> RenderEffect?, transform: GraphicsLayerScope.() -> Unit): Modifier {
    val gl = usesGlsl
    val placed = graphicsLayer {
        transform()
        renderEffect = if (gl) null else effect(size)
        compositingStrategy = if (renderEffect == null && alpha > 0.0005f && (abs(scaleX - 1f) > 0.002f || alpha < 0.999f)) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    return if (gl) placed.glContentEffect { effect(size) } else placed
}

/**
 * iOS 玻璃菜单的面板玻璃：跟着当前面板（[frame]）的位置、大小、圆角，从按钮的胶囊连续变成面板，不缩放。
 */
@Composable
internal fun LiquidPanelGlass(
    glass: GlassFill,
    frame: () -> DropdownFrame,
    corner: Dp,
    group: (() -> Rect?)?,
    smooth: () -> Float,
    sweep: () -> Rect,
    recipeSide: (() -> Float?)? = null,
    holdRecipeSide: (() -> Float?)? = null,
    recipeThick: (() -> Float)? = null,
    shadowScale: () -> Float = { 1f },
    freezeBackdrop: (() -> Boolean)? = null,
    alpha: () -> Float,
) {
    if (supportsShaders) {
        val held = remember { arrayOfNulls<Rect>(1) }
        fun hold(): Rect {
            val base = sweep().inflate(SweepOvershootPad)
            val p = frame().panel
            val g = group?.invoke()
            val last = held[0]
            var r = if (last != null) {
                if (last.left <= base.left && last.top <= base.top && last.right >= base.right && last.bottom >= base.bottom) {
                    last
                } else {
                    snapSweep(last.unionWith(base))
                }
            } else {
                snapSweep(base)
            }
            val inside = r.left <= p.left && r.top <= p.top && r.right >= p.right && r.bottom >= p.bottom &&
                (g == null || (r.left <= g.left && r.top <= g.top && r.right >= g.right && r.bottom >= g.bottom))
            if (!inside) {
                var u = r.unionWith(p)
                if (g != null) u = u.unionWith(g)
                r = snapSweep(u.inflate(SweepOvershootPad))
            }
            held[0] = r
            return r
        }
        val mergeCache = remember { LiquidMergeCache() }
        GlassSurface(
            glass,
            corner,
            null,
            Modifier.fillMaxSize(),
            alpha = alpha,
            cornerRadiusPx = { frame().panelRadius },
            merge = {
                val f = frame()
                val gr = group?.invoke()
                mergeCache.get(f.panel, gr, f.buttonRadius, smooth())
            },
            hold = ::hold,
            recipeSide = recipeSide,
            holdRecipeSide = holdRecipeSide,
            recipeThick = recipeThick,
            shadowScale = shadowScale,
            freezeBackdrop = freezeBackdrop,
        )
        return
    }
    fun bounds(): Rect {
        val p = frame().panel
        val g = group?.invoke() ?: return p
        val m = smooth() / 4f + 2f
        return Rect(
            floor(min(p.left, g.left) - m),
            floor(min(p.top, g.top) - m),
            ceil(max(p.right, g.right) + m),
            ceil(max(p.bottom, g.bottom) + m),
        )
    }
    GlassSurface(
        glass,
        corner,
        null,
        Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val r = bounds()
                val placeable = measurable.measure(
                    Constraints.fixed(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)),
                )
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
            },
        alpha = alpha,
        cornerRadiusPx = { frame().panelRadius },
        merge = group?.let { g ->
            {
                val gr = g()
                if (gr == null) {
                    null
                } else {
                    val o = bounds().topLeft
                    GlassMerge(frame().panel.translate(-o), gr.translate(-o), gr.height / 2f, smooth())
                }
            }
        },
    )
}

/**
 * 菜单面板的玻璃：按展开后的面板（[target]）排版一次。
 */
@Composable
internal fun BoxScope.PanelGlass(
    glass: GlassFill,
    target: Rect,
    frame: () -> DropdownFrame,
    corner: Dp,
    sweep: (() -> Rect)? = null,
    freezeBackdrop: (() -> Boolean)? = null,
    alpha: () -> Float,
) {
    if (supportsShaders) {
        val held = remember { arrayOfNulls<Rect>(1) }
        val mergeCache = remember { LiquidMergeCache() }
        val currentTarget by rememberUpdatedState(target)
        val currentSweep by rememberUpdatedState(sweep)
        fun hold(): Rect {
            val t = currentTarget
            val origin = Offset(t.left.roundToInt().toFloat(), t.top.roundToInt().toFloat())
            val baseRaw = currentSweep?.invoke() ?: t.inflate(0.15f * max(t.width, t.height))
            val base = baseRaw.inflate(SweepOvershootPad)
            val p = frame().panel
            val last = held[0]
            var r = if (last != null) {
                if (last.left <= base.left && last.top <= base.top && last.right >= base.right && last.bottom >= base.bottom) {
                    last
                } else {
                    snapSweep(last.unionWith(base))
                }
            } else {
                snapSweep(base)
            }
            val inside = r.left <= p.left && r.top <= p.top && r.right >= p.right && r.bottom >= p.bottom
            if (!inside) {
                r = snapSweep(r.unionWith(p).inflate(SweepOvershootPad))
            }
            held[0] = r
            return r.translate(-origin)
        }
        GlassSurface(
            glass,
            corner,
            null,
            Modifier.matchParentSize(),
            alpha = alpha,
            cornerRadiusPx = { frame().panelRadius },
            merge = {
                val t = currentTarget
                val origin = Offset(t.left.roundToInt().toFloat(), t.top.roundToInt().toFloat())
                mergeCache.get(frame().panel.translate(-origin), null, 0f, 0f)
            },
            hold = ::hold,
            recipeSide = {
                val t = currentTarget
                min(t.width, t.height)
            },
            freezeBackdrop = freezeBackdrop,
        )
        return
    }
    GlassSurface(
        glass,
        corner,
        null,
        Modifier.matchParentSize().graphicsLayer {
            val f = frame()
            translationX = f.panel.center.x - target.center.x
            translationY = f.panel.center.y - target.center.y
        },
        scaleX = { frame().panel.width / target.width.coerceAtLeast(1f) },
        scaleY = { frame().panel.height / target.height.coerceAtLeast(1f) },
        alpha = alpha,
    )
}

private class ReusableG2PanelClipShape : Shape {
    private val path = Path()
    private val outline: Outline = Outline.Generic(path)
    var version: Int = 0
        private set

    fun updateFromLocal(nextVersion: Int, localPath: Path, offsetX: Float, offsetY: Float) {
        version = nextVersion
        path.rewind()
        path.addPath(localPath, Offset(offsetX, offsetY))
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = outline

    override fun equals(other: Any?): Boolean = other is ReusableG2PanelClipShape && other.version == version

    override fun hashCode(): Int = version
}

/**
 * 运动与静止全程保持 G2 平滑连续圆角裁切：
 * - 双槽复用 Path 与固定 [Outline.Generic] 包装实例，零 Outline 堆分配；
 * - 独立缓存原点局部轮廓 `localPath`，当仅发生刚体平移（宽高与圆角未变，如 kickOffset、橡皮筋尾段）时直接平移复用，跳过 G2 曲线分段重建。
 */
internal class PanelClipShapeCache {
    private val slotA = ReusableG2PanelClipShape()
    private val slotB = ReusableG2PanelClipShape()
    private val localPath = Path()
    private var activeSlot: ReusableG2PanelClipShape? = null
    private var version = 0
    private var lastLeft = Float.NaN
    private var lastTop = Float.NaN
    private var lastWidth = -1f
    private var lastHeight = -1f
    private var lastRadius = -1f
    private var lastSmoothing = -1f

    fun get(rect: Rect, radiusPx: Float, smoothing: Float, fast: Boolean): Shape {
        val qLeft: Float
        val qTop: Float
        val qRight: Float
        val qBottom: Float
        val qRadius: Float
        if (fast) {
            qLeft = (rect.left * 4f).roundToInt() * 0.25f
            qTop = (rect.top * 4f).roundToInt() * 0.25f
            qRight = (rect.right * 4f).roundToInt() * 0.25f
            qBottom = (rect.bottom * 4f).roundToInt() * 0.25f
            qRadius = (radiusPx * 4f).roundToInt() * 0.25f
        } else {
            qLeft = rect.left
            qTop = rect.top
            qRight = rect.right
            qBottom = rect.bottom
            qRadius = radiusPx
        }
        val qW = qRight - qLeft
        val qH = qBottom - qTop
        val prev = activeSlot
        if (
            prev != null &&
            qLeft == lastLeft &&
            qTop == lastTop &&
            qW == lastWidth &&
            qH == lastHeight &&
            qRadius == lastRadius &&
            smoothing == lastSmoothing
        ) {
            return prev
        }
        if (qW != lastWidth || qH != lastHeight || qRadius != lastRadius || smoothing != lastSmoothing) {
            lastWidth = qW
            lastHeight = qH
            lastRadius = qRadius
            lastSmoothing = smoothing
            localPath.rewind()
            localPath.addG2RoundRect(Rect(0f, 0f, qW, qH), qRadius, smoothing)
        }
        lastLeft = qLeft
        lastTop = qTop
        val next = if (prev === slotA) slotB else slotA
        next.updateFromLocal(++version, localPath, qLeft, qTop)
        activeSlot = next
        return next
    }
}

private class LiquidMergeCache {
    private var lastPanel: Rect = Rect.Zero
    private var lastGroup: Rect? = null
    private var lastRadius: Float = -1f
    private var lastSmooth: Float = -1f
    private var cachedPartners: List<GlassMergePartner> = emptyList()
    private var cached: GlassMerge? = null

    fun get(panel: Rect, group: Rect?, buttonRadius: Float, smooth: Float): GlassMerge {
        val r = if (group == null) 0f else min(buttonRadius, min(group.width, group.height) / 2f)
        val prev = cached
        val groupSame = group == lastGroup && r == lastRadius && smooth == lastSmooth
        if (prev != null && panel == lastPanel && groupSame) {
            return prev
        }
        if (!groupSame) {
            lastGroup = group
            lastRadius = r
            lastSmooth = smooth
            cachedPartners = if (group == null) emptyList() else listOf(GlassMergePartner(group, r, smooth))
        }
        lastPanel = panel
        return GlassMerge(panel, cachedPartners).also { cached = it }
    }
}
