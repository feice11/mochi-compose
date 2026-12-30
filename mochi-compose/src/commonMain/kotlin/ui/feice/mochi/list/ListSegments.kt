// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiContinuity

/**
 * 列表的每一行是否单独成块。打开后，行与行之间留一条细缝，不再画分隔线；行更高，图标放进圆形底色里，
 * 简短的数值移到标题下方，行尾不显示「›」。默认关闭，列表是一整张卡片。
 *
 * 对 [MochiListSection]、[MochiListCard] 和 [mochiListSection] 都有效，可以包住整个应用，也可以只包住一个列表：
 *
 * ```kotlin
 * CompositionLocalProvider(LocalMochiSegmentedLists provides true) {
 *     MochiListSection(header = "连接") {
 *         MochiListRow("无线局域网", value = "已连接", onClick = openWifi)
 *         MochiListRow("蓝牙", trailing = { MochiSwitch(on, { on = it }) })
 *     }
 * }
 * ```
 */
public val LocalMochiSegmentedLists: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** 每行单独成块时的尺寸。 */
internal object ListSegments {
    /** 行与行之间的缝。 */
    val Gap: Dp = 2.dp

    /** 整组四个外角的圆角。 */
    val OuterCorner: Dp = 20.dp

    /** 行与行相邻处的圆角。 */
    val InnerCorner: Dp = 4.dp

    /** 只有一行文字时的行高。 */
    val OneLineHeight: Dp = 56.dp

    /** 有图标或说明时的行高。 */
    val TwoLineHeight: Dp = 72.dp

    /** 行首图标的圆形底色直径。 */
    val LeadingSize: Dp = 40.dp

    /** 行首图标到文字的距离。 */
    val LeadingGap: Dp = 16.dp

    /** 有说明时，文字上下的留白。 */
    val VerticalPadding: Dp = 12.dp
}

/** 一行在卡片里占的范围和上下圆角（px）。 */
internal data class ListSegment(val top: Float, val bottom: Float, val topCorner: Float, val bottomCorner: Float)

/**
 * 每一行的圆角矩形。底色一行一行地画：单个圆角矩形由显卡直接完成，合成一个轮廓再画时，
 * Skia 要先用处理器算出整张卡片的遮罩。只有需要按行裁切时才用 [union]。
 */
internal class ListSegmentsPath {
    private var segments: List<ListSegment>? = null
    private var width = -1f
    private val rows = ArrayList<Path>()
    private val union = Path()
    private var unionReady = false

    private fun update(segments: List<ListSegment>, width: Float) {
        if (segments === this.segments && width == this.width) return
        this.segments = segments
        this.width = width
        unionReady = false
        rows.clear()
        for (s in segments) {
            val height = (s.bottom - s.top).coerceAtLeast(0f)
            // 行正在收起、放不下两个圆角时按比例缩小
            val fit = (height / (s.topCorner + s.bottomCorner).coerceAtLeast(1f)).coerceAtMost(1f)
            val top = s.topCorner * fit
            val bottom = s.bottomCorner * fit
            rows += Path().apply {
                addOutline(
                    MochiContinuity.createRoundedRectangleOutline(
                        Size(width, height),
                        topLeft = top,
                        topRight = top,
                        bottomRight = bottom,
                        bottomLeft = bottom,
                    ),
                )
            }
        }
    }

    /** 画出每一行的底色。 */
    fun drawRows(scope: DrawScope, segments: List<ListSegment>, color: Color) {
        update(segments, scope.size.width)
        for (i in segments.indices) scope.translate(top = segments[i].top) { drawPath(rows[i], color) }
    }

    /** 所有行合成的轮廓。 */
    fun union(segments: List<ListSegment>, width: Float): Path {
        update(segments, width)
        if (!unionReady) {
            unionReady = true
            union.rewind()
            for (i in segments.indices) union.addPath(rows[i], Offset(0f, segments[i].top))
        }
        return union
    }
}
