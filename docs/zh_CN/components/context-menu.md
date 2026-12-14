# 上下文菜单

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/context-menu.md)

位于 `ui.feice.mochi.basic` 包。`MochiContextMenu` 为卡片、列表行、缩略图、桌面图标与聊天消息气泡提供完整的长按预览与分离式操作菜单（对应 iOS 26 `UIContextMenuInteraction`），与[下拉菜单 `MochiDropdown`](dropdown.md)共用同一套菜单引擎，并配套提供快捷表情回应条 `MochiReactionBar` 与实时网页预览卡片 `MochiWebPreviewCard`。

- **按压蓄力**：手指按下后，目标内容在系统长按判定时间内平滑缩小至 `0.95×`，提示继续按住将展开菜单；中途抬手、滑动超出触摸阈值或手势被取消时立即弹簧复位至 `1.0×`，正常轻点与外层列表滚动不受影响。
- **全屏实时背景毛玻璃**：展开期间默认（`blurBackdrop = true`）在 API 31+ 且图形档位为 `MochiGraphicsLevel.High` 或更高下直接复用窗口级背景图层（零额外场景录制），推进至 `22.dp` 高斯毛玻璃与柔和压暗；关闭开关、无背景源或低版本系统自动回退为 `MochiDefaults.scrim()` 压暗遮罩。
- **双模式预览舞台**：
  - **原位抬起与安全区避让（`preview == null`）**：适用于聊天气泡、列表行与桌面图标。空间充足时原位微幅浮起（`1.02×`）并投下双层浮动阴影；贴近屏幕顶/底导致附件或菜单越界时，沿纵向平滑推入安全区，确保 `[附件] -> 8.dp -> [预览卡片] -> 10.dp -> [操作菜单]` 零重叠排布，收起时 1:1 落回原位。
  - **富预览托盘容器形变（`preview != null`）**：适用于网页链接、会话多条消息速览与相册大图。容器轮廓由来源锚点（`cornerRadius`）平滑形变至目标预览托盘（`previewCornerRadius`），在连续曲率裁剪框内由原位内容交叉淡换至等比缩放的 `preview()`，并支持轻点已展开预览卡片触发 `onPreviewClick` 提交跳转（附带 `0.985×` 按压形变与确认触感）。
- **连贯滑选与驻留**：打开后手指不离开屏幕直接滑上菜单项松手即可选中，滑过每一项都会触发轻震；在面板外松手则保持菜单展开，点击外部区域或按系统返回键收起。

## 基本用法

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

val cardRadius = 20.dp

MochiContextMenu(
    items = persistentListOf(
        MochiItem(
            label = "拷贝",
            icon = { tint -> MochiLucideIcon("copy", tint = tint) },
        ),
        MochiItem(
            label = "删除",
            destructive = true,
            divider = true,
            icon = { tint -> MochiLucideIcon("trash", tint = tint) },
        ),
    ),
    onItemClick = { index -> /* 处理一级菜单点击 */ },
    shape = MochiRoundedRectangle(cardRadius),
    cornerRadius = cardRadius,
) {
    PhotoThumbnailCard()
}
```

> [!IMPORTANT]
> `content` 会在原位布局与浮层预览中各组合一次。请将可读写状态提升至 `MochiContextMenu` 外部，避免在 `content` 内部持有局部 `remember` 状态。

### 富预览容器形变与网页预览卡片（`MochiWebPreviewCard`）

传入 `preview` 与 `onPreviewClick` 可将紧凑链接或单行书签形变展开为 Safari / Messages 风格的实时网页预览卡片，并与[面板浏览器](browser-sheet.md)联动：

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiWebPreviewCard
import ui.feice.mochi.basic.rememberMochiBrowserState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

val browser = rememberMochiBrowserState()
val url = "https://github.com/feice11/mochi"

MochiContextMenu(
    items = persistentListOf(
        MochiItem(
            label = "打开链接",
            icon = { MochiLucideIcon("compass", tint = it) },
            onClick = { browser.open(url) },
        ),
        MochiItem(
            label = "拷贝链接",
            divider = true,
            icon = { MochiLucideIcon("copy", tint = it) },
            onClick = { copyToClipboard(url) },
        ),
    ),
    shape = MochiRoundedRectangle(18.dp),
    cornerRadius = 18.dp,
    previewCornerRadius = 24.dp,
    onPreviewClick = { browser.open(url) },
    preview = {
        MochiWebPreviewCard(
            url = url,
            title = "Mochi 开源仓库",
        )
    },
) {
    LinkBookmarkRow()
}

MochiBrowserSheet(browser)
```

