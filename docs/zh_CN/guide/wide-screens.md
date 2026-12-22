# 宽屏与横屏

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/wide-screens.md)

## 窗口与容器宽度

Android 和桌面端都用 `ui.feice.mochi.theme` 包里的 `MochiDefaults` 按可用宽度分档。旋转手机、进入分屏或调整桌面窗口大小，都可能改变 `MochiWidthClass`。

| 扣除左右安全区后的宽度 | 分档 | 根页默认导航 | 列表与详情 |
|---|---|---|---|
| 小于 `600dp` | 紧凑 `Compact` | 底栏 | 单栏 |
| 从 `600dp` 到不足 `840dp` | 中等 `Medium` | 侧栏 | 单栏 |
| 至少 `840dp` | 展开 `Expanded` | 侧栏 | 双栏 |

每个骨架按自己的容器宽度判断。可用宽度为 `900dp` 的窗口，放入 `88dp` 的侧栏后，正文只剩 `812dp`。这时正文里的[列表与详情骨架](../components/list-detail.md)仍显示单栏。

`availableWidth()` 从窗口宽度中扣除 `safeDrawing` 和 `mandatorySystemGestures` 合并后的左右安全区，覆盖挖孔和侧边系统导航栏。`widthClass()` 返回这个窗口宽度的分档。嵌套布局已避开安全区时，把当前可用的 `Dp` 传给 `widthClass(width)`。

```kotlin
val window = MochiDefaults.widthClass()
val width = MochiDefaults.availableWidth()
BoxWithConstraints {
    val pane = MochiDefaults.widthClass(maxWidth)
    Text("$window ($width) / $pane ($maxWidth)")
}
```

### 小窗与分屏

拖动小窗或分屏边框时，Android 默认会重建 Activity，页面可能闪一下，没有用 `rememberSaveable` 保存的状态也会丢。在 `AndroidManifest.xml` 里声明自己处理尺寸变化，Mochi 的布局会直接按新宽度更新：

```xml
<activity
    android:name=".MainActivity"
    android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout" />
```

如果应用靠重建来切换 `layout-land` 这类按尺寸区分的资源，先不要加。

## 根页标签

[MochiTabScaffold](../components/tabbar.md) 在可用宽度达到 `MochiDefaults.MediumWidth`（`600dp`）时改用[常驻侧栏](../components/navigation-rail.md)（`MochiNavigationRail`）。默认采用 `MochiNavigationRailDefaults.DefaultPreset`（即 `PillPreset`）：`88dp` 宽贴紧起始边通高排布，以 `56×32dp` 的 `secondaryContainer` 实心胶囊包裹选中图标，默认仅选中项显示文字（`selectedLabelOnly = true`），且当前页 `MochiTitleBar` 的滚动边缘材质会横跨贴边侧栏整宽延伸、消除左右断缝。可通过 `MochiTabScaffold` 的 `rail*` 参数切换其余预设（`TilePreset`、`FloatingPreset`、`IconOnlyPreset`、`AccentOnlyPreset`）、分组短分隔线（`railDividersAfter`）或底部固定项（`railFooter` 配合 `MochiNavigationRailItem`）。切换布局后保留当前标签与各页滚动位置；再次点击当前标签会回顶，自定义滚动容器用 `MochiTabReselectHandler` 登记回顶操作。

使用侧栏时，`LocalMochiBottomBarInset` 为零。自定义列表仍可用 `MochiTabScaffoldDefaults.contentBottomPadding()` 避开系统导航栏。希望始终显示底栏时，传 `adaptiveNavigation = false`。

```kotlin
MochiTabScaffold(items = tabs, adaptiveNavigation = false) { index ->
    Text(tabs[index].label)
}
```

## 正文限宽与低高度窗口

[标题骨架](../components/navbar.md)默认将正文居中，宽度上限为 `MochiDefaults.ContentMaxWidth`（`640dp`，含左右各 `16dp` 的页边距）。表单和阅读页可沿用默认值。网格、预览与控制区并排的页面可以单独设置 `LocalMochiContentMaxWidth`。传 `960.dp` 等有限值可调整上限，传 `Dp.Infinity` 可取消上限。左右安全区仍然生效。

```kotlin
CompositionLocalProvider(LocalMochiContentMaxWidth provides Dp.Infinity) {
    MochiLazyLargeTitleScaffold(title = "Library") {
        item { Text("Photos") }
    }
}
```

窗口高度不足 `480dp` 时，`MochiDefaults.isCompactHeight()` 返回 `true`。大标题骨架只显示顶栏里的紧凑标题，保留搜索栏插槽。高度判断取窗口高度，不另扣软键盘高度。选中项和正在编辑的值放在宽度分支外，用 `rememberSaveable` 保存。

## 浮层

可用宽度达到 `600dp` 时，[底部面板](../components/sheet.md)居中，左右各留至少 `16dp`，最大宽度为 `640dp`；桌面窗口下 `MochiSheetDefaults.ShrinkBackdrop` 默认为 `false`，`Modifier.mochiSheetBackdrop(state)` 保持后方窗口原尺寸不缩退（传 `shrink = true` 可显式开启叠卡缩放）。[对话框](../components/dialog.md)正文过长时可滚动，空间足够时按钮固定在底部。[菜单](../components/dropdown.md)和[弹出层](../components/popover.md)会避开左右安全区与软键盘。内置交互控件在键盘 `Tab` 或方向键导航时绘制同心 G2 焦点环（`Modifier.mochiFocusRing`），鼠标与触摸点击不显示焦点框；桌面 JVM 窗口可搭配 `ui.feice.mochi.window.MochiWindowTitleBar(title, modifier, dragModifier, icon, actions)` 绘制自定义窗口标题栏。

在示例应用打开「导航 → 横屏与宽屏」，调整窗口大小和正文上限，对照窗口宽度与正文实际宽度。
