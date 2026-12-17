# MochiTaskProgressCard

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/task-progress-card.md)

`ui.feice.mochi.basic.MochiTaskProgressCard` displays the live status, transfer rate, progress bar, and trailing action for a single background export, upload, or download task. On Android and desktop the card uses a solid grouped surface, and [MochiMarqueeText](marquee-text.md) scrolls a long title once. The app runs the task, calculates the transfer rate and manages actions.

An unknown total shows an indeterminate bar without a percentage. Pass `0f` for a determinate bar at `0%`. The percentage rounds down and only reaches `100%` on completion. See cancel and retry in the [transfer demo](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/TransferPage.kt).

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.basic.Text

@Composable
fun ExportTask(name: String, progress: Float?, onCancel: () -> Unit) {
    MochiTaskProgressCard(name, progress, status = "Exporting audio") {
        MochiButton(onClick = onCancel) { Text("Cancel") }
    }
}
```

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `title` | `String` | Required | Task or file name. |
| `progress` | `Float?` | Required | `null` for an unknown total. Other values are clamped to 0–1. `NaN` counts as zero. |
| `modifier` | `Modifier` | `Modifier` | Fills the available width by default. |
| `status` | `String?` | `null` | Current step. Blank text is hidden. |
| `rate` | `String?` | `null` | Rate with units. Blank text is hidden. |
| `colors` | `MochiTaskProgressCardColors` | `MochiTaskProgressCardDefaults.colors()` | Colors for the solid surface, title, details, progress and track. |
| `action` | `@Composable () -> Unit` | `{}` | Trailing action. The button provides its enabled state and accessible name. |

## MochiTaskProgressCardDefaults

| Name | Value | Description |
|---|---|---|
| `Padding` | `16.dp` | Inset on all sides from `MochiDefaults.PageHorizontalPadding`. |
| `Spacing` | `12.dp` | Gap between the main content, action and progress area. |
| `DetailSpacing` | `4.dp` | Spacing between detail lines. |
| `colors(container, title, detail, progress, track)` | `MochiTaskProgressCardColors` | `container = MochiDefaults.groupedContainer()`, `title = onSurface`, `detail = onSurfaceVariant`, `progress = primary`, `track = progress.copy(alpha = progress.alpha * MochiProgressDefaults.TrackAlpha)`. |