### 聊天气泡快捷表情回应条（`MochiReactionBar`）

消息气泡可通过 `accessory` 插槽挂载 `MochiReactionBar`。位于 `MochiContextMenu` 内时，各项从 `0.38×` 随菜单空间弹簧长出，按内容显影进度依次出现，收回和折返共用同一进度；独立挂载在普通页面中时，各回应项从 `0.4×` 按 `16ms` 间隔以 `MochiMotionTokens.Bounce` 错峰弹出。回应条支持内容超宽横向滚动、按住横向滑选放大（悬停项放大 `+24%` 并上浮 `4.dp`，逐项触发刻度轻震），并在启用 `MochiTheme.materials.menuGlass`（`menu ?: bar`）时自动渲染为毛玻璃液态折射胶囊：

```kotlin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiReactionBar
import ui.feice.mochi.basic.MochiReactionItem
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.LocalContentColor

val reactions = persistentListOf(
    MochiReactionItem("heart", "爱心", selectedTint = Color(0xFFFF2D55)) { selected ->
        MochiLucideIcon(
            name = "heart",
            style = MochiIconStyle.Filled,
            tint = if (selected) Color(0xFFFF2D55) else LocalContentColor.current,
            size = 20.dp,
        )
    },
    MochiReactionItem("up", "赞同", selectedTint = Color(0xFF007AFF)) { selected ->
        MochiLucideIcon(
            name = "thumbs-up",
            style = MochiIconStyle.Filled,
            tint = if (selected) Color(0xFF007AFF) else LocalContentColor.current,
            size = 20.dp,
        )
    },
)

MochiContextMenu(
    items = persistentListOf(
        MochiItem(label = "回复", onClick = ::reply),
        MochiItem(label = "拷贝", onClick = ::copyMessage),
        MochiItem(label = "删除", destructive = true, divider = true, onClick = ::deleteMessage),
    ),
    accessory = { close ->
        MochiReactionBar(
            items = reactions,
            selectedIndex = currentReactionIndex,
            onSelect = { index ->
                updateReaction(index)
                close()
            },
        )
    },
) {
    MessageBubble()
}
```

## 参数

### `MochiContextMenu`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `List<MochiItem>` | 必填 | 菜单项列表（建议使用 `persistentListOf(...)`）；与[下拉菜单 `MochiDropdown`](dropdown.md)共用 `MochiItem`，列表为空时不拦截长按手势 |
| `onItemClick` | `(Int) -> Unit` | `{}` | 一级菜单项选中回调，在该项自身的 `MochiItem.onClick` 之后执行；每项都自带 `onClick` 时可省略 |
| `modifier` | `Modifier` | `Modifier` | 作用于包裹容器的修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用长按触发与无障碍长按动作；菜单展开期间变为 `false` 时自动收起菜单 |
| `shape` | `Shape` | `MochiTheme.shapes.extraLarge` | 来源内容在原位与浮层中的外形轮廓 |
| `cornerRadius` | `Dp` | `28.dp` | 来源卡片圆角半径，用于计算投影及富预览形变起点圆角，应与 `shape` 一致 |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | 菜单面板、滑动高亮、按压发光、危险项与阴影配色 |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | 控制选项排版（`itemLayout`）、触觉档位（`hapticProfile`）与选中收起延迟（`dismissDelayMillis`）；水平对齐按卡片在窗口内的左右半区自动决定 |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | G2 连续曲率平滑度与面板外橡皮筋拉出上限 |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | 控制菜单项错开显影（`stagger`）；液态玻璃模式下默认解析为 `MochiMotions.Ios27Menu` |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.MenuWidth` | 菜单面板宽度（独立于卡片宽度；液态玻璃模式下默认宽度切换为 `250.dp`） |
| `blurBackdrop` | `Boolean` | `true` | 是否在展开期间对窗口底层页面施加 `22.dp` 实时毛玻璃模糊（API 31+ 且图形档位为 `MochiGraphicsLevel.High` 或更高生效） |
| `previewCornerRadius` | `Dp` | `24.dp` | 传入 `preview` 时展开态富预览托盘的目标圆角半径 |
| `onPreviewClick` | `(() -> Unit)?` | `null` | 轻点已展开预览卡片时的提交回调（触发确认触感、收起菜单并执行回调） |
| `preview` | `(@Composable () -> Unit)?` | `null` | 可选的展开态富预览视图（如 `MochiWebPreviewCard`、会话消息速览或宽幅大图） |
| `accessory` | `(@Composable (close: () -> Unit) -> Unit)?` | `null` | 卡片顶部附件插槽（如 `MochiReactionBar`）；调用 `close()` 关闭整个上下文菜单 |
| `content` | `@Composable () -> Unit` | 必填 | 被包裹的目标内容（原位与浮层各组合一次） |

### `MochiReactionBar`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiReactionItem>` | 必填 | 回应条展示的回应项列表 |
| `onSelect` | `(Int) -> Unit` | 必填 | 点击或按住滑选松手时触发的下标回调 |
| `modifier` | `Modifier` | `Modifier` | 外部修饰符（默认条高 `46.dp`，单项热区 `38.dp`，间距 `4.dp`，左右内边距 `6.dp`） |
| `selectedIndex` | `Int` | `-1` | 当前已选中的回应项下标；`-1` 表示无选中项 |
| `onMoreClick` | `(() -> Unit)?` | `null` | 可选的尾部圆形「`+`」更多表情按钮回调；为 `null` 时不显示 |
| `colors` | `MochiReactionBarColors` | `MochiReactionBarDefaults.colors()` | 纯色胶囊底色、细描边、浮动阴影与默认选中态配色 |

