# Navigation rail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navigation-rail.md)

`ui.feice.mochi.navigation`

The [root tab scaffold](tabbar.md) displays `MochiNavigationRail` at available widths of `600dp` or more. It handles safe insets, selection and reselecting a tab to scroll to the top. The rail uses the theme’s bar material. A droplet trails the indicator on solid bars. Pressing a glass bar reveals a lens. It brings the selected item into view when the selection or viewport size changes. For a drawer see [Sidebar](sidebar.md).

When using the rail on its own, place it beside the content in a row with bounded height and handle window insets in the host. Keep the selected index outside any width branch.

Drag vertically from the current item and release over a destination to select it. When all items fit, the drag can start anywhere on the rail. In a short window, dragging from another item scrolls the list. Cancelling the gesture returns the indicator to the original item. Disabling the rail also disables scrolling.

Pass a pair of `ImageVector` icons to morph between outlines with `MochiMorphIcon` on solid rails. A single icon serves both states. Glass rails prefer the filled variant. Custom icon slots use a blur transition. Labels use `MochiBlurText` when their text changes.

```kotlin
val photo = requireNotNull(rememberMochiLucideIcon("image", MochiIconStyle.Outline))
val selectedPhoto = requireNotNull(rememberMochiLucideIcon("image", MochiIconStyle.Filled))
val destinations = persistentListOf(
    MochiTabItem("Photos", photo, selectedPhoto),
    MochiTabItem("Videos") { MochiLucideIcon("film", tint = it) },
)
var index by rememberSaveable { mutableIntStateOf(0) }
Row(Modifier.fillMaxSize()) {
    MochiNavigationRail(destinations, index, onSelect = { index = it })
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

| Name | Value | Description |
|---|---|---|
| `MochiNavigationRailDefaults.Width` | `88dp` | Rail width. |
| `MinItemHeight` | `52dp` | Minimum destination height. |
| `Padding` | `8dp` | Content inset. |
