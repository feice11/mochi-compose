# MochiSheet

In `ui.feice.mochi.basic`. An iOS-style modal bottom sheet supporting `Medium` (floating half-screen) and `Large` (full-height) detents. When sheet glass is configured in the theme (`MochiTheme.materials.sheetGlass`), the sheet renders liquid glass at the medium detent and crossfades smoothly to an opaque surface as it expands to full height.

- **`Medium` (floating)**: The top edge rests halfway up the window while the left, right, and bottom edges float `8.dp` inside the window bounds within a single continuous rounded (G2) outline.
- **`Large` (full-height)**: The top edge stops `12.dp` below the status bar or display cutout, and the left, right, and bottom edges extend flush to the window edges. An underlying root page carrying `Modifier.mochiSheetBackdrop(state)` reveals a black backdrop, scales down to `0.93×` from its top-center origin, shifts below the status bar, and peeks out as a rounded card above the sheet.
- **Dragging and snapping**: The entire sheet surface drags vertically with the finger. Pulling upward past the highest detent applies a rubber-band stretch (`48.dp` max pull); releasing snaps to the nearest detent by projected velocity (emitting a light haptic tick when switching between `Medium` and `Large`), while a fast downward fling hands its velocity directly to the dismiss animation.
- **Scrim tap and Back dismissal**: Tapping outside on the dimmed scrim (`MochiDefaults.scrim()`) dismisses the sheet. From the moment dismissal begins, touches pass straight through to the page behind without waiting for the exit animation to finish. Calling `state.show()` during dismissal or predictive back smoothly reverses from the current position and scale. When paired with an internal navigator, Back pops inner subpages first and dismisses the sheet only at the settled root page.

## Usage

### `MochiSheetHeader` and `MochiSheetContent`

Place `MochiSheetHeader` above `MochiSheetContent` inside `MochiSheet` for standard sheet layouts:

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

val sheet = rememberMochiSheetState() // Medium + Large by default
var autoJoin by remember { mutableStateOf(true) }

Box(Modifier.mochiSheetBackdrop(sheet)) {
    MochiButton(onClick = { sheet.show() }) {
        Text("Open Sheet")
    }
}

