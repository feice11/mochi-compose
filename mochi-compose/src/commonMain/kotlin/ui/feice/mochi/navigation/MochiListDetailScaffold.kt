// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.LocalMochiReflowSpec
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiWidthClass
import ui.feice.mochi.theme.horizontalSafeInsets
import ui.feice.mochi.theme.rememberReflowFraction

/** 列表与详情并排时的默认尺寸。 */
public object MochiListDetailDefaults {
    /** 起始侧列表宽度。 */
    public val ListWidth: Dp = 320.dp
}

/**
 * 扣除左右安全区后，容器宽度达到 [MochiDefaults.ExpandedWidth] 时同时显示 [listPane] 和 [detailPane]。
 * 窄于该值时由 [showDetail] 选择显示详情或列表。调用方保存选择并处理返回，两栏各自管理滚动。
 * [listWidth] 和 [paneSpacing] 仅在并排时生效。列表最多占去间距之外的一半宽度。
 */
@Composable
public fun MochiListDetailScaffold(
    showDetail: Boolean,
    listPane: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    listWidth: Dp = MochiListDetailDefaults.ListWidth,
    paneSpacing: Dp = MochiDefaults.SectionSpacing,
    detailPane: @Composable () -> Unit,
) {
    require(listWidth > 0.dp && paneSpacing >= 0.dp)
    val panes = rememberSaveableStateHolder()
    val clip = if (LocalMochiReflowSpec.current != null) Modifier.clipToBounds() else Modifier
    BoxWithConstraints(modifier.fillMaxWidth().windowInsetsPadding(horizontalSafeInsets()).then(clip)) {
        val available = maxWidth
        val split = constraints.hasBoundedWidth && MochiDefaults.widthClass(available) == MochiWidthClass.Expanded
        val gap = if (constraints.hasBoundedWidth) minOf(paneSpacing, available / 3) else 0.dp
        val column = minOf(listWidth, (available - gap) / 2)
        if (LocalMochiReflowSpec.current == null || !constraints.hasBoundedWidth) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (split) gap else 0.dp)) {
                if (split || !showDetail) {
                    Box(if (split) Modifier.width(column) else Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                        panes.SaveableStateProvider("list", listPane)
                    }
                }
                if (split || showDetail) {
                    Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
                        panes.SaveableStateProvider("detail", detailPane)
                    }
                }
            }
            return@BoxWithConstraints
        }

        // 表面可以交叠。按终点宽度排版，移出窗口的栏在动画结束后才释放。
        val progress = rememberReflowFraction(split)
        val moving = remember(progress) { derivedStateOf { progress.value > 0f } }
        val showBoth = split || moving.value
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        val distance = column + gap
        val target = if (split) 1f else 0f
        if (showBoth || !showDetail) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .width(if (split || showDetail) column else available)
                    .then(if (!split && showDetail) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        translationX = if (showDetail) direction * (p - 1f) * size.width else 0f
                    },
                propagateMinConstraints = true,
            ) {
                panes.SaveableStateProvider("list", listPane)
            }
        }
        if (showBoth || showDetail) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .width(if (split || !showDetail) available - distance else available)
                    .then(if (!split && !showDetail) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        translationX = direction * if (showDetail) (p - target) * distance.toPx() else (1f - p) * size.width
                    },
                propagateMinConstraints = true,
            ) {
                panes.SaveableStateProvider("detail", detailPane)
            }
        }
    }
}
