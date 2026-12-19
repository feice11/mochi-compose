<p align="center">
  <img src="docs/assets/mochi-logo.svg" width="68" height="68" alt="">
</p>

<h1 align="center">Mochi Compose</h1>

<p align="center">面向 Jetpack Compose 的 Android 组件库</p>

<p align="center">
  <a href="README.md">English</a> &nbsp; <a href="#安装">安装</a> &nbsp; <a href="#组件">组件</a> &nbsp; <a href="#指南">指南</a> &nbsp; <a href="https://github.com/feice11/mochi-compose/releases/latest">示例 APK</a> &nbsp; <a href="https://t.me/mochicompose">Telegram</a>
</p>

<p align="center">
  <a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-zh.svg" alt="在爱发电赞助 Mochi" height="68"></a>
</p>

<p align="center">
  <img src="docs/assets/preview/zh-CN/demo.png" width="100%" alt="Mochi 示例应用，从组件目录进入长按预览，长按链接卡片展开菜单">
</p>

Mochi 支持 Android 壁纸动态取色和 Material 3 Expressive 形状，提供 iOS 风格的分组列表、折叠大标题和从按钮展开的菜单。核心模块不依赖 `material3`。

Mochi 以 Jetpack Compose（AndroidX）为主要目标。Compose Multiplatform 的 desktop 目标处于 Alpha 阶段，接口和行为可能在任何版本中变更。Maven Central 产物包含 desktop 变体。

**试用当前分支的示例应用**　可[在 Windows 上运行](#windows-示例)或构建 Android 应用。进入「主题 → 语言」切换简体中文、English 或 Español。搜索「毛玻璃」可试用材质预设，在「关于 → 应用接入指南」可复制 Compose 示例。

## 安装

从 Material 3 逐页迁移时，可用 [`mochi-material3`](docs/zh_CN/guide/material3.md) 沿用现有主题。迁完后移除桥接模块。新接口见 [更新日志](CHANGELOG.md)。

Maven Central 上的 Mochi `0.5.10` 适用于 AndroidX Compose（`minSdk` 23），并包含 Alpha 阶段的 desktop 变体。本项目使用 `compileSdk` 36 和 Kotlin 2.3。在 `settings.gradle.kts` 中启用 `mavenCentral()`，再将核心依赖添加到应用模块的 `build.gradle.kts`。

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.5.10")
}
```

图标和外观模块按需添加，各模块使用相同版本。

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-icons:0.5.10")
    implementation("io.github.feice11:mochi-ios:0.5.10")
    implementation("io.github.feice11:mochi-nothing:0.5.10")
}
```

