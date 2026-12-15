# 在 Android 上使用 Hiro

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/hiro.md)

普通 AndroidX Compose 应用按 [Android 安装说明](../../../README.zh-CN.md#安装)添加依赖，用 `setContent` 挂载界面，最低支持 API 23。系统模糊需要 API 31，AGSL 着色器需要 API 33。

[Hiro](https://github.com/EarzuChan/Hiro) 在 Android 9 及以上（API 28+）运行 Mochi 的 desktop JVM 变体。Skiko 用 Skia 执行 SkSL，Android 9 至 12L 上的玻璃折射、融球和菜单透镜也使用这些着色器。

本页介绍仅使用 Hiro 的 `example-hiro`。要在同一个 APK 中启动时选择 AndroidX 或 Skia，见 [Mochi Skia](mochi-skia.md)。两个示例使用不同的 Gradle 插件。

## 接入前的限制

- Hiro `1.9.0-alpha-cmp1.12.2` 只提供 `arm64-v8a` 和 `x86_64` 本机库，图形后端只有 OpenGL ES。示例的清单要求 OpenGL ES 3.0。Hiro 上游估计，打包两种架构和相关资源会使安装包增大约 6 MB。本示例未测量这一增量。
- TalkBack 无法读取 Hiro 界面。需要读屏支持的应用请使用 AndroidX Compose。
- Compose、手势处理和 Skia 绘制运行在独立渲染线程。回调中要操作 Android View 或显示 `Toast`，请用 `Activity.runOnUiThread { … }` 切回主线程。Hiro 的 `ViewModelStore` 与 Activity 分开，跨界面共享数据时可共用仓库。详见 [Hiro 线程与状态管理](https://github.com/EarzuChan/Hiro/blob/master/docs/hiro-compose-arch.md)。

## 从源码构建示例

Mochi `0.4.1` 只有 Android 产物。本分支的 KMP 变体尚未发布。在仓库根目录运行以下命令。

```bash
./gradlew :example-hiro:assembleDebug
```

[示例构建脚本](../../../example-hiro/build.gradle.kts)直接引用四个 Mochi 模块的 `desktopJar` 任务产物。同一工程中的 `implementation(project(":mochi-compose"))` 会优先匹配 Android AAR。文件依赖不带传递依赖，因此示例另外声明了 Kyant Backdrop `2.0.1` 等依赖。

[HiroActivity](../../../example-hiro/src/main/kotlin/ui/feice/mochi/demo/HiroActivity.kt) 打开[效果示例](../../../example/src/debug/java/ui/feice/mochi/demo/EffectsDemo.kt)。示例包含「液态玻璃」「模糊」「主题揭幕」「融球与阴影」，还复用了 AndroidX 示例中的下拉菜单和滑块等页面。

### 对照两种渲染结果

在 API 33 或更高版本安装 `:example:assembleDebug` 生成的 APK 作 AndroidX 对照，在 API 28 至 32 安装 Hiro 示例。分别在对应设备运行下列命令。AndroidX 的 `ReferenceActivity` 只包含在 debug 包里。

```bash
adb shell am start -W -n ui.feice.mochi.demo/.ReferenceActivity --es start glass --es language zh-CN
adb shell am start -W -n ui.feice.mochi.demo.hiro/ui.feice.mochi.demo.HiroActivity --es start glass --es language zh-CN
```

`language` 可选 `zh-CN`、`en` 或 `es`，不写入语言偏好。用 `start` 指定同一场景并等首帧绘制完毕。滚动 `glass` 查看水面穿过融合按钮时的折射，在 `blur` 对照三种模糊，在 `ball` 检查连接处的混色和阴影。点 `reveal` 中央按钮观察揭幕，在 `dropdown` 展开菜单，观察过渡中的透镜。

## KMP 版本发布后从 Maven 接入

Hiro 要求 AGP 9、Kotlin 2.2 及以上。本仓库使用 AGP `9.0.1`、Kotlin `2.3.21` 和 Compose Multiplatform `1.12.2`。Hiro 插件与 `me.earzuchan.hiro:compose` 使用相同版本。

在 `settings.gradle.kts` 的 `pluginManagement.repositories` 和 `dependencyResolutionManagement.repositories` 中都加入下方仓库。保留 `google()` 和 `mavenCentral()`。路径中的 `Maven` 首字母大写。

```kotlin
maven("https://earzuchan.github.io/Maven/")
```

在根 `build.gradle.kts` 的 `plugins` 块中声明插件。

```kotlin
id("me.earzuchan.hiro") version "1.9.0-alpha-cmp1.12.2" apply false
```

在 Android 应用模块的 `build.gradle.kts` 中合并以下配置。保留项目原有的 Kotlin 配置。将 `<kmp-version>` 换成包含 desktop 变体的正式版本号。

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

`mochi-icons`、`mochi-ios` 和 `mochi-nothing` 按需添加，版本与核心库一致。各模块沿用 `io.github.feice11` 下的原坐标，由 Hiro 插件根据 Maven 仓库中的 Gradle 模块元数据选择 desktop 变体，无需手写 `-desktop` 后缀。

Hiro 提供 Compose 运行库和 Skiko。应用模块使用 `androidx.activity:activity`，不要再引入 `activity-compose`、AndroidX Compose 或桌面 Skiko 运行库。需要 Material 3 时另加同版本的 `me.earzuchan.hiro:material3`。

## 在 Activity 中显示内容

将 [README 中的 `PlaybackSettings()`](../../../README.zh-CN.md#用法) 放在同一个包里。Activity 用 `enableEdgeToEdge()` 配置窗口，用 `setHiroComposeContent` 挂载界面。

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

要显示玻璃折射，在根部设置 `MochiTheme(materials = mochiGlassMaterials())`，并给玻璃栏提供[背景采样源](effects.md)。`High`（默认）和 `Extra` 档支持着色器，`Mid` 档关闭着色器。上面的设置行保持实色。

## Skiko 与 AndroidX 的差异

| 功能 | Hiro 使用的 Skiko 实现 |
|---|---|
| [网页](../components/browser-sheet.md) | 没有内嵌 WebView。`MochiBrowserSheet` 和 `MochiWebPreviewCard` 不显示内容，也不发起网络请求。`ProvideMochiBrowserUriHandler` 保留宿主的 `LocalUriHandler`，可用它打开链接。 |
| 窗口与系统栏 | `mochiEnableEdgeToEdge()` 仅在 AndroidX 提供。Hiro 传入窗口边距，宿主负责系统栏显隐和图标深浅、刷新率及广色域窗口。 |
| 屏幕圆角 | `rememberMochiScreenCorners()` 返回 `MochiScreenCorners.None`。即使系统版本达到 API 31，导航转场和底部面板也使用内置半径。 |
| 壁纸取色 | Monet 模式使用 `ThemeController.keyColor` 生成色板，不读取 Android 壁纸色。 |
| 返回与触感 | 此版本 Hiro 只转发系统返回完成事件，无法按系统手势进度预览转场。触感通过宿主的 `LocalHapticFeedback` 发送。 |

各档位的绘制条件见[兼容性说明](compatibility.md)。
