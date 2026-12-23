# MochiSheet

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/sheet.md)

A sheet rises from the bottom of the screen for editing, choosing or completing a short task without leaving the page.

## Quick example

<!-- snippet: sheet -->
```kotlin
val sheet = rememberMochiSheetState()

MochiButton(onClick = { sheet.show() }) {
    Text("Open sheet")
}
MochiSheet(state = sheet) {
    MochiSheetHeader(title = "Sheet title")
    MochiSheetContent {
        Text("Sheet content")
    }
}
```

## Overview

`ui.feice.mochi.basic.MochiSheet` presents supplementary tasks, pickers, or multi-step sub-flows in a draggable modal bottom sheet with `Medium` (floating half-screen) and `Large` (full-height) detents. When sheet glass is configured in the theme (`MochiTheme.materials.sheetGlass`), the sheet renders liquid glass at the medium detent and crossfades to an opaque surface as it expands to full height.

The sheet excludes system bars, cutouts and mandatory gesture areas on both sides. It uses all remaining width below `600.dp`. At `600.dp` or more, it centers the sheet with at least `16.dp` on each side and caps its width at `640.dp`. Both detents use this width. The scrim and outside-tap target still cover the entire window.

- `Medium` rests halfway up the window. The floating surface adds an `8.dp` inset on both sides and at the bottom, with continuous (G2) corners.
- `Large` stops `12.dp` below the status bar or top display cutout and extends to the window bottom. On Android, an underlying root page carrying `Modifier.mochiSheetBackdrop(state)` reveals a black backdrop, scales down to `0.93×` from its top-center origin, shifts below the status bar, and peeks out as a rounded card above the sheet; on desktop, backdrop shrinking and the black frame are disabled by default (`MochiSheetDefaults.ShrinkBackdrop = false`), leaving only the dimmed scrim.
- **Dragging and snapping**: The entire sheet surface drags vertically with the finger. Pulling upward past the highest detent applies a rubber-band stretch (`48.dp` max pull); releasing snaps to the nearest detent by projected velocity (emitting a light haptic tick when switching between `Medium` and `Large`), while a fast downward fling hands its velocity directly to the dismiss animation.
- **Scrim tap and Back dismissal**: Tapping outside on the dimmed scrim (`MochiDefaults.scrim()`) dismisses the sheet. From the moment dismissal begins, touches pass straight through to the page behind without waiting for the exit animation to finish. Calling `state.show()` during dismissal or predictive back reverses from the current position and scale. When paired with an internal navigator, Back pops inner subpages first and dismisses the sheet only at the settled root page.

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

- **Coordinated nested scrolling**: `MochiSheetContent` includes vertical scrolling; do not wrap another vertical scroll container inside or around it. In a bottom sheet with overflowing content, dragging upward raises the sheet to its highest detent before scrolling the body; dragging downward once scrolled to the top moves the sheet itself and snaps or dismisses by velocity on release.
- **Unboxed layouts vs. grouped cards**: `MochiSheetContent` does not require wrapping everything in `MochiListSection`. For device pairing, single-permission prompts, quick confirmations, and status sheets, center the icon, title, short copy, and primary button directly on the sheet, separated by spacing instead of cards. When a sheet does present multi-row options or settings in grouped cards, `MochiSheet` provides `LocalMochiElevated = true` automatically so `MochiListDefaults.colors()` stays one tone step above the sheet surface (white in light mode, elevated grouped container in dark mode) without manually overriding `surfaceContainerHigh` or nesting cards inside cards.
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
- Once content scrolls beneath the header, the header band applies the same scroll-edge effect as page top bars (`mochiScrollEdgeBlur` + `mochiScrollEdgeFade`): under the default frosted style, an even blur is covered by a translucent solid sheet fill (`surfaceContainer` in light mode, `surfaceContainerLow` in dark mode; liquid-glass sheets get the same fill) and ends in a hairline divider `8.dp` below the bottom of the header controls.
- Body content uses the dynamic concentric inset on the start, end, and bottom by default, or uses the start, end, and bottom values of `contentPadding` when supplied. Built-in scrolling coordinates with sheet dragging under the same nested-scroll rules; do not add another scroll container.

### Long lists (`MochiLazySheetScaffold`)

Place `MochiLazySheetScaffold` directly inside `MochiSheet`. It shares the pinned header and scroll edge effects of `MochiSheetScaffold`. Its `LazyColumn` composes items near the viewport. Avoid wrapping it in `MochiSheetContent` or `verticalScroll`.

This example uses the basic imports above and a `List<String>` called `networks` with unique names. Each row in `mochiListSection` has its own key and the rows form one card. Keep `listState` outside the sheet to retain the scroll position when the sheet closes and reopens.

