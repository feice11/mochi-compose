# MochiIntField

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/int-field.md)

`ui.feice.mochi.basic` 中的单行整数输入框。数值改变且在允许范围内时立即回调。编辑中可以暂时清空、只写负号或输入越界值。越界和整数溢出会显示错误，混有其他字符的输入会整次拒绝。

按完成、失焦、禁用、重建或外部更改数值或范围时，丢弃临时文本并重新显示 `value`。用 `rememberSaveable` 保存已接受的数值。组件不会把外部传入的值自动夹到上下限。

仅接收 `0` 至 `9` 和负数开头的 `-`。非负范围请求数字键盘，允许负数时请求 ASCII 键盘。输入法决定实际按键布局，负号可能在符号页。

[数量与搜索示例](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/FieldEditingPage.kt)用这两个输入框选择饮品、修改杯数和计算合计。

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
| `rangeError` | `String?` | `null` | 越界时的提示，默认显示上下限。 |
| `supportingText` | `String?` | `null` | 输入框下方的补充信息。 |
| `selectAllOnFocus` | `Boolean` | `true` | 获得焦点时是否全选。 |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | 输入框的颜色。 |
| `leading` | `@Composable (() -> Unit)?` | `null` | 输入区前的内容。 |
| `trailing` | `@Composable (() -> Unit)?` | `null` | 输入区后的内容。 |

## MochiIntFieldDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `ValueRange` | `Int.MIN_VALUE..Int.MAX_VALUE` | 有符号 32 位整数。 |
