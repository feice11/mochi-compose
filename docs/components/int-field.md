# MochiIntField

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/int-field.md)

`ui.feice.mochi.basic.MochiIntField` edits a bounded integer on a single line for quantities, ports, or numeric limits, invoking the callback as soon as the number changes within range. An empty field, a lone minus sign or an out-of-range number can stay on screen while editing. Overflow and out-of-range numbers show an error. An edit containing other characters is rejected in full.

Done, focus loss, disabling, recreation and changes to the external value or range discard temporary text and display `value`. Use `rememberSaveable` for the last accepted number. Values passed in by the caller are never clamped.

The field accepts digits `0` through `9` and an initial `-` for signed ranges. It requests a number keyboard for nonnegative ranges and an ASCII keyboard for signed ranges. The keyboard app controls the layout and may place the minus sign on a symbols page.

The [quantity and search example](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/FieldEditingPage.kt) pairs `MochiIntField` with [`MochiSuggestionField`](suggestion-field.md) to pick a drink, set the quantity and calculate the total.

## Usage

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiIntField

@Composable
fun Quantity() {
    var cups by rememberSaveable { mutableIntStateOf(3) }
    MochiIntField(
        value = cups,
        onValueChange = { cups = it },
        valueRange = 1..99,
    )
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Int` | Required | Current integer. |
| `onValueChange` | `(Int) -> Unit` | Required | Receives a new valid integer. |
| `modifier` | `Modifier` | `Modifier` | Applied to the whole component. |
| `enabled` | `Boolean` | `true` | Whether editing is enabled. |
| `valueRange` | `IntRange` | `MochiIntFieldDefaults.ValueRange` | Nonempty range, inclusive of both endpoints. |
| `placeholder` | `String` | `""` | Text to show when the field is empty. |
| `rangeError` | `String?` | `null` | Out-of-range message. Defaults to `"${valueRange.first} – ${valueRange.last}"`. |
| `supportingText` | `String?` | `null` | Supporting text below the field. |
| `selectAllOnFocus` | `Boolean` | `true` | Select all text on focus. |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | Field colors. |
| `leading` | `(@Composable () -> Unit)?` | `null` | Content before the input. |
| `trailing` | `(@Composable () -> Unit)?` | `null` | Content after the input. |

## MochiIntFieldDefaults

| Name | Value | Description |
|---|---|---|
| `ValueRange` | `Int.MIN_VALUE..Int.MAX_VALUE` | Signed 32-bit integers. |

## Circular PIN & Dialer Keypad (`MochiKeypad`)

`ui.feice.mochi.basic.MochiKeypad` renders a 3×4 circular digit keypad (`1`–`9` across three rows, with `bottomStart`, `0`, and `bottomEnd` on the bottom row) for lock-screen PIN entry, passcode prompts, and phone dialers:

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiKeypad
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun PasscodeKeypad(onDigit: (Int) -> Unit, onDelete: () -> Unit) {
    MochiKeypad(
        onDigit = onDigit,
        showLetters = true,
        bottomEnd = {
            MochiIconButton(onClick = onDelete) {
                MochiLucideIcon("delete", contentDescription = "Delete")
            }
        },
    )
}
```

- **Immediate press input and scroll-safe rhythm**: Pressing a key emits `onDigit(0..9)` on press-down (matching iOS PIN and Phone pads, waiting `90ms` inside scrollable containers to avoid accidental entry during scrolling), swaps the circle fill to `pressedContainer` immediately, and fades back to `container` over `ReleaseFadeMillis` (`420ms`) on release. When `onDigitLongPress` is non-null, holding past the system long-press timeout invokes `onDigitLongPress` after the initial `onDigit` (for example replacing a trailing `0` with `+`).
- **Responsive key sizing and wallpaper vibrancy**: Keys default to `78.dp` diameter (`KeySize`) with `26.dp` horizontal and `16.dp` vertical spacing, scaling down proportionally in narrow containers (floored at `MinKeySize = 56.dp`) while expanding under large accessibility font scales so digits never clip. Use `MochiKeypadDefaults.colors()` on themed surfaces, or `MochiKeypadDefaults.wallpaperColors()` paired with `MochiKeypadVibrancy(backdrop, matrix, blur)` over photos and dark wallpapers (all 10 circles share a single `MochiVibrant` sampling pass).

### MochiKeypad Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onDigit` | `(Int) -> Unit` | Required | Invoked with `0..9` when a digit key is pressed. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the keypad grid. |
| `enabled` | `Boolean` | `true` | Enables digit taps and haptics; dims labels when `false`. |
| `colors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | Resting circle, pressed circle, digit, and secondary letter colors (`MochiKeypadColors(container, pressedContainer, content, secondaryContent)`). |
| `showLetters` | `Boolean` | `true` | Displays telephone letter captions (`ABC`..`WXYZ`) beneath digits `2`–`9` while preserving vertical baseline alignment on `1` and `0`. |
| `showPlus` | `Boolean` | `false` | Displays `+` beneath `0` (for international dialers). |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | Optional `MochiKeypadVibrancy(backdrop, matrix, blur = 0.dp)` sampling a `4×5` color-matrix-filtered `MochiBackdrop` into all 10 key circles. |
| `haptics` | `Boolean` | `true` | Plays a light haptic tick on each digit press. |
| `onDigitLongPress` | `((Int) -> Unit)?` | `null` | Optional long-press callback invoked after holding a digit key past the system long-press timeout. |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | Bottom-left auxiliary slot (receives `colors.content` and `body` text style; can span up to `keySize + horizontalSpacing`). |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | Bottom-right auxiliary slot (commonly a backspace icon or text button). |

### MochiKeypadDefaults

| Name | Value | Description |
|---|---|---|
| `KeySize` | `78.dp` | Default circular key diameter. |
| `MinKeySize` | `56.dp` | Minimum key diameter when narrowed to fit available width. |
| `HorizontalSpacing` | `26.dp` | Default horizontal gap between keys in a row. |
| `VerticalSpacing` | `16.dp` | Default vertical gap between rows. |
| `ReleaseFadeMillis` | `420` | Duration in milliseconds for `pressedContainer` to fade back after release. |
| `Letters` | `ImmutableList<String>` | `["", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"]` indexed by digit `0..9`. |
| `colors(container, pressedContainer, content, secondaryContent)` | `MochiKeypadColors` | Surface keypad palette (`MochiDefaults.fill()` resting circle, `onSurface` at `28%` light / `45%` dark pressed, `onSurface` labels). |
| `wallpaperColors(container, pressedContainer, content, secondaryContent)` | `MochiKeypadColors` | Lock-screen / dark-wallpaper palette (`White 20%` resting, `White 62%` pressed, white labels). |
