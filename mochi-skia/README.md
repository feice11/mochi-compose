# Mochi Skia

Mochi Skia 基于 EarzuChan/Hiro 修改，源码取自 [5acd871](https://github.com/EarzuChan/Hiro/tree/5acd8713ef3002508043bcb380cf59a9be7ee7f0)。上游的 [MIT 许可](LICENSE)、[第三方声明](THIRD_PARTY_NOTICES.md)和[许可证原文](licenses)随模块保留。

本模块从源码编译 Hiro 的 Android 宿主。构建时从 Hiro 发布的 `compose` AAR 提取已裁剪的 Compose、架构适配层和资源库。[skia](skia/build.gradle.kts) 从同版本的 `skia` AAR 提取 Skiko、ICU 数据和 Skia 本机库。[host](host/build.gradle.kts) 提供 `MochiContent` 与 `setMochiContent`，默认在 API 28–32 选择 Skia，其他版本选择 AndroidX。更新上游时要同时核对 [Hiro 和 Compose Multiplatform 版本](../gradle/libs.versions.toml)。

在双路径应用中，[Mochi Skia 插件](../mochi-skia-gradle-plugin/README.md)统一重定位宿主和 desktop 界面类。直接将未处理的宿主加入 AndroidX 应用会引入同名 Compose 类。Skia 路径要求 API 28 及以上和 OpenGL ES，支持 `arm64-v8a`、`x86_64`。需要 TalkBack 时请选择 AndroidX。

[字体加载器](src/main/kotlin/androidx/compose/ui/text/font/HiroSkiaFontLoader.kt)用 Android 的 `monospace` 别名解析 `FontFamily.Monospace`。系统缺少 Compose 默认查找的字体时，代码仍能使用等宽字体。其他字体沿用上游逻辑。

接入和运行示例见[在同一 APK 中使用 AndroidX 和 Skia](../docs/zh_CN/guide/mochi-skia.md)。

## English

Mochi Skia is based on [EarzuChan/Hiro at 5acd871](https://github.com/EarzuChan/Hiro/tree/5acd8713ef3002508043bcb380cf59a9be7ee7f0). This module retains the [MIT license](LICENSE), [upstream notices](THIRD_PARTY_NOTICES.md) and [third-party licenses](licenses).

The build compiles Hiro’s Android host from source. It extracts the trimmed Compose runtime, architecture adapters and resource library from Hiro’s published `compose` AAR. The [skia module](skia/build.gradle.kts) extracts Skiko, ICU data and Skia native libraries from the matching `skia` AAR. The [host module](host/build.gradle.kts) provides `MochiContent` and `setMochiContent`, selecting Skia on API 28–32 and AndroidX elsewhere by default. Check the [Hiro and Compose Multiplatform versions](../gradle/libs.versions.toml) together when updating.

The [Mochi Skia plugin](../mochi-skia-gradle-plugin/README.md) relocates the host and desktop UI classes together. Adding the unprocessed host to an AndroidX app would introduce duplicate Compose classes. The Skia path requires API 28+ and OpenGL ES on `arm64-v8a` or `x86_64`. Select AndroidX for TalkBack support.

The [font loader](src/main/kotlin/androidx/compose/ui/text/font/HiroSkiaFontLoader.kt) resolves `FontFamily.Monospace` through Android’s `monospace` alias so code keeps a fixed width when the default Compose font names are unavailable. Other families use upstream behavior.

See [AndroidX and Skia in one APK](../docs/guide/mochi-skia.md) for setup and a runnable sample.
