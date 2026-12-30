# 随心配

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/looks.md)

Mochi 自带四套外观：Mochi、Material 3、iOS 和 Nothing。先选一整套，再改想改的几项，写在一处，页面代码不用动。

## 选一整套

<!-- snippet: look -->
```kotlin
MochiTheme(look = MochiLooks.Ios) { App() }
```

| 外观 | 模块 | 样子 |
|---|---|---|
| `MochiLooks.Mochi` | `mochi-compose` | 从壁纸取色，白色卡片列表，与直接写 `MochiTheme { }` 相同 |
| `MochiLooks.Material` | `mochi-m3` | 从壁纸取色，表面带主题色调，列表每行分开，Material 3 的开关、滑块和进度条等[控件](../components/m3-controls.md#一次换成-material-3-样式) |
| `MochiLooks.Ios` | `mochi-ios` | iOS 系统颜色，分组卡片列表，液态玻璃 |
| `MochiLooks.Nothing` | `mochi-nothing` | 黑白灰，用红色表示选中 |

后三套在各自的模块里，加上依赖就能用。它们都由 Mochi 自己绘制，不需要 Google 的 `material3` 库。

深浅色默认跟随系统，自己控制时传 `isDark`。

## 改其中几项

<!-- snippet: look-customize -->
```kotlin
private val MyLook = MochiLooks.Ios.customize {
    colors = MochiLookColors.Wallpaper // 从壁纸取色
    lists = MochiListStyle.Separate // 列表每行分开
    controls = M3ControlStyle // Material 3 的开关、滑块和进度条等
    glass = null // 不用液态玻璃
}
```

没有写的项跟着原来那套走。

| 项 | 可以填 |
|---|---|
| `colors` | `MochiLookColors.Wallpaper`、`Ios`、`Nothing`，应用自己的颜色用 `seed(color)`，做好的配色用 `custom(light, dark)` |
| `lists` | `Grouped` 一整张卡片，`Separate` [每行分开](../components/list.md#每行分开) |
| `controls` | `null` 使用 Mochi 自己的，`M3ControlStyle` 换成 [Material 3 样式](../components/m3-controls.md) |
| `glass` | `null` 不用玻璃，`MochiGlassDefaults.Regular` 等[玻璃样式](theme.md#液态玻璃mochiglass) |
| `topBar` | `Frosted`、`GradientBlur`、`SolidFade`、`TranslucentFade`，`null` 没有效果 |
| `textStyles` | 应用自己的[字阶](theme.md#mochitextstyles)，`null` 使用默认 |
| `pureBlackDark` | 深色背景是否纯黑，`null` 由配色决定 |

- 平滑圆角、弹簧动效和手势每套都一样，不在这里切换。
- `controls` 管开关、勾选框、单选按钮、滑块、进度条和加载图标。某一块想保持 Mochi 的样子，[在那里提供 `null`](../components/m3-controls.md#让某一块保持-mochi-的样子)。
- 颜色成组更换。iOS 外观换成壁纸取色后，开关也不再是绿色，不会混用两套颜色。
- 想让卡片带主题色调，用 `MochiLookColors.wallpaper(tonalSurfaces = true)` 或 `seed(color, tonalSurfaces = true)`。
- 菜单、面板需要各用一种玻璃时，给 `MochiTheme` 传 `materials`。

## 应用开着时切换

<!-- snippet: look-switch -->
```kotlin
var look by remember { mutableStateOf(MochiLooks.Mochi) }

MochiTheme(look = look) {
    MochiButton(onClick = { look = MochiLooks.Ios }) { Text("换成 iOS") }
}
```

整个画面从旧外观淡入新外观，停在哪一页、滚到哪里都不变。只换颜色时，颜色逐渐变化。系统关闭动画时立即切换。

想让新外观从手指处展开，自己保存过渡状态，在 `reveal` 里修改：

```kotlin
val transition = rememberMochiThemeRevealState()

MochiTheme(look = look, isDark = dark, transition = transition) {
    MochiSwitch(dark, { on -> transition.reveal { dark = on } })
}
```

外观不会自动保存。让用户自己选时，保存选了哪一套，下次启动再对应回来。

## 只换一小块

<!-- snippet: look-scope -->
```kotlin
MochiLookScope(MochiLooks.Material) { SettingsPreview() }
```

适合在设置页里预览另一套外观，或者让某一块固定使用一种样式。圆角、动画和阴影沿用外面的主题。

## 几处都设置了，听谁的

离控件越近越优先：

| 顺序 | 在哪里设置 | 例子 |
|---|---|---|
| 1 | 控件自己的参数 | `MochiSwitch(colors = …)`、`MochiProgressBar(color = …)` |
| 2 | 包住这一块的外观 | `MochiLookScope(…)`、`LocalMochiControlStyle provides null` |
| 3 | 在预设上改过的项 | `MochiLooks.Ios.customize { … }` |
| 4 | 预设自带的默认值 | `MochiLooks.Ios` |

所以换预设时，页面里明确写了颜色的控件不会变色。传入的颜色或进度条粗细正好等于默认值时，按没写处理，跟着外观走。

带 `M3` 前缀的控件始终是 Material 3 的样子，不受 `controls` 影响。

## 让用户自己改预设

只保存用户改过的项，不要把改完的整套外观存下来。这样没改过的项始终跟着预设，用户也能随时恢复原样：

<!-- snippet: look-user -->
```kotlin
/** 用户在设置里改过的项，没改过的是 null。 */
private data class UserLook(val lists: MochiListStyle? = null, val glass: Boolean? = null)

/** 先用预设，再盖上用户改过的项。 */
private fun MochiLook.with(user: UserLook): MochiLook = customize {
    user.lists?.let { lists = it }
    user.glass?.let { glass = if (it) MochiGlassDefaults.Regular else null }
}
```

```kotlin
MochiTheme(look = MochiLooks.Ios.with(user)) { App() }
```

- 恢复原样：换回一个空的 `UserLook()`。
- 有几套预设可选时，每套各存一份 `UserLook`。这样在 iOS 上关掉玻璃，不会影响 Material，切回来时改动也还在。示例的 [EditableLook.kt](../../../example/src/commonMain/kotlin/ui/feice/mochi/demo/EditableLook.kt) 就是这样做的，还包括保存和读取。

## 从原来的写法换过来

`MochiTheme(controller)`、`MochiIosTheme`、`MochiNothingTheme` 和 `LocalMochiSegmentedLists` 等都照常能用，不改也没关系。

| 原来 | 现在 |
|---|---|
| `MochiIosTheme(glass = false)` | `MochiLooks.Ios.customize { glass = null }` |
| `MochiIosTheme(highContrast = true)` | `colors = MochiLookColors.IosHighContrast` |
| `MochiNothingTheme { }` | `MochiLooks.Nothing` |
| `ThemeController` 的主题色、取色算法和对比度 | `MochiLookColors.wallpaper(…)`、`seed(…)` 的参数 |
| `ThemeController.tonalSurfaces` | `wallpaper(…)`、`seed(…)` 的 `tonalSurfaces` |
| `materials = mochiGlassMaterials()` | `glass = MochiGlassDefaults.Regular` |

## 做一套自己的

项目里反复用到的搭配，写成一个 `MochiLook` 就能到处用。连配色也想自己做时，实现 `MochiLookColors`，`mochi-ios` 的 [IosLook.kt](../../../mochi-ios/src/commonMain/kotlin/ui/feice/mochi/ios/IosLook.kt) 是一个完整的例子。
