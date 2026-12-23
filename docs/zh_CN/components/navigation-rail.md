# 常驻侧栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/navigation-rail.md)

`ui.feice.mochi.navigation.MochiNavigationRail` 用于在平板、横屏手机与桌面窗口（可用宽度 `600dp` 及以上）提供起始侧常驻一级导航。

[根页标签脚手架](tabbar.md)在可用宽度达到 `600dp` 时自动切换为 `MochiNavigationRail`，并处理安全区、标签选择和重选回顶。`MochiNavigationRail` 与底部 `MochiTabBar` 共用同一套配色令牌（`MochiTabBarDefaults.colors()`）、`MochiTabBarBehavior`、`MochiTabItem`（含 `selectedIcon` 实心图标）以及弹簧形变动效引擎：

- **同心圆角与同源配色**：**选中指示块不加阴影与描边，配色与底栏同源，外框圆角由间距推导保持同心**。`solidSelected = true` 时，选中指示块直接使用与底栏一致的 `secondaryContainer` 实色底（继承莫奈动态取色，在 Mochi / iOS / Nothing 三套外观下均与底栏选中态同色同质感），选中图标与文字取 `LocalMochiControlPalette.current?.tabSelected ?: onSecondaryContainer`（玻璃栏下同底栏取 `primary`）；`solidSelected = false` 时不画底块（`Color.Transparent`），图标与文字采用强调色。实心与非实心指示块均不绘制阴影或描边；`Floating` 悬浮外框仅保留与底栏同档的 `MochiTheme.shadows.raised` 柔和双层阴影，外框与键盘焦点环圆角均由运行时实际测量的内层半径加最小间距推导（`outerRadius = innerRadius + actualMinGap`），不写死常量。液态玻璃主题下，`Docked` 侧栏与页面、横跨的顶栏共用同一块底面，选中块为实色；`Floating` 才使用玻璃。按压辉光仅跟随并裁剪在被按的单条目轮廓内，按下方空白区域不点亮整条侧栏。
- **默认外观与底栏派生预设（`MochiNavigationRailPreset`）**：默认采用 `MochiNavigationRailDefaults.DefaultPreset`（即 `PillPreset`：`Docked + Pill + 仅选中项显示文字 selectedLabelOnly = true + 实心`）——贴紧起始边通高排布，选中块为与原版一致的 `56dp × 32dp`（仅图标模式下 `56dp × 36dp`）连续圆角胶囊，仅当前选中项在胶囊下方显示标签，未选中项仅显示居中线框图标。`MochiNavigationRailDefaults` 同时提供 5 套由底栏规则派生的具名预设：`PillPreset`（默认底栏同款胶囊）、`TilePreset`（`64dp` 宽、`18dp` G2 圆角实心方块包裹图标与全部文字）、`FloatingPreset`（垂直居中悬浮同心包裹容器 + 底栏同款胶囊）、`IconOnlyPreset`（贴边纯图标胶囊）与 `AccentOnlyPreset`（强调色文字无底块）。
- **可连续打断的平滑过渡**：跨多项切换时选中块沿用与底栏一致的弹簧平移与拉伸收回，点击当帧即有反馈，飞行中途可随时打断而不回抽；切换各套预设或单独调整 `Docked / Floating`、`Tile / Pill`、`solidSelected` 与文字档位时均平滑过渡，不瞬切。选中项或视口尺寸改变时，侧栏会将当前项滚入可见区域。抽屉见[侧边栏](sidebar.md)。

单独使用时，将侧栏和正文放在高度有限的同一行，由宿主处理系统栏边距。通过 `dividersAfter` 可在指定索引后插入分组短分隔线，通过 `footer` 与 `MochiNavigationRailItem` 可在侧栏底部固定辅助入口（如设置）。需要切换布局时，在宽度判断之外保存选中位置。

从当前项上下拖动，松手选中指尖所在项。全部项目都放得下时，可从任一项起拖。高度不足时，从其他项起拖滚动列表。取消拖动时选中块回到原项。禁用后不能点按、拖选或滚动。

