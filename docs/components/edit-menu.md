# Edit Menu and Text Toolbar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/edit-menu.md)

In `ui.feice.mochi.basic`. Includes an iOS `UIEditMenuInteraction`-style horizontal capsule edit menu (`MochiEditMenu`, `Modifier.mochiEditMenu`, `MochiEditMenuBox`) and text selection toolbar bridges (`ProvideMochiTextToolbar`, `rememberMochiTextToolbar`, `MochiTextToolbar`). When menu glass (`MochiTheme.materials.menuGlass`) is enabled and a backdrop source exists, the capsule renders as liquid glass with foreground and separator colors adjusted for contrast; in solid mode it is a G2 continuous-curvature capsule with a dual-layer floating shadow (`MochiTheme.shadows.floating`).

## Text Selection Toolbar

Wrap text fields or selectable text regions in `ProvideMochiTextToolbar` (Android target `androidMain` only; `MochiEditMenu`, `Modifier.mochiEditMenu`, and `MochiEditMenuBox` are multiplatform in `commonMain`) to replace the platform floating action mode (shown on double-tap word selection or handle drag) with Mochi's horizontal capsule edit menu:

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.ProvideMochiTextToolbar

var text by rememberSaveable { mutableStateOf("Double-tap a word or drag selection handles to open the edit menu.") }

ProvideMochiTextToolbar {
    MochiTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = false,
    )
}
```

- **Covers both legacy and Compose 1.10+ text context menu pipelines**: Compose Foundation 1.10 enables `LocalTextContextMenuToolbarProvider` by default, which `BasicTextField` and `SelectionContainer` invoke ahead of `LocalTextToolbar`. `ProvideMochiTextToolbar` records anchor `LayoutCoordinates` inside the host page's own layout tree and provides both `LocalTextContextMenuToolbarProvider` and `LocalTextToolbar`, converting local selection bounds to window coordinates and mapping `TextContextMenuItem` entries into horizontal menu actions.
- **Preserves selection handle dragging**: In text toolbar mode, touches outside the capsule are not intercepted (`dismissOnOutsideTap = false`), so users can drag the selection teardrop handles, tap elsewhere in the field to move the caret, or scroll the page while the menu is open. The capsule position and available actions follow the selection.

## Long-Press Anchor and Controlled Overlay

Attach `Modifier.mochiEditMenu` (or wrap content in `MochiEditMenuBox`) on non-input elements such as chat bubbles or annotation cards to open the horizontal edit menu at the element's window bounds on long press, or call `MochiEditMenu` directly with an explicit window `Rect`:

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiEditMenuItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiEditMenu
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

val actions = persistentListOf(
    MochiEditMenuItem("Copy") { copyMessage() },
    MochiEditMenuItem("Reply") { replyMessage() },
    MochiEditMenuItem("Forward") { forwardMessage() },
    MochiEditMenuItem("Bookmark") { favoriteMessage() },
    MochiEditMenuItem("Translate") { translateMessage() },
    MochiEditMenuItem("Delete", destructive = true) { deleteMessage() },
)

Box(
    Modifier
        .mochiEditMenu(items = actions)
        .background(MochiTheme.colorScheme.primary, MochiRoundedRectangle(18.dp))
        .padding(horizontal = 14.dp, vertical = 10.dp),
) {
    Text("Long-press this bubble to open the edit menu", color = MochiTheme.colorScheme.onPrimary)
}
```

### Interaction and Layout Behavior

