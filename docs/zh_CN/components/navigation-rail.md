# 常驻侧栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navigation-rail.md)

`ui.feice.mochi.navigation`

将 `MochiNavigationRail` 和正文放在高度有限的同一行，宿主处理系统栏边距。在宽度判断之外保存选中位置，窄屏[标签栏](tabbar.md)与宽屏侧栏可共用目的地。侧栏为实色，高度不足时可纵向滚动。抽屉见[侧边栏](sidebar.md)。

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

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | 标题、图标与角标。 |
| `selectedIndex` | `Int` | — | 从 0 开始，越界时无选中项。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击位置，选中状态由调用方保存。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择。 |
| `showLabels` | `Boolean` | `true` | 隐藏标题时仍保留读屏名称。 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 复用标签栏配色。 |

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiNavigationRailDefaults.Width` | `88dp` | 侧栏宽度。 |
| `MinItemHeight` | `52dp` | 目的地最小高度。 |
| `Padding` | `8dp` | 内容边距。 |
