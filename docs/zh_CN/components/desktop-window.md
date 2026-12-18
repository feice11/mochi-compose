# 桌面窗口与顶栏导航

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/desktop-window.md)

> desktop 目标处于 Alpha 阶段。本页接口可能在任何版本中变更，且不随 Maven Central 发布。Mochi 的主要目标是 Jetpack Compose（AndroidX）。

桌面窗口宿主 `MochiDesktopWindow`、一体式顶栏导航 `MochiDesktopTopBar`、通栏骨架 `MochiDesktopTopBarScaffold`、紧凑窗口标题栏 `MochiWindowTitleBar`、红绿灯控制组 `MochiWindowTrafficLights`、窗口级返回状态 `MochiWindowBackState` 与通用桌面悬浮提示 `MochiWindowTooltip` 均位于 `desktopMain` 源集的 `ui.feice.mochi.window` 包中。

## 一行接入桌面窗口（MochiDesktopWindow）

`MochiDesktopWindow` 将无边框 Compose 桌面窗口与平台原生窗口能力封装为单一入口，无需在应用侧复制系统边框桥接、拖拽手势或遮罩焦点代码：

- **Windows 64 位原生边框桥接**：自动挂载 `WS_OVERLAPPEDWINDOW` 与 DWM 窗口属性，保留系统打开、最小化、最大化、还原与关闭过渡动画，支持拖向屏幕边缘触发系统分屏（Aero Snap）与 `Win + 方向键` 贴靠；通过 `WM_NCCALCSIZE` 对齐目标显示器工作区，最大化时不溢出至副屏且不遮挡任务栏；拖动窗口时自动约束 `y >= rcWork.top`，防止标题栏越出显示器工作区顶边后无法抓回。
- **非 Windows 平台优雅降级**：在 macOS 与 Linux 上自动回退至 Compose 拖拽、双击标题栏最大化/还原、边缘与四角贴靠、工作区顶边防越界及 8 方向边缘缩放手柄，对外保持同一套 `MochiDesktopWindowScope` 接口。
- **窗口级返回路由**：内置 `MochiWindowBackState` 与 `NavigationEventDispatcher` 宿主，统一接管页内 `BackHandler`、鼠标侧键（`PointerButton.Back` / `XButton1`）以及 `Alt + ←` 键盘返回快捷键。
- **模态遮罩同步压暗**：配合 `MochiDesktopTopBar`、`MochiWindowTitleBar` 或 `MochiWindowScaffold` 使用时，页内弹出对话框、底部面板或菜单期间顶栏背景会随遮罩同步压暗，同时保持最外侧窗口控制按钮在遮罩层之上可点击、可关闭窗口。
- **滚轮与精确触控板分流**：默认关闭 Compose Desktop 内置的 100ms 匀速滚轮动画。离散鼠标滚轮由帧同步指数衰减平滑器（`tau = 34ms`）驱动，拨动当帧即刻响应、连续拨轮叠加提速、到边界即停且不拉出橡皮筋；Windows 精确触控板连续 `WM_MOUSEWHEEL` 流零延迟 1:1 直通，保留系统驱动原生惯性与边界弹性。
- **ClearType 次像素文字光栅化**：提供 `subpixelText` 开关（默认值 `isMochiSubpixelTextDefaultEnabled`：Windows 为 `true`，macOS 与 Linux 为 `false`），也可在自定义窗口中直接调用 `ProvideMochiDesktopTypography(subpixelText = ...)`。开启且宿主为开启 ClearType 的不透明窗口时，底层 `SkiaLayer` 像素几何对齐系统 `RGB_H` / `BGR_H`，并为 `MochiTheme.textStyles` 注入 `FontSmoothing.SubpixelAntiAlias` 与对应字阶的 `FontHinting`；设为 `false` 时回到 Compose 默认灰度抗锯齿并将 `SkiaLayer` 像素几何重置为 `UNKNOWN`，运行时切换即时生效。液态玻璃、磨砂栏及过渡模糊动效进行中的离屏图层按半透明合成规则保持灰度抗锯齿。
- **缩放防黑边与运行时 DPI / 分辨率同步**：Direct3D 渲染与原生 `WM_ERASEBKGND` 同步填充当前主题实色背景，并在 `SkiaLayer.reshape` 首帧绘制前同步触发布局更新；接管 `WM_DPICHANGED`、`WM_DISPLAYCHANGE` 与 `WM_SETTINGCHANGE`，运行中更改系统缩放比例或屏幕分辨率时自动重对齐显示器工作区、子画布尺寸、`LocalDensity` 与顶栏命中坐标。

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.dynamicMochiColorScheme
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopWindow

