// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalTextStyle

internal class DemoAction(val label: String, val style: MochiButtonStyle, val fuseGroup: String? = null, val onClick: () -> Unit)

/** Keep action labels intact at the current font scale. At larger sizes, move whole buttons to another row. */
@Composable
internal fun DemoActionButtons(vararg actions: DemoAction, fillButtons: Boolean = true) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val textStyle = LocalTextStyle.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 8.dp
        // Leave room for the rounding of weighted widths and the two padding edges.
        val widest = with(density) { (actions.maxOf { measurer.measure(it.label, textStyle, softWrap = false).size.width } + 2).toDp() }
        val columns = ((maxWidth + gap) / (widest + 12.dp + gap)).toInt().coerceIn(1, actions.size)
        val cell = (maxWidth - gap * (columns - 1)) / columns
        val horizontal = ((cell - widest) / 2).coerceIn(6.dp, 24.dp)
        val padding = PaddingValues(horizontal = horizontal, vertical = 12.dp)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            actions.asList().chunked(columns).forEach { row ->
                MochiButtonGroup(modifier = if (fillButtons) Modifier.fillMaxWidth() else Modifier, spacing = gap) {
                    row.forEach { action ->
                        MochiButton(
                            onClick = action.onClick,
                            modifier = if (fillButtons) Modifier.weight(1f) else Modifier,
                            style = action.style,
                            behavior = MochiButtonDefaults.behavior(fuseGroup = action.fuseGroup),
                            contentPadding = padding,
                        ) { Text(action.label) }
                    }
                }
            }
        }
    }
}
