# Buttons

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/button.md)

Buttons trigger an action. `MochiButton` shows text and `MochiIconButton` shows an icon.

## Quick example

<!-- snippet: button -->
```kotlin
MochiButton(onClick = { save() }) {
    Text("Save track")
}
```

## Overview

`MochiButton`, `MochiIconButton`, `MochiBarButton`, and `MochiDownloadButton` (`ui.feice.mochi.basic`, alongside `ui.feice.mochi.navigation.MochiBackButton`) trigger primary/secondary actions, icon commands, top/bottom bar actions, and multi-stage downloads.

Buttons scale up slightly on press, emit a damped radial highlight from the touch point, and shift and stretch slightly toward the finger. Releasing beyond `cancelSlop` cancels the click, while releasing inside springs back with a light bounce. Inside a `MochiButtonGroup`, a pressed button enlarges and forms a metaball neck with close neighbors of the same kind while pulling nearby buttons slightly toward it.

Buttons consume the initial press and release. A parent list, sheet, or back gesture can claim movement and cancel the click. With `yieldToScroll = false`, movement alone does not cancel the click until a parent takes over. With `true`, moving past `touchSlop` cancels the click immediately. Disabling a button or cancelling the gesture releases the deformation and glow. A parent taking over also cancels the [hold-to-confirm timer](toolbar.md#hold-to-confirm-button-mochiholdbutton).

In page content, liquid glass is controlled explicitly by `MochiButtonStyle`: `Filled`, `Tonal`, `Outlined`, and `Text` always render solid colors; `ProminentGlass` and `Glass` render liquid glass when `MochiTheme.materials.controlGlass` is present and fall back to `Filled` and `Tonal` otherwise. Bar buttons (`MochiBarButton`, `MochiBarIconButton`, `MochiBarGroup`, `MochiBarIconDropdown`) automatically adopt bar glass when the bar provides a backdrop source and `controlGlass`.

## Choosing buttons and page composition

Match button size and form to the action's role and the screen's visual focal point instead of defaulting every control to `"leading icon + label"` or full-width twin pills:

| Scenario | Recommended form | Composition notes |
|---|---|---|
| Single in-page primary action (play / pause, start recording, shutter, cast connect) | `MochiHeroIconButton` (`64.dp` `IconSizeLarge` and `Filled` by default; pass `72.dp` `IconSizeHero` on full-screen stages) | The large circular icon-only button is the visual anchor, placed directly on the page background; flanking secondary actions use `48.dp` (`IconSize`) or `36.dp` (`IconSizeSmall`) icon-only buttons to set the size hierarchy |
| Floating primary action over scrolling content (compose note, add photo) | `MochiFloatingActionButton` (`56.dp` `FloatingActionSize` default) | Place in the `toolbar` slot of `MochiToolbarScaffold`; refracts live scrolling content when `controlGlass` is enabled and draws a dual-layer elevated shadow in solid mode |
| Universal single-action glyph (close, add, send, share, refresh, favorite) | `MochiIconButton` (`48.dp` default) or top-bar `MochiBarIconButton` (`44.dp`) | Prefer icon-only with `contentDescription` rather than pairing an icon and text |
| Specific action that needs words (`"Save track"`, `"Export logs"`, `"Retry"`) | Text-only `MochiButton` | Write a concrete `"Verb + Object"` label without a leading icon by default; wrap natural content width (centered or start-aligned), reserving `fillMaxWidth()` for bottom form submissions |
| Paired controls acting on the same target (undo / redo, decrement / increment, text formatting) | `MochiButtonGroup` (or `MochiBarGroup` for adjacent bar items) | Group only semantically paired actions that need metaball fusion; independent primary and secondary actions keep their natural widths instead of equal-width twin capsules |

## Usage

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiFloatingActionButton
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

// 1. Unboxed focal stage: generous whitespace + MochiHeroIconButton flanked by 48dp secondary actions
Column(
    modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = MochiDefaults.SectionSpacing),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(24.dp),
) {
    MochiCounterText(elapsedSeconds, style = MochiTheme.textStyles.displaySmall, format = { "${it / 60}:${"%02d".format(it % 60)}" })
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiIconButton(onClick = { onRewind() }, style = MochiButtonStyle.Tonal) {
            MochiLucideIcon("skip-back", style = MochiIconStyle.Filled, size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Previous")
        }
        MochiHeroIconButton(onClick = { playing = !playing }) {
            MochiBlurCrossfade(playing) { isPlaying ->
                MochiLucideIcon(
                    if (isPlaying) "pause" else "play",
                    style = MochiIconStyle.Filled,
                    size = MochiButtonDefaults.IconGlyphLarge,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                )
            }
        }
        MochiIconButton(onClick = { onForward() }, style = MochiButtonStyle.Tonal) {
            MochiLucideIcon("skip-forward", style = MochiIconStyle.Filled, size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Next")
        }
    }
}

// 2. Floating primary action over scrolling content: live liquid glass refraction
MochiToolbarScaffold(
    toolbar = {
        MochiFloatingActionButton(
            onClick = { onCreateNote() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(MochiDefaults.PageHorizontalPadding),
        ) {
            MochiLucideIcon("plus", size = MochiButtonDefaults.IconGlyphFloating, contentDescription = "Create")
        }
    },
) {
    NotesList()
}

// 3. Text-only action button: natural content width, no redundant leading icon
MochiButton(onClick = { onSave() }) {
    Text("Save Track")
}

// 4. Semantically paired actions: fuse with a metaball neck inside MochiButtonGroup
MochiButtonGroup {
    MochiIconButton(onClick = { onUndo() }) {
        MochiLucideIcon("undo-2", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Undo")
    }
    MochiIconButton(onClick = { onRedo() }) {
        MochiLucideIcon("redo-2", size = MochiButtonDefaults.IconGlyphMedium, contentDescription = "Redo")
    }
}
```

Buttons provide their active foreground color through `LocalContentColor`, which `Text` and `MochiLucideIcon` read automatically. Unless multi-line parameters or line breaks are specified explicitly, `Text` inside `MochiButton` defaults to a single line, scaling down to `0.8f` before truncating with an ellipsis.

Buttons read their enabled and disabled foregrounds from `MochiButtonColors.content` and `disabledContent`. When you change the background, check label and icon contrast in both states. For hold-to-confirm buttons, also check the label against the progress fill.

## Parameters

### MochiButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state; switches to disabled colors and disables input when `false` |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | Visual style controlling default colors and body liquid glass rendering |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Container, content, outline, pressed overlay, glow, and disabled colors |
| `cornerRadius` | `Dp?` | `null` | Corner radius; draws a capsule when `null` or a G2 continuous-curvature rounded rectangle when specified |
| `contentPadding` | `PaddingValues` | `MochiButtonDefaults.ContentPadding` | Inner padding around content (`24.dp` horizontal, `12.dp` vertical by default; when using the default token under bounded width, horizontal padding compresses symmetrically down to `12.dp`) |
| `minHeight` | `Dp` | `MochiButtonDefaults.Height` | Minimum button height (`48.dp` by default; use `44.dp` `MochiBarButton` in top bars) |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.behavior()` | Press scale, follow offset, cancel slop, growth cap, fusion group, and scroll handoff for solid buttons |
| `content` | `@Composable RowScope.() -> Unit` | Required | Horizontally centered row slot with `8.dp` spacing between items |

### MochiIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Tonal` | Button style, tonal by default |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Button color set |
| `cornerRadius` | `Dp?` | `null` | Corner radius; draws a circle when `null` or a G2 continuous-curvature rounded square when specified |
| `size` | `Dp` | `MochiButtonDefaults.IconSize` | Width and height of the button (`48.dp` by default; sizes below `44.dp` automatically expand touch bounds to `44.dp`) |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.behavior()` | Press and group fusion parameters |
| `content` | `@Composable () -> Unit` | Required | Centered icon content |

### MochiHeroIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `style` | `MochiButtonStyle` | `MochiButtonStyle.Filled` | Hero button style (solid primary fill by default; pass `ProminentGlass` for body glass) |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(style)` | Button color set |
| `size` | `Dp` | `MochiButtonDefaults.IconSizeLarge` | Circle diameter (`64.dp` by default; pass `IconSizeHero` `72.dp` on full-screen stages) |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.heroBehavior()` | Large-circle press physics preset (`maxGrow = 8.dp`, `follow = 5.dp`, `cancelSlop = 56.dp`) |
| `content` | `@Composable () -> Unit` | Required | Centered icon content (pair with `IconGlyphLarge` or `IconGlyphHero`) |

### MochiFloatingActionButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button (`mochiNavOccluder()` is attached automatically) |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `size` | `Dp` | `MochiButtonDefaults.FloatingActionSize` | Circle diameter (`56.dp` by default) |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.colors(MochiButtonStyle.Filled)` | Button colors; tints the live backdrop glass with `container` when bar glass is active |
| `behavior` | `MochiButtonBehavior` | `MochiButtonDefaults.heroBehavior()` | Press physics used in solid fallback mode |
| `navId` | `String?` | `null` | Shared-bar transition ID; leave `null` for standard bottom-end floating buttons |
| `contentKey` | `Any?` | `null` | Icon identity key paired with `navId` |
| `content` | `@Composable () -> Unit` | Required | Centered icon content (pair with `IconGlyphFloating` `24.dp`) |

### MochiButtonGroup

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the group container |
| `spacing` | `Dp` | `8.dp` | Horizontal spacing between adjacent buttons |
| `behavior` | `MochiButtonGroupBehavior` | `MochiButtonDefaults.groupBehavior()` | Metaball neck radius, reach distance, neighbor attraction, and cross-kind fusion behavior |
| `content` | `@Composable RowScope.() -> Unit` | Required | Row slot holding `MochiButton` or `MochiIconButton` children; `MochiButton` items automatically match the tallest item height in the row |

### MochiButtonStyle

| Name | Value | Description |
|---|---|---|
| `Filled` | Solid | Primary solid fill (`primary` / `onPrimary`), solid regardless of theme glass settings |
| `Tonal` | Solid | Secondary container fill (`secondaryContainer` / `onSecondaryContainer`; `0.5f` container alpha inside glass sheets), always solid |
| `Outlined` | Solid | Transparent container with a `1.dp` `outlineVariant` border and `10%` primary pressed overlay |
| `Text` | Solid | Borderless transparent button with a `10%` primary pressed overlay |
| `Glass` | Glass | Matches iOS 26 `glass`; renders liquid glass when `controlGlass` is present, falling back to `Tonal` otherwise |
| `ProminentGlass` | Glass | Matches iOS 26 `prominentGlass`; renders liquid glass tinted with the container color when `controlGlass` is present, falling back to `Filled` otherwise |

`MochiButtonStyle` exposes two helper properties:

- `isGlass: Boolean`: `true` when the style is `Glass` or `ProminentGlass`.
- `solid: MochiButtonStyle`: Returns the solid fallback style (`ProminentGlass` maps to `Filled`, `Glass` maps to `Tonal`, and solid styles return `this`).

### MochiButtonBehavior

Create an instance with `MochiButtonDefaults.behavior(...)` or `MochiButtonDefaults.heroBehavior(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pressScale` | `Float` | `1.08f` | Target scale factor while pressed on solid buttons |
| `follow` | `Dp` | `4.dp` (`5.dp` in `heroBehavior`) | Maximum follow shift toward the finger during a press drag |
| `cancelSlop` | `Dp` | `48.dp` (`56.dp` in `heroBehavior`) | Distance outside the button bounds past which releasing cancels the click |
| `maxGrow` | `Dp` | `6.dp` (`8.dp` in `heroBehavior`) | Maximum per-side expansion while pressed so wide buttons stay within card edges (dialogs use `3.dp`; pass `Dp.Unspecified` for uncapped scaling) |
| `fuseGroup` | `Any?` | `null` | Explicit fusion group key inside `MochiButtonGroup`; when `null`, buttons match automatically by equal `container`, `content`, and glass material |
| `yieldToScroll` | `Boolean` | `false` | Set `true` inside horizontally scrollable rows or chip strips so pointer movement past `touchSlop` releases deformation and hands the gesture to parent scrolling |

### MochiButtonGroupBehavior

Create an instance with `MochiButtonDefaults.groupBehavior(...)`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `fuseRadius` | `Dp` | `20.dp` | Maximum radius of the metaball neck; `0.dp` disables fusion |
| `reach` | `Dp` | `20.dp` | Maximum edge-to-edge gap within which a pressed button connects to a neighbor |
| `attraction` | `Dp` | `3.dp` | Maximum distance neighbors lean toward a pressed button |
| `fuseAcrossKinds` | `Boolean` | `false` | Fuses all adjacent buttons regardless of color or `fuseGroup` when `true`; fuses only matching kinds by default |

### MochiButtonColors

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | Varies by `style` | Container fill color when enabled |
| `content` | `Color` | Varies by `style` | Text and icon tint color when enabled |
| `outline` | `Color` | Varies by `style` | `1.dp` border stroke color (`outlineVariant` for `Outlined`, transparent otherwise) |
| `pressedContainer` | `Color` | Varies by `style` | Overlay drawn on press for transparent-container styles (`Outlined` and `Text`) |
| `glow` | `Color` | Varies by `style` | Radial press highlight color; `alpha` sets peak brightness |
| `disabledContainer` | `Color` | Varies by `style` | Container fill color when disabled |
| `disabledContent` | `Color` | `onSurface` (`38%`) | Content color when disabled |

## Defaults

`MochiButtonDefaults` provides dimension tokens and factory functions:

| Name | Value | Description |
|---|---|---|
| `Height` | `48.dp` | Default `minHeight` for `MochiButton` |
| `IconSizeSmall` | `36.dp` | Compact secondary icon-button size (touch bounds automatically expand to at least `44.dp`) |
| `IconSize` | `48.dp` | Default regular `size` for `MochiIconButton` |
| `FloatingActionSize` | `56.dp` | Default circle diameter for `MochiFloatingActionButton` |
| `IconSizeLarge` | `64.dp` | Default circle diameter for `MochiHeroIconButton` |
| `IconSizeHero` | `72.dp` | Full-screen media, recorder, or shutter stage hero circle diameter |
| `IconGlyphSmall` / `IconGlyphMedium` / `IconGlyphFloating` / `IconGlyphLarge` / `IconGlyphHero` | `18.dp` / `22.dp` / `24.dp` / `28.dp` / `32.dp` | Recommended inner icon glyph sizes matching the five circular button size tiers |
| `ContentPadding` | `PaddingValues(horizontal = 24.dp, vertical = 12.dp)` | Default inner padding for `MochiButton` |
| `BarItemSize` | `44.dp` | Shared height and circle diameter for top-bar buttons and bar groups |
| `BarHorizontalPadding` | `16.dp` | Horizontal bar inset aligning outer button edges with list cards below |
| `BarContentPadding` | `PaddingValues(horizontal = 16.dp)` | Horizontal padding for `MochiBarButton` |
| `colors(style: MochiButtonStyle = MochiButtonStyle.Filled)` | `MochiButtonColors` | Default body button colors for a `MochiButtonStyle` |
| `barColors()` | `MochiButtonColors` | Top-bar button colors (`surfaceContainerLowest` in light mode, `surfaceContainerHigh` in dark mode), opaque on every top-bar style, including frosted, gradient blur and translucent fade |
| `behavior(...)` / `heroBehavior(...)` | `MochiButtonBehavior` | Factory functions for standard and large hero button press physics |
| `groupBehavior(fuseRadius = 20.dp, reach = 20.dp, attraction = 3.dp, fuseAcrossKinds = false)` | `MochiButtonGroupBehavior` | Factory function for button-group metaball fusion, reach, and neighbor attraction |

## Button Groups and Metaball Fusion

`MochiButtonGroup` draws the containers of all buttons inside it directly, including translucent theme fills. When a pressed button connects to equal-alpha translucent neighbors on one or both sides, the connected cluster composites once as an opaque intermediate surface before applying alpha so anti-aliased joins never double-darken; do not add a separate background modifier behind grouped buttons. The group draws a neck when [metaball shading](../guide/effects.md) is available. Otherwise, each button keeps its own G2 outline and the gap stays open.

By default (`fuseAcrossKinds = false`), a pressed button forms a metaball neck only with neighbors of the same kind: identical `container`, `content`, and glass material, or an equal non-null `MochiButtonBehavior.fuseGroup`. Neighbors with contrasting semantics or styles (such as "Cancel" beside "Done", or "Cancel" beside a destructive red "Delete") stay separate and lean only `0.35×` of `attraction` toward the pressed button, whereas paired controls such as `-` / `+` fuse. Pass `MochiButtonDefaults.groupBehavior(fuseAcrossKinds = true)` to fuse all adjacent buttons regardless of kind.

## Bar buttons

Top bars (`MochiLargeTitleScaffold`, `MochiCompactTitleScaffold`, `MochiTitleBar`) and sheet headers (`MochiSheetHeader`) use the `44.dp` bar button family, sharing `MochiButtonDefaults.barColors()` and material treatment. Disabled bar buttons keep their container color unchanged and dim only their label or icon so they stay visually aligned with adjacent bar controls and search bars.

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon

// Single text capsule ("Edit" -> "Done" crossfades via MochiBlurText)
MochiBarButton(
    text = if (editing) "Done" else "Edit",
    onClick = { editing = !editing },
    navId = "notes.edit",
)

// Two or more adjacent icon actions share one capsule group
MochiBarGroup(navId = "notes.actions") {
    MochiBarGroupItem(
        onClick = { onShare() },
        navId = "notes.share",
        contentKey = "share",
    ) {
        MochiLucideIcon("share", size = 22.dp, contentDescription = "Share")
    }
    MochiBarGroupDropdownItem(
        expanded = menuOpen,
        onExpandedChange = { menuOpen = it },
        items = persistentListOf(MochiItem("Pin"), MochiItem("Delete", destructive = true)),
        onItemClick = { index -> onMenuAction(index) },
        navId = "notes.more",
        contentKey = "more",
    ) {
        MochiLucideIcon("ellipsis", size = 22.dp, contentDescription = "More")
    }
}

// Standalone menu button in a bar: use the circular MochiBarIconDropdown
MochiBarIconDropdown(
    expanded = menuOpen,
    onExpandedChange = { menuOpen = it },
    items = persistentListOf(MochiItem("Sort By"), MochiItem("Select")),
    onItemClick = { index -> onMenuAction(index) },
    navId = "notes.more",
    contentKey = "more",
) {
    MochiLucideIcon("ellipsis", size = 22.dp, contentDescription = "More")
}
```

When a top bar has only one menu icon button, use the `44.dp` circular `MochiBarIconDropdown` rather than a single-item `MochiBarGroup` (`MochiBarGroup` adds `2.dp` horizontal end padding, which makes a single item oval). Pressing any item in `MochiBarGroup` illuminates and flexes the entire capsule; opening a `MochiBarGroupDropdownItem` expands the menu from the whole group capsule in both glass and solid modes (see [Dropdown menu](dropdown.md)). Use `ui.feice.mochi.navigation.MochiBackButton` for the leading back button, which pops `MochiNavigator` by default and delegates to `OnBackPressedDispatcher` at the stack root or outside a nav host.

### MochiBarButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Button label; label changes crossfade with blur via `MochiBlurText` |
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Bar button colors; custom opaque/translucent accent containers tint bar glass |
| `navId` | `String?` | `null` | Shared-toolbar transition ID; internally uses `text` as `contentKey` |

### MochiBarIconButton

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Bar button colors |
| `navId` | `String?` | `null` | Shared-toolbar transition ID |
| `contentKey` | `Any?` | `null` | Icon identity key; matching keys across pages with the same `navId` travel intact without blur-replacing |
| `content` | `@Composable () -> Unit` | Required | Centered icon inside the `44.dp` circular button |

### MochiBarIconDropdown

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the dropdown menu is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when expansion state changes |
| `items` | `ImmutableList<MochiItem>` | Required | Menu items |
| `onItemClick` | `(Int) -> Unit` | Required | Callback invoked with the clicked item index |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `selectedIndex` | `Int` | `-1` | Selected item index, or `-1` for an action menu without selection state |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Bar button colors |
| `navId` | `String?` | `null` | Shared-toolbar transition ID |
| `contentKey` | `Any?` | `null` | Icon identity key |
| `icon` | `@Composable () -> Unit` | Required | Centered icon inside the `44.dp` circular button |

### MochiBarGroup

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the group capsule |
| `colors` | `MochiButtonColors` | `MochiButtonDefaults.barColors()` | Shared capsule colors |
| `navId` | `String?` | `null` | Shared-toolbar ID for the group capsule shape (can morph into a single round button on another page) |
| `content` | `@Composable RowScope.() -> Unit` | Required | Row slot holding `MochiBarGroupItem` and `MochiBarGroupDropdownItem` children |

### MochiBarGroupItem

Declared as `RowScope.MochiBarGroupItem` for use inside `MochiBarGroup`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onClick` | `() -> Unit` | Required | Callback invoked on click |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the item slot |
| `enabled` | `Boolean` | `true` | Controls the enabled state; dims the item icon alpha when `false` |
| `navId` | `String?` | `null` | Shared-toolbar transition ID for this item's icon |
| `contentKey` | `Any?` | `null` | Icon identity key |
| `width` | `Dp` | `44.dp` | Hit-target width of the item cell |
| `content` | `@Composable () -> Unit` | Required | Centered icon content |

### MochiBarGroupDropdownItem

With `onClick`, a tap runs the action and a long press opens the menu. Omit it or pass `null` to open the menu on press.

Use the overload with `onDismissComplete` to update the items after the menu closes and returns control to the button group. Reopening during the closing animation cancels the previous dismissal callback.

Declared as `RowScope.MochiBarGroupDropdownItem` for use inside `MochiBarGroup`:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `expanded` | `Boolean` | Required | Whether the dropdown menu is open |
| `onExpandedChange` | `(Boolean) -> Unit` | Required | Callback invoked when expansion state changes |
| `items` | `ImmutableList<MochiItem>` | Required | Menu items |
| `onItemClick` | `(Int) -> Unit` | Required | Callback invoked with the clicked item index |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the item slot |
| `enabled` | `Boolean` | `true` | Controls the enabled state |
| `selectedIndex` | `Int` | `-1` | Selected item index |
| `navId` | `String?` | `null` | Shared-toolbar transition ID for this item's icon |
| `contentKey` | `Any?` | `null` | Icon identity key |
| `width` | `Dp` | `44.dp` | Hit-target width of the item cell |
| `icon` | `@Composable () -> Unit` | Required | Centered icon content |

### Shared Toolbar and Navigation IDs

Push destinations inside `MochiNavHost` should register stable semantic `navId` values on bar controls and stable `contentKey` values on icons (including each item inside `MochiBarGroup`) so the toolbar stays in place and morphs smoothly across push/pop transitions; reserve `navId = null` for non-navigation contexts. Reuse the same `navId` for the same semantic action across pages and keep `navId` values unique on a single page: capsule shapes pair by toolbar side and order, while contents pair by `navId`. `MochiBackButton` registers automatically. Source-card transitions (`mochiNavSource`) morph the entire page and its toolbar together as one surface without pinning the bar separately. See [Navigation → Shared toolbar](../guide/navigation.md#shared-toolbar) and the [Application starter](../guide/application-integration.md#3-copy-the-starter-skeleton).

## Liquid Glass

### Body Glass vs. Solid Styles

Whether `MochiButton` and `MochiIconButton` in page content render glass is determined strictly by `style`: with theme glass enabled, `Filled`, `Tonal`, `Outlined`, and `Text` remain solid. Specify `ProminentGlass` or `Glass` to opt into liquid glass: when `MochiTheme.materials.controlGlass` is non-null, they render as iOS 26 `prominentGlass` and `glass` (`_UIViewGlass` regular variant, `adaptive = false`, flexible, metrics read from iOS 26.0 `24A435` UIKit); when `controlGlass` is `null`, they fall back via `style.solid` to `Filled` and `Tonal`, so screen code never branches on the glass setting. Custom `colors` also render as glass unless the active container is fully transparent.

Because a control inside page content cannot sample a backdrop that contains itself, standalone body glass buttons and uniform-fill `MochiButtonGroup` items use a zero-pyramid single-pass solid-color backdrop, allocating a `32.dp`-padded offscreen canvas backdrop only when a `MochiButtonGroup` mixes different container base colors within the same `MochiGlass` material layer:

- `ProminentGlass`: Uses `MochiTheme.colorScheme.surface` as the backdrop base color and tints the glass material with the button's `container` color (`disabledContainer` when disabled) via `MochiGlass.tint`.
- `Glass`: Uses `controlGlass.fallbackColor(isDark)` as the backdrop base color when using default colors, or the button's custom container color otherwise, with untinted glass.
- Translucent container colors (such as semantic fills or disabled fills) are composited over an opaque `MochiTheme.colorScheme.surface` base before sampling to approximate the underlying page background.

Inside `MochiButtonGroup`, solid and glass button styles can be mixed. On Skiko and AndroidX API 29+ (API 29–32 requires GLSL and `MochiGraphics.legacyFullLiquidGlass = true`) with `MochiGraphics.shaders` enabled, buttons sharing the same `MochiGlass` material render on one shared glass layer (padded `24.dp` beyond the group bounds, up to 12 shapes per material layer) shaped as their union, joining pressed buttons and linked neighbors with smooth metaball necks (`smin`). Without shader support, buttons draw separate solid fills. Because body glass samples a position-independent solid or offscreen backdrop, scrolling does not re-record the backdrop; cached layers are reused until press state, size, or material recipe changes.

### Press and Drag Physics (_UIFlexInteraction)

Glass buttons in both page content and bars follow `_UIFlexInteraction` (metrics read from iOS 26.0 `24A435` UIKit), ignoring `pressScale`, `maxGrow`, and `follow` in `MochiButtonBehavior`:

- **Press lift**: Scales uniformly along both axes to `(D + lift) / D`, where `D` is the long side. When `D < 120dp`, `lift = 16dp` (a `44dp` icon button scales to about `1.36×`); when `D >= 120dp`, `lift` interpolates linearly by the short side from `16dp` (at `44dp`) to `4dp` (at `160dp`).
- **Drag stretch and drift**: Dragging stretches the button along the drag axis, narrows the perpendicular axis, and shifts it toward the finger (`drift = e * shortSide`). Displacement inside the button counts at `1/4` weight and displacement outside counts in full, evaluated quadratically (`(t² - i²) / T + i² / (4T)`) with threshold `T = 2000` under `120dp`, or interpolated by the short side from `6000` (`44dp`) to `24000` (`160dp`). Deformation caps smoothly via `tanh` from `12%` at a `44dp` long side down to `2%` at `160dp` and above, with an exponential tail past twice the cap. Click hit-testing on release still uses `cancelSlop`.
- **Shared spring**: Scale, stretch, and drift share one spring: `response = 0.262s`, `dampingRatio = 0.625` while held, and `response = 0.4s`, `dampingRatio = 0.375` on release; buttons with `D >= 120dp` interpolate by the long side toward `0.314s / 0.625` while held and `0.36s / 0.6` on release.

### Floating Buttons Over Scrolling Content

Do not use `MochiButtonStyle.Glass` for controls floating directly over scrolling content (such as a bottom-end floating action button, a chat composer's attachment button, a "jump to latest" button, or bottom toolbar actions). Because body glass samples a static solid canvas, placing it beside bar glass that samples live scrolling content makes it look heavier and flatter. Place the scrolling content inside a backdrop source (`MochiToolbarScaffold` or `Modifier.mochiBackdropSource(...)`) and use `MochiFloatingActionButton`, `MochiBarIconButton`, `MochiBarButton`, or `MochiGlassSurface` so the control samples the live backdrop underneath. Passing accent `colors` to a bar button or `MochiFloatingActionButton` tints the shared bar glass material.

Do not apply `Modifier.clip(...)` to `MochiGlassSurface`: rim highlights and drop shadows draw outside the layout bounds (see `mochiGlassOverflow()`), so clipping leaves a hollow ring. Pass `interactionSource` directly to `MochiGlassSurface` for press illumination; do not attach a separate `indication`. Back buttons with history menus (`MochiBackButton(history = ...)`) and `MochiBarIconDropdown` also render as bar glass with drag stretch when a backdrop source is present, without pre-expansion glass press glow.

## Download Button (MochiDownloadButton)

`MochiDownloadButton` implements an App Store-style multi-stage download capsule (`30.dp` tall): it morphs width with a spring between a text pill ("Get", "Download") and a circular progress ring, crossfading between distinct state kinds via `MochiBlurCrossfade` without re-triggering crossfades on continuous progress updates. State transitions (start, cancel while loading, open or install when done) are handled by the caller inside `onClick`.

```kotlin
import ui.feice.mochi.basic.MochiDownloadButton
import ui.feice.mochi.basic.MochiDownloadState

MochiDownloadButton(
    state = downloadState,
    label = "Get",
    doneLabel = "Open",
    onClick = {
        when (downloadState) {
            MochiDownloadState.Idle -> startDownload()
            MochiDownloadState.Waiting, is MochiDownloadState.Loading -> cancelDownload()
            MochiDownloadState.Done -> openApp()
        }
    },
)
```

### MochiDownloadButton Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiDownloadState` | Required | Current download lifecycle stage |
| `label` | `String` | Required | Pill label displayed in `Idle` |
| `onClick` | `() -> Unit` | Required | Click callback (typically starts in `Idle`, cancels while waiting/loading, and opens in `Done`) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the button |
| `doneLabel` | `String` | `label` | Pill label displayed in `Done` (such as `"Open"` or `"Install"`) |
| `enabled` | `Boolean` | `true` | Controls the enabled state; switches text to `onSurfaceVariant` and disables clicks when `false` |

### MochiDownloadState

| Name | Value | Description |
|---|---|---|
| `Idle` | `data object` | Not started; renders a `secondaryContainer` pill displaying `label` |
| `Waiting` | `data object` | Queued or connecting; fades out the pill plate and collapses button width to `30.dp`, displaying a `28.dp` (`2.5.dp` stroke) indeterminate `MochiProgressRing` |
| `Loading(progress)` | `data class` (`progress: Float`) | Downloading (`0f..1f`); displays a `28.dp` determinate `MochiProgressRing` around a `9.dp` (`2.dp` corner radius) stop square |
| `Done` | `data object` | Completed; expands back into a text pill displaying `doneLabel` |

### MochiDownloadButtonDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `30.dp` | Fixed button height and ring-state width (minimum text pill width is `Height * 2.4f`, i.e., `72.dp`) |
| `HorizontalPadding` | `16.dp` | Horizontal inner padding in text pill states |
