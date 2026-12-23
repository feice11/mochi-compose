# Navigation rail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navigation-rail.md)

`ui.feice.mochi.navigation.MochiNavigationRail` provides persistent side-rail root navigation on tablets, landscape phones, and desktop windows (`600dp` or wider).

The [root tab scaffold](tabbar.md) displays `MochiNavigationRail` automatically at available widths of `600dp` or more, handling safe insets, selection, and reselect-to-top. `MochiNavigationRail` shares color tokens (`MochiTabBarDefaults.colors()`), `MochiTabBarBehavior`, `MochiTabItem` (including `selectedIcon`), and the spring indicator motion engine with `MochiTabBar`:

- **Concentric corners and shared selection tokens**: **Selection indicators never add drop shadows or borders, derive their colors from the same source as `MochiTabBar`, and derive outer corner radii from the runtime-measured gap to remain concentric**. When `solidSelected = true`, the indicator uses the exact `secondaryContainer` fill of `MochiTabBar` (inheriting Monet dynamic colors and matching `MochiTabBar` across Mochi, iOS, and Nothing appearances), with `LocalMochiControlPalette.current?.tabSelected ?: onSecondaryContainer` (`primary` on glass bars) for the active icon and label; when `solidSelected = false`, no background block is drawn (`Color.Transparent`) while active icons and labels render in the accent color. Neither solid nor non-solid indicators draw shadows or strokes; the `Floating` outer container uses the exact same `MochiTheme.shadows.raised` shadow tier as `MochiTabBar`, and both the floating container corner radius and keyboard focus ring radius equal `innerRadius + actualMinGap` computed at runtime without hardcoded constants. Press glow tracks and clips strictly to the pressed item contour without lighting up empty rail space.
- **Default appearance and tab-derived presets (`MochiNavigationRailPreset`)**: Defaults to `MochiNavigationRailDefaults.DefaultPreset` (`PillPreset`: `Docked + Pill + selectedLabelOnly = true + Solid`) — full-height edge-docked layout with the original `56dp × 32dp` (`56dp × 36dp` in icon-only mode) continuous capsule, showing the label only below the active item while unselected items center their outline icons. `MochiNavigationRailDefaults` provides five named presets derived from `MochiTabBar` rules: `PillPreset` (default tab-style capsule), `TilePreset` (`64dp`-wide `18dp` G2 solid tile wrapping icon and all labels), `FloatingPreset` (vertically centered concentric floating container with tab capsule), `IconOnlyPreset` (docked icon-only capsule), and `AccentOnlyPreset` (accent icon and label without a background block).
- **Glass themes**: a `Docked` rail shares one surface with the page and the top bar above it, with a solid selected pill. Only `Floating` uses glass.
- **Continuous interruptible motion**: Cross-destination selection stretches and settles along the same spring as `MochiTabBar`, responds on the press frame, and can be interrupted mid-flight without snapping backward. Switching between presets or individual `Docked` / `Floating`, `Tile` / `Pill`, `solidSelected`, and label options animates smoothly without instant cuts. It brings the selected item into view when the selection or viewport size changes. For a drawer see [Sidebar](sidebar.md).

When using the rail on its own, place it beside the content in a row with bounded height and handle window insets in the host. Pass `dividersAfter` to insert short group dividers after specific item indices, and use `footer` with `MochiNavigationRailItem` to pin auxiliary actions (such as Settings) at the bottom of the rail. Keep the selected index outside any width branch.

Drag vertically from the current item and release over a destination to select it. When all items fit, the drag can start anywhere on the rail. In a short window, dragging from another item scrolls the list. Cancelling the gesture returns the indicator to the original item. Disabling the rail also disables scrolling.