MochiSheet(
    state = sheet,
    onDismiss = { /* Called after the dismiss animation finishes and unmounts */ },
) {
    MochiSheetHeader(
        title = "Join Network",
        navigationIcon = {
            MochiBarIconButton(onClick = { sheet.hide() }) {
                MochiLucideIcon("x", contentDescription = "Close")
            }
        },
        actions = {
            MochiBarIconButton(
                onClick = {
                    save()
                    sheet.hide()
                },
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
            ) {
                MochiLucideIcon("check", contentDescription = "Confirm")
            }
        },
    )
    MochiSheetContent {
        MochiListSection {
            MochiListRow("Auto-Join", trailing = { MochiSwitch(autoJoin, { autoJoin = it }) })
        }
    }
}
```

- **Coordinated nested scrolling**: `MochiSheetContent` includes vertical scrolling—do not wrap another vertical scroll container inside or around it. When content overflows, dragging upward raises the sheet to its highest detent before scrolling the body; dragging downward once scrolled to the top moves the sheet itself and snaps or dismisses by velocity on release.
- **Unboxed layouts vs. grouped cards**: `MochiSheetContent` does not require wrapping everything in `MochiListSection`. Device pairing, single-permission prompts, quick confirmations, and focal status sheets read cleaner when icons, titles, concise copy, and primary buttons are arranged directly on the sheet canvas with generous spacing. When a sheet does present multi-row options or settings in grouped cards, `MochiSheet` provides `LocalMochiElevated = true` automatically so `MochiListDefaults.colors()` stays one tone step above the sheet surface (white in light mode, elevated grouped container in dark mode) without manually overriding `surfaceContainerHigh` or nesting cards inside cards.
- **Full-height only**: Pass `rememberMochiSheetState(detents = listOf(MochiSheetDetent.Large))`.

### Floating Header (`MochiSheetScaffold`)

Use `MochiSheetScaffold` when long body content should scroll underneath a pinned header:

```kotlin
MochiSheet(sheet) {
    MochiSheetScaffold(
        header = {
            MochiSheetHeader(
                title = "Color",
                navigationIcon = {
                    MochiBarIconButton(onClick = { sheet.hide() }) {
                        MochiLucideIcon("x", contentDescription = "Close")
                    }
                },
            )
        },
    ) {
        MochiListSection { /* Option rows */ }
        MochiListSection { /* Additional rows */ }
    }
}
```

- At scroll offset zero, spacing and concentric alignment match `MochiSheetHeader` + `MochiSheetContent`.
- Once content scrolls beneath the header, the header band applies the same scroll-edge effect as page top bars (`mochiScrollEdgeBlur` + `mochiScrollEdgeFade`): under the default frosted style, an even blur is covered by a translucent solid sheet fill (`surfaceContainer` in light mode, `surfaceContainerLow` in dark mode—including inside liquid-glass sheets) and ends in a hairline divider `8.dp` below the bottom of the header controls.
- Body content uses the dynamic concentric inset on the start, end, and bottom by default, or uses the start, end, and bottom values of `contentPadding` when supplied. Built-in scrolling coordinates with sheet dragging under the same nested-scroll rules; do not add another scroll container.

## Parameters

### `MochiSheet`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSheetState` | Required | Sheet state controller created via `rememberMochiSheetState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the sheet surface container inside the window overlay. |
| `onDismiss` | `() -> Unit` | `{}` | Invoked after the dismiss animation completes and the overlay unmounts. |
| `color` | `Color` | `MochiDefaults.sheetBackground()` | Sheet surface color (elevated grouped background, matching iOS elevated `systemGroupedBackground`). |
| `grabber` | `Boolean` | `true` | Draws a centered `36.dp × 5.dp` drag indicator `6.dp` below the top edge without consuming layout height. |
| `hideNavigationBar` | `Boolean` | `true` | Hides system navigation-bar icons and the gesture pill while floating when `Medium` is in `detents`; independent of the transparent navigation-bar background policy. |
| `navigator` | `MochiNavigator?` | `null` | Navigator instance shared with an internal `MochiNavHost`; inner subpages and active exit transitions handle Back first. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Sheet content (typically `MochiSheetHeader` + `MochiSheetContent`, `MochiSheetScaffold`, or `MochiNavHost`). |

### `MochiSheetDetent`, `rememberMochiSheetState`, `MochiSheetState`, and Backdrop Modifier

`MochiSheetDetent` values:

| Name | Value | Description |
|---|---|---|
| `Medium` | Half-screen floating | Top edge rests at `50%` window height; left, right, and bottom edges float `8.dp` inside the window bounds with top corner radii capped at `48.dp`. |
| `Large` | Full-height | Top edge stops `12.dp` below the status bar or display cutout; left, right, and bottom edges extend flush to the window bounds while `mochiSheetBackdrop` scales the underlying page back. |

`rememberMochiSheetState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `detents` | `List<MochiSheetDetent>` | `listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)` | Allowed resting height detents (falls back to `listOf(MochiSheetDetent.Large)` if empty). |
| `initial` | `MochiSheetDetent` | `detents.first()` | Target detent when opening the sheet. |

`MochiSheetState` members and companion modifier:

| Name | Type / Signature | Description |
|---|---|---|
| `isVisible` | `Boolean` | Whether the sheet is currently requested to be visible (becomes `false` as soon as `hide()` starts closing). |
| `show()` | `fun show()` | Opens the sheet, smoothly reversing in place if called mid-dismissal or mid-back gesture. |
| `hide()` | `fun hide()` | Dismisses the sheet. |
| `Modifier.mochiSheetBackdrop(state)` | `(MochiSheetState) -> Modifier` | Applied to the root page behind the sheet to scale, shift, and round it into a stacked card as the sheet approaches `Large`. |

