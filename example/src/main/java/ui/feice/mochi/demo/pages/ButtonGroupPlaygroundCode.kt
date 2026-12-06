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

internal fun buttonGroupCode(pills: Boolean, settings: ButtonGroupSettings, labels: List<String>): String {
    val names = labels.take(settings.count).joinToString { "\"$it\"" }
    val icons = buttonGroupIcons.take(settings.count).joinToString { "\"$it\"" }
    val function = if (pills) "PillButtonGroup" else "RoundButtonGroup"
    val contentImport = if (pills) "ui.feice.mochi.basic.Text" else "ui.feice.mochi.icons.MochiIonicon"
    val textImport = if (pills) "import androidx.compose.ui.text.style.TextOverflow\n" else ""
    val iconList = if (pills) "" else "    val icons = listOf($icons)\n"
    val content = if (pills) {
        "Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)"
    } else {
        "MochiIonicon(icons[index], size = 22.dp, contentDescription = label)"
    }
    return """
        |import androidx.compose.foundation.horizontalScroll
        |import androidx.compose.foundation.layout.PaddingValues
        |import androidx.compose.foundation.layout.padding
        |import androidx.compose.foundation.layout.width
        |import androidx.compose.foundation.rememberScrollState
        |import androidx.compose.runtime.Composable
        |import androidx.compose.ui.Modifier
        |${textImport}import androidx.compose.ui.unit.dp
        |import ui.feice.mochi.basic.MochiButton
        |import ui.feice.mochi.basic.MochiButtonDefaults
        |import ui.feice.mochi.basic.MochiButtonGroup
        |import ui.feice.mochi.basic.MochiButtonStyle
        |import $contentImport
        |import ui.feice.mochi.effect.mask.mochiScrollFadeMask
        |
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
