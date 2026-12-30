# M3 控件

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/m3-controls.md)

- `M3Switch`：Material 3 风格的开关，切换后立即生效。
- `M3Checkbox`：Material 3 风格的勾选框，从一组选项里选多个。
- `M3TriStateCheckbox`：一组选项的「全选」，可以表示只选了一部分。
- `M3RadioButton`：Material 3 风格的单选按钮，从几个选项里只选一个。
- `M3Slider`：Material 3 风格的滑块，在连续或离散的区间里取一个值。
- `M3RangeSlider`：Material 3 风格的范围滑块，用两个手柄圈出一段范围。
- `M3WavyProgressBar`、`M3WavyProgressRing`：已完成部分带波浪的进度条和进度环。
- `M3LoadingIndicator`：在几种形状之间变化的加载图标，`M3ContainedLoadingIndicator` 多一块底色。
- `M3TextField`：Material 3 风格的填充式输入框，编辑单行或多行文字。
- `M3OutlinedTextField`：Material 3 风格的描边式输入框。

这组组件在 `mochi-m3` 模块里，包名 `ui.feice.mochi.m3`，不需要 Google 的 `material3` 库。它们按 Material 3 的几何绘制（52×32 开关轨道、会变大小的拇指、G2 圆角盒、16dp 滑块轨道配 4×44dp 手柄），组件本身不调用 Material 3 的控件，配色读自 `MochiTheme.colorScheme` 的同名角色。需要 Material 3 的外观与动效时使用；不需要 M3 形变时用 [`MochiSwitch`](switch.md) 家族或 [`MochiSlider`](slider.md)。

## 基本用法

开关状态由调用方保存。点击或按住拇指横向拖动都会回调新值，把新值写回 `checked` 后开关才会停在新位置：

<!-- snippet: m3-switch -->
```kotlin
var wifi by rememberSaveable { mutableStateOf(true) }

M3Switch(
    checked = wifi,
    onCheckedChange = { wifi = it },
)
```

带图标的重载把 `thumbContent` 放在尾随插槽（通常是选中侧的打勾，边长 `M3SwitchDefaults.IconSize`）。图标只在选中侧显示（Material 3 的 `Switch` 关闭时也能放图标），随选中以模糊过渡进出；拇指大小与无图标时一致（未选中 16dp、选中 24dp）。

## 一次换成 Material 3 样式

已经用 Mochi 控件写好的页面，不用逐个改名。在主题里换一项，开关、勾选框、单选按钮、滑块、进度条、加载图标和输入框就都换成 Material 3 样式：

```kotlin
val look = MochiLooks.Mochi.customize { controls = M3ControlStyle }
MochiTheme(look = look) { App() }
```

连配色和列表也想要 Material 3 的样子，直接用 `MochiLooks.Material`，见 [随心配](../guide/looks.md)。

只换一个页面时，在外面包一层：

```kotlin
CompositionLocalProvider(LocalMochiControlStyle provides M3ControlStyle) {
    SettingsPage()
}
```

| 原来的控件 | 换成 |
|---|---|
| `MochiSwitch` | `M3Switch` |
| `MochiCheckbox`、`MochiTriStateCheckbox` | `M3Checkbox`、`M3TriStateCheckbox` |
| `MochiRadioButton` | `M3RadioButton` |
| `MochiSlider`、`MochiVerticalSlider`、`MochiStepSlider`、`MochiListSliderRow` | `M3Slider` |
| `MochiProgressBar` | `M3WavyProgressBar` |
| `MochiProgressRing`，包括下载按钮里的 | `M3WavyProgressRing` |
| `MochiActivityIndicator`，包括加载按钮、列表行和下拉刷新里的 | `M3LoadingIndicator` |

应用开着时也能换。

- 从中间开始填充（`origin`）、吸附点（`detents`）和调用处传入的颜色照常有效。`gel` 只影响 Mochi 外观，替换后不起作用。
- 替换后占位不变，开关也不会撑高列表行。滑块不显示数值气泡。
- 有具体进度时，只有数值在变才起波浪，停住约 2 秒后变平，刚开始和快完成时也是平的。存储占用这类不会走的数值一直是平的。进度未知时始终有波浪。
- 直径小于 `40dp` 的进度环不画波浪，只用留有空隙的圆弧，更清楚。
- 按钮、列表和配色不受影响，可以和其他外观选项[随心搭配](../guide/looks.md)。
- 配色自带开关颜色时，换样式后仍跟着用，例如 iOS 配色的绿色开关。