### `MochiSheetHeader`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Single-line title centered across the full sheet width (`MochiTheme.textStyles.navTitle`, ellipsized on overflow). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the header layout container. |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | Leading `44.dp` bar control slot (outer glass button shadow is suppressed automatically). |
| `actions` | `(@Composable () -> Unit)?` | `null` | Trailing `44.dp` bar action slot (outer glass button shadow is suppressed automatically). |

### `MochiSheetContent`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the scrollable body column. |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Vertical arrangement and spacing between child items. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Scrollable body content with stable four-sided concentric insets aligned to header controls without reflow during detent drags. |

### `MochiSheetScaffold`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | Required | Header pinned above the scrolling content (typically `MochiSheetHeader`). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer scaffold container. |
| `scrollState` | `ScrollState` | `rememberScrollState()` | Scroll state for the vertical body column. |
| `contentPadding` | `PaddingValues?` | `null` | Custom start, end, and bottom padding override; `null` uses the dynamic concentric inset. |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Vertical arrangement and spacing between child items. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Body content that scrolls underneath the header. |

## Multi-Page Navigation Inside a Sheet

Create a dedicated `MochiNavigator` for the sheet and pass it to both `MochiSheet` and the internal `MochiNavHost`:

```kotlin
val nav = rememberMochiNavigator("network")

MochiSheet(sheet, navigator = nav) {
    MochiNavHost(
        navigator = nav,
        // Leave corners as null to inherit the sheet's active transition corners
        spec = MochiNavDefaults.spec(pushBackdrop = MochiDefaults.sheetBackground()),
    ) { route ->
        Column(Modifier.fillMaxSize()) {
            when (route) {
                "network" -> {
                    MochiSheetHeader(
                        title = "Join Network",
                        navigationIcon = {
                            MochiBarIconButton(
                                onClick = { sheet.hide() },
                                navId = "sheet.leading",
                                contentKey = "close",
                            ) { MochiLucideIcon("x", contentDescription = "Close") }
                        },
                        actions = {
                            MochiBarButton(
                                text = "Next",
                                onClick = { nav.push("advanced") },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* Root page content */ }
                }
                "advanced" -> {
                    MochiSheetHeader(
                        title = "Advanced",
                        navigationIcon = {
                            MochiBackButton(onClick = { nav.pop() })
                        },
                        actions = {
                            MochiBarButton(
                                text = "Done",
                                onClick = { nav.pop() },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* Subpage content */ }
                }
            }
        }
    }
}
```

- **Back order and shared toolbar**: Sharing the dedicated `MochiNavigator` between `MochiSheet` and `MochiNavHost` routes Back and predictive back gestures to internal pages first. While the last subpage is still animating out (`navigator.isTransitioning`), repeated Back events are absorbed so the sheet never closes prematurely; Back dismisses the sheet only after settling on the root route. Header controls with stable `navId` and `contentKey` values (`MochiBackButton` participates automatically) stay in the header and morph in place across push transitions.
- **Inherited transition corners**: Leave `corners = null` on the internal `MochiNavHost` (do not pass `MochiScreenCorners.None`, which explicitly disables transition corner clipping). Corner radii are read lazily during drawing without per-frame recomposition:
  - While floating (`Medium` or mid-drag), push transitions clip all four corners, placing both bottom corners on the sheet's current visible bottom edge.
  - Once settled at `Large` with bottom fill active (including upward rubber-band overpull and spring return), push transitions round only the top two corners and keep both bottom corners square (`0px`) so transitions never cut gaps in the navigation bar area.
  - At rest, clipping is owned solely by the outer sheet surface without an extra static clip layer.
