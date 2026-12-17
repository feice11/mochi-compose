# MochiEditableGrid

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/editable-grid.md)

`ui.feice.mochi.list.MochiEditableGrid` arranges a small set of dashboard or control-center tool cards into an equal-height multi-column grid that users can reorder and resize by column span. The available width determines the number of columns. Each card occupies one or more columns in a single row. Cards that do not fit start a new row. Narrow screens limit the visible span while the app keeps the requested span.

Long-press and drag over another card to move it. Other cards make room as you drag. Drag the bottom trailing handle to resize in column steps. Tap it to widen by one column or wrap to one column at full width. Changes commit on release. Cancelling, changing the column count or leaving edit mode discards the preview. A regular tap on a card invokes `onItemClick`.

The grid lays out every card at once. Use it for a small set of tools in a parent with bounded width. Pass the surrounding column’s `ScrollState` or a `LazyColumn`’s `LazyListState` to scroll automatically near the top or bottom of the visible area. Use a regular top-to-bottom scroll container.

Screen readers can move a card earlier or later and widen or narrow it by one column. Only available actions are exposed at boundaries. The [tools example](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/EditableGridPage.kt) saves order and span.

## Usage

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiEditableGrid

@Composable
fun ToolGrid() {
    val scroll = rememberScrollState()
    var tools by rememberSaveable { mutableStateOf(arrayOf("Calendar", "Clock", "Files")) }
    var widths by rememberSaveable { mutableStateOf(mapOf("Calendar" to 2)) }
    Column(Modifier.verticalScroll(scroll)) {
        MochiEditableGrid(
            items = tools.toList().toImmutableList(),
            key = { it },
            onMove = { from, to ->
                tools = tools.toMutableList().apply { add(to, removeAt(from)) }.toTypedArray()
            },
            span = { widths[it] ?: 1 },
            onSpanChange = { tool, count -> widths = widths + (tool to count) },
            scrollState = scroll,
        ) { tool, _ ->
            Text(tool)
        }
    }
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<T>` | Required | Cards in the current order. |
| `key` | `(T) -> Any` | Required | A unique stable key independent of position. |
| `onMove` | `(Int, Int) -> Unit` | Required | Original and destination indices, both zero-based. The caller updates the order. |
| `modifier` | `Modifier` | `Modifier` | Applied to the full grid. |
| `editing` | `Boolean` | `true` | Whether reordering and resizing are allowed. |
| `span` | `(T) -> Int` | `{ 1 }` | Requested column count. Must be positive. |
| `onSpanChange` | `((T, Int) -> Unit)?` | `null` | Receives the card and new span. Omit to hide handles. |
| `onItemClick` | `((T) -> Unit)?` | `null` | Action on a regular tap. |
| `scrollState` | `ScrollableState?` | `null` | Parent scroll state. Omit to turn off automatic scrolling. |
| `minColumnWidth` | `Dp` | `MochiEditableGridDefaults.MinColumnWidth` | Minimum column width of at least 44dp. Displays one column in narrower spaces. |
| `rowHeight` | `Dp` | `MochiEditableGridDefaults.RowHeight` | Row height of at least 44dp. |
| `spacing` | `Dp` | `MochiEditableGridDefaults.Spacing` | Nonnegative gap between rows and columns. |
| `actionLabels` | `MochiGridActionLabels` | `MochiEditableGridDefaults.actionLabels()` | Accessibility labels `MochiGridActionLabels(earlier, later, wider, narrower)` for moving earlier, moving later, widening and narrowing. |
| `content` | `@Composable BoxScope.(T, Int) -> Unit` | Required | Receives the item and its displayed span. The grid draws the solid `groupedContainer()` card background (`26.dp` corner). |

## MochiEditableGridDefaults

| Name | Value | Description |
|---|---|---|
| `MinColumnWidth` | `136.dp` | Default minimum column width. |
| `RowHeight` | `104.dp` | Card height. |
| `Spacing` | `12.dp` | Gap between cells. |
| `ScrollEdge` | `52.dp` | Height of each automatic scrolling zone. |
| `MaxScrollSpeed` | `640.dp` | Maximum scrolling distance per second. |
| `HandleSize` | `44.dp` | Touch target size for resizing. |
| `actionLabels()` | `MochiGridActionLabels` | Chinese, Spanish or English labels according to the system language. |
