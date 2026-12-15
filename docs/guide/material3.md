# Use Mochi in an existing Material 3 app

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/material3.md)

Inside the host’s `MaterialTheme`, wrap a control, settings row or screen in `MochiMaterialTheme`. It maps the current `colorScheme`, `typography` and `shapes` to `MochiTheme`. Keep the host’s window and system bar settings, navigation and overscroll. The bridge leaves `LocalIndication` in place.

## Add the dependency

`mochi-material3` is an optional Kotlin Multiplatform module. It has not been published yet. Keep the app’s existing Material 3 dependency. In an AndroidX app module in this repository, add the following dependency.

```kotlin
dependencies {
    implementation(project(":mochi-material3"))
}
```

The module brings in `mochi-compose`. Using the core library alone does not pull in Material 3.

| Target | Material 3 dependency in this repository |
|---|---|
| AndroidX | `androidx.compose.material3:material3` at `1.4.0` via Compose BOM `2026.02.00` |
| desktop JVM | `org.jetbrains.compose.material3:material3:1.12.0-alpha03` |

For a local [Hiro-only](hiro.md) build, add the `mochi-material3` desktop JAR alongside the core desktop JAR. Add `me.earzuchan.hiro:material3` at the same version as Hiro. The [Mochi Skia dual-renderer plugin](mochi-skia.md) does not yet package Hiro’s Material 3 implementation.

## Replace one switch

This settings row keeps Material 3’s `Text` and replaces only the switch with `MochiSwitch`. The caller still supplies the checked state and callback.

```kotlin
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.material3.MochiMaterialTheme

@Composable
fun SyncSetting(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row {
        Text("Sync")
        MochiMaterialTheme {
            MochiSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
```

The bridge reads Material 3’s `LocalContentColor` and `LocalTextStyle`. Delegated buttons and icon buttons copy both values again inside their content slots. Mochi text and icons in those slots inherit the button’s current content color, and text inherits the host’s text style. The surrounding Material 3 values stay unchanged.

The bridge uses the core library’s `MochiHostTheme` to scope the theme and `MochiHostControls` to supply host controls. Material 3 apps only need to call `MochiMaterialTheme`. [MaterialHostTest](../../mochi-material3/src/androidUnitTest/kotlin/ui/feice/mochi/material3/MaterialHostTest.kt) shows mixed controls and a light-to-dark theme change.

## MochiMaterialTheme parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `dark` | `Boolean` | `surface.luminance() < onSurface.luminance()` | Uses the host’s color scheme. Passing a dark mode flag changes Mochi’s `isDark` flag without recoloring the palette. |
| `materials` | `MochiMaterials` | `MochiMaterials(scrollEdge = null)` | Glass and scroll-edge blur are off by default. |
| `useMochiControls` | `Boolean` | `false` | Pass `true` to use Mochi rendering and interactions for the controls below while keeping the host theme. |
| `content` | `@Composable () -> Unit` | Required | Both libraries’ components can share this scope. |

## Which controls delegate by default

With `useMochiControls = false`, the following controls delegate to Material 3 by default.

| Mochi control | When it delegates |
|---|---|
| [`MochiButton` and `MochiIconButton`](../components/button.md) | Solid, outlined and text styles with default press behavior. Mochi handles explicit glass styles, glass bar controls and custom press behavior. |
| [`MochiSwitch`](../components/switch.md) | Uses `Switch` when `gel`, `hapticProfile` and `colors.thumbShadow` keep their defaults. |
| [`MochiSlider`](../components/slider.md) | Uses `Slider` with the same three defaults, a finite positive range span, `origin = null` and empty `detents`. Supports `steps`. |

Clickable [`MochiListRow` and `MochiListButton`](../components/list.md) keep their Mochi layout. Compose’s `Modifier.clickable` handles taps and uses the host’s `LocalIndication` for press feedback. Mochi skips its own row highlight.

By default, `MochiMaterialTheme` provides `LocalMochiReduceMotion = true` and `MochiShadows.None` throughout its content. Reduced motion affects only Mochi components that read this value. Material 3 animations and controls outside the scope are unaffected.

To use Mochi interactions and shadows for the switch above, change the wrapper to `MochiMaterialTheme(useMochiControls = true)`. This preserves the parent’s `LocalMochiReduceMotion`, including an explicit `true`. A value of `null` follows the system setting.

## Enable glass or blur separately

Set `materials` on `MochiMaterialTheme` independently of `useMochiControls`. `mochiGlassMaterials()` enables both glass and scroll-edge blur by default.

- For scroll-edge blur alone, pass `MochiMaterials()`. Its `scrollEdge` defaults to `MochiScrollEdge.Default`.
- For glass alone, pass `mochiGlassMaterials(scrollEdge = null)`. Body buttons also require an explicit `MochiButtonStyle.Glass` or `MochiButtonStyle.ProminentGlass`. Without `controlGlass`, they fall back to `Tonal` and `Filled` respectively. Floating bars need a [backdrop](effects.md) to refract scrolling content.