- **No under-page dimming and separated surface height**: Push transitions inside a sheet neither dim the outgoing lower page nor cast an edge shadow on the incoming page, separating pages cleanly with the continuous rounded outline alone. Transition layers resize with the sheet's full visible height (including the bottom navigation bar area at `Large`), while page containers extend full-bleed to the window bottom (minus keyboard overlap) and `MochiSheetContent` / `MochiSheetScaffold` apply the bottom navigation-bar safe inset inside their scroll content so items glide transparently behind the gesture pill and rest above it at the end. Do not add extra bottom safe-area padding outside the internal `MochiNavHost`.

## Concentric Geometry, System Bars, and Keyboard

### Corner Formula and Bottom Fill

- **Floating inset and top corners**: At `Medium`, the left, right, and bottom edges float `8.dp` from the window edges (closing linearly to `0.dp` with `largeness`, matching `mediumSheetInset` in iOS 26 `_UISheetPresentationMetrics`). Each top corner radius follows:
  `min(48.dp, max(physicalRadius, 32.dp) - floatingGap)`
  The `48.dp` cap is a fixed maximum derived from a `58.dp` physical-corner reference display (`58.dp - 10.dp`); displays with smaller physical radii keep their unreduced value without subtracting `10.dp`, and displays reporting zero physical radius fall back to `32.dp`.
- **Bottom corners and full-height bottom fill**: While floating or dragging downward, bottom corners follow `max(physicalRadius, 32.dp) - floatingGap` to stay concentric with physical screen corners. When the animation to `Large` settles (or a drag starts from a settled `Large` detent), bottom fill engages: bottom corners drop to `0px` and remain square across upward overpull and spring return so a single continuous surface reaches the window bottom without seams or system elevation shadows (`shadowElevation = 0f`). Dragging downward away from `Large`, closing, or starting predictive back clears bottom fill immediately.
- **Backdrop interpolation (`mochiSheetBackdrop`)**: Preserves the complete underlying page without cropping its lower half. At the start of expansion from `Medium`, corner outlines match circular physical screen arcs; both corner radii and continuous-curvature Bezier control points interpolate continuously with `largeness`, converging at `Large` to the sheet's top-left and top-right continuous corner radii on both top and bottom (divided by the `0.93×` scale factor), and reset cleanly upon returning to `Medium`.
- **Fixed content measurement and first-frame settle**: The outer sheet shell measures at constant full window width (closing the `8.dp` side gaps via hardware `graphicsLayer` clipping) and body content is measured at the highest detent's fixed height, changing only the outer surface viewport height across vertical drag frames without remeasuring or reflowing text and cards. On initial open, the spring animation waits for the first overlay frame to compose, lay out, and draw (`awaitFrameSettle`) so opening frames never stutter.

### Header and Content Concentric Insets

- `MochiSheetHeader` positions `44.dp` (`MochiButtonDefaults.BarItemSize`) leading and trailing controls at equal top, start, and end insets of `max(12.dp, sheetTopRadius - 22.dp)` so circular buttons sit concentrically inside the sheet's top corners, updating button placement in the layout placement phase without remeasuring as the sheet drags between `Medium` and `Large`. Controls and the centered title share a horizontal centerline with zero bottom padding on the header itself. The grabber is drawn `6.dp` below the top edge independently of header layout.
- `MochiSheetContent` locks its top and bottom insets to the stable full-height concentric inset `max(12.dp, fullSheetTopRadius - 22.dp)` and its horizontal inset to `max(fullInset, 20.dp)` when `Medium` is in `detents` (`12.dp + 8.dp` floating gap), keeping body width, measurement, and placement invariant across `Medium <-> Large` drags with zero text reflow while staying aligned with the outer edge of header buttons.

### System Navigation Bar and Predictive Back