- **Placement, flipping, and safe-area clamping**: Mounted in `InWindowOverlay` and kept inside `WindowInsets.safeDrawing` (status bar, display cutout, navigation bar, and IME). The capsule sits above the anchor by default (`10.dp` gap) and flips below when there is not enough space above; when a tall multi-line selection reaches both vertical edges, it is clamped inside the top of the safe area so it stays visible. It centers horizontally on the anchor within `12.dp` screen margins and follows selection-handle movement with a `0.12s` critically damped spring.
- **Droplet-to-capsule growth and inner lens**: Opens from a circular droplet seed (`min(30.dp, rowHeight * 0.68)`) at the end facing the anchor and grows to the capsule's actual width and height along a spatial spring (`stiffness = 400, dampingRatio = 0.76`); height leads width, with a `4.5.dp` `riseAndFall` impulse away from the anchor. On every frame `radius == min(width, height) * 0.5` and no non-uniform matrix scale is applied, so end caps and any optional rim stay circular. The outline, rim and shadow stay sharp. On Skiko and AndroidX API 29+ (API 29–32 requires GLSL and `MochiGraphics.legacyFullLiquidGlass = true`), `MochiGraphics.shaders` enables an inner lens for the clipped foreground. It combines inward refraction, five-tap blur (`4.5.dp -> 0.dp`) and a focus change (`1.16x -> 1.0x`). Without the lens, `MochiGraphics.blur` allows blur alone. The offscreen buffer is released when motion settles. Dismissal shrinks monotonically (`response = 0.26s, dampingRatio = 0.92`) back to a `0.85x` seed droplet while content refracts and fades out over `95ms`; reversing mid-flight keeps position and velocity continuous (C1). Once closing starts, `InWindowOverlay(leaving = ...)` passes new touches through immediately.
- **Pagination, width spring, and lens pulse**: When the items' combined width exceeds the available window width, they are pre-measured into pages without subcomposition, with compact `‹` / `›` chevrons at the ends. Turning a page springs the outer capsule width (`0.30s, ζ = 0.86`), slides the outgoing page out by `18.dp` and the incoming page in from `12.dp` with `6.dp` blur and a small per-item stagger, and drives a lens pulse peaking near `0.45` with `MochiSpringState.pulse`. Page turns can be interrupted mid-flight.
- **Sliding highlight, divider fade, and rubber-band drag**: Tap a cell directly, or press and slide horizontally across cells on the current page and release to confirm. Pressing a cell draws a `4.dp`-inset concentric G2 highlight pill (semicircular caps near the outer capsule ends; in glass mode, a top-lit white fill at `38%` light / `20%` dark alpha with a sharp specular inner hairline). When sliding to a neighbor, the leading edge (`0.15s`) moves faster than the trailing edge (`0.25s`), stretching the pill, and nearby hairline dividers fade by distance. Crossing cells fires `tick` haptics; release fires `confirm`. Dragging a held finger past any capsule edge pulls the whole capsule via `rememberMochiRubberBandState` (`26.dp` max pull, `0.45x` resistance toward the anchor), and it springs back on release.
- **Theme materials and filleted callout pointer**: With menu glass enabled, glass thickness, recipe short side, and drop shadow grow with `settled` (`0..1`) and respond to a localized finger glow; in solid mode, the live pixel `Rect` is drawn directly with cached G2 capsule/callout paths, an optional `1.dp` rim (`border`, `Color.Transparent` by default), press glow, and a dual-layer floating shadow. `arrow = true` grows a rounded-shoulder callout pointer (`smoothstep(0.35, 0.90, settled)`) on the facing edge in both solid and liquid glass modes.

## API Reference

