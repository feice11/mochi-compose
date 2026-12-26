# M3Switch

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/m3-switch.md)

- `M3Switch`：Material 3 风格的开关，切换后立即生效。
- `M3Checkbox`：Material 3 风格的勾选框，从一组选项里选多个。
- `M3TriStateCheckbox`：一组选项的「全选」，可以表示只选了一部分。

这组组件在 `mochi-material3` 模块里，包名 `ui.feice.mochi.material3`。它们按 Material 3 的几何绘制（52×32 轨道、会变大小的拇指、G2 圆角盒），组件本身不调用 Material 3 的控件，配色读自 `MochiTheme.colorScheme` 的同名角色。需要 Material 3 的外观与动效时使用；不需要 M3 形变时用 [`MochiSwitch`](switch.md) 家族。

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

Material 3 的 18dp 方盒勾选框，圆角以 G2 连续曲线绘制。切换时框体先压扁再用回弹弹簧冲回（不超出原尺寸），对勾从一半大小描画进入、以回弹弹簧到位；取消时先轻微回顶再加速缩出，标记整体以模糊过渡进出。只能选一个时用 [`MochiRadioButton`](radio-button.md)。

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