- **Transparent window navigation bar**: While any `MochiSheet` is composed, the enclosing `DialogWindowProvider` or Activity window's navigation-bar background and divider (Android 9+) are set to transparent and `isNavigationBarContrastEnforced` (Android 10+) is disabled so full-height sheet surfaces and scrollable content extend edge-to-edge behind navigation icons without an opaque bottom bar. This policy is independent of `hideNavigationBar` (`false` retains the transparent bar); multiple sheets share the window override via reference counting and restore the window's original settings when the last sheet unmounts.
- **Light status-bar icons over the black backdrop**: Whenever `MochiSheet` expands past `Medium` (`largeness > 0.002f`) and reveals the black backdrop behind `Modifier.mochiSheetBackdrop`, it automatically forces light (white) status-bar icons so status indicators remain legible against the dark backdrop, restoring the theme's status-bar icon tone upon returning to `Medium` or closing.
- **Hiding the navigation bar while floating**: When `hideNavigationBar = true` and `Medium` is in `detents`, the system navigation bar (gesture pill) hides once settled below `Large` (swiping up from the bottom edge reveals it transiently), and reappears at `Large` or upon closing; `Large`-only sheets keep it visible throughout. `MochiSheetContent` and `MochiSheetScaffold` reserve `WindowInsets.navigationBarsIgnoringVisibility` inside their scrollable content (while the outer sheet reserves horizontal `displayCutout` insets in landscape), letting content scroll transparently behind the bar without layout jumps when bar visibility changes.
- **Predictive back**: Swiping system Back from the left edge at the root shrinks the sheet toward its visible bottom-center (down to `90%` scale); releasing dismisses, and canceling springs back. Swiping Back from the right edge (`BackEventCompat.EDGE_RIGHT`) skips the live shrink preview and dismisses cleanly when the gesture commits.

### Keyboard Tracking

When a text field inside the sheet opens the software keyboard, the sheet tracks `WindowInsets.ime` frame by frame in two stages:

1. **Whole-sheet lift**: While below `Large`, the sheet translates upward (`keyboardLift`) to ride above the keyboard up to `largeTop`, adjusting placement offset alone without mutating `state.top`, detent snapping, or `mochiSheetBackdrop` progress.
2. **Content viewport reduction**: Any keyboard overlap remaining once lifted to `largeTop` reduces the full-bleed measured content height of both `MochiSheet` and internal `MochiNavHost` pages, while the bottom navigation-bar padding inside `MochiSheetContent` and `MochiSheetScaffold` collapses proportionally to `0` so bottom padding never double-stacks, scrolling focused fields above the keyboard in lockstep while the outer sheet surface stays anchored to the window bottom.

Dismissing the sheet while the keyboard is open clears focus first (`clearFocus(force = true)`) so the keyboard and sheet animate down together.

## Liquid Glass

When sheet glass is active in the theme (`MochiTheme.materials.sheetGlass`, resolving `sheet ?: bar`), the sheet background follows iOS 26 UIKit `SheetLayoutInfo`:

- **Floating glass to full-height opaque crossfade**: Below `Large`, the sheet renders regular liquid glass (`_UIViewGlass` `"sheet"`) sampling the undimmed window backdrop (`LocalGlassSources.current.overlay`), while the scrim dims only the area outside the sheet so glass whitening never turns pre-dimmed content gray. Sheet glass locks its tone to the active theme (`adaptive = false`), ignoring backdrop luminance. As the sheet expands toward `Large`, the opaque `color` overlay computes `(largeness * 1.85f).coerceIn(0f, 1f)`, reaching full opacity (`1f`) at `largeness ≈ 0.54` so full-screen glass shader evaluation is skipped entirely across the upper half of expansion.
- **Automatic background transparency inside sheets**: Reading `MochiDefaults.sheetBackground()` or `MochiDefaults.groupedBackground()` inside `MochiSheet { ... }` returns `Color.Transparent`, and `MochiDefaults.groupedContainer()` returns a translucent card fill (`55%` alpha in light mode, `45%` in dark mode) so grouped cards let the sheet's glass show through without per-page glass conditionals. Call these functions **inside** the `MochiSheet` content lambda; calling them outside returns their standard opaque colors.
- **Inner navigation on glass**: At medium height inside a glass sheet, page backgrounds are transparent and the outgoing lower page fades out proportionally (`1 - cover * (1 - opaque)`) as an incoming pushed page covers it so translucent pages never overlap; once `opaque` reaches `1f` (`largeness >= 0.54`), transitions behave identically to an opaque sheet.

