# Mochi Skia Gradle plugin

Mochi Skia 基于 EarzuChan/Hiro 修改。插件沿用 [Hiro 5acd871](https://github.com/EarzuChan/Hiro/tree/5acd8713ef3002508043bcb380cf59a9be7ee7f0/packages/hiro-gradle-plugin) 的平台重链接逻辑，只处理 Skia 路径。上游的 [MIT 许可](../mochi-skia/LICENSE)、[第三方声明](../mochi-skia/THIRD_PARTY_NOTICES.md)和[许可证原文](../mochi-skia/licenses)保存在运行时模块中。

插件把 [Mochi Skia 运行时](../mochi-skia/README.md)、Compose、Mochi、应用界面及第三方 desktop 界面依赖中的类一起重定位。AndroidX Compose 保留原包名。`org.jetbrains.skia` 和 `org.jetbrains.skiko` 保留 JNI 所需的类名。

双路径应用使用本插件。上游 `me.earzuchan.hiro` 插件会接管整个模块的依赖解析，仅用于独立的 `example-hiro`。接入方法见[双路径指南](../docs/zh_CN/guide/mochi-skia.md)。

## English

Mochi Skia is based on EarzuChan/Hiro. The plugin applies [Hiro’s platform linking at 5acd871](https://github.com/EarzuChan/Hiro/tree/5acd8713ef3002508043bcb380cf59a9be7ee7f0/packages/hiro-gradle-plugin) only to the Skia path. The runtime module retains the [MIT license](../mochi-skia/LICENSE), [upstream notices](../mochi-skia/THIRD_PARTY_NOTICES.md) and [third-party licenses](../mochi-skia/licenses).

The plugin relocates the [Mochi Skia runtime](../mochi-skia/README.md), Compose, Mochi, app UI and third-party desktop UI classes together. AndroidX Compose keeps its original packages. `org.jetbrains.skia` and `org.jetbrains.skiko` retain the class names required by JNI.

Use this plugin in the dual-renderer app. The upstream `me.earzuchan.hiro` plugin manages dependency resolution for an entire module and belongs in the separate `example-hiro` app. See [AndroidX and Skia in one APK](../docs/guide/mochi-skia.md) for setup.
