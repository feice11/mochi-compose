# MochiBrowserSheet

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/browser-sheet.md)

位于 `ui.feice.mochi.basic` 包。Android 上，`MochiBrowserSheet` 在 `MochiSheet` 内承载 `android.webkit.WebView`。嵌入自定义容器时使用 `MochiBrowserView`。加载网络地址需要 `INTERNET` 权限。

**desktop 目标不支持 WebView。** `MochiBrowserSheet` 和 [`MochiWebPreviewCard`](context-menu.md) 不显示内容，也不发起网络请求。`MochiBrowserState.isVisible` 始终为 `false`，调用 `open(url)` 和 `dismiss()` 均无效果。`ProvideMochiBrowserUriHandler` 保留宿主的 `LocalUriHandler`，desktop 可通过它打开链接。

以下功能和示例适用于 Android（`androidMain`）。`commonMain` 未声明跨平台 `expect` 浏览器接口：desktop 目标仅提供 3 参数空实现 `MochiBrowserSheet(state, modifier, onDismiss)`、`rememberMochiBrowserState(detents, initialDetent)`（仅含 `sheetState`、`isVisible`、`open(url)`、`dismiss()`）及 `ProvideMochiBrowserUriHandler`；`colors`、`behavior`、`onExternalUri`、`MochiBrowserDefaults`、`MochiBrowserView` 与 `openHtml(html)` 仅在 Android 提供。

- **卡片堆叠与停靠档位**：默认以 `MochiSheetDetent.Large` 全屏卡片档位展开，也可配置 `Medium` + `Large` 双档停靠；在下层根页面挂载 `Modifier.mochiSheetBackdrop(browser.sheetState)` 后，根页面随面板展开向后缩小至 `0.93×` 并插值连续圆角。
- **页内多页跳转与单页路由同步**：HTTP 与 HTTPS 链接留在面板内部完成多页前进后退，捕获单页应用 `history.pushState` / `replaceState` 路由变化，同步更新地址显示与 `canGoBack` 状态；同源或常规 `target="_blank"`、`window.open()` 请求在当前面板内打开，不跳出宿主应用。
- **外部深链与防重定向劫持**：针对自定义 Scheme（如支付、社交客户端协议）与 `intent://` 深链提供 `MochiBrowserExternalPolicy`（`Ask`、`Allow`、`Block`）三级策略，并内置用户手势校验，拦截后台脚本或重定向链自动发起的非交互跳出请求。
- **三级返回优先级**：系统返回键与预测性返回手势按「退出网页全屏视频 → 网页历史栈后退（`goBack()`）→ 预测性返回缩小关闭面板」的顺序依次处理。
- **单指到顶下拉关闭**：内置 `WebView` 滚动位置与 `MochiSheet` 嵌套滚动联动。处于 `Medium` 档位时上推先把面板拉至 `Large` 再滚动网页；网页滚回顶部（`scrollY == 0`）后继续单指向下拖动直接拉动面板，松手按速度投影吸附或关闭。
- **Vulkan 安全的液态玻璃栏**：顶栏滚动边缘模糊与栏按钮、底部浮动胶囊、「更多」菜单及外部跳转确认框从双缓冲软件光栅背景源（`isHardwareAccelerated == false`）取样，实时折射网页色彩；硬件加速 `WebView` 不进入硬件离屏 `RenderNode` 录制树，以避开 Vulkan 崩溃。网页画布延伸至透明系统导航栏背后。

## 基本用法

### 打开网页与背景页联动

在应用清单中声明网络访问权限：

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

在页面根容器挂载 `Modifier.mochiSheetBackdrop(browser.sheetState)`，并通过 `MochiBrowserState.open` 打开链接：

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState()

Box(Modifier.mochiSheetBackdrop(browser.sheetState)) {
    MochiButton(onClick = { browser.open("https://developer.android.com") }) {
        Text("查看开发文档")
    }
}

