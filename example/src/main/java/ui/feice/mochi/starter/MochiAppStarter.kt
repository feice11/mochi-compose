// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.starter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

/** 可直接拷进新项目的最小启动页示例。 */
class MochiAppStarterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { MochiAppStarter() }
    }
}

private const val Home = "home"
private const val ListRoute = "list"
private const val Detail = "detail"
private const val ListSource = "starter.list-card"

// 推进前后共用同一 navId，顶栏按钮才能配对变形
private const val PrimaryAction = "starter.primary"
private const val SecondaryAction = "starter.secondary"

/** 仅依赖 Mochi 公开 API 的三页应用模板。 */
@Composable
fun MochiAppStarter(modifier: Modifier = Modifier) {
    val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
    MochiTheme(controller = controller) {
        val nav = rememberMochiNavigator(Home)
        val toast = rememberMochiToastState()
        var seconds by rememberSaveable { mutableLongStateOf(0L) }
        var running by rememberSaveable { mutableStateOf(false) }
        var visits by rememberSaveable { mutableLongStateOf(0L) }
        var refreshes by rememberSaveable { mutableLongStateOf(0L) }
        var editing by rememberSaveable { mutableStateOf(false) }
        var expanded by rememberSaveable { mutableStateOf(false) }
        var textAction by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(running) {
            while (running) {
                delay(1_000L)
                seconds++
            }
        }

        ProvideMochiOverscroll {
            MochiNavHost(nav, modifier.fillMaxSize()) { route ->
                val back: @Composable () -> Unit = { MochiBackButton(history = ::starterTitle) }
                when (route) {
                    Home -> MochiLazyLargeTitleScaffold(title = "首页") {
                        item {
                            val displaySmall = MochiTheme.textStyles.displaySmall
                            val counterStyle = remember(displaySmall) {
                                displaySmall.copy(fontFeatureSettings = "tnum")
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = MochiDefaults.SectionSpacing),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(24.dp),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    MochiCounterText(
                                        seconds,
                                        style = counterStyle,
                                        format = { "${it / 60}:${"%02d".format(it % 60)}" },
                                    )
                                    MochiBlurText(
                                        if (running) "正在计时" else "准备就绪",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MochiIconButton(
                                        onClick = {
                                            running = false
                                            seconds = 0L
                                        },
                                        enabled = seconds > 0L || running,
                                        style = MochiButtonStyle.Tonal,
                                    ) {
                                        MochiLucideIcon("rotate-cw", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "归零")
                                    }
                                    MochiHeroIconButton(
                                        onClick = { running = !running },
                                    ) {
                                        MochiBlurCrossfade(running) { isRunning ->
                                            MochiLucideIcon(
                                                if (isRunning) "pause" else "play",
                                                style = MochiIconStyle.Filled,
                                                size = MochiButtonDefaults.IconGlyphLarge,
                                                contentDescription = if (isRunning) "暂停" else "开始",
                                            )
                                        }
                                    }
                                    MochiIconButton(
                                        onClick = { nav.push(Detail) },
                                        style = MochiButtonStyle.Tonal,
                                    ) {
                                        MochiLucideIcon(
                                            "chart-no-axes-column-increasing",
                                            size = MochiButtonDefaults.IconGlyphMedium,
                                            contentDescription = "查看统计",
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            MochiListCard(
                                modifier = Modifier.mochiNavSource(
                                    ListSource,
                                    MochiListDefaults.SectionCorner,
                                    MochiDefaults.groupedContainer(),
                                ),
                            ) {
                                // 从卡片整页展开，返回时缩回原位
                                MochiListRow(
                                    "记录与设置",
                                    value = if (visits > 0L) "$visits 次" else null,
                                    chevron = true,
                                    onClick = { nav.push(ListRoute, from = ListSource) },
                                )
                            }
                        }
                    }

                    ListRoute -> MochiLazyLargeTitleScaffold(
                        title = "列表",
                        navigationIcon = back,
                        actions = {
                            MochiBarGroup(navId = PrimaryAction) {
                                MochiBarGroupItem(
                                    onClick = { editing = !editing },
                                    modifier = Modifier.semantics { contentDescription = if (editing) "完成编辑" else "编辑" },
                                    navId = PrimaryAction,
                                    contentKey = if (editing) StarterGlyph.Check else StarterGlyph.Edit,
                                ) {
                                    MochiBlurCrossfade(if (editing) StarterGlyph.Check else StarterGlyph.Edit) { glyph ->
                                        StarterIcon(glyph)
                                    }
                                }
                                MochiBarGroupItem(
                                    onClick = { toast.show("已更新列表") },
                                    modifier = Modifier.semantics { contentDescription = "更新列表" },
                                    navId = SecondaryAction,
                                    contentKey = StarterGlyph.Refresh,
                                ) { StarterIcon(StarterGlyph.Refresh) }
                            }
                        },
                        onRefresh = {
                            delay(450)
                            refreshes++
                        },
                    ) {
                        item {
                            MochiBlurText(
                                if (editing) "正在编辑" else "选择一项查看详情",
                                modifier = Modifier.padding(horizontal = MochiDefaults.PageHorizontalPadding),
                                style = MochiTheme.textStyles.subhead,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        item {
                            MochiListCard {
                                MochiListRow(
                                    "本次计时",
                                    value = "${seconds}s",
                                    chevron = true,
                                    onClick = {
                                        visits++
                                        nav.push(Detail)
                                    },
                                )
                                MochiListRow("刷新次数", trailing = { MochiCounterText(refreshes) })
                                MochiListRow("详情顶栏用文字按钮", trailing = { MochiSwitch(textAction, { textAction = it }) })
                            }
                        }
                    }

                    Detail -> MochiLazyLargeTitleScaffold(
                        title = "详情",
                        navigationIcon = back,
                        actions = {
                            if (textAction) {
                                MochiBarButton(
                                    "完成",
                                    onClick = {
                                        toast.show("已保存")
                                        nav.pop()
                                    },
                                    navId = PrimaryAction,
                                )
                            } else {
                                MochiBarIconButton(
                                    onClick = {
                                        toast.show("已保存")
                                        nav.pop()
                                    },
                                    modifier = Modifier.semantics { contentDescription = "完成" },
                                    navId = PrimaryAction,
                                    contentKey = StarterGlyph.Check,
                                ) { StarterIcon(StarterGlyph.Check) }
                            }
                        },
                    ) {
                        item {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "打开次数",
                                    style = MochiTheme.textStyles.subhead,
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                                MochiCounterText(visits, style = MochiTheme.textStyles.displaySmall)
                            }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                MochiButton(
                                    onClick = { expanded = !expanded },
                                    style = MochiButtonStyle.Tonal,
                                ) {
                                    MochiBlurText(if (expanded) "收起备注" else "查看备注")
                                }
                                MochiBlurVisibility(expanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            "每天留出 25 分钟专注做一件事，中途尽量不看消息。",
                                            style = MochiTheme.textStyles.body,
                                        )
                                        Text(
                                            "计时结束后休息五分钟，站起来走动一下。",
                                            style = MochiTheme.textStyles.subhead,
                                            color = MochiTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // 放在 NavHost 外，翻页时提示不中断
            MochiToastHost(toast)
        }
    }
}

private fun starterTitle(route: String): String = when (route) {
    Home -> "首页"
    ListRoute -> "列表"
    Detail -> "详情"
    else -> route
}

private enum class StarterGlyph(val iconName: String, val optical: Boolean = true) {
    Edit("square-pen"),
    Check("check", optical = false),
    Refresh("rotate-cw"),
}

@Composable
private fun StarterIcon(glyph: StarterGlyph) {
    MochiLucideIcon(glyph.iconName, size = 22.dp, optical = glyph.optical)
}