### 让某一块保持 Mochi 的样子

在那一块外面提供 `null`，里面的控件就回到 Mochi 自己的外观：

```kotlin
CompositionLocalProvider(LocalMochiControlStyle provides null) {
    MochiProgressBar(progress = 0.6f)
}
```

### 不替换的控件

| 控件 | 原因 |
|---|---|
| 仪表盘、带开口的进度环 | Material 3 没有对应的样式 |
| 验证码、原地改名 | Material 3 没有对应的样式 |
| 输入框 | Material 3 的方框和底部指示线与旁边的圆形按钮、胶囊不搭，所以不跟着换。需要时直接用 [`M3TextField`](#m3textfield) |
| 搜索栏、强度滑块、撤销提示的倒计时环 | 用途和尺寸不同，保持 Mochi 的样子 |

### 用自己的外观

实现 `MochiControlStyle` 接口，再用同样的方式提供。只想在现成的一套上改一两项时，用 `by` 接过来，只写要改的：

<!-- snippet: control-style -->
```kotlin
/** Material 3 的控件，再给输入框换一种外形。 */
object MyControls : MochiControlStyle by M3ControlStyle {
    @Composable
    override fun textFieldStyle(enabled: Boolean, focused: Boolean, isError: Boolean, colors: MochiTextFieldColors?, shape: Shape?) =
        MochiTextFieldStyle(
            colors = colors ?: MochiTextFieldDefaults.colors(),
            shape = shape ?: MochiRoundedRectangle(16.dp),
            minHeight = 56.dp,
        )
}
```

```kotlin
val look = MochiLooks.Material.customize { controls = MyControls }
```

- 参数里的 `colors`、`shape` 是页面明确指定的值，`null` 表示没有指定。先用它，没有时再用自己的默认值，这样页面里的设置不会失效。`ProgressBar` 等直接传颜色的方法，用 `Color.Unspecified` 表示没有指定。
- 从头写时，`Switch`、`Checkbox` 和 `Slider` 必须写，其余不写就保持 Mochi 的样子。
- 尺寸尽量与原控件接近，否则列表行会被撑高。

## 交互与配色细节

- **点击与拖动**：点击后直接切换；按住拇指可以横向拖动，拇指逐帧跟手，松手时按越过中点或甩动方向用 Mochi 弹簧结算到一侧，拖动越过中点有轻震提示。纵向拖动会交还给外层滚动容器。
- **滑动**：切换时拇指加速滑过去，冲过终点时把轨道也往外带一点，再一起软软地弹回。滑得快时沿运动方向略微拉长并带一点模糊，停下后是正圆。中途反向会接着当前速度走。系统关闭动画时直接到位。
- **拖出两端**：拖到头继续往外拖，整个开关会跟着被拉过去并拉长，越远越拉不动，松手弹回。轨道、拇指和图标一起变形，边距始终均匀。旁边最好留出约 8dp 空位，也不要把它放进会裁切的窄容器。
- **按住**：拇指变大，手指处亮起与其他 Mochi 控件相同的高光，跟着手指移动，不会照到轨道外面。
- **颜色随位置插值**：轨道、拇指与图标的颜色在滑过中段时换成另一侧的配色；未选中时轨道带 2dp `outline` 描边，滑向选中侧时描边淡出。配色取自 M3 同名角色；未选中拇指默认取 `outline`，个别主题里它与轨道色对比不足（拇指融进轨道）时自动改用 `onSurfaceVariant`；选中与未选中图标对比不足时分别改用 `primary` 与 `onSurface`。禁用色按 M3 透明度规则推导。
- **禁用**：整体换成 M3 禁用配色（灰阶），不再响应交互。
- 放在 `MochiListRow` 的 `trailing` 里时，`onCheckedChange` 传 `null`，点击交给整行处理。

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `checked` | `Boolean` | 必填 | 当前开关状态 |
| `onCheckedChange` | `((Boolean) -> Unit)?` | 必填 | 状态变更回调；传 `null` 时仅展示状态、不响应手势 |
| `thumbContent` | `(@Composable () -> Unit)?` | 尾随插槽 | 仅图标重载有；拇指中心的内容，应为单色，传 `null` 时无图标 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时使用 M3 禁用配色且不响应交互 |
| `colors` | `M3SwitchColors` | `M3SwitchDefaults.colors()` | 启用与禁用、选中与未选中的轨道、拇指、描边与图标配色 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 切换时的震动方式 |

## M3SwitchDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `TrackWidth` / `TrackHeight` | `52.dp` / `32.dp` | 轨道尺寸 |
| `UncheckedThumbSize` | `16.dp` | 未选中拇指直径 |
| `CheckedThumbSize` | `24.dp` | 选中拇指直径 |
| `PressedThumbSize` | `28.dp` | 选中时按住的拇指直径，未选中时为 `24.dp` |
| `StateLayerSize` | `40.dp` | 已废弃，不再绘制圆形按压层 |
| `TrackOutlineWidth` | `2.dp` | 未选中轨道描边宽度 |
| `IconSize` | `16.dp` | 拇指内图标边长 |
| `TouchHeight` | `44.dp` | 独立开关的最小触控高度 |

## M3Checkbox

Material 3 的 18dp 方盒勾选框，圆角以 G2 连续曲线绘制。切换时框体先压扁再用回弹弹簧冲回（不超出原尺寸），对勾从一半大小描画进入、以回弹弹簧到位；取消时先轻微回顶再加速缩出，标记整体以模糊过渡进出。只能选一个时用 [`M3RadioButton`](#m3radiobutton)。

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.material3.M3Checkbox

var dontAskAgain by rememberSaveable { mutableStateOf(false) }

M3Checkbox(
    checked = dontAskAgain,
    onCheckedChange = { dontAskAgain = it },
)
```

### M3Checkbox 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `checked` | `Boolean` | 必填 | 当前勾选状态 |
| `onCheckedChange` | `((Boolean) -> Unit)?` | 必填 | 状态变更回调；传 `null` 时仅绘制，点击交给外层 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时使用 M3 禁用配色且不响应交互 |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | 盒子、描边与对勾在各状态下的配色 |

## M3TriStateCheckbox

用一个盒子表示一组选项的选择：未选时是空心描边盒，部分选中时是居中横线，全选时是打勾。横线与对勾之间以回弹弹簧形变，框体同样压扁回弹，盒子与描边颜色保持不变。

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.ui.state.ToggleableState
import ui.feice.mochi.material3.M3TriStateCheckbox

@Composable
fun SelectAllFiles(total: Int, selected: Int, onSelectAll: (Boolean) -> Unit) {
    val state = when (selected) {
        0 -> ToggleableState.Off
        total -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    M3TriStateCheckbox(
        state = state,
        onClick = { onSelectAll(state != ToggleableState.On) },
        enabled = total > 0,
    )
}
```

### M3TriStateCheckbox 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `ToggleableState` | 必填 | `Off` 未选，`Indeterminate` 部分选中，`On` 全选 |
| `onClick` | `(() -> Unit)?` | 必填 | 调用方决定下一步选择；传 `null` 时仅绘制标记 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 禁用时不响应操作，保留勾选状态 |
| `colors` | `M3CheckboxColors` | `M3CheckboxDefaults.colors()` | 与 `M3Checkbox` 共用配色 |

### M3CheckboxDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Size` | `18.dp` | 盒子边长 |
| `CornerRadius` | `2.dp` | 盒子圆角半径（G2 连续曲线） |
| `StrokeWidth` | `2.dp` | 描边与对勾线宽 |
| `TouchSize` | `44.dp` | 独立操作时的最小触控区域 |

## M3RadioButton

从几个选项里只选一个，每个选项放一个。选中时圆点弹出来，外圈同时换色；系统关闭动画时直接到位。

<!-- snippet: m3-radio-button -->
```kotlin
var bitrate by rememberSaveable { mutableIntStateOf(256) }

Row(Modifier.selectableGroup()) {
    listOf(128, 256, 320).forEach { rate ->
        M3RadioButton(
            selected = bitrate == rate,
            onClick = { bitrate = rate },
            modifier = Modifier.semantics { contentDescription = "$rate kbps" },
        )
    }
}
```

放在 `MochiListRow` 的 `trailing` 里时让整行可点，做法与 [`MochiRadioButton`](radio-button.md) 相同。

### M3RadioButton 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Boolean` | 必填 | 当前选项是否选中 |
| `onClick` | `(() -> Unit)?` | 必填 | 点击时调用；传 `null` 时只显示状态，点击交给外层 |
| `modifier` | `Modifier` | `Modifier` | 作用于最外层 |
| `enabled` | `Boolean` | `true` | 为 `false` 时变灰且不能点击 |
| `colors` | `M3RadioButtonColors` | `M3RadioButtonDefaults.colors()` | 选中、未选中和禁用时的颜色 |

圆圈直径 `20.dp`，圆点 `10.dp`，线宽 `2.dp`，可以点击时至少占 `44.dp`。这些尺寸在 `M3RadioButtonDefaults` 里。

## M3Slider

M3 Expressive 的滑块：16dp 全圆角轨道、4×44dp 手柄、手柄与轨道之间留间隙、两端有停点（`steps` 生效时有 4dp 刻度点）。点按轨道，手柄带着一点过冲弹簧跳到触点；从手柄起拖是相对跟手，不打断微调，从轨道上起拖则手柄直接跟到手指下；拖动中手柄一直跟手，松手就停在原地，不会带着惯性冲出去，滑得快时略微拉长并带一点横向模糊；拖出两端，整条轨道被软软拉走，松手弹回。设了 `steps` 时拖动中手柄照样跟手，松手才跳到最近的刻度，回调值始终落在刻度上。按住时手柄收窄到 2dp，上方浮出当前值气泡。系统关闭动画时全部直接到位。

连续取值时手柄到达两端各震一次，步进取值时每越过一条刻度震一次。组件总高固定 84dp：底部 44dp 是手柄区，上方留给值气泡，不要再给它加高度约束。无障碍服务读到的是一个可调节的进度条，可以直接写入目标值。

<!-- snippet: m3-slider -->
```kotlin
var volume by rememberSaveable { mutableFloatStateOf(0.6f) }

M3Slider(
    value = volume,
    onValueChange = { volume = it },
)
```

### M3Slider 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Float` | 必填 | 当前值，超出 `valueRange` 时按收进区间后的值显示 |
| `onValueChange` | `(Float) -> Unit` | 必填 | 取值回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 为 `false` 时使用 M3 禁用配色且不响应交互 |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | 取值区间，两端必须是有限数 |
| `steps` | `Int` | `0` | 区间内的步进刻度数；值始终落在刻度上，拖动中手柄跟手，松手才跳到最近刻度 |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | 一次点按（含点在手柄上）或拖动结束时调用一次 |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | 轨道、手柄、停点与值气泡的各状态配色 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 越过步进刻度或到达两端时的震动方式 |

也可以把状态交给 `rememberM3SliderState` 保存，再写成 `M3Slider(state)`。转屏后数值会保留。

## M3RangeSlider

同一条轨道上的两个手柄，用来圈出一段范围。触点靠近哪个手柄就动哪个，重合或距离相近时按拖动方向定夺，点按则取较近的一只（等距取起点手柄）；两个手柄相互阻挡不能交叉，但可以贴在一起表示等值范围，弹簧过冲时也贴在对方身上，不会飞过去。弹簧、越界软弹、松手不惯性冲出与值气泡的行为与 `M3Slider` 一致，每只手柄只按自己的速度拉长和模糊，拖动一只时另一只保持清晰。无障碍服务读到两个可调节节点，各对应一只手柄，写入的值不能越过另一只。

```kotlin
var priceStart by rememberSaveable { mutableFloatStateOf(20f) }
var priceEnd by rememberSaveable { mutableFloatStateOf(80f) }

M3RangeSlider(
    value = priceStart..priceEnd,
    onValueChange = {
        priceStart = it.start
        priceEnd = it.endInclusive
    },
    valueRange = 0f..100f,
)
```

### M3RangeSlider 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `ClosedFloatingPointRange<Float>` | 必填 | 当前范围，两个端点必须是有限数；超出 `valueRange` 的端点按收进区间后的值显示，写反时自动对调 |
| `onValueChange` | `(ClosedFloatingPointRange<Float>) -> Unit` | 必填 | 范围回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 为 `false` 时使用 M3 禁用配色且不响应交互 |
| `valueRange` | `ClosedFloatingPointRange<Float>` | `0f..1f` | 取值区间，两端必须是有限数 |
| `steps` | `Int` | `0` | 区间内的步进刻度数；值始终落在刻度上，拖动中手柄跟手，松手才跳到最近刻度 |
| `onValueChangeFinished` | `(() -> Unit)?` | `null` | 一次点按（含点在手柄上）或拖动结束时调用一次 |
| `colors` | `M3SliderColors` | `M3SliderDefaults.colors()` | 与 `M3Slider` 共用 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 越过步进刻度或到达两端时的震动方式 |

也可以把状态交给 `rememberM3RangeSliderState` 保存，再写成 `M3RangeSlider(state)`。转屏后范围会保留。

### M3SliderDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `TrackHeight` | `16.dp` | 轨道高度 |
| `HandleWidth` | `4.dp` | 手柄宽度，按住时收窄到 `PressedHandleWidth` |
| `PressedHandleWidth` | `2.dp` | 按住时的手柄宽度 |
| `HandleHeight` | `44.dp` | 手柄高度 |
| `HandleGap` | `6.dp` | 手柄与两侧轨道段之间的间隙（每侧） |
| `TrackInsideCornerRadius` | `2.dp` | 轨道段朝向手柄间隙一侧的圆角半径，外端为全圆角 |
| `StopIndicatorSize` | `4.dp` | 端部停点与步进刻度圆点的直径 |
| `ValueIndicatorBottomSpace` | `12.dp` | 值气泡底边与手柄顶边之间的距离 |
| `ValueIndicatorCornerRadius` | `4.dp` | 值气泡的圆角半径（G2 连续） |
| `ValueIndicatorHorizontalPadding` / `ValueIndicatorVerticalPadding` | `8.dp` / `4.dp` | 值气泡文字的内边距 |

`colors()` 里的停点与所在轨道形成对比：激活段上取未激活轨道色，未激活段上取激活轨道色；禁用色按 M3 的透明度规则叠在表面色上。

## M3WavyProgressBar

已完成部分带波浪的进度条，一眼就能看出任务还在进行，适合播放、下载和转码。页面需要安静一些时，用 [`MochiProgressBar`](refresh.md)。

<!-- snippet: m3-wavy-progress -->
```kotlin
M3WavyProgressBar(progress = downloaded, active = !paused)

M3WavyProgressRing(progress = downloaded, active = !paused) {
    Text("${(downloaded * 100).roundToInt()}%")
}
```

- `progress` 传 `null` 表示不知道进度，波浪会来回扫过，圆环则边转边伸缩。
- `active` 传 `false` 时波浪变平，适合暂停。完成、窗口失去焦点或系统减弱动态效果时也会变平。
- 进度条默认占满宽度，跟随阅读方向，从右到左的语言会反过来。

### M3WavyProgressBar 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `Float?` | 必填 | 完成的比例，`0f..1f`。`null` 表示进度未知 |
| `modifier` | `Modifier` | `Modifier` | 作用于进度条 |
| `active` | `Boolean` | `true` | 是否显示波浪 |
| `color` | `Color` | `colorScheme.primary` | 已完成部分的颜色 |
| `trackColor` | `Color` | `color` 的 30% | 未完成部分的颜色 |
| `strokeWidth` | `Dp` | `4.dp` | 线条粗细 |
| `amplitude` | `Dp` | `3.dp` | 波浪高度 |
| `wavelength` | `Dp` | `24.dp` | 相邻两个波峰的距离 |
| `gap` | `Dp` | `6.dp` | 已完成和未完成部分之间的空隙 |

### M3WavyProgressRing 参数

`progress`、`modifier`、`active`、`color` 和 `trackColor` 与进度条相同，其余如下：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `size` | `Dp` | `48.dp` | 圆环直径 |
| `strokeWidth` | `Dp` | `4.dp` | 圆环粗细 |
| `amplitude` | `Dp` | `2.2.dp` | 波浪高度 |
| `waves` | `Int` | `8` | 一整圈有几个波浪 |
| `content` | `(@Composable () -> Unit)?` | `null` | 圆环中间的内容 |

默认尺寸都在 `M3WavyProgressDefaults` 里。

## M3LoadingIndicator

在几种形状之间循环变化的加载图标，用在页面中央这类较大的加载状态。列表行里用更小的 [`MochiActivityIndicator`](refresh.md)。同一页不要放好几个，画面会很乱。

<!-- snippet: m3-loading-indicator -->
```kotlin
M3LoadingIndicator()

// 知道进度时，形状跟着进度变
M3LoadingIndicator(progress = { downloaded })

// 放在图片上时，加一块底色
M3ContainedLoadingIndicator()
```

### M3LoadingIndicator 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `() -> Float` | 可省略 | 返回完成的比例，`0f..1f`。省略时一直循环 |
| `modifier` | `Modifier` | `Modifier` | 作用于图标 |
| `size` | `Dp` | `38.dp` | 图标边长 |
| `colors` | `M3LoadingIndicatorColors` | `M3LoadingIndicatorDefaults.colors()` | 图标颜色，默认主题色 |
| `shapes` | `ImmutableList<MochiPolygon>` | `IndeterminateShapes` / `DeterminateShapes` | 依次变化的[形状](shapes.md)，至少两种 |

`M3ContainedLoadingIndicator` 没有 `size`，改用底块边长 `containerSize`（`48.dp`）、图标边长 `indicatorSize`（`28.dp`）和底块形状 `containerShape`（胶囊形）。颜色默认取 `M3LoadingIndicatorDefaults.containedColors()`。

## M3TextField

带底色的输入框，适合表单里需要明显边界的字段。每个重载都有两版：`value` 加 `onValueChange`，或传入自带选区和编辑历史的 `TextFieldState`。

- **标签**：聚焦或有内容时浮到上方并缩小，收起后才显示占位文字。
- **指示线**：聚焦时从手指按下的位置向两侧展开，用键盘聚焦时从中间展开。
- **说明文案**：模糊淡入淡出，下方内容平滑让位。想让文字互换时也有过渡，在槽位里用 `MochiBlurText`。
- **出错**：`isError` 变为 `true` 时抖动一次并轻震。想在别的时机抖动，改传 `shakeTrigger`。
- **宽度**：默认占满可用宽度，用 `Modifier.width` 指定固定宽度。
- 系统关闭动画时，标签和指示线直接到位。

<!-- snippet: m3-text-field -->
```kotlin
var name by rememberSaveable { mutableStateOf("") }

M3TextField(
    value = name,
    onValueChange = { name = it },
    label = { Text("姓名") },
    supportingText = { Text("与证件上一致") },
)
```

密码框不需要专门组件：`trailingIcon` 放一只眼睛切换 `PasswordVisualTransformation` 即可。眼睛图标切换用 `MochiMorphIcon`；变换切换时已输入的文字自动模糊过渡，光标不受影响：

<!-- snippet: m3-text-field-password -->
```kotlin
var password by rememberSaveable { mutableStateOf("") }
var revealed by rememberSaveable { mutableStateOf(false) }

M3TextField(
    value = password,
    onValueChange = { password = it },
    label = { Text("密码") },
    visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
    trailingIcon = {
        Box(
            Modifier.size(44.dp).clickable(role = Role.Button) { revealed = !revealed },
            contentAlignment = Alignment.Center,
        ) {
            MochiMorphIcon(if (revealed) eyeOffIcon else eyeIcon)
        }
    },
)
```

字数计数器放在说明行右端，用 `MochiCounterText`：

<!-- snippet: m3-text-field-counter -->
```kotlin
var bio by rememberSaveable { mutableStateOf("") }

M3TextField(
    value = bio,
    onValueChange = { if (it.length <= 40) bio = it },
    label = { Text("简介") },
    supportingText = {
        Row(Modifier.fillMaxWidth()) {
            Text("公开可见")
            Spacer(Modifier.weight(1f))
            MochiCounterText(bio.length.toLong(), format = { "$it / 40" })
        }
    },
)
```

### M3TextField 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `String` | 必填 | 当前文字 |
| `onValueChange` | `(String) -> Unit` | 必填 | 文字变化回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 为 `false` 时使用 M3 禁用配色且不响应交互 |
| `readOnly` | `Boolean` | `false` | 为 `true` 时可聚焦、可选中，不可编辑 |
| `textStyle` | `TextStyle` | `MochiTheme.textStyles.bodyLarge` | 输入文字样式，标签与占位沿用 |
| `label` | `@Composable (() -> Unit)?` | `null` | 标签槽位，聚焦或有内容时收起 |
| `placeholder` | `@Composable (() -> Unit)?` | `null` | 占位槽位，标签收起且内容为空时显示 |
| `leadingIcon` | `@Composable (() -> Unit)?` | `null` | 首部图标槽位 |
| `trailingIcon` | `@Composable (() -> Unit)?` | `null` | 尾部图标槽位，出错时按错误色着色 |
| `prefix` | `@Composable (() -> Unit)?` | `null` | 输入文字前的前缀槽位 |
| `suffix` | `@Composable (() -> Unit)?` | `null` | 输入文字后的后缀槽位 |
| `supportingText` | `@Composable (() -> Unit)?` | `null` | 容器下方的说明文案槽位，出错时按错误色着色 |
| `isError` | `Boolean` | `false` | 是否处于错误状态；首次变为 `true` 时抖动并轻震 |
| `visualTransformation` | `VisualTransformation` | `VisualTransformation.None` | 文字的视觉变换，例如密码 |
| `keyboardOptions` | `KeyboardOptions` | `KeyboardOptions.Default` | 键盘选项 |
| `keyboardActions` | `KeyboardActions` | `KeyboardActions.Default` | 键盘动作 |
| `singleLine` | `Boolean` | `false` | 是否单行 |
| `maxLines` | `Int` | 单行时为 `1` | 最多行数 |
| `minLines` | `Int` | `1` | 最少行数 |
| `interactionSource` | `MutableInteractionSource` | 新实例 | 交互源 |
| `shape` | `Shape` | `M3TextFieldDefaults.Shape` | 容器形状，默认上沿 G2 圆角、下沿直角 |
| `colors` | `M3TextFieldColors` | `M3TextFieldDefaults.colors()` | 各状态配色 |
| `shakeTrigger` | `Any?` | `isError` | 这个值变化时输入框抖动一次；变成 `null` 或 `false` 不抖 |

状态版重载把 `value`/`onValueChange`/`visualTransformation`/`keyboardActions`/`singleLine`/`maxLines`/`minLines` 换成 `state: TextFieldState`、`inputTransformation: InputTransformation?`、`outputTransformation: OutputTransformation?`、`onKeyboardAction: KeyboardActionHandler?` 与 `lineLimits: TextFieldLineLimits`，其余参数一致。

## M3OutlinedTextField

没有底色、四周描边的输入框，适合字段较多、不想让色块太重的页面。聚焦时描边加粗并换成主题色，标签浮起后落在上边框，描边会让出缺口。其余行为与 `M3TextField` 相同。

<!-- snippet: m3-outlined-text-field -->
```kotlin
var email by rememberSaveable { mutableStateOf("") }

M3OutlinedTextField(
    value = email,
    onValueChange = { email = it },
    label = { Text("邮箱") },
    isError = email.isNotEmpty() && "@" !in email,
    supportingText = { Text("不会分享给任何人") },
)
```

参数与 `M3TextField` 相同，默认值换成 `M3OutlinedTextFieldDefaults.Shape` 与 `M3OutlinedTextFieldDefaults.colors()`（描边未聚焦取 `outline`，禁用取 12% `onSurface`）。

### M3TextFieldDefaults 与 M3OutlinedTextFieldDefaults

两个对象分别提供 filled 与 outlined 的默认形状和 `colors()`。尺寸令牌（`ContainerMinHeight` 56dp、`IconSize` 24dp、`LabelCollapsedScale` 0.75、`UnfocusedOutlineWidth` 1dp、`FocusedOutlineWidth` 2dp、官方动效时长等）集中在 `M3TextFieldDefaults`。配色默认取自 `MochiTheme.colorScheme` 的同名 M3 角色，禁用色按 M3 透明度规则合成。
