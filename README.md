<p align="center">
  <img src="docs/assets/mochi-cover.svg" alt="Mochi Compose" width="100%">
</p>

<p align="center">The best of both worlds for Jetpack Compose: Monet dynamic color and MD3 Expressive shapes, paired with iOS design conventions, components, interaction, motion, and liquid glass.</p>

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.feice11/mochi-compose"><img src="https://img.shields.io/maven-central/v/io.github.feice11/mochi-compose?label=Maven%20Central" alt="Maven Central"></a>
  <a href="https://github.com/feice11/mochi-compose/actions/workflows/build.yml"><img src="https://github.com/feice11/mochi-compose/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/minSdk-23-3DDC84?logo=android&logoColor=white" alt="minSdk 23">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.3">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License"></a>
</p>

<p align="center">
  English · <a href="README.zh-CN.md">简体中文</a> · <a href="https://github.com/feice11/mochi-compose/releases/latest">Demo APK</a> · <a href="CHANGELOG.md">Changelog</a> · <a href="https://t.me/mochicompose">Telegram</a>
</p>

<p align="center">
  <a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-en.svg" alt="Sponsor Mochi on afdian" height="68"></a>
</p>

## Highlights

Mochi is a Jetpack Compose UI library for Android (with no `material3` dependency) that brings Android's color and shape expressiveness together with iOS layout conventions, components, touch physics, and materials—giving you the best of both worlds without having to choose:

- **Monet dynamic color & pluggable appearances**: Built-in Android wallpaper dynamic color and Material 3 Expressive tonal palettes and type scale with smooth palette and dark-mode transitions, plus optional [iOS](docs/guide/ios-theme.md) and [Nothing](docs/guide/nothing-theme.md) appearance modules.
- **MD3 Expressive shapes & G2 continuous corners**: Ships all 35 Material 3 Expressive normalized polygons and custom extensions (`MochiExpressiveShapes`) with interruptible spring morphing, alongside G2 continuous-curvature corners and concentric insets across containers and capsules.
- **iOS design conventions & full component suite**: Follows iOS 26 grouped-list metrics, collapsing large titles, optical alignment, and layout spacing across buttons, dropdown and context menus, sheets, wheel and calendar pickers, charts, search, and navigation scaffolds.
- **1:1 touch interaction, spring motion & liquid glass**: Controls deform elastically with fingertip press glow, menus expand from their trigger buttons, and push, source-card, and predictive-back transitions run on interruptible springs; floating chrome supports optional AGSL liquid glass and scroll-edge blur, paired with `MochiFeedback` same-frame five-tier adaptive haptics and physical-modeling sound.

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/assets/preview/catalog.png" alt="Component catalog"><br><sub>Component catalog</sub></td>
    <td align="center" width="25%"><img src="docs/assets/preview/glass.png" alt="Liquid glass tab bar"><br><sub>Liquid glass tab bar</sub></td>
    <td align="center" width="25%"><img src="docs/assets/preview/menu-dark.png" alt="Glass menu, dark mode"><br><sub>Glass menu, dark mode</sub></td>
    <td align="center" width="25%"><img src="docs/assets/preview/nothing.png" alt="Nothing appearance"><br><sub>Nothing appearance</sub></td>
  </tr>
</table>

In the demo, choose **Theme → Language** to switch between English, Español and 简体中文. In Components, Effects or Navigation, open the view menu next to Search to choose grid or list. Search also finds examples and presets, such as Aurora or Frosted. Open **About → What’s New** for the changes or **About → Integration Guide** for copyable Compose examples.

