# Mix and match

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/looks.md)

Mochi comes with four looks: Mochi, Material 3, iOS and Nothing. Start with a complete look and change only the parts you want. It all goes in one place, and your screens stay as they are.

## Pick a look

<!-- snippet: look -->
```kotlin
MochiTheme(look = MochiLooks.Ios) { App() }
```

| Look | Module | What you get |
|---|---|---|
| `MochiLooks.Mochi` | `mochi-compose` | Wallpaper colors and white card lists, the same as plain `MochiTheme { }` |
| `MochiLooks.Material` | `mochi-m3` | Wallpaper colors, tinted surfaces, separate list rows, and Material 3 [controls](../components/m3-controls.md#switch-to-material-3-at-once) such as switches, progress bars and text fields |
| `MochiLooks.Ios` | `mochi-ios` | iOS system colors, grouped card lists and liquid glass |
| `MochiLooks.Nothing` | `mochi-nothing` | Black, white and gray, with red for selection |

The last three live in their own modules; add the dependency to use them. Mochi draws all of them itself, so none needs Google's `material3` library.

Light and dark follow the system. Pass `isDark` to control it yourself.

## Change a few parts

<!-- snippet: look-customize -->
```kotlin
private val MyLook = MochiLooks.Ios.customize {
    colors = MochiLookColors.Wallpaper // 从壁纸取色
    lists = MochiListStyle.Separate // 列表每行分开
    controls = M3ControlStyle // Material 3 的开关、进度条和输入框等
    glass = null // 不用液态玻璃
}
```

Anything you leave out stays as it was in the original look.

| Part | Values |
|---|---|
| `colors` | `MochiLookColors.Wallpaper`, `Ios`, `Nothing`, `seed(color)` for your brand color, or `custom(light, dark)` for finished schemes |
| `lists` | `Grouped` for one card, `Separate` for [separate rows](../components/list.md#separate-rows) |
| `controls` | `null` for Mochi's own, `M3ControlStyle` for the [Material 3 style](../components/m3-controls.md) |
| `glass` | `null` for none, or a [glass style](theme.md#liquid-glass-mochiglass) such as `MochiGlassDefaults.Regular` |
| `topBar` | `Frosted`, `GradientBlur`, `SolidFade`, `TranslucentFade`, or `null` for no effect |
| `textStyles` | Your own [type scale](theme.md#mochitextstyles), `null` for the default |
| `pureBlackDark` | Whether dark backgrounds are pure black, `null` to let the colors decide |

- Smooth corners, spring motion and gestures are the same in every look and are not switched here.
- `controls` covers switches, checkboxes, radio buttons, sliders, progress bars, loading icons and text fields. To keep Mochi's own in one area, [provide `null` there](../components/m3-controls.md#keep-the-mochi-look-in-one-area).
- Colors change as a set. Give the iOS look wallpaper colors and its switches stop being green, so two palettes never mix.
- For tinted cards, use `MochiLookColors.wallpaper(tonalSurfaces = true)` or `seed(color, tonalSurfaces = true)`.
- To use different glass for menus and sheets, pass `materials` to `MochiTheme`.

## Switch while the app is running

<!-- snippet: look-switch -->
```kotlin
var look by remember { mutableStateOf(MochiLooks.Mochi) }

MochiTheme(look = look) {
    MochiButton(onClick = { look = MochiLooks.Ios }) { Text("换成 iOS") }
}
```

The whole screen fades from the old look to the new one, and the current page and scroll position stay put. When only colors change, they shift gradually. With system animations off, the switch is instant.

To open the new look from the finger instead, keep the transition state and make the change inside `reveal`:

```kotlin
val transition = rememberMochiThemeRevealState()

MochiTheme(look = look, isDark = dark, transition = transition) {
    MochiSwitch(dark, { on -> transition.reveal { dark = on } })
}
```

Looks are not saved for you. If users can choose one, store which one they picked and map it back at the next launch.

## Change one part of the screen

<!-- snippet: look-scope -->
```kotlin
MochiLookScope(MochiLooks.Material) { SettingsPreview() }
```

Use it to preview another look in settings, or to keep one area in a fixed style. Corners, motion and shadows come from the surrounding theme.

## Coming from the earlier APIs

`MochiTheme(controller)`, `MochiIosTheme`, `MochiNothingTheme`, `LocalMochiSegmentedLists` and the rest keep working. You do not have to change anything.

| Before | Now |
|---|---|
| `MochiIosTheme(glass = false)` | `MochiLooks.Ios.customize { glass = null }` |
| `MochiIosTheme(highContrast = true)` | `colors = MochiLookColors.IosHighContrast` |
| `MochiNothingTheme { }` | `MochiLooks.Nothing` |
| Key color, palette style and contrast on `ThemeController` | Parameters of `MochiLookColors.wallpaper(…)` and `seed(…)` |
| `ThemeController.tonalSurfaces` | `tonalSurfaces` in `wallpaper(…)` and `seed(…)` |
| `materials = mochiGlassMaterials()` | `glass = MochiGlassDefaults.Regular` |

## Make your own

Keep a combination you use often in a `MochiLook` and reuse it anywhere. To supply your own colors as well, implement `MochiLookColors`. [IosLook.kt](../../mochi-ios/src/commonMain/kotlin/ui/feice/mochi/ios/IosLook.kt) in `mochi-ios` is a complete example.
