# iOS native build

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/ios-native.md)

The iOS native build compiles Mochi and the catalog with Kotlin/Native and runs directly on iPhone and iPad. It is in Alpha and not yet on Maven Central. Its API may change at any time.

To use an iOS look on Android or desktop, see [iOS theme](ios-theme.md).

## Install the catalog

The [iOS workflow](https://github.com/feice11/mochi-compose/actions/workflows/ios.yml) on GitHub Actions produces an unsigned package.

1. Open the latest successful run, download `mochi-iphoneos` and unzip it to get `Mochi-iphoneos.ipa`. Downloading requires a GitHub account.
2. Sign it with your own certificate or signing tool, then install it.

It needs iOS 15 or later.

## Build from source

Compiling the code does not need a Mac. It also runs on Windows, which is enough to catch errors while editing.

```bash
./gradlew :example-ios:compileKotlinIosArm64 -Pmochi.apple
```

Building the app needs a Mac with Xcode 26, JDK 21 and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

```bash
./gradlew :example-ios:syncAppResources -Pmochi.apple
cd example-ios/app
xcodegen
open Mochi.xcodeproj
```

Choose a signing team and a device in Xcode, then run. Add the launch argument `-start_route slider` to open one page directly.

Without `-Pmochi.apple`, Gradle does not load the iOS modules.

## Use it in your own app

Use `MochiViewController` as the root of the app. Its status bar text follows the theme.

```kotlin
fun MainViewController(): UIViewController = MochiViewController {
    MochiTheme {
        App()
    }
}
```

Icons and fonts for the library live in the `mochi-resources` folder of the app bundle. See the `syncAppResources` task in `example-ios/build.gradle.kts`. `Info.plist` must set `CADisableMinimumFrameDurationOnPhone` to `true`, or the app exits at launch.

## Source layout

| Path | Contents |
| --- | --- |
| `native-apple/mochi-compose` | Compiles the shared Mochi sources with iOS implementations |
| `example-ios/src` | iOS entry point and system features; pages come from `example` |
| `example-ios/app` | Xcode project settings and launch code |
| `example-ios/scripts/sweep.sh` | Opens every page in the simulator and takes screenshots |

Edit shared pages and components in their original modules. Files under `build/` are generated again on each sync.

## Differences from Android

- There are no wallpaper colors. The theme uses its own palette.
- There is no built-in browser. `MochiBrowserSheet` and `MochiWebPreviewCard` show nothing, and links open in Safari.
- The text selection menu uses the system style.
- The screen corner radius is not available, so pushed pages use a fixed corner.
- `mochi-material3` and `mochi-navigation3` are not included.
