# Radio button

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/radio-button.md)

`ui.feice.mochi.basic.MochiRadioButton` selects one option from a mutually exclusive group in forms or tappable list rows.

Place standalone groups under `Modifier.selectableGroup()` and give each standalone button an accessible name. Inside a tappable `MochiListRow`, pass `onClick`, `selected`, and `role = Role.RadioButton` to the row and `onClick = null` to the indicator. The ring is solid and ignores glass settings.

## Usage

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiRadioButton

var bitrate by rememberSaveable { mutableIntStateOf(256) }
Column(Modifier.selectableGroup()) {
    listOf(128, 256, 320).forEach { rate ->
        MochiRadioButton(
            selected = bitrate == rate,
            onClick = { bitrate = rate },
            modifier = Modifier.semantics { contentDescription = "$rate kbps" },
        )
    }
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Boolean` | Required | Whether the center selection dot is drawn. |
| `onClick` | `(() -> Unit)?` | Required | Callback invoked when selected; `null` makes the indicator passive so an enclosing row can handle taps. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root layout. |
| `enabled` | `Boolean` | `true` | Enables selection; lowers opacity to `0.4f` (`MochiDefaults.DisabledAlpha`) when `false`. |
| `colors` | `MochiRadioButtonColors` | `MochiRadioButtonDefaults.colors()` | Selected and unselected colors (`MochiRadioButtonColors(selected, unselected)`). |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiRadioButtonDefaults.Size` | `24.dp` | Outer ring diameter. |
| `MochiRadioButtonDefaults.TouchSize` | `44.dp` | Minimum standalone touch-target size. |
| `MochiRadioButtonDefaults.colors(selected, unselected)` | `primary` / `outline` | Returns `MochiRadioButtonColors` for selected and unselected states. |