---

## Frosted Blur Sheet (MochiBlurSheet)

Use `MochiBlurSheet` when you want an in-hierarchy, `LazyColumn`-backed two-detent (`Half = 0.54f`, `Expanded = 0.92f`) drawer layered directly over a sibling `MochiBackdrop` rather than a window-level modal overlay:

- **Choose `MochiSheet`** for modal flows requiring window-level `InWindowOverlay` isolation, physical-screen concentric floating corners, `mochiSheetBackdrop` root-page card scaling, two-stage software keyboard tracking, or internal multi-page `MochiNavHost` navigation.
- **Choose `MochiBlurSheet`** for inline drawers (such as playback queues, filter trays, or inspector lists) hosted inside a `Box` beside a `Modifier.mochiBackdropSource(backdrop)` page. On Android 12+ (API 31+), the full-screen backdrop frosted veil (`maxBackdropBlur = 20.dp`) scales in opacity with sheet height (`0f..0.48f` from hidden to `Half`, `0.48f..1f` from `Half` to `Expanded`), while the pinned header's progressive edge blur (`maxHeaderBlur = 24.dp`) and `30.dp` smooth gradient tail respond jointly to `LazyColumn` scroll depth (over the first `56.dp` of scroll) and sheet expansion. Below Android 12 (or without a live backdrop), the backdrop veil falls back to `colors.fallbackScrimColor`.
- **Nested scroll and Back stepping**: Pushing upward expands the sheet to `Expanded` before scrolling the `LazyColumn`, and pulling downward once the list reaches item `0` drags the sheet down (emitting `MochiSoundCue.Snap` when changing detents). System Back steps from `Expanded` down to `Half` first, and hides the sheet from `Half`. Inside `MochiBlurSheet`, `LocalMochiElevated = true` is provided automatically.

### Usage

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBlurSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBlurSheetState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

val backdrop = rememberMochiBackdrop()
val blurSheetState = rememberMochiBlurSheetState()
val listState = rememberLazyListState()

Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        MochiButton(onClick = { blurSheetState.showHalf() }) {
            Text("Open Queue")
        }
    }

    MochiBlurSheet(
        state = blurSheetState,
        listState = listState,
        backdrop = backdrop,
        header = { _, _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Up Next", style = MochiTheme.textStyles.navTitle)
                    Text(
                        "24 tracks",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MochiButton(
                    onClick = { blurSheetState.hide() },
                    style = MochiButtonStyle.Tonal,
                    minHeight = 36.dp,
                ) {
                    Text("Close")
                }
            }
        },
    ) {
        items(24, key = { it }) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(MochiRoundedRectangle(18.dp))
                    .background(MochiTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Track ${index + 1}", style = MochiTheme.textStyles.body)
            }
        }
    }
}
```

### State, Parameters, and Defaults

`MochiBlurSheetDetent` values:

| Name | Value | Description |
|---|---|---|
| `Hidden` | `0f` | Dismissed and unmounted once the settle animation completes. |
| `Half` | `0.54f` | Resting half-height detent (`MochiBlurSheetDefaults.HalfFraction`). |
| `Expanded` | `0.92f` | Resting expanded detent (`MochiBlurSheetDefaults.ExpandedFraction`). |

`rememberMochiBlurSheetState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `initialDetent` | `MochiBlurSheetDetent` | `MochiBlurSheetDetent.Hidden` | Initial resting detent when the state is created. |

