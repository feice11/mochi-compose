# Radio button

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/radio-button.md)

`ui.feice.mochi.basic`

Use `MochiRadioButton` for mutually exclusive options. Place the group under `Modifier.selectableGroup()`. Give each standalone button an accessible name. Inside a tappable `MochiListRow`, pass `onClick`, `selected`, and `role = Role.RadioButton` to the row and `onClick = null` to the indicator. The ring is solid and ignores glass settings.

```kotlin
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

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Boolean` | — | Draw the center dot. |
| `onClick` | `(() -> Unit)?` | — | Null makes the indicator passive. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `enabled` | `Boolean` | `true` | Allow selection. |
| `colors` | `MochiRadioButtonColors` | `MochiRadioButtonDefaults.colors()` | Selected and idle colors. |

| Name | Value | Description |
|---|---|---|
| `MochiRadioButtonDefaults.Size` | `24dp` | Outer diameter. |
| `TouchSize` | `44dp` | Minimum standalone target. |
| `colors()` | `primary / outline` | Selected / idle. |
