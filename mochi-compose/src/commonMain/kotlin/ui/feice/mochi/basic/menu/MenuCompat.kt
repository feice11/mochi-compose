// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.basic.menu

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.effect.content.glContentEffect
import ui.feice.mochi.effect.content.layerBlurEffect
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.utils.supportsBlur
import ui.feice.mochi.utils.usesGlsl

// 菜单引擎按 0.3.0 原样恢复后，0.3.0 之后新增的其他组件（弹出层、编辑菜单、回应条、按住滑选手势）
// 仍要用到的几个独立小工具放在这里；它们不参与下拉菜单 / 选择列表的开合。

/** 和 DropdownMorph 里 0.3.0 的阻尼弹簧同一公式（回应条等组件复用） */
internal fun menuDampedSpring(stiffness: Float, ratio: Float, t: Float): Float {
    if (t <= 0f) return 0f
    val w = sqrt(stiffness)
    if (ratio >= 0.9999f) {
        return 1f - exp(-w * t) * (1f + w * t)
    }
    val wd = w * sqrt(1f - ratio * ratio)
    return 1f - exp(-ratio * w * t) * (cos(wd * t) + ratio * w / wd * sin(wd * t))
}

/** 0.3.0 菜单打开弹簧（同 DropdownMorph.openSpring） */
internal fun menuOpenSpring(t: Float): Float = menuDampedSpring(400f, 0.754f, t)

/** 上下文菜单同步时钟（0.3.0 菜单不提供，回应条走自己的计时） */
@Immutable
internal data class ContextMenuMorphTick(
    val openSeconds: Float,
    val spatial: Float,
    val settled: Float,
    val reveal: Float,
    val closing: Boolean,
)

internal val LocalContextMenuMorphClock = compositionLocalOf<(() -> ContextMenuMorphTick)?> { null }

/** 第 [index] 项上方是否有分组分割线（0.3.0 菜单不画分割线，按住滑选的命中仍兼容带 divider 的条目） */
internal fun List<MochiItem>.hasDividerBefore(index: Int): Boolean = index in 1 until size && this[index].divider

/** 总是冻结取样 */
internal val AlwaysFreezeBackdrop: () -> Boolean = { true }

/** 单槽高斯模糊缓存：按 0.5px 量化复用 */
internal class BlurEffectCache {
    private var lastRadius = -1f
    private var cached: RenderEffect? = null

    fun get(sigma: Float, visibleAlpha: Float = 1f, minSigma: Float = 0.6f): RenderEffect? {
        if (visibleAlpha <= 0.001f || sigma < minSigma || !supportsBlur) return null
        val r = (((sigma - 0.5f) / 0.57735f) * 2f).roundToInt() * 0.5f
        if (r < 0.5f) return null
        val prev = cached
        if (prev != null && r == lastRadius) return prev
        lastRadius = r
        return layerBlurEffect(r, r, TileMode.Decal).also { cached = it }
    }
}

/** GL 路径只录制变换前的内容，外层保留原有的缩放和裁剪 */
internal fun Modifier.menuLensLayer(effect: (Size) -> RenderEffect?, transform: GraphicsLayerScope.() -> Unit): Modifier {
    val gl = usesGlsl
    val placed = graphicsLayer {
        transform()
        renderEffect = if (gl) null else effect(size)
        compositingStrategy = if (renderEffect == null && (abs(scaleX - 1f) > 0.002f || alpha < 0.999f)) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
    }
    return if (gl) placed.glContentEffect { effect(size) } else placed
}

private class ReusableG2PanelClipShape : Shape {
    private val path = Path()
    private var outline: Outline = Outline.Generic(path)
    var version: Int = 0
        private set

    fun update(nextVersion: Int, rect: Rect, radiusPx: Float, smoothing: Float) {
        version = nextVersion
        path.rewind()
        path.addG2RoundRect(rect, radiusPx, smoothing)
        outline = Outline.Generic(path)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = outline

    override fun equals(other: Any?): Boolean = other is ReusableG2PanelClipShape && other.version == version

    override fun hashCode(): Int = version
}

/** G2 圆角裁切形状缓存，双槽复用 Path */
internal class PanelClipShapeCache {
    private val slotA = ReusableG2PanelClipShape()
    private val slotB = ReusableG2PanelClipShape()
    private var activeSlot: ReusableG2PanelClipShape? = null
    private var version = 0
    private var lastRect = Rect.Zero
    private var lastRadius = -1f
    private var lastSmoothing = -1f

    fun get(rect: Rect, radiusPx: Float, smoothing: Float, fast: Boolean): Shape {
        val qRect = if (fast) {
            Rect(
                (rect.left * 4f).roundToInt() * 0.25f,
                (rect.top * 4f).roundToInt() * 0.25f,
                (rect.right * 4f).roundToInt() * 0.25f,
                (rect.bottom * 4f).roundToInt() * 0.25f,
            )
        } else {
            rect
        }
        val qRadius = if (fast) (radiusPx * 4f).roundToInt() * 0.25f else radiusPx
        val prev = activeSlot
        if (prev != null && qRect == lastRect && qRadius == lastRadius && smoothing == lastSmoothing) {
            return prev
        }
        lastRect = qRect
        lastRadius = qRadius
        lastSmoothing = smoothing
        val next = if (prev === slotA) slotB else slotA
        next.update(++version, qRect, qRadius, smoothing)
        activeSlot = next
        return next
    }
}

private val MenuWheelStep = 64.dp

/** 鼠标滚轮滚动可滚动的菜单列表；只在列表真的移动时消费事件 */
internal fun Modifier.menuWheelScroll(enabled: Boolean, controller: MochiController, scroller: DropdownScroller): Modifier = if (!enabled) {
    this
} else {
    pointerInput(controller, scroller) {
        val stepPx = MenuWheelStep.toPx()
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                if (event.type != PointerEventType.Scroll) continue
                if (controller.maxScroll <= 0f || event.changes.any { it.isConsumed }) continue
                var deltaY = 0f
                for (i in event.changes.indices) {
                    deltaY += event.changes[i].scrollDelta.y
                }
                if (deltaY == 0f || !deltaY.isFinite()) continue
                scroller.stop()
                val before = controller.scroll
                scroller.scrollByClamped(deltaY * stepPx)
                if (controller.scroll != before) {
                    controller.pointer?.let(controller::track)
                    for (i in event.changes.indices) {
                        event.changes[i].consume()
                    }
                }
            }
        }
    }
}
