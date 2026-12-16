# 常驻侧栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navigation-rail.md)

`ui.feice.mochi.navigation`

[根页标签脚手架](tabbar.md)在可用宽度达到 `600dp` 时自动显示 `MochiNavigationRail`，并处理安全区、标签选择和重选回顶。侧栏沿用主题的栏材质。实色栏的选中块拖着尾滴移动，玻璃栏按下时显示透镜。选中项或视口尺寸改变时，侧栏会将当前项滚入可见区域。抽屉见[侧边栏](sidebar.md)。

单独使用时，将侧栏和正文放在高度有限的同一行，由宿主处理系统栏边距。需要切换布局时，在宽度判断之外保存选中位置。

从当前项上下拖动，松手选中指尖所在项。全部项目都放得下时，可从任一项起拖。高度不足时，从其他项起拖滚动列表。取消拖动时选中块回到原项。禁用后不能点按、拖选或滚动。

传一对 `ImageVector` 时，实色侧栏用 `MochiMorphIcon` 切换轮廓。只传一个图标时沿用它。玻璃栏优先使用实心图标。自定义图标插槽保留，切换时以模糊过渡，标签文本变化用 `MochiBlurText`。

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

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | 标题、图标与角标。 |
| `selectedIndex` | `Int` | — | 从 0 开始，越界时无选中项。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击或拖选的位置，选中状态由调用方保存。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择。 |
| `showLabels` | `Boolean` | `true` | 隐藏标题时仍保留读屏名称。 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 复用标签栏配色。 |

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiNavigationRailDefaults.Width` | `88dp` | 侧栏宽度。 |
| `MinItemHeight` | `52dp` | 目的地最小高度。 |
| `Padding` | `8dp` | 内容边距。 |
