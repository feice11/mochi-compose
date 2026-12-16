# MochiIntField

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/int-field.md)

A single-line integer field in `ui.feice.mochi.basic`. The callback runs as soon as the number changes within range. An empty field, a lone minus sign or an out-of-range number can stay on screen while editing. Overflow and out-of-range numbers show an error. An edit containing other characters is rejected in full.

Done, focus loss, disabling, recreation and changes to the external value or range discard temporary text and display `value`. Use `rememberSaveable` for the last accepted number. Values passed in by the caller are never clamped.

The field accepts digits `0` through `9` and an initial `-` for signed ranges. It requests a number keyboard for nonnegative ranges and an ASCII keyboard for signed ranges. The keyboard app controls the layout and may place the minus sign on a symbols page.

The [quantity and search example](../../example/src/commonMain/kotlin/ui/feice/mochi/demo/pages/FieldEditingPage.kt) uses both fields to pick a drink, set the quantity and calculate the total.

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

## Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `value` | `Int` | Required | Current integer. |
| `onValueChange` | `(Int) -> Unit` | Required | Receives a new valid integer. |
| `modifier` | `Modifier` | `Modifier` | Applied to the whole component. |
| `enabled` | `Boolean` | `true` | Whether editing is enabled. |
| `valueRange` | `IntRange` | `MochiIntFieldDefaults.ValueRange` | Nonempty range, inclusive of both endpoints. |
| `placeholder` | `String` | `""` | Text to show when the field is empty. |
| `rangeError` | `String?` | `null` | Out-of-range message. Defaults to the two bounds. |
| `supportingText` | `String?` | `null` | Supporting text below the field. |
| `selectAllOnFocus` | `Boolean` | `true` | Select all text on focus. |
| `colors` | `MochiTextFieldColors` | `MochiTextFieldDefaults.colors()` | Field colors. |
| `leading` | `@Composable (() -> Unit)?` | `null` | Content before the input. |
| `trailing` | `@Composable (() -> Unit)?` | `null` | Content after the input. |

## MochiIntFieldDefaults

| Name | Value | Description |
|---|---|---|
| `ValueRange` | `Int.MIN_VALUE..Int.MAX_VALUE` | Signed 32-bit integers. |