传一对 `ImageVector` 时，选中态用 `MochiMorphIcon` 在线框与实心轮廓间平滑变形；只传一个图标时沿用该图标。自定义图标插槽切换时以模糊交叉淡入过渡，标签文本变化用 `MochiBlurText`。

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
        preset = MochiNavigationRailDefaults.DefaultPreset,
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
| `preset` | `MochiNavigationRailPreset` | （预设重载必填） | 一步应用 `MochiNavigationRailDefaults` 中的底栏派生组合预设（`style`、`indicator`、`solidSelected`、`behavior`）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于侧栏根容器。 |
| `enabled` | `Boolean` | `true` | 是否允许点击、竖向拖选与滚动。 |
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | 与 `MochiTabBar` 共用：默认仅选中项显示文字（`selectedLabelOnly = true`），也可切为全部文字（`selectedLabelOnly = false`）或仅图标（`MochiTabBarDefaults.iconOnlyBehavior()`）。 |
| `style` | `MochiNavigationRailStyle` | `MochiNavigationRailDefaults.Style` | `Docked` 为贴边通高默认样式，`Floating` 为垂直居中悬浮同心容器。 |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | `Pill`（默认）为与底栏同源的 `56dp × 32dp` 胶囊，`Tile` 为同时包住图标与文字的 `64dp` 宽连续圆角方块。 |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | `true` 时使用与底栏一致的不透明 `secondaryContainer` 底块（零阴影零描边）；`false` 时不画底块并以强调色高亮图标与文字。 |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected, style)` | 与 `MochiTabBarDefaults.colors()` 同源的容器、选中块、选中/未选中前景色、阴影与角标配色。 |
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
| `behavior` | `MochiTabBarBehavior` | `MochiNavigationRailDefaults.behavior()` | 与主导航保持一致的文字显示规则（默认仅选中显示文字）与行高。 |
| `indicator` | `MochiNavigationRailIndicator` | `MochiNavigationRailDefaults.Indicator` | 与主导航一致的 `Pill` 或 `Tile` 按压/选中几何形状。 |
| `solidSelected` | `Boolean` | `MochiNavigationRailDefaults.SolidSelected` | 与主导航一致的实心底块或无底块强调色样式。 |
| `colors` | `MochiTabBarColors` | `MochiNavigationRailDefaults.colors(solidSelected)` | 底部辅助项配色。 |

### MochiNavigationRailDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Style` | `MochiNavigationRailStyle.Docked` | 默认容器样式。 |
| `Indicator` | `MochiNavigationRailIndicator.Pill` | 默认选中块形状（原版胶囊）。 |
| `SolidSelected` | `true` | 默认启用与底栏同色的实心选中底块。 |
| `DefaultPreset` / `PillPreset` | `MochiNavigationRailPreset` | 默认预设：贴边通高 + 原尺寸胶囊 + 实心底块 + 仅选中项显示文字。 |
| `TilePreset` | `MochiNavigationRailPreset` | 实心方块预设：贴边通高 + `64dp` G2 圆角方块包裹图标与文字 + 全部显示文字。 |
| `FloatingPreset` | `MochiNavigationRailPreset` | 悬浮包裹预设：垂直居中悬浮同心容器 + 底栏同款胶囊 + 仅选中项显示文字。 |
| `IconOnlyPreset` | `MochiNavigationRailPreset` | 纯图标预设：贴边通高 + 居中胶囊 + 隐藏全部文字。 |
| `AccentOnlyPreset` | `MochiNavigationRailPreset` | 强调色无底块预设：贴边通高 + 无选中底块 + 强调色图标与选中文字。 |
| `behavior(showLabels = true, selectedLabelOnly = true)` | `MochiTabBarBehavior` | 默认返回 `selectedLabelOnly = true` 的底栏共用行为配置。 |
| `Width` | `88dp` | 侧栏默认宽度。 |
| `MinItemHeight` | `52dp` | 目的地最小高度。 |
| `TileWidth` | `64dp` | `Tile` 选中方块宽度。 |
| `TileHeight` | `60dp` | 带文字时 `Tile` 选中方块的基准高度。 |
| 仅选中项显示文字时的行高 | `60dp` / `52dp` | 选中项 `60dp`，其余 `52dp`。切换时文字从图标下方滑出，上下项跟着让开或合拢。 |
| `TileIconOnlyHeight` | `56dp` | 仅图标时 `Tile` 选中方块的高度。 |
| `TileCornerRadius` | `18dp` | `Tile` 选中方块的 G2 连续圆角半径。 |
| `IndicatorWidth` | `56dp` | `Pill` 选中胶囊宽度。 |
| `IndicatorHeight` | `32dp` | 带文字时 `Pill` 选中胶囊高度（仅图标时为 `36dp`）。 |
| `DividerWidth` | `32dp` | 分组短分隔线宽度。 |
| `Padding` | `8dp` | 内容外边距。 |
| `colors(solidSelected = SolidSelected, style = Style, container, indicator, selectedContent, content, shadow, badge, onBadge)` | `MochiTabBarColors` | 委托 `MochiTabBarDefaults.colors()`（`MochiDefaults.selectedIndicator()` 与 `selectedContent(glass)`）生成莫奈/外观配色；纯色 `Docked` 默认无阴影（`Color.Transparent`），`Floating` 使用 `MochiTheme.colorScheme.shadow`。 |
