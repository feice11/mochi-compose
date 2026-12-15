# Using Hiro on Android

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/hiro.md)

For AndroidX Compose, follow the [Android installation instructions](../../README.md#installation) and use `setContent`. The minimum API level is 23. System blur requires API 31 and AGSL shaders require API 33.

[Hiro](https://github.com/EarzuChan/Hiro) runs Mochi’s desktop JVM variant on Android 9+ (API 28+). Skiko runs SkSL shaders through Skia for glass refraction, metaballs and menu lenses, including on Android 9–12L.

This guide covers the Hiro-only `example-hiro` app. To select AndroidX or Skia at startup in the same APK, see [Mochi Skia](mochi-skia.md). The two apps use different Gradle plugins.

## Constraints

- Hiro `1.9.0-alpha-cmp1.12.2` ships native libraries for `arm64-v8a` and `x86_64` only. OpenGL ES is the only graphics backend. The sample manifest requires OpenGL ES 3.0. Hiro estimates that bundling both ABIs and their resources adds about 6 MB to the APK. We have no size measurement for this sample.
- TalkBack cannot read Hiro content. Use AndroidX Compose if your app needs screen reader support.
- Compose, gesture handling and Skia drawing run on a separate render thread. In callbacks, use `Activity.runOnUiThread { … }` to update Android views or show a `Toast`. Hiro and the Activity have separate `ViewModelStore` instances. They can share a data repository. See [Hiro’s threading and state model](https://github.com/EarzuChan/Hiro/blob/master/docs/hiro-compose-arch.md).

## Build the sample from source

Mochi `0.4.1` is Android-only. The KMP variants on this branch are unreleased. Run the following command from the repository root.

```bash
./gradlew :example-hiro:assembleDebug
```

The [sample build script](../../example-hiro/build.gradle.kts) uses the `desktopJar` outputs of all four Mochi modules. A local `implementation(project(":mochi-compose"))` dependency would favor the Android AAR. File dependencies carry no transitive dependency metadata, so the sample declares Kyant Backdrop `2.0.1` and the other required libraries separately.

[HiroActivity](../../example-hiro/src/main/kotlin/ui/feice/mochi/demo/HiroActivity.kt) opens the [effects demo](../../example/src/debug/java/ui/feice/mochi/demo/EffectsDemo.kt). It includes Liquid Glass, Blur, Theme reveal and Metaball shadows. It also reuses the dropdown and slider pages from the AndroidX sample.

### Compare the two renderers

Install the APK from `:example:assembleDebug` on API 33 or later for the AndroidX reference. Install the Hiro sample on API 28 to 32. Run each command on the corresponding device. The AndroidX sample includes `ReferenceActivity` only in debug builds.

```bash
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --es language zh-CN
adb shell am start -W -n ui.feice.mochi.demo.hiro/ui.feice.mochi.demo.HiroActivity --es start glass --es language zh-CN
```

The optional `language` value accepts `zh-CN`, `en` or `es` without saving a preference. Select the same scene with `start` and wait for the first frame. Scroll `glass` to see the water refract beneath the joined buttons. Check the three blur treatments in `blur` and the color transition and shadow in `ball`. Tap the center button in `reveal` to see the theme change. Open a menu in `dropdown` and inspect the lens during the transition.

## Use Maven after the KMP release

Hiro requires AGP 9 and Kotlin 2.2 or later. This repository uses AGP `9.0.1`, Kotlin `2.3.21` and Compose Multiplatform `1.12.2`. Match the Hiro plugin version to `me.earzuchan.hiro:compose`.

In `settings.gradle.kts`, add this repository to both `pluginManagement.repositories` and `dependencyResolutionManagement.repositories`. Keep `google()` and `mavenCentral()`. The uppercase `M` in `Maven` matters.

```kotlin
maven("https://earzuchan.github.io/Maven/")
```

Declare the plugin in the root `build.gradle.kts` plugins block.

```kotlin
id("me.earzuchan.hiro") version "1.9.0-alpha-cmp1.12.2" apply false
```

Merge these settings into the Android app module’s `build.gradle.kts`. Keep your project’s Kotlin configuration. Replace `<kmp-version>` with a released version that includes the desktop variant.

```kotlin
plugins {
    id("me.earzuchan.hiro")
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    compileSdk = 36
    defaultConfig {
        minSdk = 28
        ndk.abiFilters += setOf("arm64-v8a", "x86_64")
    }
    packaging.jniLibs.useLegacyPackaging = true
}

dependencies {
    implementation("me.earzuchan.hiro:compose:1.9.0-alpha-cmp1.12.2")
    implementation("androidx.activity:activity:1.10.1")
    implementation("io.github.feice11:mochi-compose:<kmp-version>")
}
```

Add `mochi-icons`, `mochi-ios` or `mochi-nothing` as needed at the same version. Keep the original `io.github.feice11` module coordinates. The Hiro plugin selects the desktop variant from Gradle module metadata in the Maven repository. Omit the `-desktop` suffix.

Hiro supplies the Compose runtime and Skiko. Use `androidx.activity:activity` in this module. Leave out `activity-compose`, AndroidX Compose and the desktop Skiko runtime. If you use Material 3, add `me.earzuchan.hiro:material3` at the same Hiro version.

## Show content in an Activity

Put [`PlaybackSettings()` from the README](../../README.md#usage) in the same package. The Activity configures the window with `enableEdgeToEdge()` and hosts the UI with `setHiroComposeContent`.

```kotlin
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import me.earzuchan.hiro.compose.setHiroComposeContent
import ui.feice.mochi.theme.MochiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setHiroComposeContent {
            MochiTheme { PlaybackSettings() }
        }
    }
}
```

For glass refraction, set `MochiTheme(materials = mochiGlassMaterials())` at the root and give the glass bar a [backdrop](effects.md) to sample. Graphics levels `High` (default) and `Extra` enable shaders. `Mid` disables them. The settings row above stays solid.

## How Skiko differs from AndroidX

| Feature | Skiko behavior under Hiro |
|---|---|
| [Web content](../components/browser-sheet.md) | No embedded WebView. `MochiBrowserSheet` and `MochiWebPreviewCard` display nothing and make no network requests. `ProvideMochiBrowserUriHandler` preserves the host’s `LocalUriHandler`. Use it to open links. |
| Window and system bars | `mochiEnableEdgeToEdge()` is AndroidX-only. Hiro supplies window insets. The host controls system bar visibility and icon contrast, refresh rate and wide color gamut. |
| Screen corners | `rememberMochiScreenCorners()` returns `MochiScreenCorners.None`. Navigation transitions and sheets use built-in radii even on API 31+. |
| Wallpaper colors | Monet modes generate a palette from `ThemeController.keyColor` without reading Android wallpaper colors. |
| Back and haptics | This Hiro version forwards only completed system back events, so there is no gesture progress for predictive previews. Haptics use the host’s `LocalHapticFeedback`. |

See [compatibility](compatibility.md) for the rendering conditions at each graphics level.
