# 单选按钮

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/radio-button.md)

`ui.feice.mochi.basic.MochiRadioButton` 用于在表单或整行可点击列表中从互斥选项组里选择唯一一项。

独立分组外层用 `Modifier.selectableGroup()` 标记，并为独立按钮提供无障碍名称。放在 `MochiListRow` 中且整行可点时，给行传 `onClick`、`selected` 与 `role = Role.RadioButton`，圆点传 `onClick = null`。圆环用实色，不受玻璃设置影响。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiRadioButton

var bitrate by rememberSaveable { mutableIntStateOf(256) }
Column(Modifier.selectableGroup()) {
    listOf(128, 256, 320).forEach { rate ->
        MochiRadioButton(
            selected = bitrate == rate,
            onClick = { bitrate = rate },
            modifier = Modifier.semantics { contentDescription = "$rate kbps" },
        )
    }
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Boolean` | 必填 | 是否绘制中心选中圆点。 |
| `onClick` | `(() -> Unit)?` | 必填 | 点击回调；传 `null` 时仅展示状态，便于外层整行接管点击。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择；为 `false` 时不透明度降为 `0.4f`（`MochiDefaults.DisabledAlpha`）。 |
| `colors` | `MochiRadioButtonColors` | `MochiRadioButtonDefaults.colors()` | 选中与未选中配色（`MochiRadioButtonColors(selected, unselected)`）。 |

## 默认值

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiRadioButtonDefaults.Size` | `24.dp` | 圆环外径。 |
| `MochiRadioButtonDefaults.TouchSize` | `44.dp` | 独立按钮最小触控热区。 |
| `MochiRadioButtonDefaults.colors(selected, unselected)` | `primary` / `outline` | 返回选中态与未选中态的 `MochiRadioButtonColors`。 |
