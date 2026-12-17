# 颜色选择

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/color-picker.md)

`MochiColorWell` 与 `MochiColorPickerSheet`（`ui.feice.mochi.picker` 包）用于在底部面板中拾取自定义颜色，`MochiSeedPalette` 与 `MochiSeedSwatch` 用于预览和切换 Material You 动态主题种子色。

`MochiColorPickerSheet` 基于[底部面板](sheet.md)（`MochiSheet`）构建，按 `MochiTheme.materials.sheetGlass`（`sheet ?: bar`）呈现液态玻璃或纯色面板材质。

## 预设色与粘贴色值

页面持有 `MochiSheetState` 时，用 `Modifier.mochiSheetBackdrop(sheet)` 让背景跟随面板缩放。传给 `MochiColorWell` 的 `presets` 固定在最近使用的颜色前。两组去重后共显示至多 8 色。点原色与现色的对比块可还原。

粘贴 `0x800A84FF` 和 `#0A84FF80` 得到相同的半透明蓝色。只有 `0x` 开头的八位值把透明度放在开头。禁用透明度时保留 RGB。

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.picker.MochiColorWell

val sheet = rememberMochiSheetState()
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiColorWell(
    state = sheet,
    color = accent,
    onColorChange = { accent = it },
    presets = listOf(Color(0xFF0A84FF), Color(0xFF248A3D)),
)
```

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.picker.MochiColorPickerSheet
import ui.feice.mochi.picker.MochiColorWell

// 列表行尾色块（内置面板与最近使用记录）
var accent by remember { mutableStateOf(Color(0xFF0A84FF)) }
MochiListSection {
    MochiListRow(
        title = "强调色",
        trailing = {
            MochiColorWell(
                color = accent,
                onColorChange = { accent = it },
                title = "强调色",
            )
        },
    )
}

// 自行管理面板开关与最近使用列表
val sheetState = rememberMochiSheetState(
    detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initial = MochiSheetDetent.Large,
)
MochiColorPickerSheet(
    state = sheetState,
    color = accent,
    onColorChange = { accent = it },
    title = "强调色",
)
```

## 莫奈色板

`MochiSeedPalette` 提供类似 Android「壁纸与风格」的主题种子色选择器。每个圆形色块按当前 `PaletteStyle`（`ui.feice.mochi.theme.PaletteStyle`）预览该种子色生成的整套配色（上半圆为主色 `primary`，左下与右下四分之一圆分别为辅助色 `secondary` 和第三色 `tertiary`）：

```kotlin
import androidx.compose.runtime.remember
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.ThemeController

val controller = remember { ThemeController() }

MochiSeedPalette(
    selected = controller.keyColor,
    onSelect = { controller.keyColor = it },
    style = controller.paletteStyle,
)
```

色块默认直径 `52.dp`，按容器宽度与最小间距（`12.dp`）自动计算列数；每行两端对齐等距排布，末行与上方列保持左对齐。选中的色块向内收缩留出 `3.dp` 间隙，外圈淡入 `2.5.dp` 宽的主色同心环；按压时产生弹性形变，切换种子色时触发刻度轻震，整页主题配色由 `MochiTheme` 插值过渡（详见[主题](../guide/theme.md)）。

开启 `custom = true` 时，末尾追加一枚彩虹加号色块，点击弹出默认展开至 `Large` 档（支持下拉停靠 `Medium` 档）且禁用不透明度的 `MochiColorPickerSheet`。自定义种子色通过 `rememberSaveable` 保存；面板内拖动选色期间仅实时更新该色块预览，实际修改过颜色并关闭面板后才调用 `onSelect` 提交给主题，避免拖动过程中整页高频重组；若先切回预设种子色后再点开自定义面板但未做修改直接关闭，不会将已选预设色误覆盖回旧草稿色。当 `selected` 不在 `seeds` 列表中时，自动映射到末尾彩虹环色块；传入 `null` 表示未选中任何预设或自定义种子色（例如正在跟随系统壁纸取色）。需要单独渲染一枚色块时可直接使用 `MochiSeedSwatch`。

## 参数

