# 在已有 Material 3 应用中接入

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/material3.md)

在宿主的 `MaterialTheme` 内，用 `MochiMaterialTheme` 包住要替换的控件、设置行或页面。它将当前的 `colorScheme`、`typography` 和 `shapes` 映射到 `MochiTheme`。窗口和系统栏、导航、越界回弹以及 `LocalIndication` 仍由宿主管理。

## 添加依赖

`mochi-material3` 是可选的 Kotlin Multiplatform 模块，尚未发布。保留应用已有的 Material 3 依赖。在本仓库的 AndroidX 应用模块中添加以下依赖。

```kotlin
dependencies {
    implementation(project(":mochi-material3"))
}
```

该模块已引入 `mochi-compose`。单独使用核心库不会引入 Material 3。

| 目标 | 本仓库的 Material 3 依赖 |
|---|---|
| AndroidX | `androidx.compose.material3:material3`，由 Compose BOM `2026.02.00` 选择 `1.4.0` |
| desktop JVM | `org.jetbrains.compose.material3:material3:1.12.0-alpha03` |

本地构建[单独使用 Hiro 的应用](hiro.md)时，在核心库的 desktop JAR 之外加入 `mochi-material3` 的 desktop JAR，并添加与 Hiro 同版本的 `me.earzuchan.hiro:material3`。[Mochi Skia 双路径插件](mochi-skia.md)尚未打包 Hiro 的 Material 3 实现。

## 替换一个开关

下面的设置行保留 Material 3 的 `Text`，只把开关换成 `MochiSwitch`。选中状态和回调仍由调用方传入。

```kotlin
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.material3.MochiMaterialTheme

@Composable
fun SyncSetting(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row {
        Text("同步")
        MochiMaterialTheme {
            MochiSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
```

桥接入口读取 Material 3 的 `LocalContentColor` 和 `LocalTextStyle`。委托给 Material 3 的按钮和图标按钮会在内容插槽内再次同步这两个值。插槽里的 Mochi 文字和图标因此沿用按钮当前的内容色，文字也沿用宿主的字样式。外层 Material 3 的设置保持不变。

桥接模块通过核心库的 `MochiHostTheme` 提供局部主题，并用 `MochiHostControls` 接入宿主控件。使用 Material 3 时只需调用 `MochiMaterialTheme`。可运行 [MaterialHostTest](../../../mochi-material3/src/androidUnitTest/kotlin/ui/feice/mochi/material3/MaterialHostTest.kt) 查看同屏混用和切换深浅色的例子。

## MochiMaterialTheme 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `dark` | `Boolean` | `surface.luminance() < onSurface.luminance()` | 默认按宿主色板判断。显式传入深色模式状态只改变 Mochi 的 `isDark` 标记，色板保持不变。 |
| `materials` | `MochiMaterials` | `MochiMaterials(scrollEdge = null)` | 默认关闭玻璃和滚动边缘模糊。 |
| `useMochiControls` | `Boolean` | `false` | 传 `true` 让下列控件使用 Mochi 原有的绘制和交互，仍沿用宿主主题。 |
| `content` | `@Composable () -> Unit` | 必填 | 可在同一作用域中混用两套组件。 |

## 默认委托范围

`useMochiControls = false` 时，下列控件默认委托给 Material 3。

| Mochi 控件 | 委托条件 |
|---|---|
| [`MochiButton`、`MochiIconButton`](../components/button.md) | 使用默认按压行为的实色、描边和文字样式。显式玻璃样式、栏内玻璃和自定义按压行为由 Mochi 处理。 |
| [`MochiSwitch`](../components/switch.md) | `gel`、`hapticProfile` 和 `colors.thumbShadow` 都为默认值时使用 `Switch`。 |
| [`MochiSlider`](../components/slider.md) | 与开关相同的三项保留默认值，范围跨度有限且大于零，`origin = null` 且 `detents` 为空时使用 `Slider`。支持 `steps`。 |

可点击的 [`MochiListRow` 和 `MochiListButton`](../components/list.md) 保留 Mochi 布局，用 Compose 的 `Modifier.clickable` 处理点击，按宿主的 `LocalIndication` 显示按压反馈，不再叠加 Mochi 的整行高亮。

默认在整个 `MochiMaterialTheme` 内容范围内提供 `LocalMochiReduceMotion = true` 和 `MochiShadows.None`。减弱动效只影响读取该值的 Mochi 组件，不改变 Material 3 的动画或范围外的控件。

要让示例中的开关使用 Mochi 交互和阴影，改用 `MochiMaterialTheme(useMochiControls = true)`。此时保留上层的 `LocalMochiReduceMotion`，包括上层已设置的 `true`。值为 `null` 时跟随系统。

## 单独开启玻璃或模糊

通过 `MochiMaterialTheme` 的 `materials` 参数配置材质，与 `useMochiControls` 分开设置。`mochiGlassMaterials()` 默认同时开启玻璃和滚动边缘模糊。

- 只开启滚动边缘模糊时，传 `MochiMaterials()`。它的 `scrollEdge` 默认为 `MochiScrollEdge.Default`。
- 只开启玻璃时，传 `mochiGlassMaterials(scrollEdge = null)`。正文按钮还要显式选用 `MochiButtonStyle.Glass` 或 `MochiButtonStyle.ProminentGlass`。没有 `controlGlass` 时分别回退为 `Tonal` 和 `Filled`。需要折射滚动内容的浮动栏须提供[背景采样源](effects.md)。