Pass a pair of `ImageVector` icons to morph between outlines and filled shapes with `MochiMorphIcon` when active. A single icon serves both states. Custom icon slots use a blur crossfade transition, and labels use `MochiBlurText` when their text changes.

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
        preset = MochiNavigationRailDefaults.DefaultPreset,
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
| `preset` | `MochiNavigationRailPreset` | (required in preset overload) | Applies a tab-derived preset (`style`, `indicator`, `solidSelected`, `behavior`) from `MochiNavigationRailDefaults`. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root rail column. |
| `enabled` | `Boolean` | `true` | Enables tap, vertical drag selection, and scrolling. |
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | Shared with `MochiTabBar`; defaults to selected label only (`selectedLabelOnly = true`), and also supports all labels (`selectedLabelOnly = false`) or icon-only (`MochiTabBarDefaults.iconOnlyBehavior()`). |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` for a full-height edge-docked rail, or `Floating` for a vertically centered concentric floating container. |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | `Pill` (default) for the original `56dp × 32dp` icon capsule, or `Tile` for a `64dp`-wide continuous rounded rectangle wrapping icon and label. |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | `true` for an opaque `secondaryContainer` block matching `MochiTabBar` (zero shadow, zero border); `false` for no block with accent-colored icon and label. |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected, style)` | Container, indicator, active/inactive foreground, shadow, and badge colors derived from `MochiTabBarDefaults.colors()`. |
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
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | Matches label visibility (selected label only by default) and row height with the main rail. |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | Matches `Pill` or `Tile` press/active indicator geometry. |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | Matches solid indicator block or accent-only styling. |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected)` | Color tokens for the footer item. |

### MochiNavigationRailDefaults

| Name | Value | Description |
|---|---|---|
| `Style` | `MochiNavigationRailStyle.Docked` | Default rail container style. |
| `Indicator` | `MochiNavigationRailIndicator.Pill` | Default selected indicator shape (original capsule). |
| `SolidSelected` | `true` | Default solid `secondaryContainer` selection mode. |
| `DefaultPreset` / `PillPreset` | `MochiNavigationRailPreset` | Default preset: docked full-height + original pill + solid block + selected label only. |
| `TilePreset` | `MochiNavigationRailPreset` | Solid tile preset: docked full-height + `64dp` G2 rounded rectangle wrapping icon and label + all labels. |
| `FloatingPreset` | `MochiNavigationRailPreset` | Floating wrapper preset: vertically centered concentric floating container + tab capsule + selected label only. |
| `IconOnlyPreset` | `MochiNavigationRailPreset` | Icon-only preset: docked full-height + centered capsule + labels hidden. |
| `AccentOnlyPreset` | `MochiNavigationRailPreset` | Accent-only preset: docked full-height + no background block + accent icon and selected label. |
| `behavior(showLabels = true, selectedLabelOnly = true)` | `MochiTabBarBehavior` | Returns the shared behavior with `selectedLabelOnly = true` by default. |
| `Width` | `88dp` | Default rail width. |
| `MinItemHeight` | `52dp` | Minimum destination height. |
| `TileWidth` | `64dp` | Width of the `Tile` indicator. |
| `TileHeight` | `60dp` | Baseline height of the labeled `Tile` indicator. |
| Row height with labels on the selected item only | `60dp` / `52dp` | `60dp` for the selected item, `52dp` for the rest. On selection the label slides out from under the icon and the neighbors move apart or close up. |
| `TileIconOnlyHeight` | `56dp` | Height of the `Tile` indicator in icon-only mode. |
| `TileCornerRadius` | `18dp` | Continuous G2 corner radius of the `Tile` indicator. |
| `IndicatorWidth` | `56dp` | Width of the `Pill` indicator. |
| `IndicatorHeight` | `32dp` | Height of the `Pill` indicator when labels are shown (`36dp` in icon-only mode). |
| `DividerWidth` | `32dp` | Width of group dividers. |
| `Padding` | `8dp` | Outer content inset. |
| `colors(solidSelected = SolidSelected, style = Style, container, indicator, selectedContent, content, shadow, badge, onBadge)` | `MochiTabBarColors` | Delegates to `MochiTabBarDefaults.colors()` (`MochiDefaults.selectedIndicator()` and `selectedContent(glass)`), keeping `Docked` solid rails shadowless (`Color.Transparent`) and `Floating` rails on `MochiTheme.colorScheme.shadow`. |
