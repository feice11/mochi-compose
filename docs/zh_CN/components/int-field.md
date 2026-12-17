# MochiIntField

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/int-field.md)

`ui.feice.mochi.basic.MochiIntField` 用于在单行输入框中编辑份数、端口号或阈值等有界整数，数值在允许范围内改变时立即回调。编辑中可以暂时清空、只写负号或输入越界值。越界和整数溢出会显示错误，混有其他字符的输入会整次拒绝。

按完成、失焦、禁用、重建或外部更改数值或范围时，丢弃临时文本并重新显示 `value`。用 `rememberSaveable` 保存已接受的数值。组件不会把外部传入的值自动夹到上下限。

仅接收 `0` 至 `9` 和负数开头的 `-`。非负范围请求数字键盘，允许负数时请求 ASCII 键盘。输入法决定实际按键布局，负号可能在符号页。

[数量与搜索示例](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/FieldEditingPage.kt)将 `MochiIntField` 与 [`MochiSuggestionField`](suggestion-field.md) 配合用于选择饮品、修改杯数和计算合计。

## 基本用法

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiIntField

@Composable
fun Quantity() {
    var cups by rememberSaveable { mutableIntStateOf(3) }
    MochiIntField(
        value = cups,
        onValueChange = { cups = it },
        valueRange = 1..99,
    )
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Int` | 必填 | 当前整数。 |
| `onValueChange` | `(Int) -> Unit` | 必填 | 接收新的有效整数。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个组件。 |
| `enabled` | `Boolean` | `true` | 是否接受输入。 |
| `valueRange` | `IntRange` | `MochiIntFieldDefaults.ValueRange` | 含上下限的非空范围。 |
| `placeholder` | `String` | `""` | 空白时显示的文字。 |
| `rangeError` | `String?` | `null` | 越界时的提示，默认格式为 `"${valueRange.first} – ${valueRange.last}"`。 |
| `supportingText` | `String?` | `null` | 输入框下方的补充信息。 |
| `selectAllOnFocus` | `Boolean` | `true` | 获得焦点时是否全选。 |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | 输入框的颜色。 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 输入区前的内容。 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 输入区后的内容。 |

## MochiIntFieldDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `ValueRange` | `Int.MIN_VALUE..Int.MAX_VALUE` | 有符号 32 位整数。 |

## 锁屏与拨号圆形数字键盘（`MochiKeypad`）

`ui.feice.mochi.basic.MochiKeypad` 提供 3 列 × 4 行圆形数字按键（前三行为 `1`–`9`，末行依次为 `bottomStart`、`0`、`bottomEnd`），适用于锁屏 PIN 密码输入、口令校验与电话拨号盘：

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiKeypad
import ui.feice.mochi.icons.MochiLucideIcon

@Composable
fun PasscodeKeypad(onDigit: (Int) -> Unit, onDelete: () -> Unit) {
    MochiKeypad(
        onDigit = onDigit,
        showLetters = true,
        bottomEnd = {
            MochiIconButton(onClick = onDelete) {
                MochiLucideIcon("delete", contentDescription = "删除")
            }
        },
    )
}
```

- **按下即时输入与滚动防误触**：手指按下瞬间即触发 `onDigit(0..9)` 并切换为 `pressedContainer` 高亮圆底（在可滚动容器内自动等待 `90ms` 防误触），松手后按 `ReleaseFadeMillis`（`420ms`）平滑淡回 `container`；传入非空 `onDigitLongPress` 时，按满系统长按时长额外触发 `onDigitLongPress`（如电话拨号长按 `0` 将刚输入的 `0` 替换为 `+`）。
- **窄屏自适应缩放与壁纸活力层**：圆键默认直径 `78.dp`（`KeySize`），横向间距 `26.dp`、纵向间距 `16.dp`；窄容器内按比例缩小（不低于 `MinKeySize = 56.dp`），大字号下自动撑开圆径防裁切。常规页面底色使用 `MochiKeypadDefaults.colors()`，照片或深色壁纸上方可搭配 `MochiKeypadDefaults.wallpaperColors()` 与 `MochiKeypadVibrancy(backdrop, matrix, blur)`（10 个圆键共用一层 `MochiVibrant` 背景采样）。

### MochiKeypad 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onDigit` | `(Int) -> Unit` | 必填 | 按下数字键时回调 `0..9`。 |
| `modifier` | `Modifier` | `Modifier` | 作用于键盘网格的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否响应数字输入与触感；为 `false` 时数字变淡。 |
| `colors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | 常态圆底、按下圆底、数字与辅助字母配色（`MochiKeypadColors(container, pressedContainer, content, secondaryContent)`）。 |
| `showLetters` | `Boolean` | `true` | 是否在 `2`–`9` 数字下方显示电话字母（`ABC`..`WXYZ`），`1` 与 `0` 同步保留基线占位。 |
| `showPlus` | `Boolean` | `false` | 是否在 `0` 下方显示 `+`（国际拨号场景）。 |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | 可选的 `MochiKeypadVibrancy(backdrop, matrix, blur = 0.dp)`，对 `MochiBackdrop` 执行模糊与 `4×5` 色矩阵提亮后填入 10 个圆键。 |
| `haptics` | `Boolean` | `true` | 按下数字键时是否触发轻刻度触感。 |
| `onDigitLongPress` | `((Int) -> Unit)?` | `null` | 按住某个数字键达到系统长按时长时的回调。 |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | 左下角辅助插槽（注入 `colors.content` 与 `body` 字阶，最宽可伸展至 `keySize + horizontalSpacing`）。 |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | 右下角辅助插槽（常放退格删除图标或文字按钮）。 |

### MochiKeypadDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `KeySize` | `78.dp` | 圆形按键默认直径。 |
| `MinKeySize` | `56.dp` | 窄容器缩放时的最小按键直径。 |
| `HorizontalSpacing` | `26.dp` | 同行按键默认水平间距。 |
| `VerticalSpacing` | `16.dp` | 上下行按键默认垂直间距。 |
| `ReleaseFadeMillis` | `420` | 松手后 `pressedContainer` 淡回的时长（毫秒）。 |
| `Letters` | `ImmutableList<String>` | 按数字 `0..9` 索引的字母表 `["", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"]`。 |
| `colors(container, pressedContainer, content, secondaryContent)` | `MochiKeypadColors` | 主题页面配色（常态圆底 `MochiDefaults.fill()`，按下为 `onSurface` 浅色 `28%` / 深色 `45%`，前景 `onSurface`）。 |
| `wallpaperColors(container, pressedContainer, content, secondaryContent)` | `MochiKeypadColors` | 锁屏与深色壁纸配色（常态 `White 20%`，按下 `White 62%`，纯白前景）。 |
