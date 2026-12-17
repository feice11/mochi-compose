# Color Picker

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/color-picker.md)

`MochiColorWell` and `MochiColorPickerSheet` (`ui.feice.mochi.picker`) let users inspect and pick custom colors in a modal bottom sheet, while `MochiSeedPalette` and `MochiSeedSwatch` preview and switch Material You theme seed colors.

`MochiColorPickerSheet` builds on [Bottom Sheet](sheet.md) (`MochiSheet`) and takes its surface from `MochiTheme.materials.sheetGlass` (`sheet ?: bar`, liquid glass or solid surface).

## Presets and pasted colors

Pass a page-owned `MochiSheetState` to `MochiColorWell` and attach `Modifier.mochiSheetBackdrop(sheet)` to the page to scale it with the sheet. The well shows `presets` before recent colors, up to eight distinct swatches in all. Tap the comparison swatch to restore the original color.

Pasting `0x800A84FF` or `#0A84FF80` yields the same translucent blue. Only eight-digit input prefixed with `0x` uses leading alpha. With transparency off, the picker keeps the RGB channels.

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.picker.MochiColorWell

val sheet = rememberMochiSheetState()
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiColorWell(
    state = sheet,
    color = accent,
    onColorChange = { accent = it },
    presets = listOf(Color(0xFF0A84FF), Color(0xFF248A3D)),
)
```

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.picker.MochiColorWell

// Trailing color well in a list row (manages its own sheet and recents)
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiListSection {
    MochiListRow(
        title = "Accent Color",
        trailing = {
            MochiColorWell(
                color = accent,
                onColorChange = { accent = it },
                title = "Accent Color",
            )
        },
    )
}

// Standalone sheet controlled with an explicit MochiSheetState
val sheetState = rememberMochiSheetState(
    detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initial = MochiSheetDetent.Large,
)
MochiColorPickerSheet(
    state = sheetState,
    color = accent,
    onColorChange = { accent = it },
    title = "Accent Color",
)
```

## Monet seed palette

`MochiSeedPalette` provides a theme seed selector modeled after Android's "Wallpaper & style" picker. Each circular swatch previews the Material 3 scheme generated from its seed under the given `PaletteStyle` (`ui.feice.mochi.theme.PaletteStyle`, with the top semicircle in `primary` and the bottom-left and bottom-right quadrants in `secondary` and `tertiary`):

```kotlin
import androidx.compose.runtime.remember
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.ThemeController

val controller = remember { ThemeController() }

MochiSeedPalette(
    selected = controller.keyColor,
    onSelect = { controller.keyColor = it },
    style = controller.paletteStyle,
)
```

Swatches default to `52.dp` in diameter and wrap into columns based on available width and `MinGap` (`12.dp`), distributing horizontal spacing evenly while keeping the final row aligned with the columns above. Selecting a swatch shrinks its inner disc to leave a `3.dp` concentric gap as a `2.5.dp` `primary` ring pops in around it; presses deform elastically, changing seeds triggers a haptic tick, and `MochiTheme` interpolates to the resulting scheme (see [Theme](../guide/theme.md)).

When `custom = true`, a trailing rainbow swatch with a plus glyph opens `MochiColorPickerSheet` (`supportsAlpha = false`, opening at `Large` detent with pull-down to `Medium`). The custom seed ARGB value is saved across configuration changes via `rememberSaveable`. Dragging inside the sheet updates only the custom swatch preview in real time and invokes `onSelect` once the sheet closes if the color was modified during that sheet session; opening and dismissing the sheet without making edits preserves any currently selected preset swatch instead of overwriting it with an earlier draft. A `selected` color absent from `seeds` maps automatically onto the trailing custom swatch, while `null` leaves all swatches unselected (for example when following dynamic wallpaper colors). Use `MochiSeedSwatch` to render an individual swatch.

## Parameters

### `MochiColorWell`

