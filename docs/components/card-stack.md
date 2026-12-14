# Card Stack

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/card-stack.md)

In `ui.feice.mochi.basic`. An iOS 26 Lock Screen and Notification Center–inspired notification card stack (`MochiCardStack`). When collapsed, the top card renders in full with up to two proportionally scaled backing layers peeking beneath its bottom edge; tapping the stack smoothly reveals a group header with a compact "Show Less" capsule button while fanning all cards into a uniformly spaced vertical list. Following body surface conventions, cards always use opaque `MochiDefaults.groupedContainer()` surfaces, `26.dp` G2 continuous corners (`MochiRoundedRectangle`), and soft `MochiTheme.shadows.raised` shadows rather than switching to liquid glass.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiCardStack
import ui.feice.mochi.basic.Text

val notifications = remember {
    mutableStateListOf("Design review moved to 15:30", "Package delivered to locker 04", "Nightly backup completed")
}
var expanded by rememberSaveable { mutableStateOf(false) }

MochiCardStack(
    items = notifications.toImmutableList(),
    expanded = expanded,
    onExpandedChange = { expanded = it },
    title = "Notifications",
    collapseLabel = "Show Less",
    onCardClick = { item -> openNotification(item) },
    onDismiss = { item -> notifications.remove(item) },
    onDismissAll = {
        notifications.clear()
        expanded = false
    },
) { item ->
    Text(item)
}
```

## Parameters and Defaults

### `MochiCardStack`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<T>` | Required | Ordered list of card items where index `0` is the frontmost card; occupies `0` height when empty. |
| `expanded` | `Boolean` | Required | Whether the stack is expanded into a vertical list (`false` = collapsed stack, `true` = expanded list). |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Invoked with `true` when tapping the collapsed stack and `false` when tapping the default collapse capsule. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer stack container. |
| `enabled` | `Boolean` | `true` | Enables tap-to-expand/collapse, per-card tap actions, and horizontal swipe-to-dismiss gestures. |
| `key` | `((item: T) -> Any)?` | `null` | Stable key selector for tracking top-card insertions and single-card dismissal reflow; defaults to the item itself when `null`. |
| `title` | `String?` | `null` | Group title displayed on the leading side of the default expanded header; when `null`, only the trailing collapse capsule is shown. |
| `collapseLabel` | `String` | `"收起"` | Text label displayed inside the default trailing collapse capsule button. |
| `onCardClick` | `((item: T) -> Unit)?` | `null` | Optional callback invoked when an individual card is tapped while expanded. |
| `onDismiss` | `((item: T) -> Unit)?` | `null` | Invoked when swiping an individual card away while expanded, or as a fallback for the top card when swiping the collapsed stack without `onDismissAll`. |
| `onDismissAll` | `(() -> Unit)?` | `null` | Invoked when swiping the entire collapsed stack past the dismissal threshold; falls back to `onDismiss` on the top card when `null`. |
| `colors` | `MochiCardStackColors` | `MochiCardStackDefaults.colors()` | Colors for card surfaces, backing stack layers, header title, collapse button, and press glow. |
| `cornerRadius` | `Dp` | `MochiCardStackDefaults.CornerRadius` | G2 continuous corner radius applied to each card surface. |
| `maxVisibleBackCards` | `Int` | `MochiCardStackDefaults.MaxVisibleBackCards` | Maximum number of backing card layers visible behind the top card when collapsed. |
| `peekOffset` | `Dp` | `MochiCardStackDefaults.PeekOffset` | Vertical peek distance exposed beneath each visible backing card when collapsed. |
| `cardSpacing` | `Dp` | `MochiCardStackDefaults.CardSpacing` | Vertical spacing between adjacent cards when expanded. |
| `headerSpacing` | `Dp` | `MochiCardStackDefaults.HeaderSpacing` | Vertical spacing between the expanded header row and the first card. |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile for crossing the swipe dismissal threshold and confirming removal. |
| `header` | `(@Composable (onCollapse: () -> Unit) -> Unit)?` | `null` | Optional custom header slot shown when expanded, receiving `onCollapse`; uses the built-in title and compact collapse capsule when `null`. |
| `content` | `@Composable (item: T) -> Unit` | Required | Card body slot, provided with `colors.contentColor` via `LocalContentColor`. |

### `MochiCardStackDefaults` and `MochiCardStackColors`

Geometry and interaction constants:

| Name | Value | Description |
|---|---|---|
| `MaxVisibleBackCards` | `2` | Maximum backing layers visible behind the top card when collapsed (3 total visible layers; deeper items rest at the last slot with `0` opacity). |
| `ScaleStep` | `0.05f` | Uniform scale reduction per backing layer when collapsed (approximating iOS 26 ratios: `1.0f`, `0.95f`, `0.90f`). |
| `BackAlphaStep` | `0f` | Opacity reduction per visible backing layer when collapsed (defaults to `0f` so visible backing layers stay opaque and convey depth via `backContainerColor` without allocating persistent offscreen buffers). |
| `PeekOffset` | `9.dp` | Bottom peek height exposed per visible backing card when collapsed (approximating the `8–10dp` iOS 26 notification stack edge). |
| `CardSpacing` | `10.dp` | Vertical gap between adjacent cards when expanded. |
| `HeaderSpacing` | `10.dp` | Vertical gap between the group header row and the first card when expanded. |
| `CornerRadius` | `26.dp` | Default G2 continuous corner radius (matching `MochiListDefaults.SectionCorner`). |
| `CollapseButtonHeight` | `32.dp` | Visual height of the default collapse capsule button (touch target automatically expands to at least `44.dp`). |
| `CollapseButtonPadding` | `PaddingValues(horizontal = 14.dp, vertical = 4.dp)` | Content padding inside the default collapse capsule button. |
| `DismissThresholdFraction` | `0.36f` | Horizontal drag fraction of card width required to arm swipe dismissal. |
| `DismissVelocityThreshold` | `480.dp` | Horizontal release velocity per second required to fling a card or stack away. |
| `PressScale` | `0.97f` | Subtle inward scale factor while pressing an interactive card. |
| `PressFollow` | `3.dp` | Maximum directional follow offset while pressing an interactive card. |

`MochiCardStackDefaults.colors(...)` parameters (returns `@Immutable class MochiCardStackColors` with `copy(...)`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `containerColor` | `Color` | `MochiDefaults.groupedContainer()` | Opaque surface color for the top card and all expanded cards (inside `MochiSheet`, `LocalMochiElevated` selects the elevated surface). |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Default foreground content color inside cards. |
| `backContainerColor` | `Color` | Subtle darkening composited over `containerColor` (`8%` black in light mode, `34%` black in dark mode) | Target surface color for the deepest visible backing card when collapsed, preserving theme surface hue while separating stacked edges. |
| `headerTitleColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Text color of the expanded group header title. |
| `collapseContainerColor` | `Color` | `MochiDefaults.fill()` | Background color of the default trailing collapse capsule button. |
| `collapseContentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Foreground color of the default trailing collapse capsule button. |
| `glowColor` | `Color` | `28%` white in light mode / `18%` white in dark mode | Radial fingertip highlight color while pressing a card. |

## Geometry, Motion, and Gestures

### Collapsed Peek Edges and Variable-Height Measurement

- **Measured bounds without top protrusion**: Every card is measured at full container width so layer scaling never causes text reflow during transitions. Anchored at `TransformOrigin(0.5f, 1f)`, the collapsed container height equals `topCardHeight + visibleBackLayers * peekOffset`. When a backing card is taller than the front card, its collapsed upper bound smoothly clamps to the top card's upper edge (retaining full G2 corners and soft shadow) so tall backing cards never protrude above the stack; backing card body content fades out while collapsed so clipped text strokes never appear inside the `9.dp` peek strip.
- **Single-clock continuous interpolation**: Expanding uses `MochiMotionTokens.Present` and collapsing uses critically damped `MochiMotionTokens.Settle`. Header reveal, per-card vertical offset, scale, opacity, and outer layout height all interpolate from the same spring progress—do not wrap `MochiCardStack` in an extra `animateContentSize` or `mochiAnimateHeight`. Tapping mid-flight smoothly reverses from the current position and velocity.

### Swipe Dismissal, Top-Card Entry, and Accessibility

- **Single-card and whole-group swipe**: Horizontal drags past `touchSlop` track the finger 1:1 while vertical scrolls yield immediately to parent lists; crossing `36%` width fires a light threshold haptic (`rememberMochiHaptics`). Releasing past the distance or velocity threshold while expanded slides the card off-screen with its release velocity while collapsing its layout slot before invoking `onDismiss`; swiping while collapsed slides the entire stack out and invokes `onDismissAll` (falling back to `onDismiss` on the top card when `onDismissAll` is `null`). When no dismiss callback is supplied, horizontal pulls are restrained by a rubber band and spring back on release.
- **Top-card insertion and press feedback**: Prepending a new key after initial mount animates the incoming top card from `92%` scale, `-12.dp` vertical offset, and `0` opacity while continuously pushing backing layers one slot deeper (snapping immediately when Reduce Motion is enabled). Interactive cards combine `mochiPressDeform` and `mochiPressGlow`, with soft shadows drawn outside the clipped alpha layer so outer shadow bounds are never cropped into rectangular boxes during fades. Occluded backing cards in the collapsed state clear their semantics (`clearAndSetSemantics`), while the collapsed stack and expanded cards expose button roles and custom accessibility dismiss actions.