```kotlin
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.rememberSaveableMochiSheetState
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows

val sheet = rememberSaveableMochiSheetState()
val listState = rememberLazyListState()
var selected by rememberSaveable { mutableStateOf(networks.firstOrNull()) }

MochiButton(onClick = { sheet.show() }) { Text(selected ?: "Choose a network") }
MochiSheet(sheet) {
    MochiLazySheetScaffold(
        header = { MochiSheetHeader("Choose a network") },
        listState = listState,
    ) {
        mochiListSection(key = "networks") {
            rows(networks, key = { it }) { name ->
                MochiListRow(name, checked = name == selected, onClick = { selected = name })
            }
        }
    }
}
```

An upward drag expands the sheet to its highest detent before scrolling the list. A downward drag moves the sheet once the list reaches the top. `rememberSaveableMochiSheetState` restores the detent and `rememberLazyListState` restores the list position. The sheet handles navigation bar and keyboard insets.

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
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Sheet content (typically `MochiSheetHeader` + `MochiSheetContent`, `MochiSheetScaffold`, `MochiLazySheetScaffold`, or `MochiNavHost`). |

### `rememberMochiSheetState`, `MochiSheetState`, and Backdrop Modifier

Use `rememberSaveableMochiSheetState(detents, initial)` to reopen a visible sheet at its target detent after recreation. It takes the same arguments as `rememberMochiSheetState`. Save the selection and form fields separately. Drag coordinates are discarded.