Draws the current color inside an outer rainbow sweep ring (showing a `1.dp`-inset checkerboard behind translucent colors to prevent anti-aliased fringe bleed), expands its touch target to at least `44.dp` with elastic press deformation, opens a `MochiColorPickerSheet` at the `Large` detent (`Medium` also available), and records the chosen color into recent history deduplicated by ARGB (up to 8 entries) when dismissed. An overload accepting `state` lets the host page attach `Modifier.mochiSheetBackdrop(state)` and supply `presets` placed ahead of recent colors.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | internal `Medium` / `Large` (initial `Large`) | Optional overload: page-owned sheet state for wiring `mochiSheetBackdrop`. |
| `color` | `Color` | Required | Currently selected color. |
| `onColorChange` | `(Color) -> Unit` | Required | Callback invoked when the color changes. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the color well canvas. |
| `title` | `String` | localized “Color” | Sheet header title and accessibility `contentDescription`. |
| `supportsAlpha` | `Boolean` | `true` | Shows the opacity slider and alpha-capable hex input inside the sheet when `true`. |
| `size` | `Dp` | `MochiColorPickerDefaults.WellSize` | Outer visual diameter of the color well. |
| `presets` | `List<Color>` | `emptyList()` | Optional overload (with `state`): fixed preset swatches shown before recent colors. |

### `MochiColorPickerSheet`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | Required | Sheet state controlling visibility and detents. |
| `color` | `Color` | Required | Current color. |
| `onColorChange` | `(Color) -> Unit` | Required | Callback invoked as the user picks or adjusts a color. |
| `modifier` | `Modifier` | `Modifier` | Modifier forwarded to `MochiSheet`. |
| `title` | `String` | localized “Color” | Header title displayed in the sheet bar. |
| `supportsAlpha` | `Boolean` | `true` | Displays the `0%..100%` opacity gradient slider and accepts 8-digit `#RRGGBBAA` hex codes when `true`. |
| `recents` | `List<Color>` | `emptyList()` | Recent colors displayed in a horizontally scrollable bottom strip (capped to `MochiColorPickerDefaults.RecentCount`). |
| `onDismiss` | `() -> Unit` | `{}` | Callback invoked when the sheet is dismissed. |

### `MochiSeedPalette`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `selected` | `Color?` | Required | Currently active seed color; values absent from `seeds` map to the custom swatch, and `null` clears selection. |
| `onSelect` | `(Color) -> Unit` | Required | Callback invoked when a preset swatch is tapped or a modified custom color sheet closes. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the palette container. |
| `seeds` | `ImmutableList<Color>` | `MochiSeedPaletteDefaults.Seeds` | Preset seed colors. |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | Scheme generation style used for swatch previews; match `ThemeController.paletteStyle`. |
| `custom` | `Boolean` | `true` | Appends a trailing rainbow custom-color swatch when `true`. |
| `swatchSize` | `Dp` | `MochiSeedPaletteDefaults.SwatchSize` | Diameter of each swatch. |

### `MochiSeedSwatch`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `seed` | `Color?` | Required | Seed color to preview; `null` renders a rainbow disc with a white plus icon. |
| `selected` | `Boolean` | Required | Whether the swatch is currently selected. |
| `onClick` | `() -> Unit` | Required | Tap callback. |
| `modifier` | `Modifier` | `Modifier` | Modifier (specify dimensions via `Modifier.size(...)`). |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | Scheme style that computes the three preview tones. |
| `rainbow` | `Boolean` | `false` | Draws a permanent outer rainbow ring when `true` (used for the custom seed entry). |

## Defaults