fun main() = application {
    val windowState = rememberWindowState(size = DpSize(1080.dp, 720.dp))
    var railIndex by remember { mutableIntStateOf(0) }
    val subStack = remember { mutableStateListOf<String>() }
    val railItems = persistentListOf(
        MochiTabItem("工作台") { tint -> MochiLucideIcon("house", null, tint = tint) },
        MochiTabItem("资源库") { tint -> MochiLucideIcon("folder", null, tint = tint) },
    )
    val breadcrumbs = remember(railIndex, subStack.size) {
        (listOf(railItems[railIndex].label) + subStack).toImmutableList()
    }

    MochiDesktopWindow(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "Mochi Desktop",
        decorator = { content ->
            MochiTheme(colors = dynamicMochiColorScheme(darkTheme = false)) {
                content()
            }
        },
        topBar = {
            MochiDesktopTopBar(
                breadcrumbs = breadcrumbs,
                canNavigateBack = subStack.isNotEmpty(),
                onNavigateBack = { if (subStack.isNotEmpty()) subStack.removeAt(subStack.lastIndex) },
                canNavigateHome = subStack.size >= 2,
                onNavigateHome = { subStack.clear() },
                onBreadcrumbClick = { idx ->
                    while (subStack.size > idx) subStack.removeAt(subStack.lastIndex)
                },
            )
        },
    ) {
        Row(Modifier.fillMaxSize()) {
            MochiNavigationRail(
                items = railItems,
                selectedIndex = railIndex,
                onSelect = {
                    railIndex = it
                    subStack.clear()
                },
                modifier = Modifier.fillMaxHeight(),
            )
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(breadcrumbs.joinToString(" › "))
            }
        }
    }
}
```

如果应用已经自行创建了无边框 `Window`（`undecorated = true`），可在其作用域内调用 `MochiDesktopWindowFrame(window = window, state = windowState, onCloseRequest = ...) { ... }` 获得相同的原生边框桥接、手势降级与 `MochiDesktopWindowScope`。

### MochiDesktopWindow 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onCloseRequest` | `() -> Unit` | 必填 | 点击窗口关闭按钮或系统关闭指令时的回调 |
| `state` | `WindowState` | `rememberWindowState()` | Compose 窗口尺寸、位置与最大化状态 |
| `visible` | `Boolean` | `true` | 窗口是否可见 |
| `title` | `String` | `"Mochi"` | 任务栏与默认标题栏显示的窗口标题 |
| `icon` | `Painter?` | `null` | Compose 窗口图标 |
| `awtIcons` | `List<java.awt.Image>` | `emptyList()` | 多尺寸任务栏与窗口切换器图标列表 |
| `resizable` | `Boolean` | `true` | 是否允许拖拽缩放与最大化 |
| `minimumSize` | `java.awt.Dimension` | `Dimension(320, 400)` | 窗口最小尺寸 |
| `controlsStyle` | `MochiWindowControlsStyle` | `TrafficLights` | 默认顶栏与模态透传层的窗口控制样式 |
| `trafficLightOrder` | `MochiWindowTrafficLightOrder` | `RightAligned` | 红绿灯顺序（默认关闭键在最右外侧） |
| `labels` | `MochiWindowControlLabels` | `MochiWindowControlLabels()` | 返回与窗口控制按钮的无障碍及提示文案 |
| `backEnabled` | `Boolean` | `true` | 是否启用鼠标侧键与 `Alt + ←` 窗口级返回 |
| `fallbackOnBack` | `(() -> Boolean)?` | `null` | 页内无活跃 `BackHandler` 时的兜底返回处理 |
| `subpixelText` | `Boolean` | `isMochiSubpixelTextDefaultEnabled` | 是否启用 ClearType 次像素文字光栅化（Windows 默认 `true`，其他系统默认 `false`；关闭时回到 Compose 默认灰度抗锯齿，运行时切换即时生效） |
| `onPreviewKeyEvent` | `(KeyEvent) -> Boolean` | `{ false }` | 先于窗口快捷键执行的按键预览回调 |
| `onKeyEvent` | `(KeyEvent) -> Boolean` | `{ false }` | 常规按键回调（优先于 `Alt + ←`） |
| `titleBarIcon` | `@Composable () -> Unit` | `{}` | 默认 `MochiWindowTitleBar` 左侧的品牌小图标 |
| `decorator` | `@Composable (@Composable () -> Unit) -> Unit` | `{ it() }` | 包裹整窗骨架的外层主题修饰器（推荐在此挂载根 `MochiTheme`） |
| `topBar` | `(@Composable MochiDesktopWindowScope.() -> Unit)?` | `null` | 自定义顶栏插槽（如传入 `MochiDesktopTopBar`）；为 `null` 时自动渲染紧凑 `MochiWindowTitleBar` |
| `content` | `@Composable MochiDesktopWindowScope.() -> Unit` | 必填 | 窗口正文，作用域内提供 `dragModifier`、`hitRegions`、`backState`、`windowActive`、`maximized`、`isNativeWindowsFrameActive` 以及 `minimize()` / `toggleMaximize()` / `close()` |

