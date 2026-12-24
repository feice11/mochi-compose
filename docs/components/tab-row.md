# Page tabs

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/tab-row.md)

A row of text tabs inside a page for switching content on the same topic, such as "All, Unread, Archived". With many tabs or long text, set `scrollable = true` to scroll sideways.

For the app's main pages, use the [tab bar](tabbar.md). For two to five short options, a [segmented control](segmented.md) also works.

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