| Name | Value | Description |
|---|---|---|
| `MochiColorPickerDefaults.WellSize` | `28.dp` | Default visual diameter of `MochiColorWell` (`44.dp` minimum touch target). |
| `MochiColorPickerDefaults.RecentCount` | `8` | Maximum number of recent colors retained and displayed. |
| `MochiSeedPaletteDefaults.SwatchSize` | `52.dp` | Default swatch diameter in `MochiSeedPalette`. |
| `MochiSeedPaletteDefaults.MinGap` | `12.dp` | Minimum horizontal spacing between swatches in `MochiSeedPalette`. |
| `MochiSeedPaletteDefaults.Seeds` | 10 preset `Color`s | Default seed colors distributed evenly across the hue wheel. |

## Sheet Picking Modes, Continuous Session, and Gamut Mapping

`MochiColorPickerSheet` holds a session-level continuous color state across `MochiBlurCrossfade` mode transitions (`rememberSaveable` preserves the active mode, spectrum color space, and slider mode; mode tabs localize automatically via `stringResource`). Dragging into pure black (`V = 0` / `L = 0`), pure white (`S = 0` / `L = 1`), grayscale, or `alpha = 0` retains the underlying hue, saturation, and unpremultiplied RGB channels without snapping back to `0°` red or black, and `360°` right-edge coordinates remain anchored at `1.0`.

1. **Grid**: A `12 × 10` swatch matrix with a white-to-black grayscale top row followed by 9 lightness/saturation rows across 12 hues. Supports tap and continuous drag selection with system gesture exclusion, cross-cell haptic ticks, concentric outer G2 corner strokes on corner cells, dark inner/outer contrast hairlines on light cells (`#FFFFFF`), and a floating follow-finger `38.dp` preview loupe (`44.dp` above the touch point).
2. **Spectrum**: A secondary segmented control switches across five color spaces, pairing an unclipped high-contrast 2D cursor and floating loupe with a live-gradient slider for the third axis:
   - **HSB** (default): Saturation horizontally (`0%..100%`), brightness vertically (`100%` at top, `0%` at bottom), hue on the slider (`0°..360°`), drawn directly on the GPU with two analytic gradients and zero Bitmap allocation.
   - **HSL**: Hue horizontally (`0°..360°`), lightness vertically (white at top, black at bottom), saturation on the slider (`0%..100%`).
   - **HCT** (Material Hue–Chroma–Tone): Hue horizontally, tone vertically (`100` at top, `0` at bottom), chroma on the slider (`0..150`).
   - **Lab**: `a` axis horizontally (green on left, red on right), `b` axis vertically (yellow at top, blue at bottom), lightness `L` on the slider (`0..100`).
   - **LCH**: Hue horizontally, lightness `L` vertically (`100` at top, `0` at bottom), chroma `C` on the slider (`0..150`).

   `HSL`, `HCT`, `Lab`, and `LCH` pre-render their initial frame synchronously and compute slider updates on `Dispatchers.Default` while retaining the previous valid frame (eliminating gray flashes). Entering `HSL`, `HCT`, or `LCH` from pure white or pure black keeps a high third-axis saturation/chroma so the 2D plane shows the full spectrum. Out-of-gamut HCT, Lab, and LCH coordinates hold lightness and hue constant while reducing chroma to the sRGB boundary, preventing hue-shifted bands.
3. **Sliders**: Switches between RGB (`0..255` per channel) and HSB (`0°..360°` hue, `0%..100%` saturation, `0%..100%` brightness) `24.dp` G2 capsule live-gradient sliders (`44.dp` touch target). Pressing the thumb performs jump-free relative fine-tuning; tapping the open track jumps directly and rolls `MochiCounterText` (`tnum` text updates directly per frame while dragging).

Below the active mode sit the optional checkerboard-backed opacity gradient slider, a `48.dp` G2 dual-half comparison tile (showing the session's initial color on the left half once modified; tap it to revert), a `#RRGGBB` / `#RRGGBBAA` hex input capsule (also accepting `0xRRGGBB` and Android `0xAARRGGBB` color literals, supporting `#RGB` 3-digit shorthand on commit, and protecting active IME input), and horizontally scrollable preset and recent swatches (hiding the divider when empty).
