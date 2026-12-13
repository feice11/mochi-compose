<p align="center">
  <img src="docs/assets/mochi-cover.svg" alt="Mochi Compose" width="100%">
</p>

<p align="center">鱼与熊掌两可兼得的 Jetpack Compose 界面组件库：既有 Monet 动态取色与 MD3E 形状，也有 iOS 的设计规范、组件、交互、动效与液态玻璃。</p>

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.feice11/mochi-compose"><img src="https://img.shields.io/maven-central/v/io.github.feice11/mochi-compose?label=Maven%20Central" alt="Maven Central"></a>
  <a href="https://github.com/feice11/mochi-compose/actions/workflows/build.yml"><img src="https://github.com/feice11/mochi-compose/actions/workflows/build.yml/badge.svg" alt="Build"></a>
  <img src="https://img.shields.io/badge/minSdk-23-3DDC84?logo=android&logoColor=white" alt="minSdk 23">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.3">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License"></a>
</p>

<p align="center">
  <a href="README.md">English</a> · 简体中文 · <a href="https://github.com/feice11/mochi-compose/releases/latest">示例 APK</a> · <a href="CHANGELOG.md">更新日志</a> · <a href="https://t.me/mochicompose">Telegram</a>
</p>

<p align="center">
  <a href="https://afdian.com/a/feice"><img src="docs/assets/sponsor-zh.svg" alt="在爱发电赞助 Mochi" height="68"></a>
</p>

## 特色

Mochi 是面向 Android 的 Jetpack Compose 界面组件库（不依赖 `material3`），将 Android 原生色彩形状表现力与 iOS 的排版、组件、手势及材质细节融于一体，鱼与熊掌两可兼得：

- **Monet 动态取色与多套外观**：内置 Android 系统壁纸动态取色与 Material 3 Expressive 色阶、字阶，切换种子色与深浅模式平滑过渡；同时提供可选的 [iOS 外观](docs/zh_CN/guide/ios-theme.md) 与 [Nothing 外观](docs/zh_CN/guide/nothing-theme.md)。
- **MD3E 形状与 G2 连续圆角**：完整收录 35 种 Material 3 Expressive 归一化多边形与扩展形状（`MochiExpressiveShapes`），支持可打断弹簧变形；容器与胶囊统一采用 G2 连续曲率圆角与内外同心内缩。
- **iOS 设计规范与完整组件**：遵循 iOS 26 的分组列表度量、大标题折叠、光学对齐与留白秩序，涵盖按钮、下拉与上下文菜单、底部面板、滚筒与日历选择器、图表、搜索及导航脚手架。
- **跟手交互、弹簧动效与液态玻璃**：控件按住随指尖柔光弹性形变，菜单自触发按钮长出并原路缩回，页面侧推、来源卡片展开与预测性返回全程可打断；浮动栏与浮层支持可选 AGSL 液态玻璃与滚动边缘模糊，并由 `MochiFeedback` 同帧驱动五层自适应触感与物理合成音效。

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/assets/preview/catalog.png" alt="组件目录"><br><sub>组件目录</sub></td>
    <td align="center" width="25%"><img src="docs/assets/preview/glass.png" alt="液态玻璃标签栏"><br><sub>液态玻璃标签栏</sub></td>
    <td align="center" width="25%"><img src="docs/assets/preview/menu-dark.png" alt="深色模式的玻璃菜单"><br><sub>深色模式的玻璃菜单</sub></td>
    <td align="center" width="25%"><img src="docs/assets/preview/nothing.png" alt="Nothing 外观"><br><sub>Nothing 外观</sub></td>
  </tr>
</table>

示例应用可在「主题 → 语言」中切换 English、Español 和简体中文。在「组件」「效果」或「导航」中，轻点搜索旁的视图菜单可切换网格和列表。搜索也能找到示例和预设，例如极光或毛玻璃。在「关于 → 更新内容」中查看改动，或打开「关于 → 应用接入指南」复制 Compose 示例。

