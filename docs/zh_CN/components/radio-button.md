# 单选按钮

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/radio-button.md)

`ui.feice.mochi.basic`

用 `MochiRadioButton` 表达互斥选择。外层用 `Modifier.selectableGroup()` 标记分组。独立按钮要提供无障碍名称。放在 `MochiListRow` 中且整行可点时，给行传 `onClick`、`selected` 与 `role = Role.RadioButton`，圆点传 `onClick = null`。圆环用实色，不受玻璃设置影响。

```kotlin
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

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `selected` | `Boolean` | — | 是否显示圆点。 |
| `onClick` | `(() -> Unit)?` | — | 传 null 时只绘制。 |
| `modifier` | `Modifier` | `Modifier` | 作用于根节点。 |
| `enabled` | `Boolean` | `true` | 是否可选择。 |
| `colors` | `MochiRadioButtonColors` | `MochiRadioButtonDefaults.colors()` | 选中和空闲颜色。 |

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiRadioButtonDefaults.Size` | `24dp` | 圆环外径。 |
| `TouchSize` | `44dp` | 独立按钮最小热区。 |
| `colors()` | `primary / outline` | 选中 / 未选中。 |
