# Page tabs

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/tab-row.md)

`ui.feice.mochi.basic.MochiTabRow` switches between peer views of the same content along an underlined horizontal tab strip.

Fixed tabs share the available width equally; enable `scrollable = true` for long labels or when a tab would receive less than `44dp`. Changing the selection scrolls hidden tabs into view, and the underline draws directly on the existing background without sampling glass.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabRow

val labels = persistentListOf("JPEG", "PNG", "WebP")
var index by rememberSaveable { mutableIntStateOf(0) }
MochiTabRow(labels, index, onSelect = { index = it })
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `tabs` | `ImmutableList<String>` | — | Labels in display order. |
| `selectedIndex` | `Int` | — | Zero-based. An invalid index leaves all items unselected. |
| `onSelect` | `(Int) -> Unit` | — | Returns the tapped index. The caller owns selection. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `enabled` | `Boolean` | `true` | Allow selection. |
| `scrollable` | `Boolean` | `false` | Measure each tab at its natural width and allow scrolling. |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | Shared with the tab bar. |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiTabRowDefaults.MinHeight` | `44dp` | Minimum tab height. |
| `HorizontalPadding` | `16dp` | Padding per side in scrolling mode. |
| `IndicatorHeight` | `3dp` | Underline thickness. |
