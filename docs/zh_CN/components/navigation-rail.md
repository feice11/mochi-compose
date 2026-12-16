# 常驻侧栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navigation-rail.md)

`ui.feice.mochi.navigation`

[根页标签脚手架](tabbar.md)在可用宽度达到 `600dp` 时自动显示 `MochiNavigationRail`，并处理安全区、标签选择和重选回顶。默认采用 `MochiNavigationRailStyle.Docked` 贴边通高样式：侧栏贴紧起始边、从顶部向底部排列项目，图标在上、标签在下，背景融入页面画布（玻璃主题下使用栏玻璃材质）；传 `MochiNavigationRailStyle.Floating` 可切换为垂直居中的独立胶囊容器。实色栏的 `56dp × 32dp` 连续圆角胶囊指示器包裹图标并拖着尾滴平移，玻璃栏按下时显示透镜，动画随时可连续打断。选中项或视口尺寸改变时，侧栏会将当前项滚入可见区域。抽屉见[侧边栏](sidebar.md)。

单独使用时，将侧栏和正文放在高度有限的同一行，由宿主处理系统栏边距。通过 `dividersAfter` 可在指定索引后插入分组短分隔线，通过 `footer` 与 `MochiNavigationRailItem` 可在侧栏底部固定辅助入口（如设置）。需要切换布局时，在宽度判断之外保存选中位置。

从当前项上下拖动，松手选中指尖所在项。全部项目都放得下时，可从任一项起拖。高度不足时，从其他项起拖滚动列表。取消拖动时选中块回到原项。禁用后不能点按、拖选或滚动。

传一对 `ImageVector` 时，实色侧栏用 `MochiMorphIcon` 切换轮廓。只传一个图标时沿用它。玻璃栏优先使用实心图标。自定义图标插槽保留，切换时以模糊过渡，标签文本变化用 `MochiBlurText`。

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

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | 标题、图标与角标。 |
| `selectedIndex` | `Int` | — | 从 0 开始，越界时无选中项。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击或拖选的位置，选中状态由调用方保存。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择。 |
| `showLabels` | `Boolean` | `true` | 隐藏标题时仍保留读屏名称。 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 复用标签栏配色。 |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` 为贴边通高默认外观，`Floating` 为居中悬浮胶囊。 |
| `dividersAfter` | `Set<Int>` | `emptySet()` | 在对应索引的项目下方插入分组短分隔线。 |
| `footer` | `(@Composable ColumnScope.() -> Unit)?` | `null` | 固定在侧栏底部的辅助项插槽（可配合 `MochiNavigationRailItem`）。 |

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiNavigationRailDefaults.Style` | `MochiNavigationRailStyle.Docked` | 默认外观样式。 |
| `Width` | `88dp` | 侧栏宽度。 |
| `MinItemHeight` | `52dp` | 目的地最小高度。 |
| `IndicatorWidth` | `56dp` | 贴边样式选中胶囊宽度。 |
| `IndicatorHeight` | `32dp` | 贴边样式选中胶囊高度。 |
| `DividerWidth` | `32dp` | 分组分隔线宽度。 |
| `Padding` | `8dp` | 内容边距。 |
