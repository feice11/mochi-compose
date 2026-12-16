# Navigation rail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navigation-rail.md)

`ui.feice.mochi.navigation`

The [root tab scaffold](tabbar.md) displays `MochiNavigationRail` at available widths of `600dp` or more. It handles safe insets, selection and reselecting a tab to scroll to the top. `MochiNavigationRail` shares `MochiTabBarBehavior`, `MochiTabItem` (including `selectedIcon`), and the spring indicator motion engine with `MochiTabBar`:

- **Default style (`Docked + Tile + All labels + Solid`)**: `MochiNavigationRailStyle.Docked` docks the rail flush to the leading edge across the full height with top-aligned destinations, icons above labels, and a background integrated into the page canvas (using the theme's bar glass material when glass is enabled). `MochiNavigationRailIndicator.Tile` wraps both icon and label in a `64dp`-wide continuous-curvature (`18dp` G2) rounded rectangle. With `solidSelected = true`, the selected tile uses an opaque elevated surface one step brighter than the rail background with a subtle hairline border, morphs to the filled `selectedIcon` when provided, and renders the active icon and label in the primary `onSurface` foreground while unselected destinations remain in `onSurfaceVariant` secondary gray without background blocks.
- **Configurable variants**: Pass `style = MochiNavigationRailStyle.Floating` for a vertically centered floating container (sharing liquid glass and press lens with `MochiTabBar` when glass is active). Pass `indicator = MochiNavigationRailIndicator.Pill` for the compact icon-only capsule (`56dp × 32dp`). Pass `solidSelected = false` for a translucent accent-tinted indicator while keeping outline icons. Pass `behavior` (`MochiTabBarDefaults.behavior()`, `MochiTabBarDefaults.behavior(selectedLabelOnly = true)`, or `MochiTabBarDefaults.iconOnlyBehavior()`) to switch between all labels, selected label only, and icon-only layouts.
- **Continuous interruptible motion**: Cross-destination selection stretches and settles along the same spring as `MochiTabBar`, responds on the press frame, and can be interrupted mid-flight without snapping backward. Switching between `Docked` and `Floating`, `Tile` and `Pill`, `solidSelected`, and label modes animates smoothly without instant cuts. It brings the selected item into view when the selection or viewport size changes. For a drawer see [Sidebar](sidebar.md).

When using the rail on its own, place it beside the content in a row with bounded height and handle window insets in the host. Pass `dividersAfter` to insert short group dividers after specific item indices, and use `footer` with `MochiNavigationRailItem` to pin auxiliary actions (such as Settings) at the bottom of the rail. Keep the selected index outside any width branch.

Drag vertically from the current item and release over a destination to select it. When all items fit, the drag can start anywhere on the rail. In a short window, dragging from another item scrolls the list. Cancelling the gesture returns the indicator to the original item. Disabling the rail also disables scrolling.

Pass a pair of `ImageVector` icons to morph between outlines and filled shapes with `MochiMorphIcon` when `solidSelected` is `true`. A single icon serves both states. Custom icon slots use a blur crossfade transition, and labels use `MochiBlurText` when their text changes.

```kotlin
val home = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Outline))
val selectedHome = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Filled))
val destinations = persistentListOf(
    MochiTabItem("Home", home, selectedHome),
    MochiTabItem("Discover") { MochiLucideIcon("compass", tint = it) },
    MochiTabItem("Library") { MochiLucideIcon("folder", tint = it) },
)
val settings = MochiTabItem("Settings") { MochiLucideIcon("sliders-horizontal", tint = it) }
var index by rememberSaveable { mutableIntStateOf(0) }
Row(Modifier.fillMaxSize()) {
    MochiNavigationRail(
        items = destinations,
        selectedIndex = index,
        onSelect = { index = it },
        behavior = MochiTabBarDefaults.behavior(),
        style = MochiNavigationRailStyle.Docked,
        indicator = MochiNavigationRailIndicator.Tile,
        solidSelected = true,
        dividersAfter = setOf(1),
        footer = { MochiNavigationRailItem(settings, onClick = { /* open settings */ }) },
    )
    MochiBlurText(destinations[index].label, Modifier.weight(1f))
}
```

### MochiNavigationRail Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | Destination labels, outline/filled icons, and badges. |
| `selectedIndex` | `Int` | — | Zero-based active index. An out-of-range index leaves all items unselected. |
| `onSelect` | `(Int) -> Unit` | — | Invoked with the index selected by tap or vertical drag. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root rail column. |
| `enabled` | `Boolean` | `true` | Enables tap, vertical drag selection, and scrolling. |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | Shared with `MochiTabBar`; controls all labels (`showLabels = true`), selected label only (`selectedLabelOnly = true`), or icon-only (`MochiTabBarDefaults.iconOnlyBehavior()`), plus gel stretch and haptics. |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` for a full-height edge-docked rail, or `Floating` for a vertically centered floating container. |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | `Tile` for a continuous rounded rectangle wrapping icon and label, or `Pill` for an icon-only capsule. |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | `true` for an opaque elevated indicator block with filled `selectedIcon` and `onSurface` foreground; `false` for a translucent accent indicator with outline icons. |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected, style)` | Container, indicator, active/inactive foreground, shadow, and badge colors. |
| `dividersAfter` | `Set<Int>` | `emptySet()` | Inserts a short group divider below each listed item index. |
| `footer` | `(@Composable ColumnScope.() -> Unit)?` | `null` | Bottom-pinned slot for auxiliary actions (pair with `MochiNavigationRailItem`). |

### MochiNavigationRailItem Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `item` | `MochiTabItem` | — | Auxiliary item label, icons, and optional badge. |
| `onClick` | `() -> Unit` | — | Invoked when the footer item is activated. |
| `modifier` | `Modifier` | `Modifier` | Applied to the item container. |
| `selected` | `Boolean` | `false` | Whether the auxiliary item renders in the active state. |
| `enabled` | `Boolean` | `true` | Enables click and focus interaction. |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | Matches label visibility and row height with the main rail. |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | Matches `Tile` or `Pill` press/active indicator geometry. |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | Matches solid or translucent active indicator styling. |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected)` | Color tokens for the footer item. |

### MochiNavigationRailDefaults

| Name | Value | Description |
|---|---|---|
| `Style` | `MochiNavigationRailStyle.Docked` | Default rail container style. |
| `Indicator` | `MochiNavigationRailIndicator.Tile` | Default selected indicator shape. |
| `SolidSelected` | `true` | Default solid elevated selection mode. |
| `Width` | `88dp` | Default rail width. |
| `MinItemHeight` | `52dp` | Minimum destination height. |
| `TileWidth` | `64dp` | Width of the `Tile` indicator. |
| `TileHeight` | `60dp` | Baseline height of the labeled `Tile` indicator. |
| `TileIconOnlyHeight` | `56dp` | Height of the `Tile` indicator in icon-only mode. |
| `TileCornerRadius` | `18dp` | Continuous G2 corner radius of the `Tile` indicator. |
| `IndicatorWidth` | `56dp` | Width of the `Pill` indicator. |
| `IndicatorHeight` | `32dp` | Height of the `Pill` indicator when labels are shown. |
| `DividerWidth` | `32dp` | Width of group dividers. |
| `Padding` | `8dp` | Outer content inset. |
| `colors(solidSelected, style, ...)` | `MochiTabBarColors` | Builds theme-aware light/dark colors for solid or translucent selection across `Docked` and `Floating` styles. |