`rememberMochiSheetState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `detents` | `List<MochiSheetDetent>` | `listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)` | The state copies the list on first composition. An empty list allows only `Large`. |
| `initial` | `MochiSheetDetent` | `detents.firstOrNull() ?: MochiSheetDetent.Large` | Target when opening the sheet. If this detent is unavailable, the sheet opens at the first allowed detent. |

`MochiSheetState` members and companion modifier:

| Name | Type / Signature | Description |
|---|---|---|
| `isVisible` | `Boolean` | Whether the sheet is currently requested to be visible (becomes `false` as soon as `hide()` starts closing). |
| `show()` | `fun show()` | Opens the sheet, reversing in place if called mid-dismissal or mid-back gesture. |
| `hide()` | `fun hide()` | Dismisses the sheet. |
| `Modifier.mochiSheetBackdrop(state, shrink = MochiSheetDefaults.ShrinkBackdrop)` | `(MochiSheetState, Boolean) -> Modifier` | Applied to the root page behind the sheet. `shrink` defaults to `MochiSheetDefaults.ShrinkBackdrop` (`true` on Android, `false` on desktop); when enabled, scales, shifts, and rounds the page into a stacked card as the sheet approaches `Large`; when disabled, keeps the page unscaled without black outer borders. Pass `shrink` explicitly to override the platform default. |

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
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Scrollable body content with stable concentric four-sided insets aligned to header controls. |

### `MochiSheetScaffold`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | Required | Header pinned above the scrolling content (typically `MochiSheetHeader`). |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer scaffold container. |
| `scrollState` | `ScrollState` | `rememberScrollState()` | Scroll state for the vertical body column. |
| `contentPadding` | `PaddingValues?` | `null` | Aligns with header controls by default; overrides start, end, and bottom padding (header height sets the top inset, and sheets supporting `Medium` add `8.dp` to each custom side inset). |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Vertical arrangement and spacing between child items. |
| `content` | `@Composable ColumnScope.() -> Unit` | Required | Body content that scrolls underneath the header. |

### `MochiLazySheetScaffold`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | Required | Pinned header, typically `MochiSheetHeader`. |
| `modifier` | `Modifier` | `Modifier` | Applies to the whole scaffold. |
| `listState` | `LazyListState` | `rememberLazyListState()` | Tracks and controls the list position. |
| `contentPadding` | `PaddingValues?` | `null` | Aligns with header controls by default. Overrides start, end and bottom padding. Header height sets the top inset. Sheets supporting `Medium` add `8.dp` to each custom side inset. |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | Spacing between items. Rows in the same `mochiListSection` stay joined. |
| `content` | `LazyListScope.() -> Unit` | Required | Define rows with `item`, `items` or `mochiListSection`. |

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

- **Back order and shared toolbar**: Sharing the dedicated `MochiNavigator` between `MochiSheet` and `MochiNavHost` routes Back and predictive back gestures to internal pages first. While the last subpage is still animating out (`navigator.isTransitioning`), repeated Back events are absorbed and do not close the sheet; Back dismisses the sheet only after settling on the root route. Header controls with stable `navId` and `contentKey` values (`MochiBackButton` participates automatically) stay in the header and morph in place across push transitions.
- **Inherited transition corners**: Leave `corners = null` on the internal `MochiNavHost` (do not pass `MochiScreenCorners.None`, which explicitly disables transition corner clipping). Corner radii are read lazily during drawing without per-frame recomposition:
  - While floating (`Medium` or mid-drag), push transitions clip all four corners, placing both bottom corners on the sheet's current visible bottom edge.
  - Once settled at `Large` with bottom fill active (including upward rubber-band overpull and spring return), push transitions round only the top two corners and keep both bottom corners square (`0px`) so transitions do not cut notches into the navigation bar area.
  - At rest, clipping is owned solely by the outer sheet surface without an extra static clip layer.
- **No under-page dimming and separated surface height**: Push transitions inside a sheet do not dim the outgoing lower page or cast an edge shadow on the incoming page; only the continuous rounded outline separates them. Transition layers resize with the sheet's full visible height (including the bottom navigation bar area at `Large`), while page containers extend full-bleed to the window bottom (minus keyboard overlap) and `MochiSheetContent`, `MochiSheetScaffold` and `MochiLazySheetScaffold` apply the bottom navigation-bar safe inset inside their scroll content so items scroll behind the gesture pill and stop above it at the end. Do not add extra bottom safe-area padding outside the internal `MochiNavHost`.

## Concentric Geometry, System Bars, and Keyboard

### Corner Formula and Bottom Fill

- **Floating inset and top corners**: At `Medium`, the left, right, and bottom edges float `8.dp` from the window edges (closing linearly to `0.dp` with `largeness`, matching `mediumSheetInset` in iOS 26 `_UISheetPresentationMetrics`). Each top corner radius follows:
  `min(48.dp, max(physicalRadius, 32.dp) - floatingGap)`
  The `48.dp` cap is a fixed maximum derived from a `58.dp` physical-corner reference display (`58.dp - 10.dp`); displays with smaller physical radii keep their unreduced value without subtracting `10.dp`, and displays reporting zero physical radius fall back to `32.dp`.
- **Bottom corners and full-height bottom fill**: While floating or dragging downward, bottom corners follow `max(physicalRadius, 32.dp) - floatingGap` to stay concentric with physical screen corners. When the animation to `Large` settles (or a drag starts from a settled `Large` detent), bottom fill engages: bottom corners drop to `0px` and remain square across upward overpull and spring return so a single surface reaches the window bottom. Dragging downward away from `Large`, closing, or starting predictive back clears bottom fill immediately. The sheet surface never uses a system elevation shadow (`shadowElevation = 0f`).
- **Backdrop interpolation (`mochiSheetBackdrop`)**: When `shrink = true` (the Android default), preserves the complete underlying page without cropping its lower half; at the start of expansion from `Medium`, corner outlines match circular physical screen arcs, and both corner radii and continuous-curvature Bezier control points interpolate continuously with `largeness`, converging at `Large` to the sheet's top-left and top-right continuous corner radii on both top and bottom (divided by the `0.93×` scale factor) before resetting upon returning to `Medium`. When `shrink = false` (the desktop default), no scaling layer or outer black backdrop is attached, and only the sheet overlay's dimmed scrim covers the window.
- **Fixed content measurement and first-frame settle**. The sheet measures its body at the highest detent. Dragging changes the visible area and floating insets by clipping the surface without reflowing text. On first open, the spring waits for the overlay to compose, lay out and draw its first frame (`awaitFrameSettle`).

### Header and Content Concentric Insets

- In centered sheets, `MochiSheetHeader` and `MochiTitleBar` place a `44.dp` round control `10.dp` from both edges. Its center coincides with the center of the `32.dp` corner. The standard title bar is `64.dp` tall. The centered frame already clears the system bars. Compact content starts `76.dp` below the panel top, including a `12.dp` gap below the title bar, regardless of the window status bar height.
- In bottom sheets, `MochiSheetHeader` positions `44.dp` (`MochiButtonDefaults.BarItemSize`) leading and trailing controls at equal top, start, and end insets of `max(12.dp, sheetTopRadius - 22.dp)` so circular buttons sit concentrically inside the sheet's top corners. Controls and the centered title share a horizontal centerline with zero bottom padding on the header itself. The grabber is drawn `6.dp` below the top edge independently of header layout.
- `MochiSheetContent` calculates body insets from the stable corner radius, with a minimum of `10.dp` for centered sheets and `12.dp` for bottom sheets. With the `Medium` detent, horizontal insets are at least `20.dp` to keep body width stable during a drag.

### System Navigation Bar and Predictive Back

- **Transparent window navigation bar**: While any `MochiSheet` is composed, the enclosing `DialogWindowProvider` or Activity window's navigation-bar background and divider (Android 9+) are set to transparent and `isNavigationBarContrastEnforced` (Android 10+) is disabled so full-height sheet surfaces and scrollable content extend edge-to-edge behind navigation icons without an opaque bottom bar. This policy is independent of `hideNavigationBar` (`false` retains the transparent bar); multiple sheets share the window override via reference counting and restore the window's original settings when the last sheet unmounts.
- **Hiding the navigation bar while floating**: When `hideNavigationBar = true` and `Medium` is in `detents`, the system navigation bar (gesture pill) hides once settled below `Large` (swiping up from the bottom edge reveals it transiently), and reappears at `Large` or upon closing; `Large`-only sheets keep it visible throughout. `MochiSheetContent`, `MochiSheetScaffold` and `MochiLazySheetScaffold` reserve `WindowInsets.navigationBarsIgnoringVisibility` inside their scrollable content, so content scrolls behind the bar and does not jump when bar visibility changes.
- **Predictive back**: Swiping system Back at the root shrinks the sheet toward its visible bottom-center (down to `90%` scale); releasing dismisses, and canceling springs back.

### Centered tablet sheets

Use `presentation = MochiSheetPresentation.Centered` to leave room around all four edges of a search or about panel. `Adaptive` centers the sheet at 600 dp and above and opens it at the bottom on narrower screens. Existing `MochiSheet(state)` calls keep their bottom placement. Set `centeredMaxWidth` and `centeredMaxHeight` to override the default 624 × 680 dp size limit.

Provide `LocalMochiSheetPresentation` at the tablet host to center all sheets, including the share sheet, color picker and in-app browser. It takes precedence over each sheet’s setting. The default value of `null` leaves those settings in control.

```kotlin
CompositionLocalProvider(LocalMochiSheetPresentation provides MochiSheetPresentation.Centered) {
    TabletContent()
}
```

Centered sheets move up with the keyboard by default. For a search field at the top, pass `liftCenteredOnIme = false` to keep the panel in place. Only the part of the keyboard that covers the panel reduces the scrollable area. Space below a custom viewport is excluded.

### Keyboard Tracking

Bottom sheets track `WindowInsets.ime` on each frame and adjust placement and content height in two stages.

1. **Whole-sheet lift**: While below `Large`, the sheet translates upward (`keyboardLift`) to ride above the keyboard up to `largeTop`, adjusting placement offset alone without mutating `state.top`, detent snapping, or `mochiSheetBackdrop` progress.
2. **Content viewport reduction**: Any keyboard overlap remaining once lifted to `largeTop` reduces the full-bleed measured content height of both `MochiSheet` and internal `MochiNavHost` pages, while the bottom navigation-bar padding inside `MochiSheetContent`, `MochiSheetScaffold` and `MochiLazySheetScaffold` collapses proportionally to `0` so bottom padding never double-stacks, scrolling focused fields above the keyboard in lockstep while the outer sheet surface stays anchored to the window bottom.

Dismissing the sheet while the keyboard is open clears focus first (`clearFocus(force = true)`) so the keyboard and sheet animate down together.

## Liquid Glass

When sheet glass is active in the theme (`MochiTheme.materials.sheetGlass`, resolving `sheet ?: bar`), the sheet background follows iOS 26 UIKit `SheetLayoutInfo`:

- **Floating glass to full-height opaque crossfade**: Below `Large`, the sheet renders regular liquid glass (`_UIViewGlass` `"sheet"`) sampling the undimmed window backdrop (`LocalGlassSources.current.overlay`), while the scrim dims only the area outside the sheet so glass whitening never turns pre-dimmed content gray. Sheet glass locks its tone to the active theme (`adaptive = false`), ignoring backdrop luminance. As the sheet approaches `Large`, the opaque `color` ramps in along `(largeness * 1.85f).coerceIn(0f, 1f)`, reaching full opacity past roughly `54%` expansion (`largeness ≈ 0.54f`) and skipping full-screen glass shading over the upper half of the drag.
- **Automatic background transparency inside sheets**: Reading `MochiDefaults.sheetBackground()` or `MochiDefaults.groupedBackground()` inside `MochiSheet { ... }` returns `Color.Transparent`, and `MochiDefaults.groupedContainer()` returns a translucent card fill (`55%` alpha in light mode, `45%` in dark mode) so grouped cards let the sheet's glass show through without per-page glass conditionals. Call these functions inside the `MochiSheet` content lambda; calling them outside returns their standard opaque colors.
- **Inner navigation on glass**: At medium height inside a glass sheet, page backgrounds are transparent and the outgoing lower page fades out proportionally (`1 - cover * (1 - opaque)`) as an incoming pushed page covers it, so the two translucent pages do not show through each other; at `Large`, transitions behave the same as in an opaque sheet.
