# MochiMarqueeText

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/marquee-text.md)

`ui.feice.mochi.effect.content.MochiMarqueeText` 用于在固定宽度区域内往返滚动超长的单行标题或文件名，避免关键后缀被直接截断。Android 和桌面端都按实测宽度判断是否滚动。文字放不下时默认滚到末尾，再回到开头停住。两端只在仍有内容被遮挡时渐隐。文字换成新内容时原位模糊过渡。

父布局需要提供有限宽度。减弱动态效果时过长的文字以省略号结尾。文字读取当前字样和前景色，不绘制背景或玻璃。可在[文件传输页](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/TransferPage.kt)查看长文件名。

```kotlin
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.content.MochiMarqueeText

@Composable
fun FileName(name: String) {
    MochiMarqueeText(name, Modifier.width(220.dp))
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 要显示的文字，换行符替换为空格。 |
| `modifier` | `Modifier` | `Modifier` | 单行文字的布局约束。 |
| `enabled` | `Boolean` | `true` | 关闭后采用单行省略。 |
| `color` | `Color` | `Color.Unspecified` | 默认沿用字样或当前前景色。 |
| `style` | `TextStyle` | `LocalTextStyle.current` | 文字样式。 |
| `iterations` | `Int` | `MochiMarqueeTextDefaults.Iterations` | 非负的往返次数，零表示静止。 |
| `velocity` | `Dp` | `MochiMarqueeTextDefaults.Velocity` | 每秒移动的距离，须为有限正值。 |
| `pauseMillis` | `Int` | `MochiMarqueeTextDefaults.PauseMillis` | 在两端各停留多久，单位为毫秒，不能为负。 |
| `fadeLength` | `Dp` | `MochiMarqueeTextDefaults.FadeLength` | 边缘渐隐长度，须为有限非负值，零关闭渐隐。 |

## MochiMarqueeTextDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Iterations` | `1` | 往返一次。 |
| `Velocity` | `30.dp` | 每秒移动距离。 |
| `PauseMillis` | `1200` | 每端的停留时长。 |
| `FadeLength` | `12.dp` | 被遮挡一侧的渐隐长度。 |