## 桌面一体式顶栏导航（MochiDesktopTopBar）

`MochiDesktopTopBar` 将页面层级导航与窗口控制融合进单条顶栏，适合带有多级子页跳转与常驻侧栏的桌面工具、启动器与工作台应用：

- **平滑过渡的返回簇**：左上角返回按钮通过 `MochiBlurVisibility` 柔和浮现与收起，不发生生硬瞬切；当同时配置 `rootNavigationIcon` 与返回态时，图标通过 `MochiMorphIcon` 原位笔画变形切换。深入二级及以上子页时，可开启 `canNavigateHome = true` 在返回键旁浮现一键回根页按钮。
- **层级面包屑与模糊标题**：传入 `breadcrumbs` 时自动渲染祖先层级与当前页标题，切换层级时通过 `MochiBlurText` 执行高斯模糊交叉淡入；传入 `onBreadcrumbClick` 后祖先节点可点击直达对应层级，且自动排除在系统拖拽命中区外。
- **右侧快捷入口与操作区**：支持一组胶囊形顶栏快捷目的地 `MochiDesktopTopBarDestination`（可选文字标签与数字角标 `badgeCount`）以及自定义 `actions`（推荐使用 `MochiDesktopTopBarIconButton`）。所有按钮在窄窗口下优先保留完整尺寸，不会被长标题挤出裁切。
- **通栏横跨侧栏与内容**：使用 `MochiDesktopTopBarScaffold` 将 `MochiDesktopTopBar` 置于顶部、`MochiNavigationRail` 置于左侧下方时，顶栏的 `mochiScrollEdgeFade` 磨砂/实色材质与下沿细线完整横跨侧栏与正文，无垂直分割断口。

### MochiDesktopTopBar 主要参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `breadcrumbs` / `title` | `ImmutableList<String>` / `String` | 必填 | 多级路径列表（末项为当前页标题）或单标题字符串 |
| `subtitle` | `String?` | `null` | 标题下方的辅助副标题 |
| `canNavigateBack` | `Boolean` | `backState.canNavigateBack`（作用域重载） | 是否显示左上角返回按钮 |
| `onNavigateBack` | `(() -> Unit)?` | `{ backState.navigateBack() }`（作用域重载） | 点击返回按钮的回调 |
| `canNavigateHome` | `Boolean` | `false` | 返回态下是否在返回键旁额外浮现回首页按钮 |
| `onNavigateHome` | `(() -> Unit)?` | `null` | 点击回首页按钮的回调 |
| `homeLabel` | `String` | `"回到首页"` | 回首页按钮的无障碍描述与悬浮提示文案 |
| `onBreadcrumbClick` | `((index: Int) -> Unit)?` | `null` | 点击祖先面包屑节点的回调；为 `null` 时祖先节点作为普通拖拽标题展示 |
| `destinations` | `ImmutableList<MochiDesktopTopBarDestination>` | `persistentListOf()` | 右侧快捷目的地胶囊列表 |
| `selectedDestinationIndex` | `Int` | `-1` | 当前激活的顶栏快捷目的地索引 |
| `onSelectDestination` | `((Int) -> Unit)?` | `null` | 点击顶栏快捷目的地的回调 |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | 顶栏材质底色 |
| `backgroundProgress` | `() -> Float` | `{ 1f }` | 顶栏底色与分隔线不透明度进度（`0f..1f`） |
| `height` | `Dp` | `46.dp` | 顶栏高度（`Windows` 胶囊控制样式下至少 `48.dp`） |
| `controlsStyle` | `MochiWindowControlsStyle` | `TrafficLights` | 窗口控制按钮样式（`TrafficLights` 红绿灯或 `Windows` 胶囊组） |
| `trafficLightOrder` | `MochiWindowTrafficLightOrder` | `RightAligned` | 红绿灯排列顺序：默认 `RightAligned`（最小化、最大化、关闭，关闭贴最右外侧）或 `MacOs` |
| `trafficLightColors` | `MochiWindowTrafficLightColors` | `MochiWindowTitleBarDefaults.trafficLightColors()` | 红绿灯三色配置 |
| `labels` | `MochiWindowControlLabels` | `MochiWindowControlLabels()` | 返回、最小化、最大化、还原、关闭的无障碍与悬浮提示文案 |
| `leadingIcon` | `(@Composable () -> Unit)?` | `null` | 标题前方的可选品牌小图标插槽 |
| `actions` | `(@Composable RowScope.() -> Unit)?` | `null` | 右侧额外图标操作插槽 |