MochiBrowserSheet(
    state = browser,
    onDismiss = { /* 收起动画结束并卸载浮层后回调 */ },
)
```

### 自动接管 `LocalUriHandler`

使用 `ProvideMochiBrowserUriHandler` 包裹页面或导航子树后，内部富文本链接（`LinkAnnotation.Url`）及所有调用 `LocalUriHandler.current.openUri(...)` 的组件会自动在 `MochiBrowserSheet` 中打开，无需逐处改写点击回调：

```kotlin
import androidx.compose.ui.platform.LocalUriHandler
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.ProvideMochiBrowserUriHandler
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState()

ProvideMochiBrowserUriHandler(browser) {
    val uriHandler = LocalUriHandler.current
    MochiButton(onClick = { uriHandler.openUri("https://kotlinlang.org") }) {
        Text("Kotlin 官网")
    }
}

MochiBrowserSheet(state = browser)
```

### 内联 HTML、停靠档位与行为策略

对于离线协议正文、更新说明或富文本预览，可配置 `Medium` + `Large` 停靠档位，调用 `openHtml` 渲染内联 HTML，并通过 `MochiBrowserDefaults.behavior` 指定「完成」按钮样式与外部应用确认策略：

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserDefaults
import ui.feice.mochi.basic.MochiBrowserDismissStyle
import ui.feice.mochi.basic.MochiBrowserExternalPolicy
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState(
    detents = persistentListOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initialDetent = MochiSheetDetent.Medium,
)

MochiButton(
    onClick = {
        browser.openHtml(
            html = "<!doctype html><html><body><h1>服务条款</h1><p>离线内联文档内容。</p></body></html>",
            baseUrl = "https://example.com",
        )
    },
) {
    Text("阅读条款")
}

MochiBrowserSheet(
    state = browser,
    behavior = MochiBrowserDefaults.behavior(
        dismissStyle = MochiBrowserDismissStyle.Done,
        externalPolicy = MochiBrowserExternalPolicy.Ask,
    ),
)
```

## 参数与默认值

### `MochiBrowserSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBrowserState` | 必填 | 浏览器与面板状态控制器，由 `rememberMochiBrowserState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内面板容器本身的修饰符。 |
| `onDismiss` | `() -> Unit` | `{}` | 收起动画完成并卸载浏览器浮层后调用。 |
| `colors` | `MochiBrowserColors` | `MochiBrowserDefaults.colors()` | 浏览器面板、顶底工具栏、地址胶囊、安全指示与进度条配色。 |
| `behavior` | `MochiBrowserBehavior` | `MochiBrowserDefaults.behavior()` | 关闭控件样式、外部深链策略与网页能力配置。 |
| `onExternalUri` | `((Uri) -> Boolean)?` | `null` | 自定义外部协议拦截回调；返回 `true` 表示宿主已处理，返回 `false` 或为 `null` 时按 `behavior.externalPolicy` 执行默认流程。 |

### `MochiBrowserView`

当需要将浏览器直接嵌入独立路由页面或自定义容器而非底部面板浮层时，使用 `MochiBrowserView`：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBrowserState` | 必填 | 浏览器状态控制器。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浏览器根容器的修饰符。 |
| `onClose` | `(() -> Unit)?` | `null` | 顶栏关闭或「完成」按钮回调；在 `MochiBrowserSheet` 中自动绑定为 `state.dismiss()`，传 `null` 时不显示关闭按钮。 |
| `colors` | `MochiBrowserColors` | `MochiBrowserDefaults.colors()` | 浏览器表面与栏控件配色。 |
| `behavior` | `MochiBrowserBehavior` | `MochiBrowserDefaults.behavior()` | 关闭控件样式、外部深链策略与网页能力配置。 |
| `onExternalUri` | `((Uri) -> Boolean)?` | `null` | 自定义外部协议拦截回调。 |

### `ProvideMochiBrowserUriHandler`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBrowserState` | 必填 | 接收网页链接打开请求的浏览器状态控制器。 |
| `content` | `@Composable () -> Unit` | 必填 | 组合子树；内部调用 `LocalUriHandler.current.openUri(uri)` 打开 `http://` 或 `https://` 链接时自动转发至 `state.open(uri)`，其余协议（如 `mailto:`、`tel:`）转交上层 `UriHandler`。 |

