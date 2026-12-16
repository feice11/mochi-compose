# 常驻侧栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navigation-rail.md)

`ui.feice.mochi.navigation`

[根页标签脚手架](tabbar.md)在可用宽度达到 `600dp` 时自动显示 `MochiNavigationRail`，并处理安全区、标签选择和重选回顶。`MochiNavigationRail` 与底部 `MochiTabBar` 共用同一套 `MochiTabBarBehavior`、`MochiTabItem`（含 `selectedIcon` 实心图标）以及弹簧形变动效引擎：

- **默认外观（`Docked + Tile + 全部文字 + 实心`）**：`MochiNavigationRailStyle.Docked` 让侧栏贴紧起始边通高排布，项目自顶部向下排列，图标在上、文字在下，背景与页面画布融为一体（玻璃主题下使用栏玻璃材质）。`MochiNavigationRailIndicator.Tile` 用宽 `64dp`、`18dp` G2 连续曲率圆角方块同时包住图标与文字。`solidSelected = true` 时，选中块采用比侧栏背景亮一档的不透明实色底并带极细描边，自动平滑变形至 `selectedIcon` 实心图标，选中项图标与文字使用 `onSurface` 主前景色；未选中项统一使用 `onSurfaceVariant` 次要灰且无底块。
- **可调变体**：传 `style = MochiNavigationRailStyle.Floating` 可切换为垂直居中的独立悬浮容器（玻璃主题下与底栏共用液态玻璃与按压透镜）；传 `indicator = MochiNavigationRailIndicator.Pill` 可切换为仅包住图标的小胶囊（`56dp × 32dp`）；传 `solidSelected = false` 可改为淡强调色半透明底并保持线框图标；通过 `behavior`（`MochiTabBarDefaults.behavior()`、`MochiTabBarDefaults.behavior(selectedLabelOnly = true)` 或 `MochiTabBarDefaults.iconOnlyBehavior()`）可在「全部显示文字」「仅选中项显示文字」「仅图标」三档之间切换。
- **可连续打断的平滑过渡**：跨多项切换时选中块沿用与底栏一致的弹簧平移与拉伸收回，点击当帧即有反馈，飞行中途可随时打断而不回抽；切换 `Docked / Floating`、`Tile / Pill`、`solidSelected` 与文字档位时均平滑过渡，不瞬切。选中项或视口尺寸改变时，侧栏会将当前项滚入可见区域。抽屉见[侧边栏](sidebar.md)。

单独使用时，将侧栏和正文放在高度有限的同一行，由宿主处理系统栏边距。通过 `dividersAfter` 可在指定索引后插入分组短分隔线，通过 `footer` 与 `MochiNavigationRailItem` 可在侧栏底部固定辅助入口（如设置）。需要切换布局时，在宽度判断之外保存选中位置。

从当前项上下拖动，松手选中指尖所在项。全部项目都放得下时，可从任一项起拖。高度不足时，从其他项起拖滚动列表。取消拖动时选中块回到原项。禁用后不能点按、拖选或滚动。

传一对 `ImageVector` 时，`solidSelected = true` 下用 `MochiMorphIcon` 在线框与实心轮廓间平滑变形；只传一个图标时沿用该图标。自定义图标插槽切换时以模糊交叉淡入过渡，标签文本变化用 `MochiBlurText`。

```kotlin
val home = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Outline))
val selectedHome = requireNotNull(rememberMochiLucideIcon("house", MochiIconStyle.Filled))
val destinations = persistentListOf(
    MochiTabItem("主页", home, selectedHome),
    MochiTabItem("发现") { MochiLucideIcon("compass", tint = it) },
    MochiTabItem("资料库") { MochiLucideIcon("folder", tint = it) },
)
val settings = MochiTabItem("设置") { MochiLucideIcon("sliders-horizontal", tint = it) }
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
        footer = { MochiNavigationRailItem(settings, onClick = { /* 打开设置 */ }) },
    )
    MochiBlurText(destinations[index].label, Modifier.weight(1f))
}
```

### MochiNavigationRail 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiTabItem>` | — | 目的地标题、线框/实心图标与角标。 |
| `selectedIndex` | `Int` | — | 从 0 开始的选中索引，越界时无选中项。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击或竖向拖选选中的索引，状态由调用方持有。 |
| `modifier` | `Modifier` | `Modifier` | 作用于侧栏根容器。 |
| `enabled` | `Boolean` | `true` | 是否允许点击、竖向拖选与滚动。 |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | 与 `MochiTabBar` 共用：控制全部显示文字（`showLabels = true`）、仅选中项显示文字（`selectedLabelOnly = true`）或仅图标（`MochiTabBarDefaults.iconOnlyBehavior()`），以及弹性拉伸与触感档位。 |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` 为贴边通高默认样式，`Floating` 为垂直居中悬浮容器。 |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | `Tile` 为同时包住图标与文字的连续圆角方块，`Pill` 为仅包住图标的小胶囊。 |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | `true` 时使用不透明抬升实色底、实心 `selectedIcon` 与 `onSurface` 主前景色；`false` 时使用淡强调色半透明底与线框图标。 |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected, style)` | 容器、选中块、选中/未选中前景色、阴影与角标配色。 |
| `dividersAfter` | `Set<Int>` | `emptySet()` | 在所列索引项目下方插入分组短分隔线。 |
| `footer` | `(@Composable ColumnScope.() -> Unit)?` | `null` | 固定在侧栏底部的辅助项插槽（配合 `MochiNavigationRailItem`）。 |

### MochiNavigationRailItem 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `item` | `MochiTabItem` | — | 底部辅助项的标题、图标与可选角标。 |
| `onClick` | `() -> Unit` | — | 点击或键盘激活时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 作用于条目容器。 |
| `selected` | `Boolean` | `false` | 该辅助项是否处于激活选中态。 |
| `enabled` | `Boolean` | `true` | 是否允许点击与聚焦。 |
| `behavior` | `MochiTabBarBehavior` | `MochiTabBarDefaults.behavior()` | 与主导航保持一致的文字显示规则与行高。 |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | 与主导航一致的 `Tile` 或 `Pill` 按压/选中几何形状。 |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | 与主导航一致的实心或半透明选中样式。 |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected)` | 底部辅助项配色。 |

### MochiNavigationRailDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Style` | `MochiNavigationRailStyle.Docked` | 默认容器样式。 |
| `Indicator` | `MochiNavigationRailIndicator.Tile` | 默认选中块形状。 |
| `SolidSelected` | `true` | 默认启用实心选中样式。 |
| `Width` | `88dp` | 侧栏默认宽度。 |
| `MinItemHeight` | `52dp` | 目的地最小高度。 |
| `TileWidth` | `64dp` | `Tile` 选中方块宽度。 |
| `TileHeight` | `60dp` | 带文字时 `Tile` 选中方块的基准高度。 |
| `TileIconOnlyHeight` | `56dp` | 仅图标时 `Tile` 选中方块的高度。 |
| `TileCornerRadius` | `18dp` | `Tile` 选中方块的 G2 连续圆角半径。 |
| `IndicatorWidth` | `56dp` | `Pill` 选中胶囊宽度。 |
| `IndicatorHeight` | `32dp` | 带文字时 `Pill` 选中胶囊高度。 |
| `DividerWidth` | `32dp` | 分组短分隔线宽度。 |
| `Padding` | `8dp` | 内容外边距。 |
| `colors(solidSelected, style, ...)` | `MochiTabBarColors` | 按当前浅色/深色主题、`style` 与 `solidSelected` 生成常驻侧栏配色。 |
