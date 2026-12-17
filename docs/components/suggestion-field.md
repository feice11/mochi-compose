# MochiSuggestionField

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/suggestion-field.md)

`ui.feice.mochi.basic.MochiSuggestionField` expands an inline completion list below a focused text input for search queries, tags, or dynamic candidates, pushing the following content down. The app filters and ranks results. Empty results take no space. Lists taller than `maxHeight` scroll independently.

Tap a row or use the up and down arrow keys and Enter (`Enter` / `NumPadEnter`) to pick a suggestion, or press `Escape` to clear focus and dismiss the list. By default, picking a suggestion fills the field. Supplying `onSuggestionSelect` gives the caller control over selection. The IME search action (or pressing Enter with no highlighted item) sends the raw text to `onSearch`. Selecting, searching, pressing `Escape`, losing focus, or disabling the field clears focus and closes the list.

The [quantity and search example](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/FieldEditingPage.kt) pairs [`MochiIntField`](int-field.md) with `MochiSuggestionField` to pick a drink, set the quantity and calculate the total.

## Usage

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSuggestionField

@Composable
fun CitySearch(cities: ImmutableList<String>, search: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    MochiSuggestionField(
        value = query,
        onValueChange = { query = it },
        suggestions = cities.filter { it.contains(query, ignoreCase = true) }.toImmutableList(),
        onSearch = search,
    )
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | Required | Current text. |
| `onValueChange` | `(String) -> Unit` | Required | Called when the user edits the text. |
| `suggestions` | `ImmutableList<String>` | Required | Suggestions in display order. |
| `modifier` | `Modifier` | `Modifier` | Applied to the whole component. |
| `enabled` | `Boolean` | `true` | Whether editing is enabled. |
| `placeholder` | `String` | `""` | Text to show when the field is empty. |
| `onSuggestionSelect` | `(String) -> Unit` | `onValueChange` | Handles one selection. |
| `onSearch` | `(String) -> Unit` | `{}` | Handles the IME search action. |
| `maxHeight` | `Dp` | `MochiSuggestionFieldDefaults.MaxHeight` | Maximum list height. Must be finite and positive. |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | Field colors. |
| `leading` | `(@Composable () -> Unit)?` | `null` | Content before the input. |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Content after the input. |

## MochiSuggestionFieldDefaults

| Name | Value | Description |
|---|---|---|
| `MaxHeight` | `MochiListDefaults.RowMinHeight * 4` (`208.dp`) | Default height for four single-line results. |
| `Gap` | `MochiListDefaults.FooterGap` (`8.dp`) | Space between the field and the list. |
