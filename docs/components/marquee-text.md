# MochiMarqueeText

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/marquee-text.md)

`ui.feice.mochi.effect.content.MochiMarqueeText` scrolls overflowing single-line titles or file names back and forth inside a bounded slot when truncation would hide key identifiers. Both Android and desktop decide whether to scroll from the measured text width. Overflowing text scrolls to the end and returns to the start once by default. Each end fades only while part of the text remains clipped beyond it. Replacing the text transitions in place with a blur fade.

Give the text a bounded width. Reduced motion uses an ellipsis for overflow. The component inherits the local text style and color and draws no background or glass. See the long file name in the [transfer demo](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/TransferPage.kt).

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

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Text to display. Line breaks become spaces. |
| `modifier` | `Modifier` | `Modifier` | Layout constraints for the line. |
| `enabled` | `Boolean` | `true` | Use an ellipsis when disabled. |
| `color` | `Color` | `Color.Unspecified` | Falls back to the style or the local content color. |
| `style` | `TextStyle` | `LocalTextStyle.current` | Text style. |
| `iterations` | `Int` | `MochiMarqueeTextDefaults.Iterations` | Nonnegative number of round trips. Zero disables scrolling. |
| `velocity` | `Dp` | `MochiMarqueeTextDefaults.Velocity` | Travel distance per second. Must be finite and positive. |
| `pauseMillis` | `Int` | `MochiMarqueeTextDefaults.PauseMillis` | Nonnegative pause at each end in milliseconds. |
| `fadeLength` | `Dp` | `MochiMarqueeTextDefaults.FadeLength` | Finite nonnegative fade length. Zero turns off fading. |

## MochiMarqueeTextDefaults

| Name | Value | Description |
|---|---|---|
| `Iterations` | `1` | One round trip. |
| `Velocity` | `30.dp` | Distance per second. |
| `PauseMillis` | `1200` | Pause at each end in milliseconds. |
| `FadeLength` | `12.dp` | Fade length at a clipped edge. |
