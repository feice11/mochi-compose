// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Layout alignment lines survive transparent Box/Row/Column wrappers. Parents read them in the
// same measure pass, without onGloballyPositioned callbacks or a second animation chasing bounds.
internal val ConcentricTop = HorizontalAlignmentLine(::min)
internal val ConcentricBottom = HorizontalAlignmentLine(::max)
internal val ConcentricStart = VerticalAlignmentLine(::min)
internal val ConcentricEnd = VerticalAlignmentLine(::max)

/** Corner centers of a rounded surface; null radius means the measured capsule radius. */
internal fun Modifier.mochiConcentricOutline(radius: Dp? = null): Modifier = this then ConcentricOutlineElement(radius)

private data class ConcentricOutlineElement(val radius: Dp?) : ModifierNodeElement<ConcentricOutlineNode>() {
    override fun create(): ConcentricOutlineNode = ConcentricOutlineNode(radius)

    override fun update(node: ConcentricOutlineNode) {
        if (node.radius != radius) {
            node.radius = radius
            node.invalidateMeasurement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiConcentricOutline"
        properties["radius"] = radius
    }
}

private class ConcentricOutlineNode(var radius: Dp?) :
    Modifier.Node(),
    LayoutModifierNode {
    private val mainLines = FourLineCache()
    private val lookaheadLines = FourLineCache()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        val halfMin = min(p.width, p.height) / 2f
        val r = (radius?.toPx() ?: halfMin).coerceIn(0f, halfMin)
        val rInt = r.roundToInt()
        val cache = if (isLookingAhead) lookaheadLines else mainLines
        val lines = cache.set(rInt, (p.height - r).roundToInt(), rInt, (p.width - r).roundToInt())
        return layout(p.width, p.height, lines) { p.place(0, 0) }
    }
}

/** A narrow optical glyph uses its ink center, rather than pretending it is a rounded tile. */
internal fun Modifier.mochiConcentricPoint(shiftY: Float = 0f): Modifier = this then ConcentricPointElement(shiftY)

private data class ConcentricPointElement(val shiftY: Float) : ModifierNodeElement<ConcentricPointNode>() {
    override fun create(): ConcentricPointNode = ConcentricPointNode(shiftY)

    override fun update(node: ConcentricPointNode) {
        if (node.shiftY != shiftY) {
            node.shiftY = shiftY
            node.invalidateMeasurement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiConcentricPoint"
        properties["shiftY"] = shiftY
    }
}

private class ConcentricPointNode(var shiftY: Float) :
    Modifier.Node(),
    LayoutModifierNode {
    private val mainLines = FourLineCache()
    private val lookaheadLines = FourLineCache()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        val center = (p.height / 2f + shiftY).roundToInt()
        val centerX = (p.width / 2f).roundToInt()
        val cache = if (isLookingAhead) lookaheadLines else mainLines
        val lines = cache.set(center, center, centerX, centerX)
        return layout(p.width, p.height, lines) { p.place(0, 0) }
    }
}

/**
 * 在测量阶段读子内容的对齐线。
 *
 * 外面有 `LookaheadScope` 时，在正式测量里读对齐线会让 Compose 把子树提前走一遍不落位的摆放，
 * 这一轮刚增减过图层的内容随后不再摆放，停在 (0, 0)。预测量时读没有这个问题，所以那时读好记下来，正式测量沿用。
 * 外面没有 `LookaheadScope` 时不会有预测量，直接读。
 */
internal class MeasuredGuides {
    private var ahead: HashMap<AlignmentLine, IntArray>? = null

    /** 第 [slot] 个子内容的 [line]，没有时返回 [AlignmentLine.Unspecified]。 */
    fun read(scope: MeasureScope, placeable: Placeable, line: AlignmentLine, slot: Int = 0): Int {
        // 高度动画途中两次测量的高度不同，底边的线按到底边的距离记
        val fromBottom = line === ConcentricBottom
        if (scope.isLookingAhead) {
            val value = placeable[line]
            val lines = ahead ?: HashMap<AlignmentLine, IntArray>(4).also { ahead = it }
            var slots = lines[line] ?: IntArray(slot + 1) { NotRead }
            if (slot >= slots.size) {
                val old = slots
                slots = IntArray(maxOf(slot + 1, old.size * 2)) { if (it < old.size) old[it] else NotRead }
            }
            slots[slot] = if (fromBottom && value != AlignmentLine.Unspecified) placeable.height - value else value
            lines[line] = slots
            return value
        }
        val value = ahead?.get(line)?.getOrNull(slot) ?: NotRead
        return when {
            value == NotRead -> placeable[line]
            fromBottom && value != AlignmentLine.Unspecified -> placeable.height - value
            else -> value
        }
    }

    private companion object {
        const val NotRead = Int.MAX_VALUE
    }
}

private class FourLineCache {
    private val map = HashMap<AlignmentLine, Int>(8, 1f)
    private var initialized = false
    private var top = 0
    private var bottom = 0
    private var start = 0
    private var end = 0

    fun set(t: Int, b: Int, s: Int, e: Int): Map<AlignmentLine, Int> {
        if (!initialized || t != top || b != bottom || s != start || e != end) {
            initialized = true
            top = t
            bottom = b
            start = s
            end = e
            map[ConcentricTop] = t
            map[ConcentricBottom] = b
            map[ConcentricStart] = s
            map[ConcentricEnd] = e
        }
        return map
    }
}
