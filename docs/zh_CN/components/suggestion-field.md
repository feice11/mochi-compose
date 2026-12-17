# MochiSuggestionField

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/suggestion-field.md)

`ui.feice.mochi.basic.MochiSuggestionField` 用于在输入框获焦后于下方内联展开搜索建议、标签或动态候选列表，后续内容随之下移。应用负责筛选和排序。没有候选时不占空间，超过 `maxHeight` 的列表可在输入框下方滚动。

点击一行或用上下方向键与回车（`Enter` / `NumPadEnter`）选中，按 `Escape` 清除焦点并收起列表；默认将选中文本写入输入框，传入 `onSuggestionSelect` 后由调用方处理选择。输入法搜索键（或无高亮项时按回车）将原文传给 `onSearch`。选择、搜索、按 `Escape`、失焦或禁用都会退出焦点并收起列表。

[数量与搜索示例](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/FieldEditingPage.kt)将 [`MochiIntField`](int-field.md) 与 `MochiSuggestionField` 配合用于选择饮品、修改杯数和计算合计。

## 基本用法

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSuggestionField

@Composable
fun CitySearch(cities: ImmutableList<String>, search: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    MochiSuggestionField(
        value = query,
        onValueChange = { query = it },
        suggestions = cities.filter { it.contains(query, ignoreCase = true) }.toImmutableList(),
        onSearch = search,
    )
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `String` | 必填 | 当前输入。 |
| `onValueChange` | `(String) -> Unit` | 必填 | 文字改变时回调。 |
| `suggestions` | `ImmutableList<String>` | 必填 | 按显示顺序排列的候选文本。 |
| `modifier` | `Modifier` | `Modifier` | 作用于整个组件。 |
| `enabled` | `Boolean` | `true` | 是否接受输入。 |
| `placeholder` | `String` | `""` | 空白时显示的文字。 |
| `onSuggestionSelect` | `(String) -> Unit` | `onValueChange` | 处理一次候选选择。 |
| `onSearch` | `(String) -> Unit` | `{}` | 输入法搜索时回调。 |
| `maxHeight` | `Dp` | `MochiSuggestionFieldDefaults.MaxHeight` | 候选区高度上限，须为有限正值。 |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | 输入框的颜色。 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 输入区前的内容。 |
| `trailing` | `(@Composable () -> Unit)?` | `null` | 输入区后的内容。 |

## MochiSuggestionFieldDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxHeight` | `MochiListDefaults.RowMinHeight * 4`（`208.dp`） | 四行单行候选的默认高度。 |
| `Gap` | `MochiListDefaults.FooterGap`（`8.dp`） | 输入框与候选列表的间距。 |
