# Toast, Banner Notification, and Capsule HUD

In `ui.feice.mochi.basic`, providing three top-anchored feedback overlays:

- **Notification banner (`MochiNotificationHost`)**: A window-level top card (`MochiRoundedRectangle`, `24.dp` corner radius) with a vertically centered `38.dp` leading app icon, a bold primary title paired with a baseline-aligned trailing timestamp, an optional bold subtitle, and a regular body message.
- **Capsule toast (`MochiToastHost`)**: A window-level compact top capsule (`MochiCapsule`) for brief status updates and confirmations.
- **Capsule HUD (`MochiCapsuleHudHost`)**: An in-hierarchy frosted top capsule that morphs between a compact pill (`22.dp` corner radius) and an expanded action card (`26.dp` corner radius) over a `MochiBackdrop`.

When sheet glass (`MochiTheme.materials.sheetGlass`) is configured in `MochiTheme.materials`, `MochiNotificationHost` and `MochiToastHost` render as liquid glass surfaces; when sheet glass is disabled or graphics tiers step down, they fall back to solid theme surfaces with procedural shadows. Only the active surface intercepts touch input; taps elsewhere pass through to the underlying page.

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

`rememberMochiNotificationState()` takes no parameters and returns a remembered `MochiNotificationState`.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiNotificationState` | Required | Notification banner state controller created via `rememberMochiNotificationState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer overlay container. |
| `colors` | `MochiNotificationColors` | `MochiNotificationDefaults.colors()` | Solid-mode container, text, and press glow colors; adapts to `MochiGlassContent` tokens when `MochiTheme.materials.sheetGlass` is active and default colors are used. |
| `topMargin` | `Dp` | `MochiNotificationDefaults.TopMargin` | Steady-state top offset below the status bar inset. |

`MochiNotificationState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `isVisible` | `Boolean` | Whether a notification banner is currently requested to be displayed. |
| `show(...)` | `fun show(...)` | Shows a banner notification or replaces the active banner in place. |
| `dismiss()` | `fun dismiss()` | Dismisses the active banner notification. |

`MochiNotificationState.show(...)` parameters (stored as `@Immutable class MochiNotificationData` properties `title`, `subtitle`, `message`, `time`, `icon`, `durationMillis`, `onClick`, and `feedback`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary bold heading on the top row (`subhead` Semibold, single line). |
| `subtitle` | `String?` | `null` | Optional bold secondary heading on the second row (`subhead` Semibold, single line). |
| `message` | `String?` | `null` | Optional regular body text on the bottom row (`subhead` Normal, up to two lines). |
| `time` | `String?` | `null` | Optional trailing timestamp aligned to the first baseline of `title` (`footnote`, e.g. `"now"`). |
| `icon` | `(@Composable () -> Unit)?` | `null` | Vertically centered `38.dp` leading app icon slot. |
| `durationMillis` | `Long` | `2800L` | Auto-dismiss duration in milliseconds; paused while pressed, keeping at least `800ms` after release. |
| `feedback` | `MochiFeedbackKind` | `MochiFeedbackKind.Subtle` | Semantic haptic and sound cue level on arrival (coalesced silently if an active touch haptic fired within the last `120ms`). |
| `onClick` | `(() -> Unit)?` | `null` | Invoked on tap before dismissing; `null` dismisses on tap without an extra action. |

`MochiNotificationDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `MaxWidth` | `400.dp` | Maximum banner width. |
| `HorizontalMargin` | `12.dp` | Horizontal margin from screen edges. |
| `TopMargin` | `8.dp` | Steady-state top margin below the status bar. |
| `CornerRadius` | `24.dp` | Continuous corner radius. |
| `IconSize` | `38.dp` | Standard leading app icon size. |