## 安装

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:0.3.0")

    // 可选模块
    implementation("io.github.feice11:mochi-icons:0.3.0")   // Lucide 矢量图标集
    implementation("io.github.feice11:mochi-ios:0.3.0")     // iOS 外观
    implementation("io.github.feice11:mochi-nothing:0.3.0") // Nothing 外观
}
```

要求 `compileSdk` 36、`minSdk` 23 与 Kotlin 2.3。构件发布在 Maven Central（组 ID 为 `io.github.feice11`；`0.1.x` 版本保留在 JitPack 的 `com.github.feice11:mochi-compose`）。

## 用法

```kotlin
setContent {
    MochiTheme(controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }) {
        var expanded by remember { mutableStateOf(false) }
        var selected by remember { mutableIntStateOf(0) }
        val items = remember { persistentListOf(MochiItem("最近"), MochiItem("名称"), MochiItem("大小")) }

        MochiDropdown(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            items = items,
            onItemClick = { selected = it },
            selectedIndex = selected,
        ) {
            Text("排序：${items[selected].label}")
        }
    }
}
```

液态玻璃在主题根部统一配置。组件直接读取 `MochiTheme.materials`，页面内无需编写材质分支：

```kotlin
MochiTheme(colors = colors, materials = mochiGlassMaterials()) { /* ... */ }
```

新建项目可直接复制 [MochiAppStarter.kt](example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt)。该文件是独立可运行的两页骨架，已接好主题、导航、共享顶栏与提示条，正文故意留空：每页版面按自己的内容来定，不要照搬演示页，演示页是组件目录，不是页面模板。页面构图与组件选用规则见 [应用接入规范](docs/zh_CN/guide/application-integration.md)；使用编程助手时可提供精简索引 [llms.txt](llms.txt)。

### 草稿模式

用编程助手开发应用时，可以先说「草稿模式」：助手会在没有设计时先提问，再出一张可拖动缩放的线框草稿，定下页面、重心、取舍和跳转，确认后才写代码。草稿只记录决定，不作为照搬的图纸；主操作色和深浅跟随应用主题。流程、模板和放进自己项目的提示词见 [草稿模式](docs/zh_CN/guide/draft-mode.md)。

## 组件

- 控件：[按钮、按钮组与下载按钮](docs/zh_CN/components/button.md)、[选择芯片](docs/zh_CN/components/chip.md)、[分段选择器](docs/zh_CN/components/segmented.md)、[开关与复选框](docs/zh_CN/components/switch.md)、[滑块](docs/zh_CN/components/slider.md)、[强度调整条](docs/zh_CN/components/intensity-slider.md)、[步进器](docs/zh_CN/components/stepper.md)、[文字输入](docs/zh_CN/components/textfield.md)、[信息流输入坞与附件栏](docs/zh_CN/components/composer-bar.md)、[密码键盘](docs/zh_CN/components/passcode.md)
- 菜单与浮层：[下拉菜单](docs/zh_CN/components/dropdown.md)、[上下文菜单与长按预览](docs/zh_CN/components/context-menu.md)、[编辑菜单与文本工具栏](docs/zh_CN/components/edit-menu.md)、[弹出层、操作确认与轮盘菜单](docs/zh_CN/components/popover.md)、[对话框](docs/zh_CN/components/dialog.md)、[顶部提示、横幅通知与顶部胶囊](docs/zh_CN/components/toast.md)、[底部面板与毛玻璃面板](docs/zh_CN/components/sheet.md)、[分享与活动面板](docs/zh_CN/components/share-sheet.md)、[系统浏览器面板](docs/zh_CN/components/browser-sheet.md)、[聚光检视、图片灯箱与焦点镜头](docs/zh_CN/components/spotlight.md)
- 列表与工具栏：[分组列表、列表编辑与字母索引](docs/zh_CN/components/list.md)、[下拉刷新、空状态与波浪加载进度](docs/zh_CN/components/refresh.md)、[底部、浮动与键盘工具栏](docs/zh_CN/components/toolbar.md)
- 选择器：[滚筒与时间日期](docs/zh_CN/components/picker.md)、[日历](docs/zh_CN/components/calendar.md)、[颜色选择](docs/zh_CN/components/color-picker.md)、[选择卡片](docs/zh_CN/components/select-frame.md)
- 展示：[轮播与页码指示器](docs/zh_CN/components/pager.md)、[通知堆叠与景深卡片堆叠](docs/zh_CN/components/card-stack.md)、[徽标、头像与仪表](docs/zh_CN/components/badge.md)、[图表](docs/zh_CN/components/chart.md)、[图标](docs/zh_CN/components/icons.md)、[符号效果](docs/zh_CN/components/symbol-effects.md)、[表现力形状与动态变形](docs/zh_CN/components/shapes.md)
- 导航与滚动：[大标题、搜索栏与搜索浮层](docs/zh_CN/components/navbar.md)、[标签栏](docs/zh_CN/components/tabbar.md)、[侧边栏](docs/zh_CN/components/sidebar.md)、[滚动指示器、滚动过渡、弹性头图与速度模糊](docs/zh_CN/components/scroll-effects.md)、[页面转场与预测性返回](docs/zh_CN/guide/navigation.md)

指南：[设计理念](docs/zh_CN/guide/philosophy.md)、[设计规范](docs/zh_CN/guide/design-principles.md)、[主题与材质](docs/zh_CN/guide/theme.md)、[通用效果](docs/zh_CN/guide/effects.md)、[内容变换](docs/zh_CN/guide/content-transitions.md)、[越界回弹](docs/zh_CN/guide/overscroll.md)、[触感与音效](docs/zh_CN/guide/haptics.md)、[iOS 外观](docs/zh_CN/guide/ios-theme.md)、[Nothing 外观](docs/zh_CN/guide/nothing-theme.md)、[兼容性](docs/zh_CN/guide/compatibility.md)。

## 兼容性

仅支持 Android，`minSdk` 23。视觉效果在低版本系统上分级回退，不会抛出运行时异常：

| 功能 | 完整支持 | 低版本回退 |
|---|---|---|
| 液态玻璃 | Android 13（API 33，AGSL） | Android 12：系统模糊加面色矩阵；Android 11 及以下：纯色表面 |
| 融球、程序化阴影、颜色融合 | Android 13（`RuntimeShader`） | 独立的连续曲率圆角形状 |
| 内容模糊、滚动边缘与渐进模糊、毛玻璃浮层、系统动态取色 | Android 12（`RenderEffect` / Monet；Android 13+ 启用多频段空间变半径模糊） | 透明度与缩放过渡、实色或半透明底色遮罩；按种子色生成色板 |
| 自适应触感与物理合成音效（`MochiFeedback` / `MochiHaptic` / `MochiSound`） | 小米澎湃高清触感、RichTap / IEEE 2861.3 `HapticPlayer`、Android 16（API 36）包络与谐振扫频；PCM 物理模态合成音效支持 API 23+ | Android 11–15：`Composition` 多原语组合；API 26+：幅度波形；更低版本或未声明 `VIBRATE` 权限：`View` 视图触感（转子马达自动静默微刻度） |

在系统「开发者选项」中关闭动画后，弹簧过冲与弹性拉伸效果会自动停用；应用也可通过 `LocalMochiReduceMotion` 主动控制。

## 稳定性

Mochi 当前处于 1.0 之前阶段。次版本更新可能包含源码不兼容变更，每处破坏性改动都会记录在 [更新日志](CHANGELOG.md) 的「不兼容」小节并附迁移说明。液态玻璃目前处于 Beta 阶段，渲染细节与 API 可能在次版本间调整。公开 API 签名记录在 `<模块>/api/*.api` 并由 CI 校验。

## 构建

编译组件库与示例应用需要 JDK 17+ 与 Android SDK 36；运行 JVM 截图测试需要 JDK 21。

```bash
./gradlew :example:assembleRelease
./gradlew spotlessApply apiCheck :mochi-compose:verifyRoborazziDebug
```

提交 Pull Request 前请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。

## Star 趋势

<a href="https://star-history.com/#feice11/mochi-compose&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date&theme=dark">
    <img alt="Star 趋势图" src="https://api.star-history.com/svg?repos=feice11/mochi-compose&type=Date" width="600">
  </picture>
</a>

## 社区

使用问题、反馈和作品分享，欢迎加入 Telegram 群 [Mochi Community](https://t.me/mochicompose)。

## 赞助

Mochi 由个人在业余时间独立维护。如果它为你节省了开发精力，欢迎在 [爱发电](https://afdian.com/a/feice) 支持维护工作。下方赞助者名单每日自动更新。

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
  </tr>
</table>
<!-- sponsors:end -->

## 致谢

- [Kyant0/Capsule](https://github.com/Kyant0/Capsule)：G2 连续曲率圆角形状
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)：背景图层采集（`io.github.kyant0:backdrop`）
- [Nevodev/Cresto](https://github.com/Nevodev/Cresto)：越界回弹弹簧与阻尼曲线改编
- [liquid.refract.im](https://liquid.refract.im/launch/)：WebGL 液态玻璃着色器与参数配方来源（已获授权移植）
- [Bear](https://github.com/mif9499)：计数器的滚动数字过渡
- [miuix](https://github.com/compose-miuix-ui/miuix)：工程与 API 规范参考
- [Lucide](https://lucide.dev)（ISC）：`mochi-icons` 图标集

## 许可

采用 [Apache License 2.0](LICENSE) 授权。第三方源码与素材声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
