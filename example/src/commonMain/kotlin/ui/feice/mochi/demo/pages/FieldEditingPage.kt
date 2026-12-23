// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiIntField
import ui.feice.mochi.basic.MochiSuggestionField
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.list.MochiListSectionHeader
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

@Composable
fun FieldEditingPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val drinks = listOf(
        tr("燕麦拿铁", "Oat latte", "Latte de avena") to 26,
        tr("冰拿铁", "Iced latte", "Latte helado") to 22,
        tr("美式咖啡", "Americano", "Café americano") to 18,
        tr("冰美式", "Iced Americano", "Americano helado") to 18,
        tr("桂花乌龙", "Osmanthus oolong", "Oolong de osmanto") to 16,
        tr("柠檬红茶", "Lemon tea", "Té con limón") to 15,
    )
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var quantity by rememberSaveable { mutableIntStateOf(3) }
    val matches = drinks.map { it.first }.filter { it.contains(query.trim(), ignoreCase = true) }.toImmutableList()
    val (drink, price) = drinks[selected]

    fun choose(name: String) {
        selected = drinks.indexOfFirst { it.first == name }.takeIf { it >= 0 } ?: return
        query = ""
    }

    DemoPanelsPage(entry, modifier) {
        panel {
            Column {
                MochiListSectionHeader(tr("饮品", "Drink", "Bebida"))
                MochiSuggestionField(
                    value = query,
                    onValueChange = { query = it },
                    suggestions = matches,
                    placeholder = tr("搜索饮品", "Find a drink", "Buscar bebida"),
                    onSuggestionSelect = ::choose,
                    onSearch = { if (it.isNotBlank()) matches.firstOrNull()?.let(::choose) },
                    leading = { Glyph(DemoIcons.SEARCH, LocalContentColor.current) },
                )
                MochiRoomVisibility(matches.isEmpty(), axis = MochiRoomAxis.Vertical) {
                    MochiListSectionFooter(tr("没有匹配的饮品", "No matching drinks", "No se encontraron bebidas"))
                }
            }
            Column {
                MochiListSectionHeader(tr("杯数", "Quantity", "Cantidad"))
                MochiIntField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    valueRange = 1..99,
                    rangeError = tr("杯数应为 1 到 99", "Choose 1 to 99 drinks", "Elige entre 1 y 99 bebidas"),
                )
            }
        }
        panel {
            Column {
                MochiListSectionHeader(tr("合计", "Total", "Total"))
                MochiCounterText(
                    value = price.toLong() * quantity,
                    modifier = Modifier.padding(horizontal = MochiListDefaults.TextRowPadding),
                    style = MochiTheme.textStyles.displaySmall,
                    color = MochiTheme.colorScheme.onSurface,
                ) { "¥$it" }
            }
            MochiListSection {
                MochiListRow(tr("饮品", "Drink", "Bebida"), value = drink)
                MochiListRow(
                    tr("单价", "Unit price", "Precio unitario"),
                    trailing = {
                        MochiCounterText(
                            price.toLong(),
                            style = MochiTheme.textStyles.body,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        ) { "¥$it" }
                    },
                )
            }
        }
    }
}
