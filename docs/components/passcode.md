# MochiPasscodeField & MochiKeypad

In `ui.feice.mochi.basic`. Covers the passcode state holder `MochiPasscodeState`, the dot indicator `MochiPasscodeField`, the 3×4 circular numeric pad `MochiKeypad`, and `MochiPasscodePad`, which stacks a title, passcode dots, and keypad using lock-screen spacing. Dot dimensions, key diameters, gaps, release fade timing, and rejection shake motion approximate the iOS lock screen and phone dialer. On theme surfaces and grouped cards, these controls render with solid or translucent foreground fills without liquid glass; over wallpapers or photos, `MochiKeypadVibrancy` enables single-layer backdrop vibrancy blending.

## Usage

Manage entered digits with `rememberMochiPasscodeState`, verify the code inside `onComplete`, and combine title, dots, and keypad with `MochiPasscodePad`:

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiPasscodePad
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiPasscodeState
import ui.feice.mochi.effect.content.MochiBlurVisibility

var unlocked by remember { mutableStateOf(false) }
val passcode = rememberMochiPasscodeState(length = 4) { code ->
    if (code == "1234") {
        unlocked = true
    } else {
        reject()
    }
}

MochiPasscodePad(
    state = passcode,
    enabled = !unlocked,
    title = { Text(if (unlocked) "Unlocked" else "Enter Passcode") },
    bottomEnd = {
        MochiBlurVisibility(!unlocked && passcode.code.isNotEmpty() && !passcode.isRejecting) {
            MochiButton(
                onClick = { passcode.deleteLast() },
                style = MochiButtonStyle.Text,
            ) {
                Text("Delete")
            }
        }
    },
)
```

For a standalone phone dialer, use `MochiKeypad` directly with `showPlus = true` and `onDigitLongPress`:

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiKeypad

var number by remember { mutableStateOf("") }

MochiKeypad(
    onDigit = { number += ('0' + it) },
    showPlus = true,
    onDigitLongPress = { digit ->
        if (digit == 0 && number.endsWith("0")) {
            number = number.dropLast(1) + "+"
        }
    },
)
```

## Interaction and layout

- **Dot fill and bounce**: Empty positions draw a `1.25dp` outline circle. Entering a digit expands a solid disc from the center with `MochiMotionTokens.Bounce`, hiding the outline ring while overshooting so antialiased edges never double up; deleting a digit shrinks the disc back with critically damped `MochiMotionTokens.Settle`. Each dot animates independently without cutting off rapid consecutive taps.
- **Rejection shake and reset**: Calling `MochiPasscodeState.reject()` waits `120ms` so the final filled dot registers visually, then shakes the row horizontally for `500ms` across `4` exponentially damped sine cycles (`24dp` initial envelope amplitude) paired with a three-pulse error haptic sequence before clearing `code`. Inputs are ignored while rejecting. When Reduce Motion is active, the horizontal shake is skipped while preserving haptics and reset. Entered digits are intentionally excluded from `Saveable` state so partially typed passcodes are not persisted across process recreation.
- **Hardware keyboard and accessibility**: When `enabled` and `hardwareKeyboard = true`, `MochiPasscodeField` is focusable and accepts physical `0`–`9` keys as well as `Backspace` and `Delete`. Pass `autoFocus = true` on dedicated full-screen passcode screens; leave it `false` inside scrollable lists so it does not steal scroll position. Semantics announce the passcode role and entered-of-total digit count.
- **Key press rhythm and release fade**: Keys switch immediately to `pressedContainer` on press, invoke `onDigit` with a light tick haptic, and fade back to `container` over `420ms` upon release. Inside scrollable containers, `awaitMochiPress` delays activation by `90ms` so scroll gestures cancel the press cleanly without typing a digit, while quick taps still play a full `90ms` highlight pulse. When `onDigitLongPress` is provided, holding past the system long-press timeout fires a long-press haptic and callback (after the initial `onDigit` on press).
- **Adaptive grid and font scaling**: The 3×4 grid defaults to `78dp` keys with `26dp` horizontal and `16dp` vertical spacing. Narrow containers shrink key diameter and gaps proportionally down to `56dp` without scaling down `displaySmall` digits or `labelSmall` letter subtitles; under large accessibility font sizes, key circles grow with intrinsic text height so subtitles are never clipped. Keys `1` and `0` reserve the subtitle line height so all digits share a common baseline. `bottomStart` and `bottomEnd` slots receive `body` typography and `colors.content`, and may expand horizontally up to `keySize + horizontalSpacing`.
- **Solid fills and wallpaper vibrancy**: `MochiKeypadDefaults.colors()` uses translucent foreground fills (`MochiDefaults.fill()`) suited for light and dark theme surfaces, whereas `wallpaperColors()` supplies translucent white circles and white labels. Passing `MochiKeypadVibrancy(backdrop, matrix, blur)` renders all 10 numeric key circles through a single shared `MochiVibrant` offscreen layer sampling `backdrop` with optional blur and a 4×5 color matrix (such as `IosVibrancy.fill` from `mochi-ios`), falling back to regular container colors below Android 10 (API 29).

## MochiPasscodeState & rememberMochiPasscodeState

| Parameter | Type | Default | Description |
|---|---|---|---|
| `length` | `Int` | `4` | Total number of digits (`> 0`); changing `length` creates a fresh empty state |
| `onComplete` | `MochiPasscodeState.(String) -> Unit` | `{}` | Invoked synchronously when the final digit is appended, with the current `MochiPasscodeState` as receiver so `reject()` or `clear()` can be called directly |

