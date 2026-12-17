# MochiTaskProgressCard

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/task-progress-card.md)

`ui.feice.mochi.basic.MochiTaskProgressCard` 用于展示单个后台导出、上传或下载任务的实时状态、速率、进度条与行尾控制按钮。Android 和桌面端使用实色分组背景，标题过长时用 [MochiMarqueeText](marquee-text.md) 往返一次。任务执行、速率计算和操作状态由应用负责。

总量未知时只显示等待进度条。传入 `0f` 后显示确定进度和 `0%`。百分比向下取整，实际完成才显示 `100%`。[文件传输页](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/TransferPage.kt)演示取消和重新发送。

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.basic.Text

@Composable
fun ExportTask(name: String, progress: Float?, onCancel: () -> Unit) {
    MochiTaskProgressCard(name, progress, status = "正在导出音频") {
        MochiButton(onClick = onCancel) { Text("取消") }
    }
}
```

## 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 任务或文件名。 |
| `progress` | `Float?` | 必填 | `null` 表示总量未知。其他值限制在 0 到 1，`NaN` 视为零。 |
| `modifier` | `Modifier` | `Modifier` | 默认占满可用宽度。 |
| `status` | `String?` | `null` | 当前步骤。空白时隐藏。 |
| `rate` | `String?` | `null` | 带单位的速率。空白时隐藏。 |
| `colors` | `MochiTaskProgressCardColors` | `MochiTaskProgressCardDefaults.colors()` | 实色背景、标题、次要文字、进度与轨道颜色。 |
| `action` | `@Composable () -> Unit` | `{}` | 行尾操作。由按钮设置启用状态和无障碍名称。 |

## MochiTaskProgressCardDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `Padding` | `16.dp` | 四周内边距，跟随 `MochiDefaults.PageHorizontalPadding`。 |
| `Spacing` | `12.dp` | 主行、行尾操作和进度区之间的间距。 |
| `DetailSpacing` | `4.dp` | 任务名下各行的间距。 |
| `colors(container, title, detail, progress, track)` | `MochiTaskProgressCardColors` | 默认 `container = MochiDefaults.groupedContainer()`、`title = onSurface`、`detail = onSurfaceVariant`、`progress = primary`、`track = progress.copy(alpha = progress.alpha * MochiProgressDefaults.TrackAlpha)`。 |
