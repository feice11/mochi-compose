// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.saveable.listSaver

internal data class ButtonGroupSettings(
    val width: Int,
    val count: Int = 2,
    val spacing: Int = 8,
    val neck: Int = 20,
    val reach: Int = 20,
    val pull: Int = 3,
    val corner: Int = 24,
) {
    companion object {
        val Saver = listSaver<ButtonGroupSettings, Int>(
            save = { listOf(it.width, it.count, it.spacing, it.neck, it.reach, it.pull, it.corner) },
            restore = { ButtonGroupSettings(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) },
        )
    }
}

internal val buttonGroupIcons = listOf("add", "create", "share", "pin")

internal data class GroupSelectorSettings(val glass: Boolean = true, val pressPercent: Int = 120, val refraction: Int = 12) {
    val pressScale: Float get() = pressPercent / 100f

    companion object {
        val Saver = listSaver<GroupSelectorSettings, Int>(
            save = { listOf(if (it.glass) 1 else 0, it.pressPercent, it.refraction) },
            restore = { GroupSelectorSettings(it[0] != 0, it[1], it[2]) },
        )
    }
}

internal val ExampleRoundSettings = ButtonGroupSettings(width = 141, spacing = 13, neck = 16, reach = 15, pull = 2)
internal val ExamplePillSettings = ExampleRoundSettings.copy(width = 80)
internal val ExampleSelector = GroupSelectorSettings()

internal fun buttonGroupCode(
    pills: Boolean,
    settings: ButtonGroupSettings,
    labels: List<String>,
    selector: GroupSelectorSettings,
    tabs: List<String>,
): String {
    val function = if (pills) "PillButtonGroup" else "RoundButtonGroup"
    return listOf(
        groupImports(selector, includeText = pills, includeIcons = !pills),
        groupCode(function, pills, settings, labels),
        selectorCode("${function}Selector", selector, tabs),
    ).joinToString("\n\n")
}

internal fun buttonGroupExampleCode(roundLabels: List<String>, pillLabels: List<String>, tabs: List<String>): String {
    val stateImports = """
        |import androidx.compose.foundation.layout.Arrangement
        |import androidx.compose.foundation.layout.Box
        |import androidx.compose.foundation.layout.Column
        |import androidx.compose.runtime.getValue
        |import androidx.compose.runtime.mutableIntStateOf
        |import androidx.compose.runtime.saveable.rememberSaveable
        |import androidx.compose.runtime.setValue
        |import androidx.compose.ui.Alignment
    """.trimMargin()
    val example = """
        |@Composable
        |fun PairedButtonGroups(onAdd: () -> Unit, onEdit: () -> Unit, onBold: () -> Unit, onItalic: () -> Unit) {
        |    var selected by rememberSaveable { mutableIntStateOf(0) }
        |    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        |        ButtonGroupSelector(selected, { selected = it })
        |        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        |            if (selected == 0) {
        |                RoundButtonGroup { if (it == 0) onAdd() else onEdit() }
        |            } else {
        |                PillButtonGroup { if (it == 0) onBold() else onItalic() }
        |            }
        |        }
        |    }
        |}
    """.trimMargin()
    return listOf(
        groupImports(ExampleSelector, includeText = true, includeIcons = true) + "\n" + stateImports,
        example,
        groupCode("RoundButtonGroup", false, ExampleRoundSettings, roundLabels),
        groupCode("PillButtonGroup", true, ExamplePillSettings, pillLabels),
        selectorCode("ButtonGroupSelector", ExampleSelector, tabs),
    ).joinToString("\n\n")
}

