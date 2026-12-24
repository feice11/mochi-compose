# 页内标签

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/tab-row.md)

页面里的一排文字标签，用来切换同一主题下的内容，例如「全部、未读、已归档」。标签较多或文字较长时，设置 `scrollable = true` 横向滚动。

切换应用的主要页面用[底部标签栏](tabbar.md)，两到五个简短选项也可以用[分段选择器](segmented.md)。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiTabRow

val labels = persistentListOf("JPEG", "PNG", "WebP")
var index by rememberSaveable { mutableIntStateOf(0) }
MochiTabRow(labels, index, onSelect = { index = it })
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `tabs` | `ImmutableList<String>` | — | 按显示顺序排列的标题。 |
| `selectedIndex` | `Int` | — | 从 0 开始，越界时无选中项。 |
| `onSelect` | `(Int) -> Unit` | — | 回传点击位置，选中状态由调用方保存。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择。 |
| `scrollable` | `Boolean` | `false` | 按内容宽度排列，允许横向滚动。 |
| `colors` | `MochiTabBarColors` | `MochiTabBarDefaults.colors()` | 复用标签栏配色。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiTabRowDefaults.MinHeight` | `44dp` | 最小高度。 |
| `HorizontalPadding` | `16dp` | 滚动模式下单侧留白。 |
| `IndicatorHeight` | `3dp` | 下划线粗细。 |
