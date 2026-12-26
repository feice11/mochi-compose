// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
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

/** 把每一行的圆角矩形合成一个轮廓，用来铺底色和裁切内容。行没有变化时重复使用上一次的结果。 */
internal class ListSegmentsPath {
    private var segments: List<ListSegment>? = null
    private var width = -1f
    private val path = Path()

    fun get(segments: List<ListSegment>, width: Float): Path {
        if (segments === this.segments && width == this.width) return path
        this.segments = segments
        this.width = width
        path.rewind()
        for (s in segments) {
            val height = s.bottom - s.top
            if (height <= 0f) continue
            // 行正在收起、放不下两个圆角时按比例缩小
            val fit = (height / (s.topCorner + s.bottomCorner).coerceAtLeast(1f)).coerceAtMost(1f)
            val top = s.topCorner * fit
            val bottom = s.bottomCorner * fit
            val row = Path().apply {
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
            path.addPath(row, Offset(0f, s.top))
        }
        return path
    }
}
