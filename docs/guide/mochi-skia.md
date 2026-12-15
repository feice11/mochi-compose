# AndroidX and Skia in one APK

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/mochi-skia.md)

Write the UI once in a KMP module’s `commonMain` and call `setMochiContent` from a single Activity at startup. The Android target uses AndroidX Compose. The desktop target runs on Android through Mochi Skia. Both compiled versions ship in one APK.

## Select a renderer

`MochiRenderer.Auto` checks `Build.VERSION.SDK_INT`. This table assumes the default `High` graphics level and a backdrop for glass.

| System | Default renderer | Effects |
|---|---|---|
| Android 6–8.1 (API 23–27) | AndroidX | Solid glass surfaces and separate shapes for metaballs |
| Android 9–12L (API 28–32) | Skia | SkSL for glass refraction, metaballs and menu lenses, plus Skia blur |
| Android 13+ (API 33+) | AndroidX | AGSL and system blur |

Pass `MochiRenderer.AndroidX` to use AndroidX on any supported version. Pass `MochiRenderer.Skia` to test Skia on API 28+. Requesting Skia below API 28 throws `IllegalArgumentException`. The function returns the active `MochiRenderer`. See [compatibility](compatibility.md) for other graphics levels.

### Skia constraints

- The Skia path requires API 28+ and OpenGL ES on `arm64-v8a` or `x86_64`. TalkBack cannot read the Skia UI. Select AndroidX explicitly if your app needs screen reader support.
- Composition, gestures and drawing run on a separate render thread. Use `Activity.runOnUiThread { … }` to update Android views, change system bars or show a `Toast`. The Activity and the Skia UI have separate `ViewModelStore` instances and can share a data repository.
- [Hiro](https://github.com/EarzuChan/Hiro/tree/5acd8713ef3002508043bcb380cf59a9be7ee7f0) estimates that native libraries for both ABIs and their resources add about 6 MB. The dual-renderer APK also includes a second copy of Compose, Mochi and the app UI bytecode. The total increase depends on ABI selection, compression and code shrinking.
- Skia uses the desktop implementations. The host controls the window and embedded WebView is unavailable. See the [Hiro guide](hiro.md) for other differences.
- The dual-renderer sample uses the core, icons, iOS and Nothing modules. The plugin does not package Hiro’s Material 3 implementation. The sample omits [`mochi-material3`](material3.md).

## Run the sample

Build [`example-auto`](../../example-auto/build.gradle.kts) from the repository root. This branch builds the runtime and plugin from source. Mochi 0.4.1 on Maven Central supports Android only.

```bash
./gradlew :example-auto:assembleDebug
adb install -r example-auto/build/outputs/apk/debug/example-auto-debug.apk
adb shell am start -S -W -n ui.feice.mochi.demo.auto/.MainActivity --es start glass
adb shell am start -S -W -n ui.feice.mochi.demo.auto/.MainActivity --es start glass --es renderer skia
adb shell am start -S -W -n ui.feice.mochi.demo.auto/.MainActivity --es start glass --es renderer androidX
```

The three launches use automatic selection, forced Skia and forced AndroidX in order. The [sample Activity](../../example-auto/src/main/java/ui/feice/mochi/demo/auto/MainActivity.kt) ignores the `skia` extra below API 28. Run `adb logcat -d -s MochiAuto:I` and check the latest `requested` and `active` values. With multiple devices attached, add `-s <serial>` after `adb`.

The sample uses Chinese labels for comparison. Set `start` to `ball` for metaballs and shadows or `blur` for three blur treatments. In `dropdown`, open a menu to inspect the lens. In `metaball`, scroll to the code block under “用法” to check the monospace font.

The sample reuses the [effects pages](../../example/src/debug/java/ui/feice/mochi/demo/EffectsDemo.kt). Keeping the AndroidX catalog in `example` preserves its dependencies and APK size. [`example-hiro`](hiro.md) keeps the upstream plugin in a separate app for comparison.

To measure the size increase, build `./gradlew :example-auto:assembleDebug -PandroidXOnly` first. Record the APK size, then rebuild without the flag. Both builds use the same output path. Only the first build omits Skia. Selecting AndroidX at runtime leaves both renderers in the APK.

The two-ABI debug build measured 15,003,457 bytes for AndroidX and 34,932,651 bytes for both renderers, an increase of 19,929,194 bytes. The two compressed Skia native libraries account for 5,974,414 bytes and the ICU data for 476,972 bytes. These figures include unshrunk sample code. Release builds will differ.

## Set up a source build

The repository uses AGP `9.0.1`, Kotlin `2.3.21`, Compose Multiplatform `1.12.2` and Hiro `1.9.0-alpha-cmp1.12.2`. The snippets assume the repository’s [version catalog](../../gradle/libs.versions.toml) and [Gradle properties](../../gradle.properties).

Add `includeBuild("mochi-skia-gradle-plugin")` to `pluginManagement` in [`settings.gradle.kts`](../../settings.gradle.kts). Keep `google()`, `mavenCentral()` and `maven("https://earzuchan.github.io/Maven/")` in the dependency repositories. Include these projects alongside the Mochi components you use.

```kotlin
include(":mochi-skia", ":mochi-skia:host", ":mochi-skia:skia")
include(":example-auto-ui", ":example-auto")
```

### Shared UI

Configure `androidTarget()` and `jvm("desktop")` in [`example-auto-ui`](../../example-auto-ui/build.gradle.kts). Add `api(project(":mochi-skia:host"))` and `implementation(project(":mochi-compose"))` to `commonMain.dependencies`. Implement `MochiContent<T>` as a top-level Kotlin `object`.

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.Text
import ui.feice.mochi.skia.MochiContent
import ui.feice.mochi.theme.MochiTheme

object App : MochiContent<Unit> {
    @Composable
    override fun Content(args: Unit) {
        MochiTheme { Text("Mochi") }
    }
}
```

Use a type shared by both renderers for `T`, such as `Unit`, `String` or a regular callback. Compose state, `Modifier` and data classes declared in the UI module have different types in the two builds. Create these objects inside `Content`.

[`EffectsApp`](../../example-auto-ui/src/commonMain/kotlin/ui/feice/mochi/demo/EffectsApp.kt) accepts a `Pair<String, (Boolean) -> Unit>`. The Activity passes the initial scene name and a callback that updates system bars on the main thread.

### Android host

Keep the app’s AndroidX Compose configuration. Apply the local plugin and specify the UI module’s Gradle path. The plugin adds the Android UI dependency, Skia runtime and relocated classes. Leave the upstream `me.earzuchan.hiro` plugin out of this host because it manages dependency resolution for the entire module.

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("ui.feice.mochi.skia")
}

mochiSkia {
    uiProject.set(":example-auto-ui")
}

android {
    defaultConfig {
        minSdk = 23
        ndk.abiFilters += setOf("arm64-v8a", "x86_64")
    }
    packaging.jniLibs.useLegacyPackaging = true
}
```

For an app with `minSdk` below 28, add an exception for the native Skia host in the [app manifest](../../example-auto/src/main/AndroidManifest.xml). The module keeps the upstream minimum SDK. Route all calls through the version check and never initialize Hiro directly below API 28.

```xml
<manifest xmlns:tools="http://schemas.android.com/tools">
    <uses-sdk tools:overrideLibrary="me.earzuchan.hiro.skia" />
</manifest>
```

In the Activity, call [`setMochiContent`](../../mochi-skia/host/src/androidMain/kotlin/ui/feice/mochi/skia/MochiRenderer.kt). This example assumes `App` is in the same package.

```kotlin
import android.os.Bundle
import androidx.activity.ComponentActivity
import ui.feice.mochi.skia.MochiRenderer
import ui.feice.mochi.skia.setMochiContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setMochiContent(App, Unit, renderer = MochiRenderer.Auto)
    }
}
```

## Changes to Hiro

Mochi Skia is based on EarzuChan/Hiro. The [runtime](../../mochi-skia/README.md) compiles the Android host from source and uses Hiro’s published Skia native libraries. The runtime includes the [MIT license](../../mochi-skia/LICENSE) and [upstream notices](../../mochi-skia/THIRD_PARTY_NOTICES.md).

The [plugin](../../mochi-skia-gradle-plugin/README.md) relinks platform types only on the Skia path and relocates Compose, Mochi, the app UI and third-party desktop UI dependencies under `ui.feice.mochi.skia.shaded`. AndroidX Compose keeps its original packages. Both paths share the base Lifecycle, SavedState and coroutine libraries. `org.jetbrains.skia` and `org.jetbrains.skiko` retain the class names required by JNI.

The relocated JAR goes to D8 or R8 as a runtime dependency. The plugin strips Kotlin metadata that still references the original packages. Avoid Kotlin reflection that relies on parameter names or types in this JAR.
