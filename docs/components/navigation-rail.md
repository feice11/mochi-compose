# Navigation rail

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/navigation-rail.md)

`ui.feice.mochi.navigation`

Place `MochiNavigationRail` beside the content in a bounded row. The host handles window insets. Keep the selected index outside the width branch so [the tab bar](tabbar.md) and rail can share destinations. The rail uses a solid background and scrolls vertically in short windows. For a drawer see [Sidebar](sidebar.md).

```kotlin
val destinations = persistentListOf(
    MochiTabItem("Photos") { MochiLucideIcon("image", tint = it) },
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
| `onSelect` | `(Int) -> Unit` | — | Returns the tapped index. The caller owns selection. |
| `modifier` | `Modifier` | `Modifier` | Applied to the root. |
| `enabled` | `Boolean` | `true` | Allow selection. |
| `showLabels` | `Boolean` | `true` | Hidden labels remain accessible. |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | Shared with the tab bar. |

| Name | Value | Description |
|---|---|---|
| `MochiNavigationRailDefaults.Width` | `88dp` | Rail width. |
| `MinItemHeight` | `52dp` | Minimum destination height. |
| `Padding` | `8dp` | Content inset. |
