# 在同一 APK 中使用 AndroidX 和 Skia

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/mochi-skia.md)

将界面写在 KMP 模块的 `commonMain`，由同一个 Activity 在启动时调用 `setMochiContent`。Android 目标使用 AndroidX Compose，desktop 目标通过 Mochi Skia 在 Android 上运行。两个目标各编译一次，打包进同一个 APK。

## 选择渲染路径

`MochiRenderer.Auto` 按 `Build.VERSION.SDK_INT` 选择路径。下表以默认的 `High` 图形档位和可用的玻璃背景源为例。

| 系统 | 默认路径 | 效果 |
|---|---|---|
| Android 6 至 8.1（API 23–27） | AndroidX | 玻璃使用实色，融球分开绘制 |
| Android 9 至 12L（API 28–32） | Skia | 用 SkSL 绘制玻璃折射、融球和菜单透镜，使用 Skia 模糊 |
| Android 13 及以上（API 33+） | AndroidX | 使用 AGSL 和系统模糊 |

指定 `MochiRenderer.AndroidX` 可在所有受支持的系统上使用 AndroidX。指定 `MochiRenderer.Skia` 可在 API 28 及以上测试 Skia，低于 API 28 时抛出 `IllegalArgumentException`。函数返回实际选中的 `MochiRenderer`。各档位的效果见[兼容性](compatibility.md)。

### 使用 Skia 的限制

