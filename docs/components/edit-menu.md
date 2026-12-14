# Edit Menu and Text Toolbar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/edit-menu.md)

In `ui.feice.mochi.basic`. Provides an iOS `UIEditMenuInteraction`-style horizontal capsule edit menu (`MochiEditMenu`, `Modifier.mochiEditMenu`, `MochiEditMenuBox`) together with text selection toolbar bridges (`ProvideMochiTextToolbar`, `rememberMochiTextToolbar`, `MochiTextToolbar`). When menu glass (`MochiTheme.materials.menuGlass`) is enabled with an active backdrop source, the capsule renders automatically as a liquid glass surface with contrast-adjusted foreground and separator tints; in solid mode it renders as a G2 continuous-curvature capsule with a dual-layer soft floating shadow (`MochiTheme.shadows.floating`).

## Text Selection Toolbar

Wrap text fields or selectable text regions in `ProvideMochiTextToolbar` to replace the platform floating action mode shown on double-tap word selection or handle drag with Mochi's horizontal capsule edit menu:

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
- **Preserves selection handle dragging**: In text toolbar mode, touches outside the capsule are not intercepted (`dismissOnOutsideTap = false`), allowing users to drag selection teardrop handles, tap elsewhere in the field to move the caret, or scroll the page while the capsule position and available actions update reactively.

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

- **Placement, flipping, and safe-area clamping**: Mounted in `InWindowOverlay` and constrained by `WindowInsets.safeDrawing` to clear the status bar, display cutout, navigation bar, and IME keyboard. Places the capsule above the anchor by default (`10.dp` gap), flipping below when space above is insufficient; when a tall multi-line selection spans both vertical edges, clamps inside the upper safe area so the capsule stays visible. Centers horizontally on the anchor within `12.dp` screen margins and tracks selection-handle movement with a `0.12s` critically damped spring.
- **True droplet-to-capsule morph and inner optical lens**: Opens from a circular liquid droplet seed (`min(30.dp, rowHeight * 0.68)`) positioned at the facing anchor pivot, blooming to the resting capsule width and height along a spatial spring (`stiffness = 400, dampingRatio = 0.76`) where height leads width with a `4.5.dp` `riseAndFall` away-from-anchor impulse; on every frame `radius == min(width, height) * 0.5` with zero non-uniform matrix squash so end caps and the `1.dp` specular rim stay geometrically circular. The outer capsule silhouette, glass rim, and floating shadow remain razor-sharp from frame 1 without outer blur, while foreground content inside the live clipped capsule passes through a single-pass AGSL inner optical lens (Android 13+ inward perimeter refraction, `4.5.dp -> 0.dp` fused 5-tap blur, and `1.16x -> 1.0x` focal settle; hardware blur fallback on Android 12; zero offscreen FBO once settled). Dismisses monotonically (`response = 0.26s, dampingRatio = 0.92`) back to a `0.85x` seed droplet with a `95ms` content refract/fade-out and C1 position/velocity continuity on mid-flight reversal, while `InWindowOverlay(leaving = ...)` passes new touches through immediately.
- **Zero-subcompose directional blur-slide pagination, width spring, and lens pulse**: Pre-measures items into pages when their combined width exceeds available window width, adding compact `‹` / `›` page chevrons at the ends. Turning pages springs the outer capsule width (`0.30s, ζ = 0.86`), slides outgoing/incoming pages by `18.dp` / `12.dp` with `6.dp` optical blur and per-item micro-stagger, and drives a lens pulse with `MochiSpringState.pulse` and a peak near `0.45` (interruptible mid-flight).
- **Asymmetric top-lit specular pill, divider melt, and rubber-band drag elasticity**: Supports both direct taps and pressing then sliding horizontally across cells on the current page before releasing. Pressing a cell displays a `4.dp`-inset concentric G2 highlight pill (adopting full semicircular caps at the outer capsule ends, and in glass mode rendering a top-lit white sheen at `38%` light / `20%` dark alpha with a crisp specular inner hairline) whose leading edge (`0.15s`) outpaces its trailing edge (`0.25s`) while melting adjacent hairline dividers by proximity, firing `tick` haptics across neighbors and `confirm` on activation. Dragging a held finger past any capsule edge stretches the entire platter via `rememberMochiRubberBandState` (`26.dp` max pull, `0.45x` resistance toward the anchor) and rebounds cleanly on release.
- **Theme materials and filleted callout pointer**: When menu glass is enabled, glass thickness, recipe short side, and drop shadow bloom organically with `settled` (`0..1`) alongside localized finger glow; in solid mode, draws the live pixel `Rect` directly with cached G2 capsule/callout paths, uniform `1.dp` specular rim (`border`), press glow, and dual-layer soft floating shadow. Passing `arrow = true` grows a rounded-shoulder callout pointer (`smoothstep(0.35, 0.90, settled)`) on the facing edge in both solid and liquid glass modes.

## API Reference

### MochiEditMenu

| Parameter | Type | Default | Description |
|---|---|---|---|
| `visible` | `Boolean` | Required | Whether the edit menu is visible |
| `onDismissRequest` | `() -> Unit` | Required | Callback invoked to close the menu (after action clicks, outside taps, or Back presses) |
| `anchorBoundsInWindow` | `Rect` | Required | Anchor bounds in the current window (`DecorView`) coordinate space |
| `items` | `ImmutableList<MochiEditMenuItem>` | Required | Horizontal action items (construct with `persistentListOf(...)`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the capsule surface inside the overlay |
| `arrow` | `Boolean` | `false` | Whether to weld a callout pointer arrow toward the anchor center (supported in both solid and liquid glass modes) |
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

### ProvideMochiTextToolbar and rememberMochiTextToolbar

`@Composable fun rememberMochiTextToolbar(arrow: Boolean = false, colors: MochiEditMenuColors = MochiEditMenuDefaults.colors()): MochiTextToolbar` returns an `androidx.compose.ui.platform.TextToolbar` implementation and mounts its overlay at the current composition site. Prefer `ProvideMochiTextToolbar` to cover both legacy and Compose 1.10+ text context menu pipelines:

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
| `MinHeight` | `46.dp` | Minimum capsule height (grows naturally under large font scales) |
| `ItemHorizontalPadding` | `16.dp` | Horizontal padding inside each action cell |
| `ItemVerticalPadding` | `11.dp` | Vertical padding inside each action cell |
| `IconSize` | `17.dp` | Default leading icon size inside an action cell |
| `IconSpacing` | `7.dp` | Spacing between an action's leading icon and label |
| `ChevronWidth` | `40.dp` | Width of left/right pagination chevron cells |
| `HighlightInset` | `4.dp` | Inset between the gliding concentric selection pill and the outer capsule edge |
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
| `border` | `outlineVariant.copy(alpha = 0.50f)` (light) / `Color.White.copy(alpha = 0.14f)` (dark) | `1.dp` specular rim border base color in solid mode (`Color.Transparent` default on the raw constructor) |
