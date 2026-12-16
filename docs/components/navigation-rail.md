# Navigation rail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navigation-rail.md)

`ui.feice.mochi.navigation`

The [root tab scaffold](tabbar.md) displays `MochiNavigationRail` at available widths of `600dp` or more. It handles safe insets, selection and reselecting a tab to scroll to the top. By default `MochiNavigationRailStyle.Docked` docks the rail flush to the leading edge across the full height with top-aligned destinations, icons above labels, and a background integrated into the page canvas (using the theme's bar glass material when glass is enabled); pass `MochiNavigationRailStyle.Floating` for a vertically centered floating capsule container. On solid rails a `56dp × 32dp` continuous capsule indicator wraps the icon with a trailing droplet, while pressing a glass rail reveals a lens, with continuous interruptible motion throughout. It brings the selected item into view when the selection or viewport size changes. For a drawer see [Sidebar](sidebar.md).

When using the rail on its own, place it beside the content in a row with bounded height and handle window insets in the host. Pass `dividersAfter` to insert short group dividers after specific item indices, and use `footer` with `MochiNavigationRailItem` to pin auxiliary actions (such as Settings) at the bottom of the rail. Keep the selected index outside any width branch.

Drag vertically from the current item and release over a destination to select it. When all items fit, the drag can start anywhere on the rail. In a short window, dragging from another item scrolls the list. Cancelling the gesture returns the indicator to the original item. Disabling the rail also disables scrolling.

Pass a pair of `ImageVector` icons to morph between outlines with `MochiMorphIcon` on solid rails. A single icon serves both states. Glass rails prefer the filled variant. Custom icon slots use a blur transition. Labels use `MochiBlurText` when their text changes.

```kotlin
val photo = requireNotNull(rememberMochiLucideIcon("image", MochiIconStyle.Outline))
val selectedPhoto = requireNotNull(rememberMochiLucideIcon("image", MochiIconStyle.Filled))
val destinations = persistentListOf(
    MochiTabItem("Photos", photo, selectedPhoto),
    MochiTabItem("Videos") { MochiLucideIcon("film", tint = it) },
    MochiTabItem("Files") { MochiLucideIcon("folder", tint = it) },
)
val settings = MochiTabItem("Settings") { MochiLucideIcon("settings", tint = it) }
var index by rememberSaveable { mutableIntStateOf(0) }
Row(Modifier.fillMaxSize()) {
    MochiNavigationRail(
        items = destinations,
        selectedIndex = index,
        onSelect = { index = it },
        dividersAfter = setOf(1),
        footer = { MochiNavigationRailItem(settings, onClick = { /* open settings */ }) },
    )
    MochiBlurText(destinations[index].label, Modifier.weight(1f))
}
```

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | Labels, icons and badges. |
| `selectedIndex` | `Int` | — | Zero-based. An invalid index leaves all items unselected. |
| `onSelect` | `(Int) -> Unit` | — | Returns the index selected by tap or drag. The caller owns selection. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `enabled` | `Boolean` | `true` | Allow selection. |
| `showLabels` | `Boolean` | `true` | Hidden labels remain accessible. |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | Shared with the tab bar. |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` for a full-height edge-docked rail, or `Floating` for a centered floating capsule. |
| `dividersAfter` | `Set<Int>` | `emptySet()` | Inserts a short group divider below each listed item index. |
| `footer` | `(@Composable ColumnScope.() -> Unit)?` | `null` | Bottom-pinned slot for auxiliary items (pair with `MochiNavigationRailItem`). |

| Name | Value | Description |
|---|---|---|
| `MochiNavigationRailDefaults.Style` | `MochiNavigationRailStyle.Docked` | Default rail appearance. |
| `Width` | `88dp` | Rail width. |
| `MinItemHeight` | `52dp` | Minimum destination height. |
| `IndicatorWidth` | `56dp` | Selected capsule width in docked style. |
| `IndicatorHeight` | `32dp` | Selected capsule height in docked style. |
| `DividerWidth` | `32dp` | Group divider width. |
| `Padding` | `8dp` | Content inset. |
