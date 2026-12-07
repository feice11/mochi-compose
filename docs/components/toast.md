# Toast and Notification Banner

In `ui.feice.mochi.basic`, providing two top-anchored feedback overlays that share the same elastic entry/exit motion and adapt to `MochiTheme.materials`:

- **Notification banner (`MochiNotificationHost`)**: A wide top card (`MochiRoundedRectangle`, `24.dp` corner radius) with a vertically centered `38.dp` leading app icon, a bold primary title paired with a baseline-aligned trailing timestamp, an optional bold subtitle, and a regular body message.
- **Capsule toast (`MochiToastHost`)**: A compact top capsule (`MochiCapsule`) for brief status updates and confirmations.

When Liquid Glass is enabled in `MochiTheme.materials`, both overlays render via `GlassSurface` (`GlassRole.Sheet`); when Liquid Glass is disabled or graphics tiers step down, they fall back to solid theme surfaces with procedural shadows. Only the active surface intercepts touch input; taps elsewhere pass through to the underlying page.

## Usage

### Notification Banner

```kotlin
import ui.feice.mochi.basic.MochiNotificationHost
import ui.feice.mochi.basic.rememberMochiNotificationState

val notification = rememberMochiNotificationState()

MochiNotificationHost(state = notification)

notification.show(
    title = "Notify Me",
    subtitle = "The Brian Tran Band Tour",
    message = "An update was detected on this page.",
    time = "now",
    icon = { AppIcon() },
    onClick = { openDetailPage() },
)
```

### Capsule Toast

```kotlin
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiLucideIcon

val toast = rememberMochiToastState()

MochiToastHost(state = toast)

toast.show(
    title = "Copied",
    icon = { tint -> MochiLucideIcon("circle-check", tint = tint) },
)
```

## Parameters and Defaults

### `MochiNotificationHost`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiNotificationState` | Required | Notification banner state controller created via `rememberMochiNotificationState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer overlay container. |
| `colors` | `MochiNotificationColors` | `MochiNotificationDefaults.colors()` | Solid-mode container, text, and press glow colors; adapts to `MochiGlassContent` tokens when Liquid Glass is active and default colors are used. |
| `topMargin` | `Dp` | `MochiNotificationDefaults.TopMargin` | Steady-state top offset below the status bar inset. |

`MochiNotificationState.show(...)` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary bold heading on the top row (`subhead` Semibold, single line). |
| `subtitle` | `String?` | `null` | Optional bold secondary heading on the second row (`subhead` Semibold, single line). |
| `message` | `String?` | `null` | Optional regular body text on the bottom row (`subhead` Normal, up to two lines). |
| `time` | `String?` | `null` | Optional trailing timestamp aligned to the first baseline of `title` (`footnote`, e.g. `"now"`). |
| `icon` | `(@Composable () -> Unit)?` | `null` | Vertically centered `38.dp` leading app icon slot. |
| `durationMillis` | `Long` | `2800` | Auto-dismiss duration in milliseconds; paused while pressed, keeping at least `800ms` after release. |
| `feedback` | `MochiFeedbackKind` | `MochiFeedbackKind.Subtle` | Semantic haptic level on arrival (coalesced silently if an active touch haptic fired within the last `120ms`). |
| `onClick` | `(() -> Unit)?` | `null` | Invoked on tap before dismissing; `null` dismisses on tap without an extra action. |

`MochiNotificationDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `MaxWidth` | `400.dp` | Maximum banner width. |
| `HorizontalMargin` | `12.dp` | Horizontal margin from screen edges. |
| `TopMargin` | `8.dp` | Steady-state top margin below the status bar. |
| `CornerRadius` | `24.dp` | Continuous corner radius. |
| `IconSize` | `38.dp` | Standard leading app icon size. |

### `MochiToastHost`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiToastState` | Required | Capsule toast state controller created via `rememberMochiToastState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer overlay container. |
| `colors` | `MochiToastColors` | `MochiToastDefaults.colors()` | Solid-mode capsule container, text, and press glow colors; adapts to `MochiGlassContent` tokens when Liquid Glass is active and default colors are used. |

`MochiToastState.show(...)` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Single-line primary label (`labelLarge` Semibold). |
| `subtitle` | `String?` | `null` | Single-line secondary label (`bodySmall`). |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Concentric leading square icon slot, invoked with the resolved `tint` color. |
| `durationMillis` | `Long` | `2200` | Auto-dismiss duration in milliseconds; paused while pressed, keeping at least `800ms` after release. |
| `feedback` | `MochiFeedbackKind` | `MochiFeedbackKind.Subtle` | Semantic haptic level on arrival (coalesced silently if an active touch haptic fired within the last `120ms`). |
| `onClick` | `(() -> Unit)?` | `null` | Invoked when the capsule is tapped before dismissing; `null` dismisses on tap without an extra action. |

`MochiToastDefaults` geometry constants:

| Name | Value | Description |
|---|---|---|
| `IslandWidth` | `120.dp` | Retained compact capsule reference width (expanded width is capped at `360.dp`). |
| `IslandHeight` | `36.dp` | Retained compact capsule reference height. |

## Motion, In-Place Replacement, and Gestures

- **Entry and exit**: Both hosts share an underdamped entry spring (`response = 0.57s`, `dampingRatio = 0.64`) emerging from the top window edge (`y = 0`) with horizontal expansion (`42%` to `100%`) and vertical squash-and-stretch (`182%` to `100%`), reaching full opacity over the first `30%` of progress. Exit retracts along the same trajectory over `280ms` and reverses from the current frame if `show(...)` is called mid-dismissal.
- **In-place replacement**: Calling `show(...)` while already visible updates the outer bounds in place while `MochiBlurText` and `MochiBlurCrossfade` transition text and icon slots.
- **Gestures**: Holding pauses the auto-dismiss timer and applies press scale and fingertip glow; dragging upward past threshold or flinging faster than `600 px/s` dismisses along release velocity (`MochiMotionTokens.Settle`), while downward drag is restrained by a rubber band.