### `rememberMochiBrowserState` 与 `MochiBrowserState`

`rememberMochiBrowserState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `initialUrl` | `String?` | `null` | 初始预填 URL；非空时在创建状态时即准备加载请求，面板首次挂载后自动加载。 |
| `detents` | `ImmutableList<MochiSheetDetent>` | `persistentListOf(MochiSheetDetent.Large)` | 底部面板允许停靠的高度档位列表（传入空列表时回退为 `Large`）。 |
| `initialDetent` | `MochiSheetDetent` | `detents.firstOrNull() ?: MochiSheetDetent.Large` | 首次展开面板时的目标初始档位。 |

`MochiBrowserState(sheetState: MochiSheetState, initialUrl: String? = null)` 构造参数（不经 `rememberMochiBrowserState` 直接实例化时使用）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `sheetState` | `MochiSheetState` | 必填 | 驱动浏览器面板显隐与停靠档位的底层面板状态控制器。 |
| `initialUrl` | `String?` | `null` | 可选初始网址；非空白时在构造阶段立即入队等待加载。 |

`MochiBrowserState` 可观察属性：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `sheetState` | `MochiSheetState` | 内部持有 | 底层面板状态控制器，可传给 `Modifier.mochiSheetBackdrop(browser.sheetState)`。 |
| `isVisible` | `Boolean` | `false` | 当前浏览器面板是否处于请求显示状态（等价于 `sheetState.isVisible`）。 |
| `currentUrl` | `String` | `""` | 当前加载或已完成导航的完整 URL。 |
| `displayHost` | `String` | `""` | 顶栏展示的精简主机名（自动去除 `www.` 前缀；内联文档或特殊协议回退为标题或「网页」）。 |
| `pageTitle` | `String` | `""` | 当前网页上报的文档标题。 |
| `progress` | `Float` | `0f` | 当前加载进度，取值范围 `0f..1f`。 |
| `isLoading` | `Boolean` | `false` | 当前主文档是否正在加载。 |
| `canGoBack` | `Boolean` | `false` | 网页历史栈是否可后退（包含多页导航与单页应用 `pushState` 记录）。 |
| `canGoForward` | `Boolean` | `false` | 网页历史栈是否可前进。 |
| `security` | `MochiBrowserSecurity` | `MochiBrowserSecurity.Internal` | 当前连接安全状态枚举。 |
| `desktopMode` | `Boolean` | `false` | 当前是否启用桌面版站点 User-Agent 与宽视口排版。 |
| `lastError` | `MochiBrowserError?` | `null` | 最近一次主框架加载错误（含 `code`、`description`、`failingUrl`）；重新加载或导航成功后清空为 `null`。 |

`MochiBrowserState` 控制方法：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `open` | `fun open(url: String)` | — | 规范化目标网址（裸域名自动补全 `https://`）、发起加载并展开浏览器面板。 |
| `openHtml` | `fun openHtml(html: String, baseUrl: String = "https://mochi.local/", title: String? = null)` | `baseUrl = "https://mochi.local/"`, `title = null` | 加载内联 HTML 字符串并展开浏览器面板。 |
| `dismiss` | `fun dismiss()` | — | 请求收起浏览器面板（调用 `sheetState.hide()`）。 |
| `loadUrl` | `fun loadUrl(url: String)` | — | 在当前会话中规范化并加载新 `url`，不改变面板显隐状态。 |
| `loadHtml` | `fun loadHtml(html: String, baseUrl: String = "https://mochi.local/", title: String? = null)` | `baseUrl = "https://mochi.local/"`, `title = null` | 在当前会话中加载内联 HTML 字符串，不改变面板显隐状态。 |
| `goBack` | `fun goBack(): Boolean` | — | 后退一页网页历史；成功触发后退返回 `true`，无历史可退返回 `false`。 |
| `goForward` | `fun goForward(): Boolean` | — | 前进一页网页历史；成功触发前进返回 `true`，无历史可进返回 `false`。 |
| `reload` | `fun reload()` | — | 重新加载当前页面。 |
| `stopLoading` | `fun stopLoading()` | — | 中止当前正在进行的页面加载。 |
| `toggleDesktopMode` | `fun toggleDesktopMode()` | — | 在移动端与桌面端站点模式之间切换并刷新当前页。 |