private fun groupImports(selector: GroupSelectorSettings, includeText: Boolean, includeIcons: Boolean): String {
    val tabControl = if (selector.glass) "MochiGlassSegmentedControl" else "MochiSegmentedControl"
    val textImport = if (includeText) "import androidx.compose.ui.text.style.TextOverflow\n" else ""
    val labelImport = if (includeText) "import ui.feice.mochi.basic.Text\n" else ""
    val iconImport = if (includeIcons) "import ui.feice.mochi.icons.MochiIonicon\n" else ""
    return """
        |import androidx.compose.foundation.horizontalScroll
        |import androidx.compose.foundation.layout.PaddingValues
        |import androidx.compose.foundation.layout.fillMaxWidth
        |import androidx.compose.foundation.layout.padding
        |import androidx.compose.foundation.layout.width
        |import androidx.compose.foundation.rememberScrollState
        |import androidx.compose.runtime.Composable
        |import androidx.compose.ui.Modifier
        |${textImport}import androidx.compose.ui.unit.dp
        |import kotlinx.collections.immutable.persistentListOf
        |import ui.feice.mochi.basic.MochiButton
        |import ui.feice.mochi.basic.MochiButtonDefaults
        |import ui.feice.mochi.basic.MochiButtonGroup
        |import ui.feice.mochi.basic.MochiButtonStyle
        |import ui.feice.mochi.basic.$tabControl
        |import ui.feice.mochi.basic.MochiSegmentedDefaults
        |${labelImport}${iconImport}import ui.feice.mochi.effect.mask.mochiScrollFadeMask
    """.trimMargin()
}

private fun groupCode(function: String, pills: Boolean, settings: ButtonGroupSettings, labels: List<String>): String {
    val names = labels.take(settings.count).joinToString { "\"$it\"" }
    val icons = buttonGroupIcons.take(settings.count).joinToString { "\"$it\"" }
    val iconList = if (pills) "" else "    val icons = listOf($icons)\n"
    val content = if (pills) {
        "Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)"
    } else {
        "MochiIonicon(icons[index], size = 22.dp, contentDescription = label)"
    }
    return """
        |@Composable
        |fun $function(onAction: (Int) -> Unit) {
        |    val labels = listOf($names)
        |$iconList    val scroll = rememberScrollState()
        |    val buttonBehavior = MochiButtonDefaults.behavior(yieldToScroll = scroll.canScrollForward || scroll.canScrollBackward)
        |    MochiButtonGroup(
        |        modifier = Modifier
        |            .mochiScrollFadeMask(scroll, extent = 12.dp, vertical = false)
        |            .horizontalScroll(scroll)
        |            .padding(12.dp),
        |        spacing = ${settings.spacing}.dp,
        |        behavior = MochiButtonDefaults.groupBehavior(
        |            fuseRadius = ${settings.neck}.dp,
        |            reach = ${settings.reach}.dp,
        |            attraction = ${settings.pull}.dp,
        |        ),
        |    ) {
        |        labels.forEachIndexed { index, label ->
        |            MochiButton(
        |                onClick = { onAction(index) },
        |                modifier = Modifier.width(${settings.width}.dp),
        |                style = MochiButtonStyle.Glass,
        |                cornerRadius = ${settings.corner}.dp,
        |                minHeight = 48.dp,
        |                contentPadding = PaddingValues(horizontal = 4.dp),
        |                behavior = buttonBehavior,
        |            ) {
        |                $content
        |            }
        |        }
        |    }
        |}
    """.trimMargin()
}

private fun selectorCode(name: String, selector: GroupSelectorSettings, tabs: List<String>): String {
    val tabControl = if (selector.glass) "MochiGlassSegmentedControl" else "MochiSegmentedControl"
    val tabLabels = tabs.joinToString { "\"$it\"" }
    val refractionLine = if (selector.glass) "        refraction = ${selector.refraction}.dp,\n" else ""
    return """
        |@Composable
        |fun $name(selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
        |    $tabControl(
        |        selectedIndex = selectedIndex,
        |        onSelect = onSelect,
        |        items = persistentListOf($tabLabels),
        |        modifier = modifier.fillMaxWidth(),
        |        behavior = MochiSegmentedDefaults.behavior(pressScale = ${selector.pressScale}f),
        |$refractionLine    )
        |}
    """.trimMargin()
}
