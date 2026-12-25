# M3Switch

[Components](../../README.md#components)  /  [中文](../zh_CN/components/m3-switch.md)

- `M3Switch`: a Material 3 switch that takes effect immediately.
- `M3Checkbox`: a Material 3 checkbox for picking any number of options from a set.
- `M3TriStateCheckbox`: a "select all" for a group that can show a partial selection.

These components live in the `mochi-material3` module, package `ui.feice.mochi.material3`. They draw Material 3 geometry (52×32 track, pressed state layer, G2-cornered box), call no Material 3 widgets themselves, and read colors from the matching roles of `MochiTheme.colorScheme`. Use them when you want the Material 3 look and motion; otherwise use the [`MochiSwitch`](switch.md) family.

## Basic usage

The caller keeps the switch state. Tapping or holding and dragging the thumb both report the new value; the switch settles in the new position only after you write it back to `checked`:

<!-- snippet: m3-switch -->
```kotlin
var wifi by rememberSaveable { mutableStateOf(true) }

M3Switch(
    checked = wifi,
    onCheckedChange = { wifi = it },
)
```

The icon overload takes `thumbContent` as the trailing slot (typically a check on the selected side, sized `M3SwitchDefaults.IconSize`). The icon only shows on the checked side, unlike Material 3's `Switch`, which can also show one while unchecked. It blurs in and out with the selection; thumb sizes match the iconless variant (16dp unchecked, 24dp checked).

## Interaction and colors

- **Tap and drag**: tap to toggle directly, or hold the thumb and drag horizontally — the thumb tracks the finger, and on release it settles to the side you crossed the midpoint toward or flung at. A light haptic tick fires when crossing the midpoint. Vertical drags are handed back to the scrolling container.
- **Position and morph**: position uses a Mochi interaction spring that inherits velocity when reversed mid-flight, and the thumb morph follows the actual travel progress through "unchecked circle → 32×22 capsule → checked circle": the thumb morphs exactly as far as it has traveled. The spring overshoot is not clamped away — on landing the thumb physically pokes a little past the end and springs back (never leaving the track). It also picks up horizontal motion blur at speed. Pressing (including the whole drag) grows the thumb to 28dp with the M3 press duration; releasing shrinks it back. With system animations off, everything snaps into place.
- **Pressed state layer**: while pressed, a 40dp circular state layer stays centered on the thumb center (through drags and animations), tinted with the thumb color at about 0.12 alpha.
- **Colors follow the position**: track, thumb and icon colors interpolate frame by frame between the two sides as the thumb moves. The unchecked track carries a 2dp `outline` border that fades out toward the checked side. Colors follow the M3 roles; the unchecked thumb defaults to `outline` and automatically falls back to `onSurfaceVariant` in themes where it would blend into the track; the checked and unchecked icons likewise fall back to `primary` and `onSurface` when they would blend into the thumb. Disabled colors follow the M3 alpha rules.
- **Disabled**: the whole control switches to the M3 disabled (gray) palette and stops responding.
- In a `MochiListRow`'s `trailing` slot, pass `null` for `onCheckedChange` and let the row handle clicks.

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `checked` | `Boolean` | required | Current switch state |
| `onCheckedChange` | `((Boolean) -> Unit)?` | required | Change callback; `null` shows state only and disables gestures |
| `thumbContent` | `(@Composable () -> Unit)?` | trailing slot | Icon overload only; content inside the thumb, expected monochrome, `null` for no icon |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `colors` | `M3SwitchColors` | `M3SwitchDefaults.colors()` | Track, thumb, border and icon colors per state |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback style for toggling |

## M3SwitchDefaults

| Name | Value | Description |
|---|---|---|
| `TrackWidth` / `TrackHeight` | `52.dp` / `32.dp` | Track size |
| `UncheckedThumbSize` | `16.dp` | Unchecked thumb diameter |
| `CheckedThumbSize` | `24.dp` | Checked thumb diameter |
| `PressedThumbSize` | `28.dp` | Thumb diameter while pressed |
| `StateLayerSize` | `40.dp` | Diameter of the pressed state layer, a circle centered on the thumb center |
| `TrackOutlineWidth` | `2.dp` | Unchecked track outline width |
| `IconSize` | `16.dp` | Icon size inside the thumb |
| `TouchHeight` | `44.dp` | Minimum touch height for a standalone switch |

## M3Checkbox

A Material 3 18dp square checkbox with G2 continuous corners. On toggle the box squashes down and rebounds on a bouncy Mochi spring (never exceeding its size), while the checkmark draws in from half size on a bouncy spring; unchecking nudges it up briefly, then shrinks it out fast, and the mark blurs in and out as a whole. For single-choice groups use [`MochiRadioButton`](radio-button.md).

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.material3.M3Checkbox

var dontAskAgain by rememberSaveable { mutableStateOf(false) }

M3Checkbox(
    checked = dontAskAgain,
    onCheckedChange = { dontAskAgain = it },
)
```

### M3Checkbox parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `checked` | `Boolean` | required | Current checkbox state |
| `onCheckedChange` | `((Boolean) -> Unit)?` | required | Change callback; `null` only draws, clicks go to the outer container |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | Box, border and checkmark colors per state |

## M3TriStateCheckbox

Represents the selection of a group: an outlined box when nothing is selected, a centered horizontal line for a partial selection, and a checkmark when all are selected. The line and checkmark morph into each other on a bouncy spring, the box squashes and rebounds the same way, and box and border colors stay put.

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.state.ToggleableState
import ui.feice.mochi.material3.M3TriStateCheckbox

@Composable
fun SelectAllFiles(total: Int, selected: Int, onSelectAll: (Boolean) -> Unit) {
    val state = when (selected) {
        0 -> ToggleableState.Off
        total -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    M3TriStateCheckbox(
        state = state,
        onClick = { onSelectAll(state != ToggleableState.On) },
        enabled = total > 0,
    )
}
```

### M3TriStateCheckbox parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `ToggleableState` | required | `Off`, `Indeterminate` or `On` |
| `onClick` | `(() -> Unit)?` | required | Caller decides the next selection; `null` only draws the mark |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | Disabled keeps the state and ignores interaction |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | Shared with `M3Checkbox` |

### M3CheckboxDefaults

| Name | Value | Description |
|---|---|---|
| `Size` | `18.dp` | Box side length |
| `CornerRadius` | `2.dp` | Box corner radius (G2 continuous) |
| `StrokeWidth` | `2.dp` | Border and checkmark stroke width |
| `TouchSize` | `44.dp` | Minimum touch area for standalone use |