`MochiBrowserError` 属性：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `code` | `Int` | 必填 | 主框架加载失败对应的系统 `WebViewClient` 错误码。 |
| `description` | `String` | 必填 | 在错误态展示给用户的失败原因说明。 |
| `failingUrl` | `String` | 必填 | 加载失败的主框架目标网址。 |

### `MochiBrowserDefaults`、样式与安全枚举

`MochiBrowserDefaults` 几何常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `HeaderHeight` | `56.dp` | 浏览器顶部标题栏最小高度。 |
| `ProgressHeight` | `2.5.dp` | 顶栏底部加载进度条高度。 |

`MochiBrowserDefaults.behavior(...)` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `dismissStyle` | `MochiBrowserDismissStyle` | `MochiBrowserDismissStyle.Close` | 顶栏左侧关闭控件展示为关闭图标（`Close`）或胶囊文字按钮（`Done`）。 |
| `externalPolicy` | `MochiBrowserExternalPolicy` | `MochiBrowserExternalPolicy.Ask` | 非 HTTP(S) 外部应用协议与 `intent://` 链接的处理策略。 |
| `showBottomBar` | `Boolean` | `true` | 是否显示包含前进、后退、刷新、分享与外部打开操作的底部浮动工具栏。 |
| `collapseBarsOnScroll` | `Boolean` | `true` | 向下滚动阅读网页时是否自动收起底栏，向上回滚或触底时重新展开。 |
| `grabber` | `Boolean` | `true` | 是否在面板顶边下方居中显示拖拽指示条。 |
| `hideNavigationBar` | `Boolean` | `true` | 包含 `Medium` 半屏悬浮档位时，非全屏状态下是否自动隐藏系统导航栏。 |
| `javaScriptEnabled` | `Boolean` | `true` | 是否允许网页执行 JavaScript。 |
| `domStorageEnabled` | `Boolean` | `true` | 是否开启 DOM Storage（`localStorage` / `sessionStorage`）。 |
| `supportZoom` | `Boolean` | `true` | 是否支持双指缩放网页内容。 |

`MochiBrowserDefaults.colors(...)` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerLow` | 面板与网页画布的不透明底色。 |
| `topBar` | `Color` | `container` | 顶栏背景色。 |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | 顶栏域名与标题文字颜色。 |
| `securityIcon` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 加密锁与内联页面图标颜色。 |
| `warningIcon` | `Color` | `MochiTheme.colorScheme.error` | 明文或证书异常警告图标颜色。 |
| `progress` | `Color` | `MochiTheme.colorScheme.primary` | 顶栏底部加载进度条（高 `2.5.dp`）颜色。 |
| `divider` | `Color` | `MochiTheme.colorScheme.outlineVariant` | 顶栏底部分隔细线颜色。 |
| `bottomEdge` | `Color` | `Color.Transparent` | 底栏背后的滚动渐隐底色；透明表示不绘制渐隐遮罩。 |

`MochiBrowserDismissStyle` 枚举值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `Close` | `MochiBrowserDismissStyle` | 默认项 | 顶栏左侧渲染 `44.dp` 圆形关闭图标按钮（`×`）。 |
| `Done` | `MochiBrowserDismissStyle` | — | 顶栏左侧渲染「完成」胶囊文字按钮，对齐 `SFSafariViewController` 默认外观。 |

`MochiBrowserExternalPolicy` 枚举值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `Ask` | `MochiBrowserExternalPolicy` | 默认项 | 仅当导航由真实用户手势触发时弹出 `MochiDialog` 询问用户确认，确认后再唤起外部应用。 |
| `Allow` | `MochiBrowserExternalPolicy` | — | 经用户手势触发的合法外部应用深链直接调起系统 `Intent`，无需二次弹窗确认。 |
| `Block` | `MochiBrowserExternalPolicy` | — | 拦截所有非 HTTP(S) 外部协议与 `intent://` 外部应用拉起；当 `intent://` 携带 HTTP(S) `S.browser_fallback_url` 时，在当前面板内加载该回退网页。 |