对于仅需紧凑窗口标题栏而不需要顶栏面包屑与快捷目的地的窗口（例如内嵌完整移动/桌面目录导航的应用），可直接使用 `MochiWindowScaffold` 或单独组合 `MochiWindowTitleBar`。若在自定义拖拽栏内放置了自定义可点击控件，为其附加 `Modifier.mochiWindowInteractiveRegion(hitRegions)` 即可将该区域从 Windows 原生 `HTCAPTION` 拖拽命中区中排除。

## 红绿灯主题配色（MochiWindowTrafficLights）

`MochiWindowTitleBarDefaults.trafficLightColors()` 会根据当前主题自动匹配最协调的三色圆点，也可单独渲染 `MochiWindowTrafficLights`：

- **Mochi 莫奈动态派生**：默认从当前 `MochiTheme.colorScheme.primary` 动态调和色相与饱和度，在贴合主题冷暖调的同时保持绿（最大化/还原）、黄（最小化）、红（关闭）的清晰语义区分。
- **iOS 与 Nothing 标准红黄绿**：当检测到 `iosControlPalette` 或 `nothingControlPalette`（或显式调用 `MochiWindowTitleBarDefaults.monetTrafficLights(monet = false)`）时，使用标准 `#FF5F57`、`#FEBC2E`、`#28C840`。
- **失焦退色与悬停符号**：`windowActive = false` 时三颗圆点自动退为柔和中性灰；鼠标移入整组红绿灯热区时，三颗圆点同步亮起并浮现 `×`、`−`、`+` 矢量符号。

## 通用桌面悬浮提示（MochiWindowTooltip）

`MochiWindowTooltip` 是面向桌面鼠标悬停交互的通用轻量提示组件，可直接包裹任意 `MochiIconButton`、`MochiBarIconButton`、`MochiDesktopTopBarIconButton` 或自定义控件：

- **窗口级热切换时序**：首次悬停延迟 `420ms` 弹出；移出后 `600ms` 内滑过相邻按钮时仅需 `80ms` 快速切换提示；点击控件后立即收起，不遮挡后续菜单或动画。
- **材质自动跟随主题**：当当前 `MochiTheme.materials` 启用菜单液态玻璃且窗口存在玻璃背景源时，提示气泡自动采用折射液态玻璃材质渲染；实色模式下使用 `MochiRoundedRectangle(8.dp)` 连续圆角实色表面与 `MochiTheme.shadows.low` 柔和阴影，无装饰描边。
- **智能边界避让**：支持 `MochiWindowTooltipPlacement.Auto`（默认优先置于下方，底部空间不足时自动翻转至上方）、`Below` 与 `Above`，距窗口四边至少保留 `8.dp` 安全边距。

需要同时覆盖 Android 长按与桌面悬停的跨平台提示时，请使用 `ui.feice.mochi.basic.MochiTooltip`，详见[工具提示](tooltip.md)。

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.window.MochiWindowTooltip
import ui.feice.mochi.window.MochiWindowTooltipPlacement

@Composable
fun RefreshAction(onClick: () -> Unit) {
    MochiWindowTooltip(
        text = "同步本地配置",
        placement = MochiWindowTooltipPlacement.Auto,
    ) {
        MochiIconButton(onClick = onClick) {
            MochiLucideIcon("refresh-cw", contentDescription = "同步本地配置")
        }
    }
}
```

### MochiWindowTooltip 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 提示文案，空白时不弹出提示 |
| `modifier` | `Modifier` | `Modifier` | 锚点包装容器修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用悬停提示 |
| `delayMillis` | `Long` | `420L` | 冷启动首次悬停延迟毫秒数（热切换窗口内固定快速响应） |
| `placement` | `MochiWindowTooltipPlacement` | `Auto` | 气泡优先方位：`Auto`、`Below` 或 `Above` |
| `content` | `@Composable () -> Unit` | 必填 | 被包裹的目标按钮或控件（另有接收共享 `MutableInteractionSource` 的无测量透传重载） |

完整交互示例见 [DesktopWindowPage.kt](../../../example-desktop/src/main/kotlin/ui/feice/mochi/demo/pages/DesktopWindowPage.kt) 与桌面宿主入口 [Main.kt](../../../example-desktop/src/main/kotlin/ui/feice/mochi/demo/Main.kt)。