**按版本选择骨架。** [0.5.10 应用骨架](https://github.com/feice11/mochi-compose/blob/v0.5.10/example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt) 使用 Lucide，请与上面的依赖配套。仍使用 Ionicons 的项目可参考 [0.3.0 骨架](https://github.com/feice11/mochi-compose/blob/v0.3.0/example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt)。旧版 `0.1.x` 仍使用 JitPack（`com.github.feice11:mochi-compose`）。

## 用法

**先试一个设置项。** 下面的组件只需 `mochi-compose`。已有主题时，在 `MochiTheme` 中调用 `PlaybackSettings()`。单独试用时，可在 Activity 中写 `setContent { MochiTheme { PlaybackSettings() } }`。切换开关后旋转屏幕，观察选中状态是否保留。

```kotlin
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiTheme

@Composable
fun PlaybackSettings() {
    var autoplay by rememberSaveable { mutableStateOf(false) }
    MochiListSection(modifier = Modifier.safeDrawingPadding(), header = "播放") {
        MochiListRow(
            title = "自动播放下一集",
            trailing = { MochiSwitch(checked = autoplay, onCheckedChange = { autoplay = it }) },
        )
    }
}
```

**接入完整页面。** 按[应用接入规范](docs/zh_CN/guide/application-integration.md)、[手写组件指南](docs/zh_CN/guide/custom-controls.md)配置边到边布局、越界回弹、导航与共享顶栏。要启用液态玻璃，在根部 `MochiTheme` 设置 `materials = mochiGlassMaterials()`。要让玻璃栏折射下方滚动的内容，还需提供[背景采样源](docs/zh_CN/guide/effects.md)。

## 组件

| 分类 | 文档 |
|---|---|
| 导航 | [标题与搜索](docs/zh_CN/components/navbar.md)、[标签栏](docs/zh_CN/components/tabbar.md)、[页内标签](docs/zh_CN/components/tab-row.md)、[侧边栏](docs/zh_CN/components/sidebar.md)、[常驻侧栏](docs/zh_CN/components/navigation-rail.md)、[桌面窗口](docs/zh_CN/components/desktop-window.md)、[列表与详情](docs/zh_CN/components/list-detail.md)、[分步引导](docs/zh_CN/components/guide-host.md)、[工具栏](docs/zh_CN/components/toolbar.md) |
| 列表 | [分组、编辑与索引](docs/zh_CN/components/list.md)、[可编辑网格](docs/zh_CN/components/editable-grid.md)、[刷新与进度](docs/zh_CN/components/refresh.md)、[任务进度卡](docs/zh_CN/components/task-progress-card.md)、[跑马灯](docs/zh_CN/components/marquee-text.md)、[滚动效果](docs/zh_CN/components/scroll-effects.md) |
| 操作 | [按钮与按钮组](docs/zh_CN/components/button.md)、[选择芯片](docs/zh_CN/components/chip.md)、[分段选择](docs/zh_CN/components/segmented.md)、[开关、复选框与三态选择](docs/zh_CN/components/switch.md)、[单选按钮](docs/zh_CN/components/radio-button.md) |
| 数值 | [横向与竖向滑块](docs/zh_CN/components/slider.md)、[强度调整条](docs/zh_CN/components/intensity-slider.md)、[步进器](docs/zh_CN/components/stepper.md) |
| 输入 | [文本框](docs/zh_CN/components/textfield.md)、[整数输入](docs/zh_CN/components/int-field.md)、[候选输入](docs/zh_CN/components/suggestion-field.md)、[输入坞与附件](docs/zh_CN/components/composer-bar.md)、[编辑菜单](docs/zh_CN/components/edit-menu.md) |
| 菜单 | [下拉菜单](docs/zh_CN/components/dropdown.md)、[上下文菜单与预览](docs/zh_CN/components/context-menu.md)、[弹出层与轮盘菜单](docs/zh_CN/components/popover.md) |
| 反馈 | [对话框](docs/zh_CN/components/dialog.md)、[提示队列、撤销与横幅](docs/zh_CN/components/toast.md)、[工具提示](docs/zh_CN/components/tooltip.md)、[通知堆叠](docs/zh_CN/components/card-stack.md) |
| 面板 | [底部面板与懒加载列表](docs/zh_CN/components/sheet.md)、[分享](docs/zh_CN/components/share-sheet.md)、[浏览器](docs/zh_CN/components/browser-sheet.md) |
| 选择器 | [滚筒与日期时间](docs/zh_CN/components/picker.md)、[日历](docs/zh_CN/components/calendar.md)、[颜色](docs/zh_CN/components/color-picker.md)、[选择卡片](docs/zh_CN/components/select-frame.md) |
| 展示 | [轮播](docs/zh_CN/components/pager.md)、[灯箱与焦点镜头](docs/zh_CN/components/spotlight.md)、[徽标、头像与仪表](docs/zh_CN/components/badge.md)、[日志](docs/zh_CN/components/log-view.md)、[图表](docs/zh_CN/components/chart.md) |
| 图形 | [图标](docs/zh_CN/components/icons.md)、[符号效果](docs/zh_CN/components/symbol-effects.md)、[隐私遮罩](docs/zh_CN/components/privacy.md)、[形状与变形](docs/zh_CN/components/shapes.md)、[实色容器与分隔线](docs/zh_CN/components/surface.md) |

## 指南

| 分类 | 文档 |
|---|---|
| 构图 | [设计理念](docs/zh_CN/guide/philosophy.md)、[设计规范](docs/zh_CN/guide/design-principles.md)、[按内容排版](docs/zh_CN/guide/layout-patterns.md)、[宽屏与横屏](docs/zh_CN/guide/wide-screens.md)、[草稿模式](docs/zh_CN/guide/draft-mode.md) |
| 接入 | [应用接入](docs/zh_CN/guide/application-integration.md)、[转场与预测性返回](docs/zh_CN/guide/navigation.md)、[Lint 检查](docs/zh_CN/guide/lint.md) |
| Material 3 | [在已有 Material 3 应用中接入](docs/zh_CN/guide/material3.md) |
| 外观 | [主题与材质](docs/zh_CN/guide/theme.md)、[iOS 外观](docs/zh_CN/guide/ios-theme.md)、[Nothing 外观](docs/zh_CN/guide/nothing-theme.md) |
| 动效 | [弹簧系统](docs/zh_CN/guide/spring-system.md)、[通用效果](docs/zh_CN/guide/effects.md)、[内容变换](docs/zh_CN/guide/content-transitions.md)、[越界回弹](docs/zh_CN/guide/overscroll.md) |
| 扩展 | [新增组件](docs/zh_CN/guide/adding-components.md)、[Android 版本支持](docs/zh_CN/guide/compatibility.md)、[Windows 原生版](docs/zh_CN/guide/windows-native.md) |

使用编程助手时，可提供项目索引 [llms.txt](llms.txt)。说「草稿模式」可先用线框稿确认页面重心、跳转与取舍，再开始实现。

## 兼容性

本分支的 AndroidX 示例在所有支持的系统版本上都使用 AndroidX Compose。下表假设已提供背景源，档位为 `High` 或 `Extra`，使用 GLSL 时设备支持 OpenGL ES 3。回退规则见 [Android 版本支持](docs/zh_CN/guide/compatibility.md)。GLSL 功能尚未发布。Alpha 阶段的 desktop 目标使用 Skiko 和 SkSL。

| Android 版本（AndroidX） | 玻璃表面 | 配色与过渡 |
|---|---|---|
| 13 及以上 | AGSL 折射与融合 | 壁纸动态取色与系统模糊 |
| 12 至 12L | 系统模糊毛玻璃 | 壁纸动态取色与系统模糊 |
| 10 至 11 | GLSL 模糊毛玻璃 | 种子色生成色板与 GLSL 模糊 |
| 6 至 9 | 实色表面 | 种子色生成色板，透明度与缩放过渡 |

API 29–32 需要折射与融合时，设置 `MochiGraphics.legacyFullLiquidGlass = true`（默认 `false`）。设置 `MochiGraphics.glslEnabled = false` 可关闭 GLSL。在 Android 13 及以上设置 `MochiGraphics.forceGlsl = true` 可与 AGSL 对照。这些开关都保留原有的 Compose 宿主与无障碍语义树。

使用 `LocalMochiReduceMotion` 可在局部控制减弱动画。液态玻璃仍处于 Beta 阶段。升级次版本前，请在[更新日志](CHANGELOG.md)中查看不兼容改动与迁移步骤。

## 构建

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.feice11/mochi-compose"><img src="https://img.shields.io/maven-central/v/io.github.feice11/mochi-compose?label=Maven%20Central" alt="Maven Central"></a>
  <a href="https://github.com/feice11/mochi-compose/actions/workflows/build.yml"><img src="https://github.com/feice11/mochi-compose/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/minSdk-23-3DDC84?logo=android&logoColor=white" alt="minSdk 23">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.3">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License"></a>
</p>

### Android 示例

使用 JDK 17+ 与 Android SDK 36 编译 AndroidX 示例目录。运行 JVM 截图测试需要 JDK 21。

```bash
./gradlew :example:compileDebugKotlin
```

按改动范围选择验证命令、核对公开 API 基线时，请参考[贡献指南](CONTRIBUTING.md)。

### Windows 示例

desktop 目标处于 Alpha 阶段，主要用于预览组件和调试，不建议用于正式产品。在 Windows 上使用 JDK 21，从仓库根目录运行示例。

```powershell
./gradlew :example-desktop:run
```

窗口默认 420 × 840 dp，不超过桌面工作区，最小可缩至 320 × 400 dp。拖动标题栏移动窗口，双击可最大化或还原。目录支持鼠标滚轮滚动，也可以按 Tab 切换条目，按 Enter 打开。

桌面应用可通过 [`MochiDesktopWindow`](docs/zh_CN/components/desktop-window.md) 一行接入原生窗口动画、分屏贴靠、红绿灯控制组、窗口级返回与模态遮罩联动，并可搭配 `MochiDesktopTopBar`、`MochiWindowTitleBar` 与 `MochiWindowTooltip` 构建一体式桌面顶栏导航。详见[示例入口](example-desktop/src/main/kotlin/ui/feice/mochi/demo/Main.kt)与[桌面窗口示例页](example-desktop/src/main/kotlin/ui/feice/mochi/demo/pages/DesktopWindowPage.kt)。

Android 与 Windows 共用目录页面、WebP 图片及 Noto Sans SC、Noto Serif SC 和 Noto Sans Mono CJK SC 字体子集。Windows 上的壁纸取色回退到默认配色，浏览器页没有内嵌 WebView。

运行以下命令生成免安装目录。

```powershell
./gradlew :example-desktop:packageDistributionForCurrentOS
```

分发时完整复制 `example-desktop/build/compose/binaries/main/app/Mochi/` 目录，保留其中的运行时。双击目录里的 `Mochi.exe` 即可启动。

示例目录也可以编译成不需要 Java 运行时的 Windows 原生程序，见 [Windows 原生版](docs/zh_CN/guide/windows-native.md)。

## 社区

欢迎在 Telegram 群 [Mochi Community](https://t.me/mochicompose) 提问、反馈或分享作品。

<details>
<summary>Star 趋势</summary>

<a href="https://star-history.com/#feice11/mochi-compose&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date&theme=dark">
    <img alt="Star 趋势图" src="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date" width="600">
  </picture>
</a>

</details>

## 赞助

Mochi 由个人在业余时间维护，可以在 [爱发电](https://afdian.com/a/feice) 赞助。下方赞助者名单每天自动更新。

<a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-zh.svg" alt="在爱发电赞助 Mochi" height="68"></a>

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
    <td align="center"><img src="https://pic1.afdiancdn.com/user/05de504aaabf11ed814a52540025c377/avatar/139016c0d1f5d70834f4b729c839c522_w600_h600_s572.png?imageView2/1/w/120/h/120" width="64" height="64" alt="墨北MovTery"><br><sub>墨北MovTery</sub></td>
  </tr>
</table>
<!-- sponsors:end -->

## 致谢

- [Kyant0/Capsule](https://github.com/Kyant0/Capsule)：G2 连续曲率圆角形状
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)：背景图层采集（`io.github.kyant0:backdrop`）
- [Nevodev/Cresto](https://github.com/Nevodev/Cresto)：越界回弹弹簧与阻尼曲线改编
- [liquid.refract.im](https://liquid.refract.im/launch/)：WebGL 液态玻璃着色器与参数配方来源（已获授权移植）
- [Bear](https://github.com/mif9499)：计数器的滚动数字过渡
- [N.F](https://github.com/aliencodingjava)：示例应用的英文与西班牙文翻译
- [miuix](https://github.com/compose-miuix-ui/miuix)：工程与 API 规范参考
- [Lucide](https://lucide.dev)（ISC）：`mochi-icons` 图标集

## 许可

采用 [Apache License 2.0](LICENSE) 授权。第三方源码与素材声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
