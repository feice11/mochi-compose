# M3 controls

[Components](../../README.md#components)  /  [中文](../zh_CN/components/m3-controls.md)

- `M3Switch`: a Material 3 switch that takes effect immediately.
- `M3Checkbox`: a Material 3 checkbox for picking any number of options from a set.
- `M3TriStateCheckbox`: a "select all" for a group that can show a partial selection.
- `M3RadioButton`: a Material 3 radio button for picking one of several options.
- `M3Slider`: a Material 3 slider for picking a value from a continuous or stepped range.
- `M3RangeSlider`: a Material 3 slider with two handles for picking a value range.
- `M3WavyProgressBar`, `M3WavyProgressRing`: a progress bar and ring whose completed part is a wave.
- `M3LoadingIndicator`: a loading icon that morphs between shapes. `M3ContainedLoadingIndicator` adds a background.
- `M3TextField`: a Material 3 filled text field for editing a line or a paragraph.
- `M3OutlinedTextField`: a Material 3 outlined text field.

These components live in the `mochi-m3` module, package `ui.feice.mochi.m3`, and do not need Google's `material3` library. They draw Material 3 geometry (52×32 switch track, thumb that changes size, G2-cornered box, 16dp slider track with a 4×44dp handle), call no Material 3 widgets themselves, and read colors from the matching roles of `MochiTheme.colorScheme`. Use them when you want the Material 3 look and motion; otherwise use the [`MochiSwitch`](switch.md) family or [`MochiSlider`](slider.md).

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

## Switch to Material 3 at once

Pages already written with Mochi controls need no renaming. Change one part of the theme and every switch, checkbox, radio button, slider, progress bar and loading icon takes the Material 3 look:

```kotlin
val look = MochiLooks.Mochi.customize { controls = M3ControlStyle }
MochiTheme(look = look) { App() }
```

For Material 3 colors and lists as well, use `MochiLooks.Material`. See [Mix and match](../guide/looks.md).

To change a single page, wrap it:

```kotlin
CompositionLocalProvider(LocalMochiControlStyle provides M3ControlStyle) {
    SettingsPage()
}
```

| Original control | Becomes |
|---|---|
| `MochiSwitch` | `M3Switch` |
| `MochiCheckbox`, `MochiTriStateCheckbox` | `M3Checkbox`, `M3TriStateCheckbox` |
| `MochiRadioButton` | `M3RadioButton` |
| `MochiSlider`, `MochiVerticalSlider`, `MochiStepSlider`, `MochiListSliderRow` | `M3Slider` |
| `MochiProgressBar` | `M3WavyProgressBar` |
| `MochiProgressRing`, including the one in download buttons | `M3WavyProgressRing` |
| `MochiActivityIndicator`, including the one in loading buttons, list rows and pull to refresh | `M3LoadingIndicator` |

You can switch while the app is running.

- Filling from the middle (`origin`), snap points (`detents`) and the colors you pass still apply. `gel` only affects the Mochi look and is ignored.
- Everything takes up the same space as before, and switches do not make list rows taller. Sliders show no value bubble.
- With a known progress, the wave appears only while the value is changing. It flattens about 2 seconds after the value stops, and near the start and the end. A value that never moves, such as used storage, stays flat. With an unknown progress the wave is always on.
- Progress rings smaller than `40dp` use a smooth arc with a gap instead of waves, which is easier to read.
- Buttons, lists and colors are unaffected, so you can [mix it with the other looks](../guide/looks.md).
- If the color set has its own switch color, such as the iOS green, the Material 3 switch keeps using it.

### Keep the Mochi look in one area

Provide `null` around that area and the controls inside go back to Mochi's own look:

```kotlin
CompositionLocalProvider(LocalMochiControlStyle provides null) {
    MochiProgressBar(progress = 0.6f)
}
```

### Controls that are not replaced

| Control | Why |
|---|---|
| Gauges and progress rings with an opening | Material 3 has no counterpart |
| Code fields and rename-in-place text | Material 3 has no counterpart |
| Text field rows in lists | They are part of a list row, and a container with a line would look like a box inside a box |
| Search bars, intensity sliders and the undo countdown ring | Their purpose and size differ, so they keep the Mochi look |

### Use a look of your own

Implement `MochiControlStyle` and provide it the same way. To change only a part or two of an existing style, take it over with `by` and write just those parts:

<!-- snippet: control-style -->
```kotlin
/** Material 3 的控件，再给输入框换一种外形。 */
object MyControls : MochiControlStyle by M3ControlStyle {
    @Composable
    override fun textFieldStyle(enabled: Boolean, focused: Boolean, isError: Boolean, colors: MochiTextFieldColors?, shape: Shape?) =
        MochiTextFieldStyle(
            colors = colors ?: MochiTextFieldDefaults.colors(),
            shape = shape ?: MochiRoundedRectangle(16.dp),
            minHeight = 56.dp,
        )
}
```

```kotlin
val look = MochiLooks.Material.customize { controls = MyControls }
```

- `colors` and `shape` hold what the page set explicitly, and `null` means it set nothing. Use them first and fall back to your own defaults, so settings made in pages keep working. Members that take a color directly, such as `ProgressBar`, use `Color.Unspecified` for "not set".
- When you start from scratch, `Switch`, `Checkbox` and `Slider` are required. Anything you leave out keeps the Mochi look.
- Keep sizes close to the original controls, or list rows get taller.

## Interaction and colors

- **Tap and drag**: tap to toggle directly, or hold the thumb and drag horizontally — the thumb tracks the finger, and on release it settles to the side you crossed the midpoint toward or flung at, eased by a Mochi spring, with a light haptic tick when crossing the midpoint. Vertical drags are handed back to the scrolling container.
- **Slide**: when toggled, the thumb speeds up, carries the track slightly past the end, and both spring back softly together. While moving fast it stretches slightly along the way with a touch of blur, and it is a perfect circle once it stops. Reversing mid-flight continues from the current speed. With system animations off, it moves straight to the end.
- **Drag past an end**: the whole switch is pulled along and stretched, with more resistance the further you go, and it springs back on release. The track, thumb and icon deform together, so the gap around the thumb stays even. Leave about 8dp of free space beside it and avoid narrow containers that clip.
- **Press**: the thumb grows, and the same highlight as other M3 controls lights up under the finger and follows it, never reaching outside the track.
- **Colors follow the position**: track, thumb and icon switch to the colors of the other side while the thumb crosses the middle. The unchecked track carries a 2dp `outline` border that fades out toward the checked side. Colors follow the M3 roles; the unchecked thumb defaults to `outline` and automatically falls back to `onSurfaceVariant` in themes where it would blend into the track; the checked and unchecked icons likewise fall back to `primary` and `onSurface` when they would blend into the thumb. Disabled colors follow the M3 alpha rules.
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
| `PressedThumbSize` | `28.dp` | Thumb diameter while pressed and checked; `24.dp` when unchecked |
| `StateLayerSize` | `40.dp` | Deprecated; the circular press layer is no longer drawn |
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

## M3RadioButton

Picks one of several options, with one button per option. The dot pops in while the ring changes color. With system animations off, both change at once.

<!-- snippet: m3-radio-button -->
```kotlin
var bitrate by rememberSaveable { mutableIntStateOf(256) }

Row(Modifier.selectableGroup()) {
    listOf(128, 256, 320).forEach { rate ->
        M3RadioButton(
            selected = bitrate == rate,
            onClick = { bitrate = rate },
            modifier = Modifier.semantics { contentDescription = "$rate kbps" },
        )
    }
}
```

In a `MochiListRow`'s `trailing` slot, make the whole row tappable, the same way as with [`MochiRadioButton`](radio-button.md).

### M3RadioButton parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Boolean` | Required | Whether this option is selected |
| `onClick` | `(() -> Unit)?` | Required | Called when tapped; pass `null` to only show the state and let the parent handle taps |
| `modifier` | `Modifier` | `Modifier` | Applied to the outermost layout |
| `enabled` | `Boolean` | `true` | When `false`, the button is gray and ignores taps |
| `colors` | `M3RadioButtonColors` | `M3RadioButtonDefaults.colors()` | Selected, unselected and disabled colors |

The ring is `20.dp` wide, the dot `10.dp` and the line `2.dp` thick. A tappable button takes up at least `44.dp`. These sizes are in `M3RadioButtonDefaults`.

## M3Slider

The M3 Expressive slider: a 16dp track with rounded ends, a 4×44dp handle, a gap around the handle, and stop indicators at both ends (4dp tick dots when `steps` is set). Tapping the track springs the handle to the touch point with a slight overshoot; dragging from the handle is a relative grab that never jumps, while dragging from the track puts the handle right under the finger; while dragging the handle tracks the finger and stops dead on release instead of coasting past it, stretching slightly with a touch of horizontal blur at speed; dragging past an end pulls the whole track along and it springs back on release. With `steps` set the handle still tracks the finger while dragging and jumps to the nearest tick only on release; the reported value always lands on a tick. While pressed the handle narrows to 2dp and a value bubble pops up above it. With system animations off, everything snaps into place.

A continuous slider gives one haptic tick on reaching either end, and a stepped one ticks on crossing each tick mark. The total height is fixed at 84dp: the bottom 44dp is the handle area and the space above is reserved for the value bubble, so don't add height constraints to it. Accessibility services see an adjustable progress bar and can write a target value straight into it.

<!-- snippet: m3-slider -->
```kotlin
var volume by rememberSaveable { mutableFloatStateOf(0.6f) }

M3Slider(
    value = volume,
    onValueChange = { volume = it },
)
```

### M3Slider parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Float` | required | Current value; one outside `valueRange` is shown clamped into it |
| `onValueChange` | `(Float) -> Unit` | required | Change callback |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | Value range; both ends must be finite |
| `steps` | `Int` | `0` | Tick count inside the range; the value always lands on a tick, the handle tracks the finger while dragging and jumps to the nearest tick on release |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | Called once when a tap (including one on the handle) or drag gesture finishes |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | Track, handle, stop indicator and value bubble colors per state |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback style for crossing tick marks and reaching the ends |

You can also keep the state in `rememberM3SliderState` and call `M3Slider(state)`. The value survives rotation.

## M3RangeSlider

Two handles on the same track for picking a range. The handle closer to the touch point responds; when they overlap or sit within the touch slop of each other the drag direction decides, and a tap takes the nearer one (the start handle when equidistant). Handles block each other and cannot cross, but can touch for an equal-value range, and a spring overshoot rests against the other handle instead of flying past it. Springs, overshoot stretch, the no-coast release and the value bubble behave like `M3Slider`, and each handle stretches and blurs only with its own speed, so the one you are not dragging stays sharp. Accessibility services see two adjustable nodes, one per handle, and a value written into either cannot pass the other.

```kotlin
var priceStart by rememberSaveable { mutableFloatStateOf(20f) }
var priceEnd by rememberSaveable { mutableFloatStateOf(80f) }

M3RangeSlider(
    value = priceStart..priceEnd,
    onValueChange = {
        priceStart = it.start
        priceEnd = it.endInclusive
    },
    valueRange = 0f..100f,
)
```

### M3RangeSlider parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `ClosedFloatingPointRange<Float>` | required | Current range; both ends must be finite, an end outside `valueRange` is shown clamped into it, and reversed ends are swapped |
| `onValueChange` | `(ClosedFloatingPointRange<Float>) -> Unit` | required | Change callback |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | `false` uses the M3 disabled palette and disables interaction |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | Value range; both ends must be finite |
| `steps` | `Int` | `0` | Tick count inside the range; the value always lands on a tick, the handle tracks the finger while dragging and jumps to the nearest tick on release |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | Called once when a tap (including one on the handle) or drag gesture finishes |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | Shared with `M3Slider` |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback style for crossing tick marks and reaching the ends |

You can also keep the state in `rememberM3RangeSliderState` and call `M3RangeSlider(state)`. The range survives rotation.

### M3SliderDefaults

| Name | Value | Description |
|---|---|---|
| `TrackHeight` | `16.dp` | Track height |
| `HandleWidth` | `4.dp` | Handle width; narrows to `PressedHandleWidth` while pressed |
| `PressedHandleWidth` | `2.dp` | Handle width while pressed |
| `HandleHeight` | `44.dp` | Handle height |
| `HandleGap` | `6.dp` | Gap between the handle and each track segment |
| `TrackInsideCornerRadius` | `2.dp` | Track corner radius on the handle-gap side; outer ends are fully rounded |
| `StopIndicatorSize` | `4.dp` | Diameter of the end stops and step ticks |
| `ValueIndicatorBottomSpace` | `12.dp` | Space between the value bubble's bottom edge and the handle's top edge |
| `ValueIndicatorCornerRadius` | `4.dp` | Value bubble corner radius (G2 continuous) |
| `ValueIndicatorHorizontalPadding` / `ValueIndicatorVerticalPadding` | `8.dp` / `4.dp` | Value bubble text padding |

In `colors()` the stop indicators contrast with the track they sit on: the active side takes the inactive track color and the inactive side takes the active track color. Disabled colors follow the M3 opacity rules, composited over the surface color.

## M3WavyProgressBar

A progress bar whose completed part is a wave, so it is easy to see that work is still going on. Good for playback, downloads and transcoding. On calmer pages, use [`MochiProgressBar`](refresh.md).

<!-- snippet: m3-wavy-progress -->
```kotlin
M3WavyProgressBar(progress = downloaded, active = !paused)

M3WavyProgressRing(progress = downloaded, active = !paused) {
    Text("${(downloaded * 100).roundToInt()}%")
}
```

- Pass `null` for `progress` when it is unknown. The wave then sweeps across the bar, and the ring spins while it grows and shrinks.
- Pass `false` for `active` to flatten the wave, for example when paused. It also flattens when the work is complete, the window loses focus, or the system reduces motion.
- The bar fills the available width and follows the reading direction.

### M3WavyProgressBar parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `Float?` | Required | Completed fraction, `0f..1f`. `null` means unknown |
| `modifier` | `Modifier` | `Modifier` | Applied to the bar |
| `active` | `Boolean` | `true` | Whether to show the wave |
| `color` | `Color` | `colorScheme.primary` | Color of the completed part |
| `trackColor` | `Color` | 30% of `color` | Color of the remaining part |
| `strokeWidth` | `Dp` | `4.dp` | Line thickness |
| `amplitude` | `Dp` | `3.dp` | Wave height |
| `wavelength` | `Dp` | `24.dp` | Distance between two crests |
| `gap` | `Dp` | `6.dp` | Space between the completed and remaining parts |

### M3WavyProgressRing parameters

`progress`, `modifier`, `active`, `color` and `trackColor` work as on the bar. The others are:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `size` | `Dp` | `48.dp` | Ring diameter |
| `strokeWidth` | `Dp` | `4.dp` | Ring thickness |
| `amplitude` | `Dp` | `2.2.dp` | Wave height |
| `waves` | `Int` | `8` | Number of waves around the full ring |
| `content` | `(@Composable () -> Unit)?` | `null` | Content in the middle of the ring |

The default sizes are in `M3WavyProgressDefaults`.

## M3LoadingIndicator

A loading icon that keeps morphing between shapes, for larger loading states such as the middle of a page. In list rows, use the smaller [`MochiActivityIndicator`](refresh.md). Avoid several on one page, as they compete for attention.

<!-- snippet: m3-loading-indicator -->
```kotlin
M3LoadingIndicator()

// 知道进度时，形状跟着进度变
M3LoadingIndicator(progress = { downloaded })

// 放在图片上时，加一块底色
M3ContainedLoadingIndicator()
```

### M3LoadingIndicator parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `progress` | `() -> Float` | Optional | Returns the completed fraction, `0f..1f`. Without it, the icon keeps cycling |
| `modifier` | `Modifier` | `Modifier` | Applied to the icon |
| `size` | `Dp` | `38.dp` | Icon size |
| `colors` | `M3LoadingIndicatorColors` | `M3LoadingIndicatorDefaults.colors()` | Icon color, the primary color by default |
| `shapes` | `ImmutableList<MochiPolygon>` | `IndeterminateShapes` / `DeterminateShapes` | [Shapes](shapes.md) to go through, at least two |

`M3ContainedLoadingIndicator` has no `size`. It takes `containerSize` (`48.dp`), `indicatorSize` (`28.dp`) and `containerShape` (a capsule) instead, and its colors default to `M3LoadingIndicatorDefaults.containedColors()`.

## M3TextField

A text field with a filled background, for form fields that need a clear boundary. Each overload comes in two versions: `value` with `onValueChange`, or a `TextFieldState` that carries selection and edit history.

- **Label**: floats up and shrinks when the field is focused or has text. The placeholder shows only after that.
- **Indicator**: grows outward from where you touched, or from the center when focused by keyboard.
- **Supporting text**: blurs in and out while the content below moves smoothly. To animate a change of wording as well, use `MochiBlurText` inside the slot.
- **Errors**: the field shakes once with a light haptic when `isError` turns `true`. Pass `shakeTrigger` to shake at another moment.
- **Width**: fills the available width by default. Use `Modifier.width` for a fixed width.
- With animations turned off in system settings, the label and indicator move into place at once.

<!-- snippet: m3-text-field -->
```kotlin
var name by rememberSaveable { mutableStateOf("") }

M3TextField(
    value = name,
    onValueChange = { name = it },
    label = { Text("姓名") },
    supportingText = { Text("与证件上一致") },
)
```

A password field needs no dedicated component: put an eye in `trailingIcon` that toggles `PasswordVisualTransformation`. Swap the eye icon with `MochiMorphIcon`; the typed text itself blurs through the transformation change automatically, leaving the caret untouched:

<!-- snippet: m3-text-field-password -->
```kotlin
var password by rememberSaveable { mutableStateOf("") }
var revealed by rememberSaveable { mutableStateOf(false) }

M3TextField(
    value = password,
    onValueChange = { password = it },
    label = { Text("密码") },
    visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
    trailingIcon = {
        Box(
            Modifier.size(44.dp).clickable(role = Role.Button) { revealed = !revealed },
            contentAlignment = Alignment.Center,
        ) {
            MochiMorphIcon(if (revealed) eyeOffIcon else eyeIcon)
        }
    },
)
```

A character counter sits at the end of the supporting row, using `MochiCounterText`:

<!-- snippet: m3-text-field-counter -->
```kotlin
var bio by rememberSaveable { mutableStateOf("") }

M3TextField(
    value = bio,
    onValueChange = { if (it.length <= 40) bio = it },
    label = { Text("简介") },
    supportingText = {
        Row(Modifier.fillMaxWidth()) {
            Text("公开可见")
            Spacer(Modifier.weight(1f))
            MochiCounterText(bio.length.toLong(), format = { "$it / 40" })
        }
    },
)
```

### M3TextField parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `String` | required | Current text |
| `onValueChange` | `(String) -> Unit` | required | Text change callback |
| `modifier` | `Modifier` | `Modifier` | Modifier |
| `enabled` | `Boolean` | `true` | When `false`, uses the M3 disabled colors and ignores interaction |
| `readOnly` | `Boolean` | `false` | When `true`, the field is focusable and selectable but not editable |
| `textStyle` | `TextStyle` | `MochiTheme.textStyles.bodyLarge` | Input text style, also used by label and placeholder |
| `label` | `@Composable (() -> Unit)?` | `null` | Label slot, collapses when focused or filled |
| `placeholder` | `@Composable (() -> Unit)?` | `null` | Placeholder slot, shown when the label is collapsed and the text is empty |
| `leadingIcon` | `@Composable (() -> Unit)?` | `null` | Leading icon slot |
| `trailingIcon` | `@Composable (() -> Unit)?` | `null` | Trailing icon slot, tinted with the error color on error |
| `prefix` | `@Composable (() -> Unit)?` | `null` | Prefix slot before the input text |
| `suffix` | `@Composable (() -> Unit)?` | `null` | Suffix slot after the input text |
| `supportingText` | `@Composable (() -> Unit)?` | `null` | Supporting row below the container, tinted with the error color on error |
| `isError` | `Boolean` | `false` | Whether the field is in error; shakes once with a haptic when it first turns `true` |
| `visualTransformation` | `VisualTransformation` | `VisualTransformation.None` | Visual transformation of the text, e.g. passwords |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | Keyboard options |
| `keyboardActions` | `KeyboardActions` | `KeyboardActions.Default` | Keyboard actions |
| `singleLine` | `Boolean` | `false` | Whether the field is single-line |
| `maxLines` | `Int` | `1` when single-line | Maximum line count |
| `minLines` | `Int` | `1` | Minimum line count |
| `interactionSource` | `MutableInteractionSource` | new instance | Interaction source |
| `shape` | `Shape` | `M3TextFieldDefaults.Shape` | Container shape, G2 corners on top and square at the bottom by default |
| `colors` | `M3TextFieldColors` | `M3TextFieldDefaults.colors()` | Colors per state |
| `shakeTrigger` | `Any?` | `isError` | The field shakes once whenever this value changes; turning `null` or `false` does not shake |

The state overload replaces `value`/`onValueChange`/`visualTransformation`/`keyboardActions`/`singleLine`/`maxLines`/`minLines` with `state: TextFieldState`, `inputTransformation: InputTransformation?`, `outputTransformation: OutputTransformation?`, `onKeyboardAction: KeyboardActionHandler?` and `lineLimits: TextFieldLineLimits`; the rest is identical.

## M3OutlinedTextField

A text field with an outline and no fill, for pages with many fields where solid blocks would feel heavy. On focus the outline thickens and takes the primary color. The label floats onto the top border, which opens a gap for it. Everything else works like `M3TextField`.

<!-- snippet: m3-outlined-text-field -->
```kotlin
var email by rememberSaveable { mutableStateOf("") }

M3OutlinedTextField(
    value = email,
    onValueChange = { email = it },
    label = { Text("邮箱") },
    isError = email.isNotEmpty() && "@" !in email,
    supportingText = { Text("不会分享给任何人") },
)
```

Parameters match `M3TextField`, with defaults from `M3OutlinedTextFieldDefaults.Shape` and `M3OutlinedTextFieldDefaults.colors()` (unfocused outline is `outline`, disabled is 12% `onSurface`).

### M3TextFieldDefaults and M3OutlinedTextFieldDefaults

The two objects provide the default shapes and `colors()` for filled and outlined fields. Size tokens (`ContainerMinHeight` 56dp, `IconSize` 24dp, `LabelCollapsedScale` 0.75, `UnfocusedOutlineWidth` 1dp, `FocusedOutlineWidth` 2dp, the official motion durations, and so on) live on `M3TextFieldDefaults`. Colors default to the same-named M3 roles of `MochiTheme.colorScheme`, with disabled colors composed by the M3 alpha rules.
