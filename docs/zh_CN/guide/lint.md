# Lint 检查

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/lint.md)

`mochi-compose` 自带一组 Android Lint 检查，用来指出像通用模板的版面：卡片套卡片、成摞等权卡片、一屏多个主操作大按钮、用圆点硬拼的文案、emoji 装饰、渐变底色，以及通栏或带前缀图标的文字按钮。规则对应 [应用接入规范](application-integration.md) 与 [设计规范](design-principles.md)。

## 接入

无需配置。检查以 `lint.jar` 打包在 `mochi-compose` 的 AAR 里，依赖 `mochi-compose` 的模块会自动带上。运行 `./gradlew lint`（或 `lintDebug`、`lintRelease`）即可，Android Studio 中也会直接在代码里标出。问题 ID 均以 `Mochi` 开头。

只有解析到 `ui.feice.mochi.*` 中函数的调用才算 Mochi 调用。文案类检查读取传给 Mochi 组件或任意 `Text(...)` 的字符串字面量，以及字符串模板中的常量部分。

## 规则

| ID | 级别 | 检查内容 | 改为 |
|---|---|---|---|
| `MochiNestedCard` | Warning | `MochiListCard`、`MochiListSection` 或 `mochiListSection` 放在另一个同类组件的内容里 | 卡片只保留一层：内层分组拆成行，或改为用 `MochiDefaults.SectionSpacing` 隔开的同级分组 |
| `MochiMultipleHeroButtons` | Warning | 同一函数中出现多个 `MochiHeroIconButton` | 一屏只留一个视觉重心，次要操作用 48dp / 36dp 的 `MochiIconButton` |
| `MochiTooManyCards` | Informational | 同一函数中卡片调用超过 4 个 | 降低信息密度；头图、读数、主操作舞台和空状态直接放在 `MochiDefaults.groupedBackground()` 上 |
| `MochiDotJoinedText` | Warning | 文案包含 `·` 或 ` • ` | 数量或简短状态放行尾 `value`，补充说明放 `subtitle`，其他事实单独成行 |
| `MochiEmojiText` | Warning | 文案包含 emoji | 用文字写明事实；需要图形表意时用 `MochiLucideIcon` |
| `MochiGradientBackground` | Warning | 在导入了 `ui.feice.mochi` 的文件里，把 `Brush.*Gradient(...)` 直接或经同一函数内的局部 `val` 传给 `Modifier.background(...)` | 背景颜色来自主题（`MochiDefaults.groupedBackground()`、`MochiTheme.colorScheme`、玻璃材质） |
| `MochiFullWidthButton` | Informational | `MochiButton` 的 `modifier` 调用了 `fillMaxWidth` | 正文按钮按内容自然宽度 |
| `MochiIconTextButton` | Informational | `MochiButton` 内容里同时有 `MochiLucideIcon` / `MochiIonicon` / `MochiIcon` 和 `Text` | 文字按钮保持纯文字；通用图形含义用带 `contentDescription` 的 `MochiIconButton` |

## 关闭检查

用标准注解在单个声明或调用处关闭：

```kotlin
@Suppress("MochiFullWidthButton")
@Composable
fun CheckoutBar() {
    MochiButton(onClick = onPay, modifier = Modifier.fillMaxWidth()) { Text("支付 42.00") }
}
```

在模块的 `build.gradle.kts` 里整体关闭或调整级别：

```kotlin
android {
    lint {
        disable += "MochiTooManyCards"
        warning += "MochiFullWidthButton"
    }
}
```

`lint.xml` 与基线文件的用法和其他 Lint 问题相同。

## 局限

这些检查是启发式的：只统计单个函数内的调用、读取字符串字面量，看不到跨多个函数拼出的版面、从资源加载的文字，也看不到实际画面。Lint 全部通过不代表页面符合设计规范，有意为之的设计也可能被误报。把提示当作对照 [设计规范](design-principles.md) 复查页面的线索，确属有意的地方直接关闭即可。
