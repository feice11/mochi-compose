// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.m3.M3ContainedLoadingIndicator
import ui.feice.mochi.m3.M3LoadingIndicator
import ui.feice.mochi.m3.M3LoadingIndicatorDefaults
import ui.feice.mochi.m3.M3Slider
import ui.feice.mochi.m3.M3WavyProgressBar
import ui.feice.mochi.m3.M3WavyProgressRing
import ui.feice.mochi.theme.MochiTheme

/** 波浪进度条和进度环，拖动滑块改变进度，暂停时波浪变平 */
@Composable
internal fun M3WavyProgressDemo() {
    val cs = MochiTheme.colorScheme
    var progress by rememberSaveable { mutableFloatStateOf(0.6f) }
    var active by rememberSaveable { mutableStateOf(true) }
    DemoSection(tr("波浪进度")) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3WavyProgressRing(progress, active = active, size = 64.dp, strokeWidth = 4.5.dp) {
                MochiCounterText(
                    (progress * 100).roundToInt().toLong(),
                    style = MochiTheme.textStyles.footnote,
                    color = cs.onSurface,
                    format = { "$it%" },
                )
            }
            M3WavyProgressRing(null, active = active, size = 52.dp, color = cs.tertiary)
        }
        M3WavyProgressBar(progress, active = active)
        M3WavyProgressBar(null, active = active, color = cs.tertiary)
        M3Slider(value = progress, onValueChange = { progress = it })
        MochiButton({ active = !active }, Modifier.align(Alignment.CenterHorizontally), style = MochiButtonStyle.Tonal) {
            MochiBlurText(if (active) tr("暂停") else tr("运行"))
        }
    }
}

/** 变形加载图标：上面一排一直循环，下面一排跟着滑块变形 */
@Composable
internal fun M3LoadingIndicatorDemo() {
    val cs = MochiTheme.colorScheme
    var progress by rememberSaveable { mutableFloatStateOf(0.35f) }
    DemoSection(tr("加载指示器")) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3LoadingIndicator(size = 26.dp)
            M3LoadingIndicator(colors = M3LoadingIndicatorDefaults.colors(cs.tertiary))
            M3ContainedLoadingIndicator()
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3LoadingIndicator({ progress }, size = 44.dp)
            M3ContainedLoadingIndicator({ progress }, containerSize = 52.dp)
        }
        M3Slider(value = progress, onValueChange = { progress = it })
    }
}
