// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.shape.mochiKeyboardActivation
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.smoothstep

/**
 * 标签一格的读屏语义：整格是一个「标签页」节点，名字是标签文字。只显示图标、或标签宽度还是 0 时，
 * 文字不可见，读屏和测试都靠这里找到它；整格合成一个节点，选中时不会把图标和文字读两遍
 */
internal fun Modifier.tabSemantics(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit): Modifier = this
    .mochiFocusRing(MochiCapsule, inset = 2.dp)
    .mochiKeyboardActivation(enabled = enabled, onActivate = onClick)
    .clearAndSetSemantics {
        role = Role.Tab
        contentDescription = label
        this.selected = selected
        if (!enabled) {
            disabled()
        } else {
            onClick {
                onClick()
                true
            }
        }
    }

/**
 * 横排标签的一格：图标在左、标签在右，整体在 [width] 给的格宽里居中。
 * 标签占的宽度 = [extra] × 选中程度，没选中时图标正好在格子中间。标签不裁切（硬裁会把文字和它的模糊切出一条直边），
 * 改成只在选中程度过半、格子差不多够宽时才淡入，过渡途中伸出格子的那一段几乎看不见
 */
@Composable
internal fun InlineTabCell(
    width: () -> Float,
    selectedness: () -> Float,
    extra: Float,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit,
) {
    val currentSelectednessState = rememberUpdatedState(selectedness)
    val blurLabelModifier = remember {
        Modifier.mochiBlur { inlineLabelBlur(currentSelectednessState.value()) }
    }
    Layout(
        content = {
            icon()
            Box(blurLabelModifier) { label() }
        },
        modifier = modifier.fillMaxHeight(),
    ) { measurables, c ->
        val w = width().roundToInt().coerceAtLeast(0)
        val h = c.maxHeight
        val ip = measurables[0].measure(Constraints())
        val lp = measurables[1].measure(Constraints())
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val gapPx = InlineLabelGap.roundToPx()
        layout(w, h) {
            val s = currentSelectednessState.value()
            val group = ip.width + extra * s
            val iconY = (h - ip.height) / 2
            val labelY = (h - lp.height) / 2
            if (isRtl) {
                val iconX = ((w + group) / 2f).roundToInt() - ip.width
                ip.place(iconX, iconY)
                if (s > 0.55f) {
                    val labelX = iconX - gapPx - lp.width
                    if (s >= 0.999f) {
                        lp.place(labelX, labelY)
                    } else {
                        lp.placeWithLayer(labelX, labelY) {
                            mochiBlurAlpha(inlineLabelAlpha(s), inlineLabelBlur(s))
                        }
                    }
                }
            } else {
                val iconX = ((w - group) / 2f).roundToInt()
                ip.place(iconX, iconY)
                if (s > 0.55f) {
                    val labelX = iconX + ip.width + gapPx
                    if (s >= 0.999f) {
                        lp.place(labelX, labelY)
                    } else {
                        lp.placeWithLayer(labelX, labelY) {
                            mochiBlurAlpha(inlineLabelAlpha(s), inlineLabelBlur(s))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 竖排标签的一格：上图标、下标签（间距 2dp，整体在格子内水平垂直居中）。
 * 在放置阶段（而非组合阶段）读取 [selectedness]：
 * - `s <= 0.35f`（且 [selectedLabelOnly]）时直接跳过标签放置，零绘制、零 `GraphicsLayer`；
 * - `s <= 0.001f` 或 `s >= 0.999f` 时使用 `place` 直出，零 `GraphicsLayer`；
 * - 过渡区间使用 `placeWithLayer` 施加连续位移与模糊透明度，切页与按住滑选全程零 `derivedStateOf` 重组。
 */
@Composable
internal fun VerticalTabCell(
    selectedness: () -> Float,
    showLabels: Boolean,
    selectedLabelOnly: Boolean,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit = {},
) {
    val currentSelectednessState = rememberUpdatedState(selectedness)
    val shift = if (showLabels && selectedLabelOnly) LabelShift else 0.dp
    val blurLabelModifier = remember(shift) {
        if (shift > 0.dp) {
            Modifier.mochiBlur { labelBlur(currentSelectednessState.value()) }
        } else {
            Modifier
        }
    }
    Layout(
        content = {
            icon()
            if (showLabels) {
                Box(blurLabelModifier) { label() }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val ip = measurables[0].measure(Constraints(maxWidth = w, maxHeight = h))
        if (!showLabels || measurables.size < 2) {
            val iconX = ((w - ip.width) / 2f).roundToInt()
            val iconY = ((h - ip.height) / 2f).roundToInt()
            return@Layout layout(w, h) {
                ip.place(iconX, iconY)
            }
        }
        val gapPx = 2.dp.roundToPx()
        val remH = if (h == Constraints.Infinity) Constraints.Infinity else (h - ip.height - gapPx).coerceAtLeast(0)
        val lp = measurables[1].measure(Constraints(maxWidth = w, maxHeight = remH))
        val totalH = ip.height + gapPx + lp.height
        val iconX = ((w - ip.width) / 2f).roundToInt()
        val iconY = ((h - totalH) / 2f).roundToInt()
        val labelX = ((w - lp.width) / 2f).roundToInt()
        val labelY = iconY + ip.height + gapPx
        val shiftRoundPx = shift.roundToPx()
        val shiftFloatPx = shift.toPx()
        layout(w, h) {
            if (shift <= 0.dp) {
                ip.place(iconX, iconY)
                lp.place(labelX, labelY)
            } else {
                val s = currentSelectednessState.value()
                when {
                    s >= 0.999f -> ip.place(iconX, iconY)
                    s <= 0.001f -> ip.place(iconX, iconY + shiftRoundPx)
                    else -> ip.placeWithLayer(iconX, iconY) { translationY = shiftFloatPx * (1f - s) }
                }
                when {
                    s >= 0.999f -> lp.place(labelX, labelY)

                    s <= 0.35f -> Unit

                    else -> lp.placeWithLayer(labelX, labelY) {
                        mochiBlurAlpha(labelAlpha(s), labelBlur(s))
                        translationY = shiftFloatPx * (1f - s)
                    }
                }
            }
        }
    }
}

/**
 * 只在选中时显示的标签跟着选中程度 [t] 出现 / 消失：模糊淡入淡出（和 [MochiBlurTransitions.Appear] 同样的模糊，
 * 和隐去程度成正比、分档复用模糊效果）。位移由调用方照常给，这里只管透明度和模糊
 */
internal fun labelAlpha(t: Float): Float = smoothstep(0.35f, 1f, t)

/** 横排标签的透明度：比竖排的晚一点出现，选中程度过半前伸出格子的部分不可见 */
internal fun inlineLabelAlpha(t: Float): Float = smoothstep(0.55f, 1f, t)

internal fun inlineLabelBlur(t: Float): Dp {
    if (inlineLabelAlpha(t) < 0.005f) return 0.dp
    val hidden = 1f - t.coerceIn(0f, 1f)
    return MochiBlurTransitions.Appear.blur * hidden
}

internal fun labelBlur(t: Float): Dp {
    if (labelAlpha(t) < 0.02f) return 0.dp
    val hidden = 1f - t.coerceIn(0f, 1f)
    return MochiBlurTransitions.Appear.blur * hidden
}

/** 只在选中时显示标签（竖排）时，没选中的图标往下挪多少才在整格里居中：(2dp 间距 + 12sp 行高) / 2 */
internal val LabelShift = 7.dp

/** 横排标签和图标之间的距离 */
internal val InlineLabelGap = 6.dp

/** 横排在图标右边的标签：比竖排的大一号，和图标同一行 */
internal val InlineLabelStyle = TextStyle(
    fontSize = 13.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.SemiBold,
    textMotion = TextMotion.Animated,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

internal val TabLabelStyle = TextStyle(
    fontSize = 10.sp,
    lineHeight = 12.sp,
    fontWeight = FontWeight.SemiBold,
    textMotion = TextMotion.Animated,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

@Composable
internal fun rememberTabLabelStyle(inline: Boolean): TextStyle {
    val base = MochiTheme.textStyles.footnote
    return remember(base, inline) {
        base.merge(if (inline) InlineLabelStyle else TabLabelStyle)
    }
}

/**
 * 单帧标签格几何与选中权重缓存：同帧内 `frame()`、多个 `Cells` 布局测量与 `graphicsLayer` 读取同一 `pos` 时，
 * 将 O(100·n²) 的重复 `selectedness` / `cellLeft` / `cellWidth` / `barWidth` 计算收敛为单次 O(n) 数组更新且零对象分配。
 */
internal class TabCellsLayoutCache(initialCount: Int) {
    private var selectednessArr = FloatArray(initialCount)
    private var leftArr = FloatArray(initialCount)
    private var widthArr = FloatArray(initialCount)

    private var lastCount = -1
    private var lastPos = Float.NaN
    private var lastMaxPx = Float.NaN
    private var lastSearchSlot = Float.NaN
    private var lastMaxExtra = Float.NaN
    private var lastMaxBarW = Float.NaN
    private var lastMinBarW = Float.NaN
    private var lastPadPx = Float.NaN
    private var lastInline = false
    private var lastSwiping = false
    private var lastFocusVersion = -1
    private var lastExtrasRef: FloatArray? = null

    var fullPx: Float = 0f
        private set
    var tabSpanPx: Float = 0f
        private set
    var barWidth: Float = 0f
        private set

    fun sync(
        count: Int,
        pos: Float,
        maxPx: Float,
        searchSlot: Float,
        maxExtra: Float,
        maxBarWidthPx: Float,
        minBarWidthPx: Float,
        padPx: Float,
        inlineLabel: Boolean,
        swiping: Boolean,
        inlineFocus: TabInlineFocus,
        extras: FloatArray,
    ): TabCellsLayoutCache {
        val focusVer = if (inlineLabel) inlineFocus.version else 0
        if (
            count == lastCount &&
            pos == lastPos &&
            maxPx == lastMaxPx &&
            searchSlot == lastSearchSlot &&
            maxExtra == lastMaxExtra &&
            maxBarWidthPx == lastMaxBarW &&
            minBarWidthPx == lastMinBarW &&
            padPx == lastPadPx &&
            inlineLabel == lastInline &&
            swiping == lastSwiping &&
            focusVer == lastFocusVersion &&
            extras === lastExtrasRef
        ) {
            return this
        }
        if (selectednessArr.size < count) {
            selectednessArr = FloatArray(count)
            leftArr = FloatArray(count)
            widthArr = FloatArray(count)
        }
        val full = min(maxPx - searchSlot - maxExtra, maxBarWidthPx).coerceAtLeast(minBarWidthPx)
        val tabW = if (count > 0) (full - padPx * 2f) / count else 0f
        fullPx = full
        tabSpanPx = tabW

        if (inlineLabel) {
            inlineFocus.selectAll(pos, count, swiping, selectednessArr)
            var extraSum = 0f
            for (i in 0 until count) {
                leftArr[i] = padPx + i * tabW + extraSum
                val extraW = extras[i] * selectednessArr[i]
                widthArr[i] = tabW + extraW
                extraSum += extraW
            }
            barWidth = full + extraSum
        } else {
            val clampedPos = pos.coerceIn(0f, (count - 1).coerceAtLeast(0).toFloat())
            for (i in 0 until count) {
                selectednessArr[i] = (1f - abs(clampedPos - i)).coerceIn(0f, 1f)
                leftArr[i] = padPx + i * tabW
                widthArr[i] = tabW
            }
            barWidth = full
        }

        lastCount = count
        lastPos = pos
        lastMaxPx = maxPx
        lastSearchSlot = searchSlot
        lastMaxExtra = maxExtra
        lastMaxBarW = maxBarWidthPx
        lastMinBarW = minBarWidthPx
        lastPadPx = padPx
        lastInline = inlineLabel
        lastSwiping = swiping
        lastFocusVersion = focusVer
        lastExtrasRef = extras
        return this
    }

    fun selectedness(index: Int): Float = selectednessArr[index]

    fun left(index: Int): Float = leftArr[index]

    fun width(index: Int): Float = widthArr[index]
}

/** 单帧缓存 [TabBarFrame]：同一帧内多个布局/绘制修饰符读取相同输入时零对象分配 */
internal class TabBarFrameCache {
    private var cached: TabBarFrame? = null
    private var lastMaxPx = Float.NaN
    private var lastBarW = Float.NaN
    private var lastSearchSlot = Float.NaN
    private var lastRowTop = Float.NaN
    private var lastHeight = Float.NaN
    private var lastGap = Float.NaN
    private var lastAccH = Float.NaN
    private var lastHasAcc = false
    private var lastHasSearch = false
    private var lastCollapse = Float.NaN
    private var lastSearch = Float.NaN

    fun get(
        maxPx: Float,
        barWidth: Float,
        searchSlot: Float,
        rowTop: Float,
        height: Float,
        gap: Float,
        accessoryHeight: Float,
        hasAccessory: Boolean,
        hasSearch: Boolean,
        collapse: Float,
        search: Float,
    ): TabBarFrame {
        val existing = cached
        if (existing != null &&
            maxPx == lastMaxPx &&
            barWidth == lastBarW &&
            searchSlot == lastSearchSlot &&
            rowTop == lastRowTop &&
            height == lastHeight &&
            gap == lastGap &&
            accessoryHeight == lastAccH &&
            hasAccessory == lastHasAcc &&
            hasSearch == lastHasSearch &&
            collapse == lastCollapse &&
            search == lastSearch
        ) {
            return existing
        }
        val next = tabBarFrame(
            maxPx = maxPx,
            barWidth = barWidth,
            searchSlot = searchSlot,
            rowTop = rowTop,
            height = height,
            gap = gap,
            accessoryHeight = accessoryHeight,
            hasAccessory = hasAccessory,
            hasSearch = hasSearch,
            collapse = collapse,
            search = search,
        )
        cached = next
        lastMaxPx = maxPx
        lastBarW = barWidth
        lastSearchSlot = searchSlot
        lastRowTop = rowTop
        lastHeight = height
        lastGap = gap
        lastAccH = accessoryHeight
        lastHasAcc = hasAccessory
        lastHasSearch = hasSearch
        lastCollapse = collapse
        lastSearch = search
        return next
    }
}