Public members of `MochiPasscodeState`: `length: Int`, `code: String`, `isComplete: Boolean`, `isRejecting: Boolean`, `append(digit: Int): Boolean`, `deleteLast(): Boolean`, `clear()`, and `reject()`.

## MochiPasscodeField parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiPasscodeState` | Required | Passcode input state |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the dot row |
| `enabled` | `Boolean` | `true` | Whether the field is enabled; multiplies dot alpha by `0.4f` and disables hardware keyboard input when `false` |
| `colors` | `MochiPasscodeColors` | `MochiPasscodeDefaults.colors()` | Filled dot (`fill`) and empty ring (`outline`) colors |
| `dotSize` | `Dp` | `MochiPasscodeDefaults.DotSize` | Diameter of each dot |
| `spacing` | `Dp` | `MochiPasscodeDefaults.DotSpacing` | Horizontal spacing between adjacent dots |
| `hardwareKeyboard` | `Boolean` | `true` | Enables focus and hardware keyboard digit and backspace handling |
| `autoFocus` | `Boolean` | `false` | Requests focus automatically when entering composition |

## MochiPasscodeDefaults

| Name | Value | Description |
|---|---|---|
| `DotSize` | `13.dp` | Default dot diameter (approximates iOS lock screen `13pt`) |
| `DotSpacing` | `16.dp` | Default spacing between adjacent dots |
| `OutlineWidth` | `1.25.dp` | Stroke width of empty dot rings |
| `ShakeAmplitude` | `24.dp` | Initial envelope amplitude of the horizontal rejection shake |
| `ShakeMillis` | `500` | Duration of the horizontal rejection shake in milliseconds |
| `ShakeCycles` | `4` | Number of sine oscillations during the rejection shake |
| `RejectDelayMillis` | `120L` | Delay in milliseconds after the last dot fills before shaking begins |
| `TitleSpacing` | `20.dp` | Spacing from title to dot row in `MochiPasscodePad` |
| `KeypadSpacing` | `52.dp` | Spacing from dot row to the top keypad row in `MochiPasscodePad` |

`MochiPasscodeDefaults.colors(...)` defaults to `fill = MochiTheme.colorScheme.onSurface` and `outline = MochiTheme.colorScheme.onSurface`; `MochiPasscodeDefaults.wallpaperColors(...)` defaults both to `Color.White`.

## MochiKeypad parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onDigit` | `(Int) -> Unit` | Required | Callback invoked on key press with the digit (`0`–`9`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the keypad layout |
| `enabled` | `Boolean` | `true` | Whether numeric keys accept input; lowers label alpha by `0.4f` when `false` |
| `colors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | Idle circle, pressed circle, digit, and secondary letter colors |
| `showLetters` | `Boolean` | `true` | Displays letter subtitles (`ABC`, `DEF`, …) beneath digits |
| `showPlus` | `Boolean` | `false` | Displays `+` beneath `0` when `showLetters = true` |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | Optional backdrop vibrancy configuration (`backdrop`, 20-element `matrix`, and `blur`) |
| `haptics` | `Boolean` | `true` | Plays tick and long-press haptics on key interaction |
| `onDigitLongPress` | `((Int) -> Unit)?` | `null` | Callback invoked when holding a digit key past the system long-press timeout; `null` disables long press |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | Optional slot in the bottom-start grid cell |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | Optional slot in the bottom-end grid cell |

## MochiKeypadDefaults

| Name | Value | Description |
|---|---|---|
| `KeySize` | `78.dp` | Natural circular key diameter (approximates iOS lock screen and dialer `78pt`) |
| `HorizontalSpacing` | `26.dp` | Natural horizontal gap between keys in the same row |
| `VerticalSpacing` | `16.dp` | Natural vertical gap between rows |
| `MinKeySize` | `56.dp` | Minimum key diameter floor when shrinking to fit narrow widths |
| `ReleaseFadeMillis` | `420` | Release fade duration from pressed back to idle color in milliseconds |
| `Letters` | `ImmutableList<String>` | Letter subtitles indexed `0`–`9` (`ABC` through `WXYZ` for `2`–`9`, empty strings for `0` and `1`) |

`MochiKeypadDefaults.colors(...)` defaults to `container = MochiDefaults.fill()`, `pressedContainer = MochiTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.45f else 0.28f)`, `content = MochiTheme.colorScheme.onSurface`, and `secondaryContent = MochiTheme.colorScheme.onSurface`; `MochiKeypadDefaults.wallpaperColors(...)` defaults to `20%` white idle circles, `62%` white pressed circles, and solid white labels.

## MochiPasscodePad parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiPasscodeState` | Required | Passcode state; key presses append digits via `state.append` |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer column |
| `enabled` | `Boolean` | `true` | Enables or disables the title emphasis, dot field, and numeric keypad together |
| `keypadColors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | Keypad colors (`title` also inherits `keypadColors.content`) |
| `fieldColors` | `MochiPasscodeColors` | `MochiPasscodeDefaults.colors()` | Passcode dot colors |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | Backdrop vibrancy configuration forwarded to `MochiKeypad` |
| `showLetters` | `Boolean` | `true` | Shows or hides letter subtitles beneath digits |
| `autoFocus` | `Boolean` | `false` | Forwards automatic hardware keyboard focus to `MochiPasscodeField` |
| `title` | `(@Composable () -> Unit)?` | `null` | Optional title slot above the dots (styled with `titleLarge`) |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | Optional bottom-start slot forwarded to `MochiKeypad` |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | Optional bottom-end slot forwarded to `MochiKeypad` |