- Skia 路径最低要求 API 28，只支持 `arm64-v8a` 和 `x86_64`，图形后端为 OpenGL ES。TalkBack 无法读取 Skia 界面。需要读屏时请显式选择 AndroidX。
- Compose、手势处理和绘制运行在独立渲染线程。操作 Android View、修改系统栏或显示 `Toast` 时，用 `Activity.runOnUiThread { … }` 切回主线程。Activity 和 Skia 界面各自持有 `ViewModelStore`，可以通过同一数据仓库共享业务数据。
- [Hiro 上游](https://github.com/EarzuChan/Hiro/tree/5acd8713ef3002508043bcb380cf59a9be7ee7f0) 估计两种架构的本机库和相关资源合计增加约 6 MB。双路径 APK 还包含另一套 Compose、Mochi 和应用界面字节码。实际增量取决于 ABI、压缩方式和代码缩减设置。
- Skia 使用 desktop 目标的实现。宿主管理窗口，内嵌 WebView 不可用。其他差异见 [Hiro 指南](hiro.md)。
- 双路径示例使用核心库、图标、iOS 和 Nothing 模块。当前插件没有打包 Hiro 的 Material 3 实现，示例未接入 [`mochi-material3`](material3.md)。

## 运行示例

在仓库根目录构建 [`example-auto`](../../../example-auto/build.gradle.kts)。本分支的运行时和插件从源码构建，Maven Central 上的 Mochi 0.4.1 只有 Android 目标。

```bash
./gradlew :example-auto:assembleDebug
adb install -r example-auto/build/outputs/apk/debug/example-auto-debug.apk
adb shell am start -S -W -n ui.feice.mochi.demo.auto/.MainActivity --es start glass
adb shell am start -S -W -n ui.feice.mochi.demo.auto/.MainActivity --es start glass --es renderer skia
adb shell am start -S -W -n ui.feice.mochi.demo.auto/.MainActivity --es start glass --es renderer androidX
```

以上三次启动依次使用自动选择、强制 Skia、强制 AndroidX。[示例 Activity](../../../example-auto/src/main/java/ui/feice/mochi/demo/auto/MainActivity.kt) 在 API 28 以下忽略 `skia` 启动参数。执行 `adb logcat -d -s MochiAuto:I`，查看最新的 `requested` 和 `active` 值。连接多台设备时，在 `adb` 后加 `-s <序列号>`。

示例固定使用中文，方便对照。将 `start` 改为 `ball` 查看融球和阴影，改为 `blur` 查看三种模糊。在 `dropdown` 页打开菜单观察透镜，在 `metaball` 页滚动至「用法」查看等宽代码。

双路径示例复用[效果页面](../../../example/src/debug/java/ui/feice/mochi/demo/EffectsDemo.kt)。独立的 `example` 保留 AndroidX 目录应用的依赖和包体，[`example-hiro`](hiro.md) 保留上游插件的单路径示例，便于单独对照。

测量包体增量时，先运行 `./gradlew :example-auto:assembleDebug -PandroidXOnly`，记录 APK 大小，再去掉参数重新构建。两次构建的输出路径相同。只有第一次构建省去 Skia，运行时强制选择 AndroidX 仍会保留两套渲染代码。

本次双 ABI Debug 实测，AndroidX 包为 15,003,457 字节，双路径包为 34,932,651 字节，增加 19,929,194 字节。其中两个 Skia 本机库压缩后共 5,974,414 字节，ICU 数据为 476,972 字节。该结果包含未缩减的示例代码，不代表发布包的增量。

## 在源码工程中接入

仓库使用 AGP `9.0.1`、Kotlin `2.3.21`、Compose Multiplatform `1.12.2` 和 Hiro `1.9.0-alpha-cmp1.12.2`。以下片段沿用本仓库的[版本目录](../../../gradle/libs.versions.toml)和 [Gradle 配置](../../../gradle.properties)。

在 [`settings.gradle.kts`](../../../settings.gradle.kts) 的 `pluginManagement` 中加入 `includeBuild("mochi-skia-gradle-plugin")`。依赖仓库保留 `google()`、`mavenCentral()` 和 `maven("https://earzuchan.github.io/Maven/")`。除需要的 Mochi 组件模块外，再包含以下项目。

```kotlin
include(":mochi-skia", ":mochi-skia:host", ":mochi-skia:skia")
include(":example-auto-ui", ":example-auto")
```

### 共享界面

[`example-auto-ui`](../../../example-auto-ui/build.gradle.kts) 配置 `androidTarget()` 和 `jvm("desktop")`。在 `commonMain.dependencies` 中声明 `api(project(":mochi-skia:host"))` 和 `implementation(project(":mochi-compose"))`。用顶层 Kotlin `object` 实现 `MochiContent<T>`。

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

参数 `T` 只能使用两条路径共用的类型，如 `Unit`、`String` 或普通回调。Compose 状态、`Modifier` 和界面模块内声明的数据类都会产生两份不同的类型。把这些对象放在各自的 `Content` 内创建。

[`EffectsApp`](../../../example-auto-ui/src/commonMain/kotlin/ui/feice/mochi/demo/EffectsApp.kt) 接收 `Pair<String, (Boolean) -> Unit>`。Activity 传入初始页面名称和一个回调，在回调中切回主线程更新系统栏。

### Android 宿主

在应用模块保留 AndroidX Compose 配置，加入本地插件并指定界面模块的 Gradle 路径。插件自动加入 Android 界面依赖、Skia 运行时和重定位产物。上游 `me.earzuchan.hiro` 插件会接管整个模块的依赖解析，请勿在同一宿主中应用它。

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

如果应用的 `minSdk` 低于 28，在[应用清单](../../../example-auto/src/main/AndroidManifest.xml)中只为 Skia 本机宿主声明例外。该模块保留上游的最低版本要求。所有调用都应经过版本判断，低于 API 28 时不能直接初始化 Hiro。

```xml
<manifest xmlns:tools="http://schemas.android.com/tools">
    <uses-sdk tools:overrideLibrary="me.earzuchan.hiro.skia" />
</manifest>
```

在 Activity 中调用 [`setMochiContent`](../../../mochi-skia/host/src/androidMain/kotlin/ui/feice/mochi/skia/MochiRenderer.kt)。下例假设 `App` 与 Activity 在同一个包中。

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

## 与 Hiro 的关系

Mochi Skia 基于 EarzuChan/Hiro 修改。[运行时](../../../mochi-skia/README.md)从源码编译 Android 宿主，复用 Hiro 发布的 Skia 本机库。上游的 [MIT 许可](../../../mochi-skia/LICENSE)和[第三方声明](../../../mochi-skia/THIRD_PARTY_NOTICES.md)随运行时保留。

[插件](../../../mochi-skia-gradle-plugin/README.md)仅对 Skia 路径重链接平台类型，统一将 Compose、Mochi、应用界面及第三方 desktop 界面依赖重定位到 `ui.feice.mochi.skia.shaded` 下。AndroidX Compose 保留原包名。两条路径共用 Lifecycle、SavedState 和协程基础库。`org.jetbrains.skia` 和 `org.jetbrains.skiko` 保留 JNI 所需的类名。

重定位的 JAR 只作为运行时输入交给 D8 或 R8。插件移除了仍指向旧包名的 Kotlin 元数据。不要在这份代码上依赖 Kotlin 反射来恢复参数名或类型。