### `MochiColorWell`

绘制带外圈彩虹环的圆形当前色块（颜色含透明度时内衬 `1.dp` 内缩棋盘格以消除边缘抗锯齿叠色），具备 `44.dp` 外扩触控热区与弹性按压形变，点击默认以 `Large` 档打开半屏/全屏两档 `MochiColorPickerSheet`，并在关闭面板时将本次颜色按 ARGB 去重记入最近使用列表（最多保留 8 个）。页面自行持有 `state` 的重载可将面板状态传给 `Modifier.mochiSheetBackdrop(state)`，并可通过 `presets` 传入排在最近使用前面的固定预设色。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 内部 `Medium` / `Large`（初始 `Large`） | 可选重载：由页面持有面板状态以便接入 `mochiSheetBackdrop`。 |
| `color` | `Color` | 必填 | 当前选中的颜色。 |
| `onColorChange` | `(Color) -> Unit` | 必填 | 颜色变更回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `title` | `String` | 本地化的「颜色」 | 选色面板顶栏标题及色块无障碍说明。 |
| `supportsAlpha` | `Boolean` | `true` | 是否在面板中显示不透明度滑块并支持透明通道十六进制输入。 |
| `size` | `Dp` | `MochiColorPickerDefaults.WellSize` | 色块视觉直径。 |
| `presets` | `List<Color>` | `emptyList()` | 可选重载（配合 `state`）：固定排在最近使用颜色之前的预设色列表。 |

### `MochiColorPickerSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 必填 | 控制底部面板显隐与档位的状态对象。 |
| `color` | `Color` | 必填 | 当前颜色。 |
| `onColorChange` | `(Color) -> Unit` | 必填 | 颜色变更回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `title` | `String` | 本地化的「颜色」 | 面板顶栏标题。 |
| `supportsAlpha` | `Boolean` | `true` | 是否显示不透明度渐变滑块（`0%..100%`）并支持 8 位 `#RRGGBBAA` 输入。 |
| `recents` | `List<Color>` | `emptyList()` | 底部横向滚动展示的最近使用颜色列表（最多取前 `MochiColorPickerDefaults.RecentCount` 项）。 |
| `onDismiss` | `() -> Unit` | `{}` | 面板收起后的回调。 |

### `MochiSeedPalette`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Color?` | 必填 | 当前选中的种子色；不在 `seeds` 中时归入末尾自定义色块，为 `null` 时全部未选中。 |
| `onSelect` | `(Color) -> Unit` | 必填 | 选定新种子色（或修改后的自定义面板关闭提交）后的回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符。 |
| `seeds` | `ImmutableList<Color>` | `MochiSeedPaletteDefaults.Seeds` | 预设种子色列表。 |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | 生成色块三色预览所用的取色风格，应与 `ThemeController.paletteStyle` 保持一致。 |
| `custom` | `Boolean` | `true` | 是否在末尾追加打开选色面板的自定义色块。 |
| `swatchSize` | `Dp` | `MochiSeedPaletteDefaults.SwatchSize` | 单个色块的直径。 |