`MochiBlurSheetState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `targetDetent` | `MochiBlurSheetDetent` | Current target resting detent (`Hidden`, `Half`, or `Expanded`). |
| `isVisible` | `Boolean` | Returns `true` whenever `targetDetent != MochiBlurSheetDetent.Hidden`. |
| `moveTo(detent)` | `fun moveTo(detent: MochiBlurSheetDetent)` | Animates the sheet to `detent`. |
| `showHalf()` | `fun showHalf()` | Shortcut for `moveTo(MochiBlurSheetDetent.Half)`. |
| `expand()` | `fun expand()` | Shortcut for `moveTo(MochiBlurSheetDetent.Expanded)`. |
| `hide()` | `fun hide()` | Shortcut for `moveTo(MochiBlurSheetDetent.Hidden)`. |

`MochiBlurSheet` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiBlurSheetState` | Required | Blur sheet state controller created via `rememberMochiBlurSheetState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the full-size overlay host container. |
| `enabled` | `Boolean` | `true` | Enables backdrop-tap dismissal, header/nested-scroll sheet dragging, and Back handling. |
| `listState` | `LazyListState` | `rememberLazyListState()` | Scroll state of the internal `LazyColumn`. |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Sibling page backdrop blurred behind the sheet on Android 12+. |
| `maxHeaderBlur` | `Dp` | `MochiBlurSheetDefaults.MaxHeaderBlurSigma` | Maximum progressive Gaussian blur sigma applied beneath the pinned header as list content scrolls under it. |
| `maxBackdropBlur` | `Dp` | `MochiBlurSheetDefaults.MaxBackdropBlurRadius` | Gaussian blur radius applied to the underlying page backdrop on Android 12+. |
| `colors` | `MochiBlurSheetColors` | `MochiBlurSheetDefaults.colors()` | Sheet container, header tint, drag handle, and backdrop scrim colors. |
| `heightFractionOverride` | `(() -> Float)?` | `null` | Optional external height fraction override (`0f..1f`) for deterministic frame testing. |
| `header` | `(@Composable (expandFraction: Float, scrollFraction: Float) -> Unit)?` | `null` | Optional header slot pinned below the `36.dp × 4.dp` drag handle, receiving quantized `expandFraction` (`0f..1f` between `Half` and `Expanded`) and `scrollFraction` (`0f..1f` over `56.dp` of list scroll). |
| `content` | `LazyListScope.() -> Unit` | Required | `LazyColumn` body content builder. |

`MochiBlurSheetDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `MaxHeaderBlurSigma` | `24.dp` | Maximum Gaussian sigma for the progressive header edge blur. |
| `MaxBackdropBlurRadius` | `20.dp` | Gaussian blur radius for the page backdrop veil. |
| `TopCornerRadius` | `28.dp` | Top-start and top-end G2 continuous corner radius (`0.dp` on bottom corners). |
| `HalfFraction` | `0.54f` | Container height fraction at `MochiBlurSheetDetent.Half`. |
| `ExpandedFraction` | `0.92f` | Container height fraction at `MochiBlurSheetDetent.Expanded`. |

`MochiBlurSheetDefaults.colors(...)` parameters (returns `@Immutable data class MochiBlurSheetColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `sheetContainerColor` | `Color` | `MochiDefaults.sheetBackground()` | Sheet surface color token. |
| `headerTintColor` | `Color` | `sheetBackground` at `90%` alpha (dark) / `lerp(sheetBackground, Color.White, 0.72f)` at `90%` alpha (light) | Translucent header backing tint that fades in with `scrollFraction` and extends into a `30.dp` smooth gradient tail. |
| `handleColor` | `Color` | `onSurfaceVariant` at `36%` alpha | Fill color of the centered `36.dp × 4.dp` top drag handle capsule. |
| `frostedScrimColor` | `Color` | `scrim` at `48%` alpha (dark) / `Color.White` at `28%` alpha (light) | Backdrop veil tint when Android 12+ frosted backdrop blur is active. |
| `fallbackScrimColor` | `Color` | `scrim` at `68%` alpha (dark) / `44%` alpha (light) | Backdrop dimming scrim used below Android 12 or without a live backdrop source. |
