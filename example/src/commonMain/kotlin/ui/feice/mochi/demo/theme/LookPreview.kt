// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiMiniature
import ui.feice.mochi.basic.MochiSelectFrame
import ui.feice.mochi.basic.MochiSelectionCheck
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoAppearance
import ui.feice.mochi.demo.DemoLook
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiLookScope
import ui.feice.mochi.theme.MochiTheme

/** 一排整套外观的小样，点一下就换。[itemModifier] 按序号给每个小样加修饰，例如依次出场。 */
@Composable
internal fun LookPicker(
    appearance: DemoAppearance,
    onSelect: (DemoLook) -> Unit,
    modifier: Modifier = Modifier,
    itemModifier: (Int) -> Modifier = { Modifier },
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DemoLook.entries.forEachIndexed { index, choice ->
            val selected = appearance.preset == choice
            Column(Modifier.weight(1f).then(itemModifier(index)), horizontalAlignment = Alignment.CenterHorizontally) {
                MochiSelectFrame(
                    selected,
                    onClick = { onSelect(choice) },
                    modifier = Modifier.fillMaxWidth().aspectRatio(0.56f),
                    cornerRadius = 20.dp,
                ) {
                    LookPreview(choice, appearance, scale = 0.23f)
                }
                Spacer(Modifier.height(8.dp))
                Text(choice.label, style = MochiTheme.textStyles.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                MochiSelectionCheck(selected)
            }
        }
    }
}

/** 缩小的设置页，使用 [choice] 这套外观和当前的明暗、主题色。 */
@Composable
internal fun LookPreview(choice: DemoLook, appearance: DemoAppearance, scale: Float) {
    MochiLookScope(appearance.preview(choice, MochiTheme.textStyles)) {
        MochiMiniature(scale, Modifier.clearAndSetSemantics { }) {
            Column(
                Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).padding(horizontal = 16.dp, vertical = 28.dp),
            ) {
                Text(tr("设置"), style = MochiTheme.textStyles.largeTitle)
                Spacer(Modifier.height(16.dp))
                MochiListSection(animateHeight = false) {
                    val lead = MochiListDefaults.LeadingSize
                    val corner = MochiListDefaults.LeadingCorner
                    MochiListRow(
                        tr("无线局域网"),
                        value = "Mochi",
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = { AppIcon(DemoIcons.WIFI, Tone.Primary.tile(), lead, corner = corner) },
                    )
                    MochiListRow(
                        tr("勿扰模式"),
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = { AppIcon(DemoIcons.MOON, Tone.Secondary.tile(), lead, corner = corner) },
                        trailing = { MochiSwitch(true, null) },
                    )
                    MochiListRow(
                        tr("通知"),
                        chevron = true,
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = { AppIcon(DemoIcons.BELL, Tone.Tertiary.tile(), lead, corner = corner) },
                    )
                }
                Spacer(Modifier.height(20.dp))
                MochiSlider(0.6f, {})
                Spacer(Modifier.weight(1f))
                MochiButton(onClick = {}, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(tr("继续")) }
            }
        }
    }
}