`MochiNotificationDefaults.colors(...)` parameters (returns `@Immutable data class MochiNotificationColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | `surfaceContainerHigh` (dark) / `surfaceContainerLowest` (light) | Solid-mode card background color. |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | Text color for `title` and `subtitle`. |
| `message` | `Color` | `onSurface` at `88%` alpha | Text color for `message`. |
| `time` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Text color for the trailing `time` label. |
| `glow` | `Color` | `Color.White` at `18%` alpha (dark) / `onSurface` at `8%` alpha (light) | Radial fingertip highlight color in solid mode. |

### `MochiToastHost`

`rememberMochiToastState()` takes no parameters and returns a remembered `MochiToastState`.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiToastState` | Required | Capsule toast state controller created via `rememberMochiToastState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer overlay container. |
| `colors` | `MochiToastColors` | `MochiToastDefaults.colors()` | Solid-mode capsule container, text, and press glow colors; adapts to `MochiGlassContent` tokens when `MochiTheme.materials.sheetGlass` is active and default colors are used. |

`MochiToastState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `show(...)` | `fun show(...)` | Shows a capsule toast or morphs the active capsule to new content in place. |
| `dismiss()` | `fun dismiss()` | Dismisses the active capsule toast. |

`MochiToastState.show(...)` parameters (stored as `@Immutable class MochiToastData` properties `title`, `subtitle`, `icon`, `durationMillis`, `onClick`, and `feedback`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Single-line primary label (`labelLarge` Semibold). |
| `subtitle` | `String?` | `null` | Single-line secondary label (`bodySmall`). |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | Concentric leading square icon slot, invoked with the resolved `tint` color. |
| `durationMillis` | `Long` | `2200` | Auto-dismiss duration in milliseconds; paused while pressed, keeping at least `800ms` after release. |
| `feedback` | `MochiFeedbackKind` | `MochiFeedbackKind.Subtle` | Semantic haptic and sound cue level on arrival (coalesced silently if an active touch haptic fired within the last `120ms`). |
| `onClick` | `(() -> Unit)?` | `null` | Invoked when the capsule is tapped before dismissing; `null` dismisses on tap without an extra action. |

`MochiToastDefaults` geometry constants:

| Name | Value | Description |
|---|---|---|
| `IslandWidth` | `120.dp` | Retained compact capsule reference width (expanded width is capped at `360.dp`). |
| `IslandHeight` | `36.dp` | Retained compact capsule reference height. |

`MochiToastDefaults.colors(...)` parameters (returns `@Immutable data class MochiToastColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | `MochiTheme.colorScheme.inverseSurface` | Solid-mode capsule background color. |
| `content` | `Color` | Contrast-checked `inverseOnSurface` against `container` | Primary label and icon tint color. |
| `secondary` | `Color` | `content` at `86%` alpha | Secondary subtitle text color. |
| `glow` | `Color` | `Color.White` at `22%` alpha | Radial fingertip highlight color in solid mode. |

## Motion, In-Place Replacement, and Gestures

- **Entry and exit**: Both `MochiToastHost` and `MochiNotificationHost` share an underdamped entry spring (`response = 0.57s`, `dampingRatio = 0.64`) emerging from the top window edge (`y = 0`) with horizontal expansion (`42%` to `100%`) and vertical squash-and-stretch (`182%` to `100%`), reaching full opacity over the first `30%` of progress. Exit retracts along the same trajectory over `280ms` and reverses from the current frame if `show(...)` is called mid-dismissal.
- **In-place replacement**: Calling `show(...)` while already visible updates the outer bounds in place while `MochiBlurText` and `MochiBlurCrossfade` transition text and icon slots.
- **Gestures**: Holding pauses the auto-dismiss timer, illuminates fingertip glow, and scales `MochiToastHost` to `1.04f` or `MochiNotificationHost` to `1.028f` (`MochiMotionTokens.PressDown` / `PressRelease`); dragging upward past threshold (`24.dp` on toast, `28.dp` on banner) or flinging faster than `600 px/s` dismisses along release velocity (`MochiMotionTokens.Settle`), while downward drag is restrained by a rubber band (`14.dp` on toast, `16.dp` on banner).

---

## Capsule HUD (MochiCapsuleHudHost)

`MochiCapsuleHudHost` renders an expandable frosted capsule anchored below the status bar inside a page `Box`, sampling a sibling `MochiBackdrop` (`LocalMochiBackdrop.current` by default):

- **Compact-to-expanded morphing**: Measures both the compact row (`22.dp` G2 corner radius: `leading`, `title`, `trailingText`) and the expanded card (`26.dp` G2 corner radius, up to `400.dp` wide: `leading`, `title`, `subtitle`, `trailingText`, plus `expandedContent`) in one layout pass, interpolating dimensions with `MochiMotionTokens.Present` / `Settle` while applying a `5.dp` midpoint sine blur and staggered opacity crossfade so compact and expanded text never overlap legibly. Tapping toggles expansion when `expandedContent != null` (`MochiSoundCue.Selection`) or dismisses immediately when `expandedContent == null` (`MochiSoundCue.Light`).
- **Auto-dismiss pause and swipe-up dismissal**: The auto-dismiss countdown (`3200ms` default) pauses automatically while pressed or while `state.expanded` is `true`, keeping at least `1200ms`–`1600ms` remaining once released or collapsed. Dragging upward past `26.dp` or flinging upward faster than `600 px/s` dismisses with initial velocity (`MochiMotionTokens.Settle`), blurring internal text out (`10.dp` exit blur) while the frosted backing remains opaque so text never collides visually with underlying page copy; downward pull is restrained by an `18.dp` rubber band.
- **Android 12+ frosted blur and fallback**: On Android 12+ (API 31+) with `MochiGraphics.blur` and a live `MochiBackdrop`, the capsule blurs the backdrop at `24.dp` (`MochiCapsuleHudDefaults.SurfaceBlurRadius`), tints with `colors.frostedContainerColor`, draws a `0.75.dp` `mochiBorder`, and casts `MochiTheme.shadows.floating`. Below Android 12 or without a backdrop, it falls back to `colors.solidContainerColor`.

### Usage

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCapsuleHudHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiCapsuleHudState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.icons.MochiLucideIcon

val backdrop = rememberMochiBackdrop()
val hudState = rememberMochiCapsuleHudState()

Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        MochiButton(
            onClick = {
                hudState.show(
                    title = "Headphones Connected",
                    subtitle = "Battery 92%",
                    trailingText = "ANC",
                    leading = { MochiLucideIcon("volume-2", size = 18.dp) },
                    expandedContent = {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MochiButton(
                                onClick = { hudState.dismiss() },
                                modifier = Modifier.weight(1f),
                                style = MochiButtonStyle.Tonal,
                                minHeight = 36.dp,
                            ) { Text("Transparency") }
                            MochiButton(
                                onClick = { hudState.dismiss() },
                                modifier = Modifier.weight(1f),
                                minHeight = 36.dp,
                            ) { Text("Noise Control") }
                        }
                    },
                )
            },
        ) {
            Text("Show Capsule HUD")
        }
    }

    MochiCapsuleHudHost(
        state = hudState,
        backdrop = backdrop,
    )
}
```

### State, Parameters, and Defaults

`rememberMochiCapsuleHudState()` takes no parameters and returns a remembered `MochiCapsuleHudState`.

`MochiCapsuleHudState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `current` | `MochiCapsuleHudData?` | Currently displayed capsule snapshot, or `null` when dismissed. |
| `expanded` | `Boolean` | Mutable flag indicating whether the capsule is expanded (active only when `expandedContent != null`). |
| `show(...)` | `fun show(...)` | Displays a new capsule HUD or updates the active capsule in place. |
| `toggleExpanded()` | `fun toggleExpanded()` | Toggles between compact and expanded states when `current?.expandedContent != null`. |
| `dismiss()` | `fun dismiss()` | Dismisses the active capsule and resets `expanded` to `false`. |

`MochiCapsuleHudState.show(...)` parameters (stored as `@Immutable class MochiCapsuleHudData` properties `title`, `subtitle`, `leading`, `trailingText`, `expandedContent`, and `durationMillis`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Primary title shown in both compact (`subhead` Semibold) and expanded (`body` Semibold) layouts. |
| `subtitle` | `String?` | `null` | Optional secondary line shown beneath `title` in the expanded layout (`footnote`). |
| `trailingText` | `String?` | `null` | Optional trailing status label shown in both compact and expanded layouts (`footnote`). |
| `expanded` | `Boolean` | `false` | Opens directly in the expanded layout when `true` and `expandedContent != null`. |
| `durationMillis` | `Long` | `3200L` | Auto-dismiss duration in milliseconds (paused while held or expanded). |
| `leading` | `(@Composable () -> Unit)?` | `null` | Optional leading icon or indicator slot, provided with `colors.contentColor`. |
| `expandedContent` | `(@Composable () -> Unit)?` | `null` | Optional bottom action or detail slot enabling compact-to-expanded morphing. |

`MochiCapsuleHudHost` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiCapsuleHudState` | Required | Capsule HUD state controller created via `rememberMochiCapsuleHudState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the full-size overlay host container. |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Sibling page backdrop blurred behind the capsule on Android 12+. |
| `applyStatusBarPadding` | `Boolean` | `true` | Applies `statusBarsPadding()` before `topMargin`. |
| `topMargin` | `Dp` | `MochiCapsuleHudDefaults.TopMargin` | Top margin below the status-bar safe inset (also caps upward entry/swipe travel). |
| `colors` | `MochiCapsuleHudColors` | `MochiCapsuleHudDefaults.colors()` | Frosted/solid container, foreground text, and border colors. |
| `presenceOverride` | `(() -> Float)?` | `null` | Optional external presence progress override (`0f..1f`) for deterministic frame testing. |
| `expandOverride` | `(() -> Float)?` | `null` | Optional external expansion progress override (`0f..1f`) for deterministic frame testing. |

`MochiCapsuleHudDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `SurfaceBlurRadius` | `24.dp` | Gaussian blur radius applied to the backdrop behind the capsule on Android 12+. |
| `CompactCornerRadius` | `22.dp` | G2 continuous corner radius in the compact pill state. |
| `ExpandedCornerRadius` | `26.dp` | G2 continuous corner radius in the expanded card state. |
| `TopMargin` | `10.dp` | Default top margin below the status bar. |

`MochiCapsuleHudDefaults.colors(...)` parameters (returns `@Immutable data class MochiCapsuleHudColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `frostedContainerColor` | `Color` | `surfaceContainerHigh` at `84%` alpha (dark) / `Color.White` at `84%` alpha (light) | Translucent capsule tint drawn over the Android 12+ frosted backdrop blur. |
| `solidContainerColor` | `Color` | `surfaceContainerHigh` (dark) / `surface` (light) | Opaque fallback container color used below Android 12 or without a live backdrop source. |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | Primary text and leading/expanded slot content color. |
| `secondaryColor` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Subtitle and `trailingText` foreground color. |
| `borderColor` | `Color` | `Color.White` at `16%` alpha (dark) / `outlineVariant` at `45%` alpha (light) | Stroke color of the `0.75.dp` G2 continuous capsule border. |