### `MochiSeedSwatch`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `seed` | `Color?` | 必填 | 种子色；为 `null` 时绘制彩虹圆盘与白色加号图标。 |
| `selected` | `Boolean` | 必填 | 是否处于选中状态。 |
| `onClick` | `() -> Unit` | 必填 | 点击回调。 |
| `modifier` | `Modifier` | `Modifier` | 修饰符（需通过 `Modifier.size(...)` 指定宽高）。 |
| `style` | `PaletteStyle` | `PaletteStyle.TonalSpot` | 预览三色圆盘所用的取色风格。 |
| `rainbow` | `Boolean` | `false` | 为 `true` 时外环始终绘制彩虹渐变环（用于自定义色块入口）。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiColorPickerDefaults.WellSize` | `28.dp` | `MochiColorWell` 默认视觉直径（最小触控热区 `44.dp`）。 |
| `MochiColorPickerDefaults.RecentCount` | `8` | 最近使用颜色最多保留并展示的数量。 |
| `MochiSeedPaletteDefaults.SwatchSize` | `52.dp` | 莫奈色板单个色块的默认直径。 |
| `MochiSeedPaletteDefaults.MinGap` | `12.dp` | 莫奈色板相邻色块之间的最小水平间距。 |
| `MochiSeedPaletteDefaults.Seeds` | 10 个预设 `Color` | 色相均匀分布的 10 个默认主题种子色。 |

## 选色面板模式、连续色彩会话与色域映射

`MochiColorPickerSheet` 在面板顶层维护会话级连续色彩状态（通过 `rememberSaveable` 保存当前模式、色谱色彩空间与滑块子模式，模式分段文案通过 `stringResource` 自动本地化），通过 `MochiBlurCrossfade` 切换模式时不会丢失连续坐标。拖到纯黑（`V = 0` / `L = 0`）、纯白（`S = 0` / `L = 1`）、灰阶或全透明（`alpha = 0`）时完整保留原有色相、饱和度与未预乘 RGB 底色，不会跳回 `0°` 大红或纯黑；横轴右边界 `360°`（`1.0`）保持原位不回绕。

1. **网格**：`12 × 10` 色盘，首行为纯白至纯黑的灰阶，其余 9 行为 12 种色相由暗到亮排列。支持点选与防手势抢占的按住拖选，跨格时触发刻度轻震；四角格的外侧角与 `12.dp` 外框保持同心圆角，浅色格（如 `#FFFFFF`）自动叠加深色内外细衬边，按住时在触点正上方 `44.dp` 弹出 `38.dp` 跟手预览圆盘。
2. **色谱**：通过二级分段选择器切换五种色彩空间，外层不裁切高对比度同心游标与浮起预览圆盘，底部配实时渐变滑块调节第三维：
   - **HSB**（默认）：横轴饱和度（`0%..100%`），纵轴明度（上 `100%` 下 `0%`），底部滑块调节色相（`0°..360°`），用 GPU 双层解析渐变直接绘制，不分配 Bitmap。
   - **HSL**：横轴色相（`0°..360°`），纵轴亮度（上白下黑），滑块调节饱和度（`0%..100%`）。
   - **HCT**（Material 色相/彩度/色调）：横轴色相，纵轴色调 Tone（上 `100` 下 `0`），滑块调节彩度（`0..150`）。
   - **Lab**：横轴 `a`（左绿右红），纵轴 `b`（上黄下蓝），滑块调节明度 `L`（`0..100`）。
   - **LCH**：横轴色相，纵轴明度 `L`（上 `100` 下 `0`），滑块调节彩度 `C`（`0..150`）。

   `HSL`、`HCT`、`Lab` 与 `LCH` 首帧同步预渲染并在 `Dispatchers.Default` 后台更新滑块变化（保留上一有效帧不闪灰）；从纯白或纯黑切入时保持饱满的第三维饱和度/彩度，使二维平面呈现完整色谱。对于超出 sRGB 显示范围的 HCT、Lab 与 LCH 坐标点，采样器固定明度与色相并将彩度降至 sRGB 边界，避免平面色相偏移或色带断层。
3. **滑块**：支持在 RGB（红、绿、蓝 `0..255`）与 HSB（色相 `0°..360°`、饱和度 `0%..100%`、明度 `0%..100%`）两组 `24.dp` 高 G2 胶囊实时渐变滑块间切换（`44.dp` 触控热区）。按在拇指热区走无跳变相对微调，轻点空白轨道直接跳达并触发 `MochiCounterText` 滚动，拖动中直接显示等宽 `tnum` 读数。

面板底部常驻可选的棋盘格不透明度渐变滑块、`48.dp` 双半原色/当前色对比块（改色后点按左半还原初始色）、`#RRGGBB` / `#RRGGBBAA` 十六进制输入胶囊（同时支持粘贴或输入 `0xRRGGBB` 与 Android `0xAARRGGBB` 色值，回车/失焦提交 3 位 `#RGB` 简写，编辑期保护半成品输入与输入法组合选区），以及横向滚动的预设色与最近使用色块（列表为空时不显示分隔竖线）。
