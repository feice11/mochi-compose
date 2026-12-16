// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiFloatingActionButton
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/** 按钮 */
@Composable
fun ButtonPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val spacing = 8.dp
    var playing by rememberSaveable { mutableStateOf(false) }
    var elapsed by rememberSaveable { mutableLongStateOf(84L) }
    var drafts by rememberSaveable { mutableIntStateOf(3) }
    var taps by rememberSaveable { mutableIntStateOf(0) }
    val behavior = MochiButtonDefaults.behavior()
    val tap: () -> Unit = { taps++ }

    LaunchedEffect(playing) {
        while (playing) {
            delay(1_000L)
            elapsed++
        }
    }

    DemoPage(entry, modifier) {
        demoItem {
            DemoSection(
                tr("播放控制"),
                container = false,
                footer = tr("点中间播放，两侧快退或快进 15 秒。"),
            ) {
                val displaySmall = MochiTheme.textStyles.displaySmall
                val timeStyle = remember(displaySmall) {
                    displaySmall.copy(fontFeatureSettings = "tnum")
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MochiCounterText(
                            elapsed,
                            style = timeStyle,
                            format = { "${it / 60}:${"%02d".format(it % 60)}" },
                        )
                        MochiBlurText(
                            if (playing) tr("正在播放第 14 期") else tr("已暂停"),
                            style = MochiTheme.textStyles.subhead,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiIconButton(
                            onClick = { elapsed = (elapsed - 15L).coerceAtLeast(0L) },
                            style = MochiButtonStyle.Tonal,
                            size = MochiButtonDefaults.IconSize,
                            behavior = behavior,
                        ) {
                            MochiLucideIcon(
                                "rewind",
                                style = MochiIconStyle.Filled,
                                size = MochiButtonDefaults.IconGlyphMedium,
                                contentDescription = tr("后退 15 秒"),
                            )
                        }
                        MochiHeroIconButton(
                            onClick = { playing = !playing },
                            size = MochiButtonDefaults.IconSizeHero,
                        ) {
                            MochiBlurCrossfade(playing) { isPlaying ->
                                MochiLucideIcon(
                                    if (isPlaying) "pause" else "play",
                                    style = MochiIconStyle.Filled,
                                    size = MochiButtonDefaults.IconGlyphHero,
                                    contentDescription = if (isPlaying) tr("暂停") else tr("播放"),
                                )
                            }
                        }
                        MochiIconButton(
                            onClick = { elapsed += 15L },
                            style = MochiButtonStyle.Tonal,
                            size = MochiButtonDefaults.IconSize,
                            behavior = behavior,
                        ) {
                            MochiLucideIcon(
                                "fast-forward",
                                style = MochiIconStyle.Filled,
                                size = MochiButtonDefaults.IconGlyphMedium,
                                contentDescription = tr("快进 15 秒"),
                            )
                        }
                    }
                }
            }
        }
        demoItem {
            DemoSection(
                tr("悬浮按钮"),
                container = false,
                footer = tr("点右下角加号新增一条速记。"),
            ) {
                val cs = MochiTheme.colorScheme
                val stageBg = MochiDefaults.groupedContainer()
                MochiToolbarScaffold(
                    toolbar = {
                        MochiFloatingActionButton(
                            onClick = { drafts++ },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(MochiDefaults.PageHorizontalPadding),
                        ) {
                            MochiLucideIcon(
                                "plus",
                                size = MochiButtonDefaults.IconGlyphFloating,
                                contentDescription = tr("新建速记"),
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(MochiRoundedRectangle(26.dp)),
                    background = stageBg,
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(tr("随手记"), style = MochiTheme.textStyles.body.emphasized(), color = cs.onSurface)
                            MochiCounterText(
                                drafts.toLong(),
                                style = MochiTheme.textStyles.subhead,
                                color = cs.primary,
                                format = { if (it == 1L) tr("1 条", "1 note", "1 nota") else tr("$it 条", "$it notes", "$it notas") },
                            )
                        }
                        Text(
                            tr("买两袋中深烘咖啡豆，顺路去楼下驿站把周末到的包裹取回来。"),
                            style = MochiTheme.textStyles.subhead,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        demoItem {
            DemoSection(
                tr("样式"),
                container = false,
                footer = if (taps ==
                    0
                ) {
                    tr("按住按钮拖动。")
                } else if (taps ==
                    1
                ) {
                    tr("点了 1 次", "Tapped once", "Pulsado 1 vez")
                } else {
                    tr("点了 $taps 次", "Tapped $taps times", "Pulsado $taps veces")
                },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiButton(tap, style = MochiButtonStyle.Filled, behavior = behavior) { Text(tr("保存")) }
                    MochiButton(tap, style = MochiButtonStyle.Tonal, behavior = behavior) { Text(tr("导出")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiButton(tap, style = MochiButtonStyle.Outlined, behavior = behavior) { Text(tr("描边")) }
                    MochiButton(tap, style = MochiButtonStyle.Text, behavior = behavior) { Text(tr("稍后")) }
                }
                // 主题没开液态玻璃时，玻璃样式退回填充、色调
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MochiButton(tap, style = MochiButtonStyle.ProminentGlass, behavior = behavior) { Text(tr("玻璃填充")) }
                    MochiButton(tap, style = MochiButtonStyle.Glass, behavior = behavior) { Text(tr("玻璃")) }
                }
            }
        }
        demoItem {
            DemoSection(
                tr("按钮组"),
                container = false,
                footer = tr("按住组里的一个按钮。"),
            ) {
                val groupBehavior = MochiButtonDefaults.groupBehavior()
                MochiButtonGroup(spacing = spacing, behavior = groupBehavior) {
                    listOf(
                        DemoIcons.SHARE to tr("分享"),
                        DemoIcons.EDIT to tr("编辑"),
                        DemoIcons.PIN to tr("置顶"),
                        DemoIcons.TRASH to tr("删除"),
                    ).forEach { (icon, _) ->
                        MochiIconButton(tap, style = MochiButtonStyle.Glass, behavior = behavior) {
                            Glyph(icon, LocalContentColor.current, size = 22)
                        }
                    }
                }
                MochiButtonGroup(spacing = spacing, behavior = groupBehavior) {
                    listOf(tr("粗体"), tr("斜体"), tr("下划线")).forEach { t ->
                        MochiButton(tap, style = MochiButtonStyle.Glass, behavior = behavior) { Text(t) }
                    }
                }
                // 样式不同的按钮不融合
                MochiButtonGroup(spacing = spacing, behavior = groupBehavior) {
                    MochiButton(tap, style = MochiButtonStyle.Glass, behavior = behavior) { Text(tr("取消")) }
                    MochiButton(tap, style = MochiButtonStyle.ProminentGlass, behavior = behavior) { Text(tr("完成")) }
                }
            }
        }
    }
}