`MochiBrowserSecurity` 枚举值：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `Https` | `MochiBrowserSecurity` | — | 通过受信任证书建立的加密 HTTPS 连接，地址栏显示安全锁标识。 |
| `Cleartext` | `MochiBrowserSecurity` | — | 未加密的明文 HTTP 连接，地址栏提示非加密状态。 |
| `Untrusted` | `MochiBrowserSecurity` | — | TLS 证书校验失败或存在安全风险（主框架证书错误默认拦截，不静默放行）。 |
| `Internal` | `MochiBrowserSecurity` | 默认初始态 | `openHtml` / `loadHtml` 内联文档、`about:blank` 或 `data:` 等非网络来源内容。 |

## 交互、安全与液态玻璃

### 三级返回优先级与嵌套下拉关闭

- **全屏视频优先**：网页内 `<video>` 请求全屏播放时，浏览器在面板浮层顶层挂载自定义全屏容器；此时按返回键首先退出视频全屏并恢复原网页滚动位置，不会回退网页或关闭面板。
- **网页历史与预测性返回衔接**：未处于全屏媒体且 `state.canGoBack == true` 时，返回键执行网页 `goBack()`；退回首个历史条目（`canGoBack == false`）后，返回手势自动交还外层 `MochiSheet`，执行跟手缩小至 `90%` 的预测性返回预览，松手关闭面板，滑回则复位。
- **嵌套滚动衔接**：`WebView` 触顶后继续单指向下拖拽时，触摸增量直接转交 `MochiSheet` 竖向位移；若网页内部处于横向轮播或双指缩放手势中，面板锁定竖向拖拽，防止浏览图表或放大图片时误关面板。

### 外部深链防护与弹窗路由

- **防重定向劫持**：广告脚本或 302 重定向链在无用户点击的情况下尝试拉起 `intent://` 或第三方应用 Scheme 时，浏览器检测到缺少有效用户交互手势会直接丢弃请求，即使 `externalPolicy` 设为 `Ask` 或 `Allow` 也不会弹出确认框或跳出应用。当 `intent://` 被 `MochiBrowserExternalPolicy.Block` 拦截、缺少用户手势或未匹配到外部应用，且携带 `S.browser_fallback_url`（限 `https` / `http`）时，自动在当前面板内加载回退网页。
- **新窗口页内打开**：遇到带用户手势的 `target="_blank"` 链接或 `window.open()` 调用时，浏览器在当前面板内承接目标 HTTP(S) 地址并压入同一历史栈，用户可直接后退回原页面。

### Vulkan 安全的液态玻璃栏

- Android 硬件加速 `WebView` 直接录入离屏 `RenderNode`（`mochiBackdropSource`）时会捕获 Chromium 的 `VkFunctorDrawable`，在部分 Vulkan 驱动机型上触发渲染线程崩溃。`MochiBrowserSheet` 与 `MochiBrowserView` 让真实 `WebView` 仅直接绘制在窗口画布上（并延伸至浮动底栏胶囊下方的透明系统导航栏背后），同时通过双缓冲软件 `Bitmap`（`isHardwareAccelerated == false`，不接触 `VkFunctorDrawable`）节流采集 `0.25×` 上下预留快照，滚动期间只在 GPU 侧平移快照纹理（单帧 CPU 捕获开销为 `0ms`）。顶栏滚动边缘模糊与栏按钮、底部浮动液态玻璃胶囊、「更多」下拉菜单与外部应用确认框都能实时折射网页内容，调用方无需包裹 `MochiMaterialsScope(MochiMaterials())` 或手动关闭全局液态玻璃。