### MochiEditMenu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `visible` | `Boolean` | Required | Whether the edit menu is visible |
| `onDismissRequest` | `() -> Unit` | Required | Callback invoked to close the menu (after action clicks, outside taps, or Back presses) |
| `anchorBoundsInWindow` | `Rect` | Required | Anchor bounds in the current window coordinate space (such as `LayoutCoordinates.boundsInWindow()`) |
| `items` | `ImmutableList<MochiEditMenuItem>` | Required | Horizontal action items (construct with `persistentListOf(...)`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the capsule surface inside the overlay |
| `arrow` | `Boolean` | `false` | Whether to draw a callout pointer arrow, joined to the capsule, toward the anchor center (supported in both solid and liquid glass modes) |
| `dismissOnOutsideTap` | `Boolean` | `true` | Whether tapping outside the capsule intercepts the touch and dismisses the menu (`false` for text toolbars) |
| `dismissOnBack` | `Boolean` | `true` | Whether pressing the system Back button dismisses the menu |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | Colors for the solid container, content, destructive tint, press highlight, dividers, and shadow |

### Modifier.mochiEditMenu and MochiEditMenuBox

`MochiEditMenuBox` is a convenience wrapper around `Box(modifier.mochiEditMenu(...))`; aside from `modifier: Modifier = Modifier` and the trailing `content: @Composable BoxScope.() -> Unit` slot, it shares the same parameters as `Modifier.mochiEditMenu`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiEditMenuItem>` | Required | Horizontal actions shown on long press; an empty list disables the gesture |
| `enabled` | `Boolean` | `true` | Whether long-press invocation is enabled; setting `false` closes an open menu |
| `arrow` | `Boolean` | `false` | Whether to draw a callout pointer arrow toward the anchor |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | Edit menu colors |

### ProvideMochiTextToolbar and rememberMochiTextToolbar (Android only)

`@Composable fun rememberMochiTextToolbar(arrow: Boolean = false, colors: MochiEditMenuColors = MochiEditMenuDefaults.colors()): MochiTextToolbar` (`androidMain`) returns an `androidx.compose.ui.platform.TextToolbar` implementation and mounts its overlay at the current composition site. Prefer `ProvideMochiTextToolbar` on Android to cover both legacy and Compose 1.10+ text context menu pipelines:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the anchor coordinate tracking box |
| `arrow` | `Boolean` | `false` | Whether to draw a callout pointer arrow toward the text selection |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | Edit menu colors |
| `content` | `@Composable () -> Unit` | Required | Subtree whose text selection toolbar is replaced |

### MochiTextToolbar

`MochiTextToolbar` implements `androidx.compose.ui.platform.TextToolbar`, exposing `status: TextToolbarStatus`, `hide()`, and `showMenu(...)` (both the 5-parameter overload and the 6-parameter overload with autofill; non-null callbacks assemble localized Cut, Copy, Paste, Select All, and Autofill items in order, hiding automatically when none are provided or after an item runs):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `rect` | `Rect` | Required | Selection bounds in the host `View` coordinate space (translated to window coordinates automatically) |
| `onCopyRequested` | `(() -> Unit)?` | Required | Copy action callback; omitted from the capsule when `null` |
| `onPasteRequested` | `(() -> Unit)?` | Required | Paste action callback; omitted from the capsule when `null` |
| `onCutRequested` | `(() -> Unit)?` | Required | Cut action callback; omitted from the capsule when `null` |
| `onSelectAllRequested` | `(() -> Unit)?` | Required | Select All action callback; omitted from the capsule when `null` |
| `onAutofillRequested` | `(() -> Unit)?` | `null` (5-arg overload) | Autofill action callback; omitted from the capsule when `null` |

### MochiEditMenuItem

| Parameter | Type | Default | Description |
|---|---|---|---|
| `label` | `String` | Required | Single-line action label |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Optional leading icon slot (`17.dp` default box size, `MochiEditMenuDefaults.IconSize`) |
| `destructive` | `Boolean` | `false` | Marks destructive actions such as Delete, tinting label and icon with `colors.destructive` |
| `enabled` | `Boolean` | `true` | Whether interactive; when `false`, multiplies alpha by `MochiDefaults.DisabledAlpha` and ignores taps |
| `onClick` | `() -> Unit` | Required | Callback invoked when selected (followed automatically by `onDismissRequest`) |

### MochiEditMenuDefaults and MochiEditMenuColors

`MochiEditMenuDefaults` metrics and color factory:

| Name | Value | Description |
|---|---|---|
| `MinHeight` | `46.dp` | Minimum capsule height (grows with line height under large font scales) |
| `ItemHorizontalPadding` | `16.dp` | Horizontal padding inside each action cell |
| `ItemVerticalPadding` | `11.dp` | Vertical padding inside each action cell |
| `IconSize` | `17.dp` | Default leading icon size inside an action cell |
| `IconSpacing` | `7.dp` | Spacing between an action's leading icon and label |
| `ChevronWidth` | `40.dp` | Width of left/right pagination chevron cells |
| `HighlightInset` | `4.dp` | Inset between the sliding concentric selection pill and the outer capsule edge |
| `DividerVerticalInset` | `11.dp` | Top and bottom inset applied to hairline vertical dividers between cells |
| `AnchorGap` | `10.dp` | Vertical spacing between the capsule and anchor bounds |
| `ScreenMargin` | `12.dp` | Minimum margin between the capsule and window safe-drawing bounds |
| `ArrowHeight` | `6.5.dp` | Height of the optional callout pointer arrow |
| `ArrowHalfWidth` | `6.5.dp` | Half-width of the optional callout pointer arrow base |
| `AnchorPressScale` | `0.97f` | Scale factor applied to the anchor element during `mochiEditMenu` long-press hold |
| `colors(...)` | `MochiEditMenuColors` | Builds edit menu colors derived from `MochiTheme.colorScheme` |

`MochiEditMenuColors` (`MochiEditMenuDefaults.colors(...)`):

| Name | Default | Description |
|---|---|---|
| `container` | `surfaceContainerLowest` (light) / `surfaceContainerHigh` (dark) | Solid capsule background color when menu glass is inactive |
| `content` | `MochiTheme.colorScheme.onSurface` | Normal action text and icon color (adapts to `MochiGlassContent.label` on glass) |
| `destructive` | `MochiTheme.colorScheme.error` | Destructive action text and icon color (adapts via `MochiGlassContent.accent` on glass) |
| `highlight` | `onSurface.copy(alpha = 0.08f)` (light) / `0.14f` (dark) | Inset concentric sliding highlight pill color in solid mode |
| `divider` | `outlineVariant.copy(alpha = 0.56f)` (light) / `0.42f` (dark) | Hairline vertical divider color between adjacent cells in solid mode |
| `shadow` | `MochiTheme.colorScheme.shadow` | Dual-layer floating capsule shadow base color in solid mode |
| `border` | `Color.Transparent` | Optional solid capsule rim border color (solid overlays draw no decorative border by default) |
