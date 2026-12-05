// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.DemoLocale
import ui.feice.mochi.demo.tr
import ui.feice.mochi.theme.LocalTextStyle

@Composable
internal fun FormattingButtonGroup(onClick: () -> Unit, style: MochiButtonStyle) {
    val labels = listOf(tr("粗体"), tr("斜体"), tr("下划线"))
    val textStyle = LocalTextStyle.current
    val spacing = 8.dp
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val paddingPerSide = groupLabelPadding(labels, spacing)
        val compact = paddingPerSide < 6.dp
        val padding = PaddingValues(
            horizontal = if (compact) 0.dp else minOf(24.dp, paddingPerSide),
            vertical = 12.dp,
        )
        val symbols = if (DemoLanguage.locale == DemoLocale.Spanish) "NCS" else "BIU"
        MochiButtonGroup(spacing = spacing) {
            labels.forEachIndexed { index, label ->
                val button = if (compact) {
                    Modifier.width(MochiButtonDefaults.IconSize).semantics { contentDescription = label }
                } else {
                    Modifier
                }
                MochiButton(onClick, button, style = style, contentPadding = padding) {
                    if (compact) {
                        val symbolStyle = when (index) {
                            0 -> textStyle.copy(fontWeight = FontWeight.Bold)
                            1 -> textStyle.copy(fontStyle = FontStyle.Italic)
                            else -> textStyle.copy(textDecoration = TextDecoration.Underline)
                        }
                        Text(
                            symbols[index].toString(),
                            modifier = Modifier.semantics { hideFromAccessibility() },
                            style = symbolStyle,
                            maxLines = 1,
                            minFontScale = 0.5f,
                        )
                    } else {
                        Text(label)
                    }
                }
            }
        }
    }
}

/** Available horizontal padding per side for individually sized buttons in a single group. */
@Composable
internal fun BoxWithConstraintsScope.groupLabelPadding(labels: List<String>, spacing: Dp): Dp {
    val style = LocalTextStyle.current
    val measurer = rememberTextMeasurer()
    val labelsWidth = labels.sumOf { measurer.measure(it, style, softWrap = false).size.width }
    return with(LocalDensity.current) {
        val gaps = spacing.roundToPx() * (labels.size - 1)
        ((constraints.maxWidth - gaps - labelsWidth) / (2 * labels.size)).toDp()
    }
}