## Installation

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.3.0")

    // Optional modules
    implementation("io.github.feice11:mochi-icons:0.3.0")   // Lucide vector icon set
    implementation("io.github.feice11:mochi-ios:0.3.0")     // iOS appearance
    implementation("io.github.feice11:mochi-nothing:0.3.0") // Nothing appearance
}
```

Requires `compileSdk` 36, `minSdk` 23, and Kotlin 2.3. Artifacts are published to Maven Central under `io.github.feice11` (`0.1.x` artifacts remain on JitPack as `com.github.feice11:mochi-compose`).

## Usage

```kotlin
setContent {
    MochiTheme(controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }) {
        var expanded by remember { mutableStateOf(false) }
        var selected by remember { mutableIntStateOf(0) }
        val items = remember { persistentListOf(MochiItem("Recent"), MochiItem("Name"), MochiItem("Size")) }

        MochiDropdown(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            items = items,
            onItemClick = { selected = it },
            selectedIndex = selected,
        ) {
            Text("Sort by ${items[selected].label}")
        }
    }
}
```

Liquid glass is configured once at the theme root. Components read `MochiTheme.materials` directly, so screens require no material branches:

```kotlin
MochiTheme(colors = colors, materials = mochiGlassMaterials()) { /* ... */ }
```

To bootstrap a new app, copy [MochiAppStarter.kt](example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt), a runnable two-screen skeleton with theme, navigation, shared toolbars, and toasts wired up. Its screen bodies are left empty on purpose: decide each screen's layout from its own content rather than from the demo pages, which are a component catalog, not screen templates. Read the [application integration guide](docs/guide/application-integration.md) for composition and component guidelines, or pass [llms.txt](llms.txt) to coding assistants.

### Draft mode

When building an app with a coding assistant, say `draft mode` first. Without a supplied design, the assistant asks a few questions, then produces a pannable, zoomable wireframe draft that settles screens, focal points, trade-offs, and navigation before any code is written. The draft records decisions rather than serving as a blueprint to copy, and its accent color and light/dark canvas follow the app's theme. See [draft mode](docs/guide/draft-mode.md) for the process, the template, and the snippet to add to your own project.

## Components

- Controls: [buttons, button groups and download button](docs/components/button.md), [chips](docs/components/chip.md), [segmented control](docs/components/segmented.md), [switch and checkbox](docs/components/switch.md), [slider](docs/components/slider.md), [intensity slider](docs/components/intensity-slider.md), [stepper](docs/components/stepper.md), [text field](docs/components/textfield.md), [composer bar and attachment trays](docs/components/composer-bar.md), [passcode and keypad](docs/components/passcode.md)
- Menus and overlays: [dropdown](docs/components/dropdown.md), [context menu and long-press preview](docs/components/context-menu.md), [edit menu and text toolbar](docs/components/edit-menu.md), [popover, confirmations and radial menu](docs/components/popover.md), [dialog](docs/components/dialog.md), [toast, banner notification and capsule HUD](docs/components/toast.md), [sheet and blur sheet](docs/components/sheet.md), [share and activity sheet](docs/components/share-sheet.md), [browser sheet](docs/components/browser-sheet.md), [spotlight, lightbox and focus lens](docs/components/spotlight.md)
- Lists and toolbars: [grouped list, editing and index bar](docs/components/list.md), [pull to refresh, empty state and wavy progress](docs/components/refresh.md), [bottom, floating and keyboard toolbars](docs/components/toolbar.md)
- Pickers: [wheel, date and time](docs/components/picker.md), [calendar](docs/components/calendar.md), [color picker](docs/components/color-picker.md), [selection cards](docs/components/select-frame.md)
- Display: [carousel and page control](docs/components/pager.md), [card stack and depth stack](docs/components/card-stack.md), [badges, avatars and gauges](docs/components/badge.md), [charts](docs/components/chart.md), [icons](docs/components/icons.md), [symbol effects](docs/components/symbol-effects.md), [expressive shapes and morphing](docs/components/shapes.md)
- Navigation and scroll: [large title, search bar and search overlay](docs/components/navbar.md), [tab bar](docs/components/tabbar.md), [sidebar](docs/components/sidebar.md), [scroll indicator, scroll transition, stretchy header and velocity blur](docs/components/scroll-effects.md), [page transitions and predictive back](docs/guide/navigation.md)

Guides: [design philosophy](docs/guide/philosophy.md), [design principles](docs/guide/design-principles.md), [theme and materials](docs/guide/theme.md), [effects](docs/guide/effects.md), [content transitions](docs/guide/content-transitions.md), [overscroll](docs/guide/overscroll.md), [haptics and sound](docs/guide/haptics.md), [iOS appearance](docs/guide/ios-theme.md), [Nothing appearance](docs/guide/nothing-theme.md), [compatibility](docs/guide/compatibility.md).

## Compatibility

Android only, `minSdk` 23. Visual effects degrade cleanly on earlier Android versions without runtime errors:

| Feature | Full support | Fallback |
|---|---|---|
| Liquid glass | Android 13 (API 33, AGSL) | Android 12: system blur with face color matrix. Android 11 and lower: solid color |
| Metaballs, procedural shadows, color blending | Android 13 (`RuntimeShader`) | Separate continuous-corner shapes |
| Content blur, scroll-edge & progressive blur, frosted overlays, dynamic color | Android 12 (`RenderEffect` / Monet; multi-band spatial variable blur on Android 13+) | Alpha/scale transitions, solid/translucent bars and scrims; palette generated from seed color |
| Adaptive haptics & synthesized sound (`MochiFeedback` / `MochiHaptic` / `MochiSound`) | Xiaomi HyperOS crisp haptics, RichTap / IEEE 2861.3 `HapticPlayer`, Android 16 (API 36) envelopes & resonant sweeps; PCM physical-modeling sound on API 23+ | Android 11–15: `Composition` primitives; API 26+: amplitude waveforms; earlier versions or without `VIBRATE` permission: `View` haptics (ERM rotor motors mute micro-ticks) |

Disabling animations in system Developer Options turns off spring overshoot and elastic stretch effects automatically. Apps can also override `LocalMochiReduceMotion`.

## Stability

Mochi is pre-1.0. Minor releases may introduce source-incompatible changes, documented under **Breaking** in the [changelog](CHANGELOG.md) with migration instructions. Liquid glass is in Beta and its visuals and API may evolve across minor releases. Public API signatures are recorded in `<module>/api/*.api` and verified in CI.

## Building

Compiling the library and demo app requires JDK 17+ and Android SDK 36. Running JVM screenshot tests requires JDK 21.

```bash
./gradlew :example:assembleRelease
./gradlew spotlessApply apiCheck :mochi-compose:verifyRoborazziDebug
```

Read [CONTRIBUTING.md](CONTRIBUTING.md) before submitting pull requests.

## Star history

<a href="https://star-history.com/#feice11/mochi-compose&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date&theme=dark">
    <img alt="Star history chart" src="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date" width="600">
  </picture>
</a>

## Community

Questions, feedback and showcase: join [Mochi Community](https://t.me/mochicompose) on Telegram.

## Sponsors

Mochi is maintained independently in spare time. If it saves you engineering effort, consider supporting development on [afdian](https://afdian.com/a/feice). The sponsor roster below updates daily.

<a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-en.svg" alt="Sponsor Mochi on afdian" height="68"></a>

<!-- sponsors:start -->
<table>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/d1676108cac211f18b7252540025c377/avatar/f6eae4f52d41374ec53ec52086ea0f82_w650_h650_s580.png?imageView2/1/w/120/h/120" width="64" height="64" alt="虚言_Xenith"><br><sub>虚言_Xenith</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/ba19a0909c5311eb8ebb52540025c377/avatar/dfb1d6a1f872b590f06b0a3c81e60c06_w1000_h1000_s858.png?imageView2/1/w/120/h/120" width="64" height="64" alt="hrsthrt74"><br><sub>hrsthrt74</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/5bd4b31acb1111f1a76f5254001e7c00/avatar/8a418c5d7086900eee258a1f2127257b_w1080_h810_s795.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="Cremy_2449"><br><sub>Cremy_2449</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/" width="64" height="64" alt="爱发电用户_19bf3"><br><sub>爱发电用户_19bf3</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/w/120/h/120" width="64" height="64" alt="蔡徐坤"><br><sub>蔡徐坤</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/fff9d61edead11f186265254001e7c00/avatar/4d7b5a7348bd952dcca05c823b940a5d_w1254_h1254_s1138.png?imageView2/1/w/120/h/120" width="64" height="64" alt="zitong"><br><sub>zitong</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/1196f4a204ce11ec8d8352540025c377/avatar/2f8aa601052af3bffa965295ee9b8e3e_w853_h853_s31.jpg?imageView2/1/w/120/h/120" width="64" height="64" alt="小蜂-MCsmallbee"><br><sub>小蜂-MCsmallbee</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/cf3db9307fd911ef9dad52540025c377/avatar/b466f6da7c8e05cdd04f54186f320d9c_w1254_h1254_s1206.png?imageView2/1/w/120/h/120" width="64" height="64" alt="洛茜不嘻嘻"><br><sub>洛茜不嘻嘻</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-yellow.png?imageView2/1/w/120/h/120" width="64" height="64" alt="爱发电用户_wtBf"><br><sub>爱发电用户_wtBf</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/1a173b46eb2d11f19e1d52540025c377/avatar/d1e6cd8f2201c2bc4cb5e60d8ddce480_w1064_h1064_s538.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="夜里种花白天开"><br><sub>夜里种花白天开</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/user_upload_osl/9a65584b310246ad7657d7b685d36b81_w132_h132_s2.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="锅锅头吉吉"><br><sub>锅锅头吉吉</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/default/avatar/avatar-purple.png?imageView2/1/" width="64" height="64" alt="爱发电用户_80836"><br><sub>爱发电用户_80836</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/user_upload_osl/3bc7017a97de308a0d5ea7a9c56aa46a_w100_h100_s3.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="袖珍"><br><sub>袖珍</sub></td>
    <td align="center"><img src="https://pic1.afdiancdn.com/user/2e3eeafaf70e11f1963a52540083324c/avatar/faef6f557f96a32716a5617be17a9ed4_w1424_h1424_s159.jpeg?imageView2/1/w/120/h/120" width="64" height="64" alt="Hyemylover"><br><sub>Hyemylover</sub></td>
  </tr>
</table>
<!-- sponsors:end -->

## Credits

- [Kyant0/Capsule](https://github.com/Kyant0/Capsule): G2 continuous-corner shapes
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass): backdrop layer capture (`io.github.kyant0:backdrop`)
- [Nevodev/Cresto](https://github.com/Nevodev/Cresto): overscroll spring and curve adaptation
- [liquid.refract.im](https://liquid.refract.im/launch/): WebGL liquid glass shader and recipe source (ported with permission)
- [Bear](https://github.com/mif9499): rolling counter digit transitions
- [miuix](https://github.com/compose-miuix-ui/miuix): project and API conventions
- [Lucide](https://lucide.dev) (ISC): icon artwork for `mochi-icons`

## License

Licensed under the [Apache License 2.0](LICENSE). Third-party notices and attributions are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