### `MochiReactionItem`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | `String` | 必填 | 稳定唯一标识，用作回应项组合键 |
| `contentDescription` | `String` | 必填 | 无障碍读屏播报描述 |
| `selectedTint` | `Color` | `Color.Unspecified` | 选中态图标与半透明圆底强调色；为 `Color.Unspecified` 时采用 `MochiReactionBarColors` 默认选中色 |
| `icon` | `@Composable (selected: Boolean) -> Unit` | 必填 | 图标内容插槽，参数指示当前项是否处于选中态（内部已注入 `LocalContentColor`） |

### `MochiReactionBarDefaults` 与 `MochiReactionBarColors`

`MochiReactionBarDefaults` 尺寸常量与配色工厂：

| 名称 | 值 | 说明 |
|---|---|---|
| `BarHeight` | `46.dp` | 回应条胶囊整体高度 |
| `ItemSize` | `38.dp` | 单个回应项与尾部「`+`」圆钮的圆形热区直径 |
| `ItemSpacing` | `4.dp` | 相邻回应项水平间距 |
| `HorizontalPadding` | `6.dp` | 胶囊左右内边距 |
| `colors(...)` | `MochiReactionBarColors` | 构建适配当前主题深浅色的回应条配色 |

`MochiReactionBarColors`（`MochiReactionBarDefaults.colors(...)`）：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `container` | 浅色 `Color.White` / 深色 `surfaceContainerHigh` | 未启用菜单玻璃时的纯色胶囊底色 |
| `content` | `MochiTheme.colorScheme.onSurface` | 纯色模式下未选中回应图标颜色（启用玻璃时切换为 `MochiGlassContent.label`） |
| `selectedContainer` | 浅色 `primary.copy(alpha = 0.14f)` / 深色 `0.24f` | `selectedTint` 未指定时的选中态圆形高亮底色 |
| `selectedContent` | `MochiTheme.colorScheme.primary` | `selectedTint` 未指定时的选中态图标颜色 |
| `moreContainer` | 浅色 `onSurface.copy(alpha = 0.07f)` / 深色 `0.14f` | 纯色模式下尾部可选「`+`」圆钮底色 |
| `moreContent` | `MochiTheme.colorScheme.onSurfaceVariant` | 纯色模式下尾部「`+`」圆钮图标着色 |
| `border` | 浅色 `Color.Black.copy(alpha = 0.06f)` / 深色 `Color.White.copy(alpha = 0.12f)` | 纯色模式下的 `0.5.dp` 细描边颜色 |
| `shadow` | `MochiTheme.colorScheme.shadow` | 纯色模式下的双层浮动胶囊投影基色 |

