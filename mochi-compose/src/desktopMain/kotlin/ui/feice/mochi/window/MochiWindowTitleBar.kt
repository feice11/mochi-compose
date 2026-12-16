// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 无系统装饰窗口的标题栏。将窗口拖动和双击手势挂在 [dragModifier] 上，避开右侧的窗口按钮。
 * [actions] 使用 MochiBarGroupItem，图标和无障碍描述由应用提供。
 */
@Composable
public fun MochiWindowTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit,
) {
    val background = MochiDefaults.groupedBackground()
    val backdrop = rememberMochiBackdrop(background)
    Box(modifier.height(56.dp)) {
        // 窗口按钮只取样标题栏自己的底色，页面和弹层不进入这张背景。
        Box(Modifier.matchParentSize().mochiBackdropSource(backdrop).background(background))
        Row(Modifier.fillMaxSize().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().then(dragModifier).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MochiTheme.textStyles.titleSmall,
                    color = MochiTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                MochiBarGroup(content = actions)
            }
        }
    }
}
