# MochiLogView

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/log-view.md)

`ui.feice.mochi.basic.MochiLogView` displays streaming or diagnostic plain-text entries in a read-only monospace scroll region with optional tail following. Android and desktop lay out entries lazily over a solid background by default. Long lines wrap, and text selection stays within one entry. The component reads no files and imposes no limit on the number of entries.

```kotlin
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiLogView

@Composable
fun BuildOutput(entries: ImmutableList<String>, follow: Boolean) {
    val state = rememberLazyListState()
    MochiLogView(lines = entries, state = state, followTail = follow)
}
```

Passing a new list preserves the reading position by default. For append-only logs the same record stays in view. Removing entries from the front preserves the index. The caller decides how much history to retain.

Turning on `followTail` scrolls to the end. Changes to the entry count or the last entry’s text scroll there again. Set it to `false` to review older entries. The [log demo](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/LogViewPage.kt) keeps the latest 200 verification results.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `lines` | `ImmutableList<String>` | Required | Entries in display order. Strings can contain newlines. |
| `modifier` | `Modifier` | `Modifier` | Fills the available width by default. Use `Modifier.height(400.dp)` to set a fixed height. |
| `state` | `LazyListState` | `rememberLazyListState()` | Scroll position, optionally controlled by the caller. |
| `followTail` | `Boolean` | `false` | Scroll to new entries when enabled. |
| `textStyle` | `TextStyle` | `MochiLogViewDefaults.textStyle()` | Text style for each entry. |
| `colors` | `MochiLogViewColors` | `MochiLogViewDefaults.colors()` | Solid background and text colors. No glass. |
| `shape` | `Shape` | `MochiTheme.shapes.large` | Clip for the background and content. |
| `contentPadding` | `PaddingValues` | `MochiLogViewDefaults.ContentPadding` | Padding inside the scrolling region. |

## MochiLogViewDefaults

| Name | Value | Description |
|---|---|---|
| `MaxHeight` | `320.dp` | Upper bound without a fixed height, including inside a vertically scrolling page. |
| `ContentPadding` | `PaddingValues(16.dp)` | Inset on all sides. |
| `textStyle()` | `MochiTheme.textStyles.bodySmall.copy(fontFamily = FontFamily.Monospace)` | Keeps the theme font size and line height. |
| `colors(container, content)` | `MochiLogViewColors` | `container = MochiDefaults.groupedContainer()`, `content = MochiTheme.colorScheme.onSurface`. |