### `MochiWebPreviewCard`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `url` | `String` | 必填 | 目标网页地址，顶栏自动解析并展示主域名与连接安全图标 |
| `modifier` | `Modifier` | `Modifier` | 外部修饰符 |
| `title` | `String?` | `null` | 可选的预设页面标题；为空时自动采用网页加载解析出的 `<title>` |
| `html` | `String?` | `null` | 可选的内联 HTML 字符串；非空时通过 `loadDataWithBaseURL` 零延迟渲染 |
| `baseUrl` | `String?` | `null` | 内联 `html` 的基准地址；为空时使用 `url` |
| `width` | `Dp` | `MochiWebPreviewDefaults.Width`（`348.dp`） | 预览卡片宽度 |
| `viewportHeight` | `Dp` | `MochiWebPreviewDefaults.ViewportHeight`（`400.dp`） | 实时网页内容视口高度 |
| `colors` | `MochiWebPreviewColors` | `MochiWebPreviewDefaults.colors()` | 顶栏、域名、分隔细线、加载进度条与视口底色配置 |
| `leadingIcon` | `(@Composable () -> Unit)?` | `null` | 可选的顶栏行首图标插槽；为空时按协议自动显示加密锁、警告或地球符号 |

### `MochiWebPreviewDefaults` 与 `MochiWebPreviewColors`

`MochiWebPreviewDefaults` 尺寸常量与配色工厂：

| 名称 | 值 | 说明 |
|---|---|---|
| `Width` | `348.dp` | 预览卡片默认宽度 |
| `ViewportHeight` | `400.dp` | 下方实时 `WebView` 视口默认高度 |
| `CornerRadius` | `24.dp` | 预览卡片默认 G2 连续曲率圆角半径 |
| `HeaderHeight` | `42.dp` | 顶部紧凑 Safari 风格地址栏高度 |
| `ProgressHeight` | `2.dp` | 顶栏底部加载进度条高度 |
| `colors(...)` | `MochiWebPreviewColors` | 从当前主题构建网页预览卡片配色 |

`MochiWebPreviewColors`（`MochiWebPreviewDefaults.colors(...)`）：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `container` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerLow` | 网页 `WebView` 视口区域的不透明底色 |
| `header` | 浅色 `surfaceContainerLow` / 深色 `surfaceContainer` | 顶部紧凑地址栏底色 |
| `domain` | `MochiTheme.colorScheme.onSurface` | 顶栏主域名文字颜色 |
| `subtitle` | `MochiTheme.colorScheme.onSurfaceVariant` | 顶栏网页标题文字颜色 |
| `securityIcon` | `MochiTheme.colorScheme.onSurfaceVariant` | HTTPS 加密锁与通用地球图标着色 |
| `warningIcon` | `MochiTheme.colorScheme.error` | 明文 HTTP 连接警告图标着色 |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)` | 顶栏底部 `0.5.dp` 分隔细线颜色 |
| `progress` | `MochiTheme.colorScheme.primary` | 顶栏加载进度条颜色 |

## 子菜单、自定义面板与共享引擎

- **多级子菜单（`MochiItem.submenu`）与二级面板（`MochiItem.panel`）**：选中带 `submenu` 或 `panel` 的菜单项不会关闭菜单，而是在父菜单上方以水滴托盘动画展开独立叠加卡片，父菜单同步缩小 `6%` 并压暗 `5%`；点击顶部返回行、外部区域或按返回键逐级收起。
- **分离式水滴种子与液态玻璃**：无论原位抬起还是富预览托盘形变，菜单面板的水滴种子（`detachSeed`，最大 `36.dp`）始终锚定在预览卡片朝向菜单一侧的边缘，展开时自预览托盘边缘自然生长，收起时原路缩回；主题启用 `MochiTheme.materials.menuGlass`（`menu ?: bar`）时，菜单面板与 `MochiReactionBar` 同步采用液态玻璃实时折射并共享同一份窗口背景图层。
- **`WebView` 渲染隔离与生命周期**：`MochiWebPreviewCard` 内部自动包裹 `MochiMaterialsScope(MochiMaterials())` 隔离玻璃采样，视口容器拦截触摸事件使轻点手势透传给外层 `onPreviewClick`，并在浮层卸载时停止加载、清空页面并销毁内核实例。
