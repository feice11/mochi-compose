// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.m3.parts.M3ColorSpring
import ui.feice.mochi.m3.parts.m3ReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing

/**
 * Material 3 样式的单选按钮，从一组互斥的选项里选一个。可以多选时用 [M3Checkbox]。
 * 不需要 Material 3 的样子时用 [ui.feice.mochi.basic.MochiRadioButton]。
 *
 * 每个选项放一个，由调用方保存选中的是哪一项。单独使用时，给外层加 `Modifier.selectableGroup()`，
 * 并为每个按钮设置 `contentDescription`。放在列表行尾时让整行可点，这里的 [onClick] 传 `null`。
 *
 * ```kotlin
 * var quality by rememberSaveable { mutableIntStateOf(0) }
 * M3RadioButton(selected = quality == 1, onClick = { quality = 1 })
 * ```
 *
 * @param selected 当前选项是否选中。
 * @param onClick 点击时调用。传 `null` 时只显示状态，点击交给外层处理。
 * @param enabled 为 `false` 时变灰且不能点击。
 * @param colors 选中、未选中和禁用时的颜色。
 */
@Composable
public fun M3RadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: M3RadioButtonColors = M3RadioButtonDefaults.colors(),
) {
    val reduce = m3ReduceMotion()
    val dot = animateFloatAsState(if (selected) 1f else 0f, if (reduce) snap() else MochiMotionTokens.Bounce, label = "dot")
    val mark = animateColorAsState(colors.mark(enabled, selected), if (reduce) snap() else M3ColorSpring, label = "mark")
    val input = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .sizeIn(minWidth = M3RadioButtonDefaults.TouchSize, minHeight = M3RadioButtonDefaults.TouchSize)
            .mochiFocusRing(MochiCapsule, inset = 4.dp)
            .selectable(
                selected = selected,
                interactionSource = null,
                indication = mochiPressIndication(MochiCapsule),
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
    }
    Box(modifier.then(input), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(M3RadioButtonDefaults.Size)) {
            val stroke = M3RadioButtonDefaults.StrokeWidth.toPx()
            val radius = (size.minDimension - stroke) / 2f
            drawCircle(mark.value, radius, style = Stroke(stroke))
            // 回弹时圆点略微变大，仍留在圆圈里面
            val dotRadius = M3RadioButtonDefaults.DotSize.toPx() / 2f * dot.value
            if (dotRadius > 0f) drawCircle(mark.value, dotRadius.coerceAtMost(radius - stroke))
        }
    }
}
