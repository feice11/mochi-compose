# MochiSheet

位于 `ui.feice.mochi.basic` 包。iOS 风格的底部面板组件，支持 `Medium`（半屏悬浮）与 `Large`（全屏展开）两档停靠高度。当主题启用面板玻璃（`MochiTheme.materials.sheetGlass`）时，半屏档位渲染液态玻璃，拉向全屏时平滑过渡为不透明表面。

- **`Medium`（半屏悬浮）**：顶边停在窗口高度一半处，左、右、底三边距窗口边缘留出 `8.dp` 悬浮边距，采用单层连续圆角（G2）轮廓。
- **`Large`（全屏展开）**：顶边停在状态栏或顶部显示挖孔下方 `12.dp`，左、右与底边贴合窗口边缘铺满到底部。挂有 `Modifier.mochiSheetBackdrop(state)` 的下层根页面同步露出纯黑背景，并以顶边中心为原点缩小至 `0.93×`、下移状态栏高度，在面板顶边上方露出一截圆角页边。
- **拖动与吸附**：整块面板支持竖向跟手拖动。向上超过最高停靠档位时受橡皮筋阻尼约束（最大拉伸 `48.dp`）；松手时按速度投影吸附至最近档位（在 `Medium` 与 `Large` 之间换档时触发轻触觉反馈），快速向下甩动则将末速度直接交给收起动画关闭面板。
- **点击遮罩与返回关闭**：点击面板外部压暗遮罩（`MochiDefaults.scrim()`）立即触发收起；从开始收起的那一刻起，触摸事件直接穿透至下层页面，无需等待收起动画结束。收起或预测性返回途中再次调用 `state.show()` 会从当前位置与缩放比例平滑反向展开。接入内部导航器后，系统返回优先弹出面板内子页，停稳于根页时返回才关闭面板。

## 基本用法

### `MochiSheetHeader` 与 `MochiSheetContent`

常规面板将 `MochiSheetHeader` 与 `MochiSheetContent` 依次放入 `MochiSheet` 中：

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

val sheet = rememberMochiSheetState() // 默认支持 Medium + Large
var autoJoin by remember { mutableStateOf(true) }

Box(Modifier.mochiSheetBackdrop(sheet)) {
    MochiButton(onClick = { sheet.show() }) {
        Text("打开面板")
    }
}

MochiSheet(
    state = sheet,
    onDismiss = { /* 收起动画结束并卸载浮层后回调 */ },
) {
    MochiSheetHeader(
        title = "加入网络",
        navigationIcon = {
            MochiBarIconButton(onClick = { sheet.hide() }) {
                MochiLucideIcon("x", contentDescription = "关闭")
            }
        },
        actions = {
            MochiBarIconButton(
                onClick = {
                    save()
                    sheet.hide()
                },
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
            ) {
                MochiLucideIcon("check", contentDescription = "确认")
            }
        },
    )
    MochiSheetContent {
        MochiListSection {
            MochiListRow("自动加入", trailing = { MochiSwitch(autoJoin, { autoJoin = it }) })
        }
    }
}
```

- **嵌套滚动联动**：`MochiSheetContent` 内置竖向滚动，无需在外层或内层再套滚动容器。内容超出一屏时，向上推会先把面板拉至最高档位再滚动正文；正文滚回顶部后继续向下拖则直接拖动面板，松手按速度投影吸附或关闭。
- **直接排布与分组卡片按需选择**：`MochiSheetContent` 并不局限于包裹 `MochiListSection`；对于配对连接、单项授权、快捷确认或状态焦点面板，可直接在 `MochiSheetContent` 内居中编排图标、标题、简短说明与主按钮，靠间距自然呼吸。当面板内确有多项设置或选项需要装入分组卡片时，面板内部已自动提供 `LocalMochiElevated = true`，直接使用默认的 `MochiListDefaults.colors()`（浅色模式为白底，深色模式为浮起层级的分组容器色，与面板底色始终拉开一档层次），无需手动覆盖为 `surfaceContainerHigh`，也不在卡片内再套子卡片。
- **仅全屏档位**：传入 `rememberMochiSheetState(detents = listOf(MochiSheetDetent.Large))`。

### 悬浮固定头部（`MochiSheetScaffold`）

当正文较长且需要从固定头部下方滚过时，使用 `MochiSheetScaffold`：

```kotlin
MochiSheet(sheet) {
    MochiSheetScaffold(
        header = {
            MochiSheetHeader(
                title = "颜色",
                navigationIcon = {
                    MochiBarIconButton(onClick = { sheet.hide() }) {
                        MochiLucideIcon("x", contentDescription = "关闭")
                    }
                },
            )
        },
    ) {
        MochiListSection { /* 选项分组 */ }
        MochiListSection { /* 更多分组 */ }
    }
}
```

- 停留在滚动顶部时，间距与同心对齐效果与「`MochiSheetHeader` + `MochiSheetContent`」一致。
- 正文滚入头部下方后，头部区域启用与页面顶栏相同的滚动边缘效果（`mochiScrollEdgeBlur` + `mochiScrollEdgeFade`）：默认毛玻璃样式下均匀模糊滚入的内容，叠加半透明实色面板底色（浅色 `surfaceContainer`、深色 `surfaceContainerLow`，液态玻璃面板同样叠加该底色），并在头部按钮下沿往下 `8.dp` 处截断并绘制淡细线。
- 正文左、右、下边距默认采用与头部相同的动态同心内缩；传入 `contentPadding` 时采用其左、右、下边距。内置竖向滚动同样与面板手势嵌套联动，不要额外嵌套滚动容器。

## 参数

### `MochiSheet`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSheetState` | 必填 | 面板状态控制器，由 `rememberMochiSheetState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内面板容器本身的修饰符。 |
| `onDismiss` | `() -> Unit` | `{}` | 收起动画完成并卸载面板浮层后调用。 |
| `color` | `Color` | `MochiDefaults.sheetBackground()` | 面板底色（浮起层级的分组底色，对应 iOS elevated `systemGroupedBackground`）。 |
| `grabber` | `Boolean` | `true` | 是否在面板顶边下方 `6.dp` 居中绘制 `36.dp × 5.dp` 的拖动指示条（不占布局高度）。 |
| `hideNavigationBar` | `Boolean` | `true` | 支持 `Medium` 档位时，在非全屏状态下是否自动隐藏系统导航栏图标与手势条；不影响窗口导航栏透明背景策略。 |
| `navigator` | `MochiNavigator?` | `null` | 与面板内部 `MochiNavHost` 共享的导航器实例；有子页或子页退出转场未结束时优先处理内部返回。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 面板内容（通常为 `MochiSheetHeader` + `MochiSheetContent`、`MochiSheetScaffold` 或 `MochiNavHost`）。 |

### `MochiSheetDetent`、`rememberMochiSheetState`、`MochiSheetState` 与背景修饰符

`MochiSheetDetent` 枚举值：

| 名称 | 值 | 说明 |
|---|---|---|
| `Medium` | 半屏悬浮 | 顶边停在窗口高度 `50%` 处，左、右、底三边距窗口边缘留出 `8.dp` 悬浮边距，顶部圆角上限为 `48.dp`。 |
| `Large` | 全屏展开 | 顶边停在状态栏或顶部显示挖孔下方 `12.dp`，左、右与底边贴合窗口边缘铺满，`mochiSheetBackdrop` 同步将下层页面缩小退后。 |

`rememberMochiSheetState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `detents` | `List<MochiSheetDetent>` | `listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large)` | 允许停靠的高度档位列表（传入空列表时回退为 `listOf(MochiSheetDetent.Large)`）。 |
| `initial` | `MochiSheetDetent` | `detents.first()` | 面板打开时吸附的目标初始档位。 |

`MochiSheetState` 成员与配套修饰符：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `isVisible` | `Boolean` | 当前是否处于请求显示状态（调用 `hide()` 开始收起时即变为 `false`）。 |
| `show()` | `fun show()` | 请求展开面板；若正处于收起或返回动画途中则原地平滑反向展开。 |
| `hide()` | `fun hide()` | 请求收起面板。 |
| `Modifier.mochiSheetBackdrop(state)` | `(MochiSheetState) -> Modifier` | 挂在下层根页面上，随面板向 `Large` 展开而执行卡片堆叠缩放、下移与圆角插值。 |

### `MochiSheetHeader`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 相对整个面板居中的单行标题（`MochiTheme.textStyles.navTitle`，超长省略）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于头部布局容器的修饰符。 |
| `navigationIcon` | `(@Composable () -> Unit)?` | `null` | 左侧 `44.dp` 顶栏控件插槽（内部自动关闭按钮玻璃外阴影）。 |
| `actions` | `(@Composable () -> Unit)?` | `null` | 右侧 `44.dp` 顶栏操作插槽（内部自动关闭按钮玻璃外阴影）。 |

### `MochiSheetContent`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 作用于可滚动内容列的修饰符。 |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | 子项垂直排列方式与间距。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 面板正文内容，自动应用与头部按钮对齐的四边恒定同心内缩，换档拖动期间不触发重排。 |

### `MochiSheetScaffold`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `header` | `@Composable () -> Unit` | 必填 | 固定悬浮在顶部的头部内容（通常为 `MochiSheetHeader`）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于脚手架外层容器的修饰符。 |
| `scrollState` | `ScrollState` | `rememberScrollState()` | 正文竖向滚动状态。 |
| `contentPadding` | `PaddingValues?` | `null` | 正文左、右、下边距覆盖值；为 `null` 时使用动态同心内缩。 |
| `verticalArrangement` | `Arrangement.Vertical` | `Arrangement.spacedBy(16.dp)` | 子项垂直排列方式与间距。 |
| `content` | `@Composable ColumnScope.() -> Unit` | 必填 | 从头部下方滚过的正文内容。 |

## 面板内多页导航

为面板创建独立的 `MochiNavigator`，同时传给 `MochiSheet` 与内部 `MochiNavHost`：

```kotlin
val nav = rememberMochiNavigator("network")

MochiSheet(sheet, navigator = nav) {
    MochiNavHost(
        navigator = nav,
        // corners 保持默认 null，自动继承面板当前转场圆角
        spec = MochiNavDefaults.spec(pushBackdrop = MochiDefaults.sheetBackground()),
    ) { route ->
        Column(Modifier.fillMaxSize()) {
            when (route) {
                "network" -> {
                    MochiSheetHeader(
                        title = "加入网络",
                        navigationIcon = {
                            MochiBarIconButton(
                                onClick = { sheet.hide() },
                                navId = "sheet.leading",
                                contentKey = "close",
                            ) { MochiLucideIcon("x", contentDescription = "关闭") }
                        },
                        actions = {
                            MochiBarButton(
                                text = "下一步",
                                onClick = { nav.push("advanced") },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* 根页内容 */ }
                }
                "advanced" -> {
                    MochiSheetHeader(
                        title = "高级设置",
                        navigationIcon = {
                            MochiBackButton(onClick = { nav.pop() })
                        },
                        actions = {
                            MochiBarButton(
                                text = "完成",
                                onClick = { nav.pop() },
                                navId = "sheet.trailing",
                            )
                        },
                    )
                    MochiSheetContent { /* 子页内容 */ }
                }
            }
        }
    }
}
```

- **返回顺序与共享顶栏**：独立导航器同时绑定到 `MochiSheet` 与 `MochiNavHost` 后，返回键与预测性返回优先弹出内部子页；即使最后一个子页仍处于退出动画途中（`navigator.isTransitioning`），连续返回手势也会被拦截，只有在根页停稳后按返回才会关闭面板。配置了稳定 `navId` 与 `contentKey` 的顶栏控件（`MochiBackButton` 自动参与）在侧推期间留在头部原位平滑变形与交叉替换。
- **继承转场圆角**：保持内部 `MochiNavHost` 的 `corners = null`（不要传入 `MochiScreenCorners.None`，否则会显式关闭转场圆角裁切）。圆角回调在绘制阶段惰性读取，拖动面板时不会触发逐帧重组：
  - 半屏悬浮及竖向拖动途中，侧推页面裁切全部四角，底部两角严格落在面板当前可见底边上。
  - 全屏停稳开启补底后（包括向上橡皮筋过拉及弹簧回程），侧推仅保留顶部两角圆角，底部两角保持直角（`0px`），避免在底部导航区切出缺口。
  - 无转场静止时，圆角裁切完全由面板外层表面承担，不叠加静态裁切层。
- **无下层压暗与图层高度分离**：面板内侧推子页时，下层页不叠加压暗遮罩，滑入的前景页也不带边缘投影，仅保留连续圆角轮廓。导航转场图层跟随面板包含底部导航区在内的当前可见高度伸缩，各页容器直达窗口物理底边（仅扣减键盘重叠高度），而底部导航栏安全区内边距下沉到 `MochiSheetContent` 与 `MochiSheetScaffold` 的滚动内容末尾，使列表在滚动中可通透滑过手势条并在触底时停在安全区上方；不要在内部 `MochiNavHost` 外侧额外追加底部安全区内边距。

## 同心几何、系统栏与键盘

### 圆角公式与底部补齐

- **悬浮边距与顶部圆角**：`Medium` 档位左、右、底三边悬浮内缩 `8.dp`（随展开进度 `largeness` 线性收拢为 `0.dp`，与 iOS 26 `_UISheetPresentationMetrics` 的 `mediumSheetInset` 一致）。顶部左右圆角半径为：
  `min(48.dp, max(physicalRadius, 32.dp) - floatingGap)`
  其中 `48.dp` 是根据 `58.dp` 物理圆角参考机型（`58.dp - 10.dp`）确定的固定上限；物理圆角较小的机型直接保留原值而不额外扣减 `10.dp`，系统未上报物理圆角时回退至 `32.dp`。
- **底部圆角与全屏补底**：悬浮与向下收起途中，底部圆角按 `max(physicalRadius, 32.dp) - floatingGap` 与屏幕物理圆角保持同心。当展开至 `Large` 的动画停稳（或手势从已停稳的 `Large` 档位起拖）时开启底部补齐，底部两角变为直角，并在向上过拉及弹簧回程期间持续保持直达窗口底边的单层表面；一旦向下拖动离开 `Large`、开始关闭或进入预测性返回，立即撤回补底。面板表面全程不叠加系统高度阴影（`shadowElevation = 0f`）。
- **下层背景页几何（`mochiSheetBackdrop`）**：完整保留下层页面内容而不裁掉下半屏。刚开始从 `Medium` 往上拉时，轮廓与屏幕物理圆弧一致；展开过程中圆角半径与连续曲率贝塞尔控制点随 `largeness` 同步连续插值，到达 `Large` 时四角收敛至面板顶部对应侧的连续圆角半径（并除以 `0.93×` 抵消图层缩放），退回 `Medium` 时复位缩放与裁切。
- **固定正文测量与首帧稳帧**：面板外壳恒定按窗口全宽测量（`8.dp` 左右外缝由硬件 `graphicsLayer` 裁切），正文固定按最高停靠档位的高度测量，竖向拖动仅改变外层表面视口高度，全程不触发内部文字与卡片重测重排。首次打开时等待浮层完成首帧组合、排版与绘制回稳（`awaitFrameSettle`）后再启动弹出弹簧，消除新建浮层首帧掉帧。

### 头部与正文同心内缩

- `MochiSheetHeader` 将两侧 `44.dp`（`MochiButtonDefaults.BarItemSize`）控件放置在距上、左、右边缘各 `max(12.dp, sheetTopRadius - 22.dp)` 的位置，使圆形按钮与面板顶部圆角严格同心，并在 `Medium` 与 `Large` 拖动换档期间仅在摆放阶段更新按钮坐标而不重新测量；按钮与居中标题共用水平中心线，头部自身不附带下边距。拖动指示条独立绘制在顶边下方 `6.dp` 处，不参与头部排版。
- `MochiSheetContent` 将上下内缩锁定为全屏高度下的恒定同心内缩 `max(12.dp, fullSheetTopRadius - 22.dp)`，并在包含 `Medium` 档位时将左右水平内缩锁定为 `max(fullInset, 20.dp)`（即 `12.dp + 8.dp` 悬浮边距），使正文宽度、测量与摆放坐标在 `Medium <-> Large` 拖动全程保持恒定、零文本重排，同时与头部按钮外沿对齐。

### 系统导航栏与预测性返回

- **窗口透明导航栏**：只要窗口中存在挂载的 `MochiSheet`，所在 `DialogWindowProvider` 或 Activity 窗口的系统导航栏背景与分隔线（Android 9+）即设为透明，并在 Android 10+ 关闭系统强制导航栏对比度遮罩（`isNavigationBarContrastEnforced = false`），使全屏面板底色与可滚动内容直达导航图标背后而不留实色底条。该规则独立于 `hideNavigationBar`（设为 `false` 同样保持透明）；多个面板共存时按引用计数共享设置，最后一个面板卸载时恢复窗口原始配置。
- **黑底退后态浅色状态栏图标**：当面板越过 `Medium` 向上展开（`largeness > 0.002f`）并在 `Modifier.mochiSheetBackdrop` 后方露出纯黑底色时，自动强制系统状态栏切换为浅色（白色）图标以保证黑色背景上的可读性，退回 `Medium` 或关闭面板时恢复主题默认状态栏图标深浅。
- **悬浮自动隐藏导航栏**：`hideNavigationBar = true` 时，包含 `Medium` 档位的面板在停稳于 `Large` 以下时自动隐藏系统导航栏（手势小白条），从屏幕底边上滑仍可临时呼出；到达 `Large` 或关闭时恢复显示，仅支持 `Large` 的面板则全程保留显示。`MochiSheetContent` 与 `MochiSheetScaffold` 在可滚动内容内部预留 `WindowInsets.navigationBarsIgnoringVisibility`（外层容器在横屏下同时避让左右 `displayCutout`），内容滚动时通透穿过导航区，导航栏显隐切换也不会引起跳动。
- **预测性返回**：在根页从屏幕左边缘执行系统返回手势时，面板以可见底边中心为原点跟手缩小（最大缩至 `90%`），松手提交关闭，滑回则按弹簧恢复原尺寸；从屏幕右边缘（`BackEventCompat.EDGE_RIGHT`）发起返回手势时跳过实时缩小预览，松手提交后直接执行关闭动画。

### 键盘联动

面板内输入框唤起软键盘时，面板按逐帧读取的 `WindowInsets.ime` 分两段平滑让位：

1. **整体抬升**：面板尚未到达 `Large` 顶边时，整块面板随键盘逐帧向上平移（最高抬至 `largeTop`），仅改变摆放偏移而不修改 `state.top`、停靠档位换算或背景页缩放。
2. **正文视口缩减**：抬至 `largeTop` 后仍被键盘遮挡的高度从直达窗口底边的 `MochiSheet` 与内部 `MochiNavHost` 页面容器底部同步扣减，同时 `MochiSheetContent` 与 `MochiSheetScaffold` 内部的导航栏底部留白随键盘升起等量收拢至 `0`（避免双重叠加），使聚焦输入框与键盘同步起步滚至键盘上方，而面板外层表面依旧铺至窗口底边。

键盘开启状态下关闭面板时，面板先主动清除焦点（`clearFocus(force = true)`），让软键盘与面板同步向下收起。

## 液态玻璃

当主题配置了面板玻璃（`MochiTheme.materials.sheetGlass`，回退顺序为 `sheet ?: bar`）时，面板背景按 iOS 26 UIKit `SheetLayoutInfo` 渲染：

- **半屏玻璃与全屏不透明过渡**：在 `Large` 以下档位，面板使用标准液态玻璃（`_UIViewGlass` `"sheet"`）取样浮层下方未压暗的窗口画面（`LocalGlassSources.current.overlay`），压暗遮罩仅绘制在面板外侧，避免取样压暗画面经过玻璃提亮矩阵后发灰；面板玻璃固定跟随当前主题明暗（`adaptive = false`），不随背景亮度翻转。拉向 `Large` 的过程中，不透明面板底色 `color` 的不透明度按 `(largeness * 1.85f).coerceIn(0f, 1f)` 计算，在 `largeness ≈ 0.54` 处即完全不透明（`1f`），后半程全屏拉升直接跳过整屏面积的玻璃着色器开销。
- **透明页面底色自适应**：在 `MochiSheet { ... }` 内部读取 `MochiDefaults.sheetBackground()` 与 `MochiDefaults.groupedBackground()` 会自动返回 `Color.Transparent`，`MochiDefaults.groupedContainer()` 则返回半透明卡片色（浅色 `55%`、深色 `45%` 不透明度）以透出底下的面板玻璃，业务页面无需按玻璃开关编写条件分支。必须在 `MochiSheet` 的内容作用域内调用上述函数，在面板外部调用返回的是常规不透明颜色。
- **玻璃面板内的侧推过渡**：半屏玻璃状态下面板内页面背景透明，侧推新页时下层页面随遮盖进度按 `1 - cover * (1 - opaque)` 淡出，避免上下两页半透明内容叠印；当 `opaque` 达到 `1f`（`largeness >= 0.54`）后与常规不透明面板一致。

---

## 毛玻璃底部面板（MochiBlurSheet）

当需要在页面层级内部直接叠放基于 `LazyColumn` 的双档位（`Half = 0.54f`、`Expanded = 0.92f`）毛玻璃抽屉，而非创建独立窗口级模态浮层时，使用 `MochiBlurSheet`：

- **选用 `MochiSheet`**：适用于需要窗口级 `InWindowOverlay` 隔离、屏幕物理圆角同心悬浮、`mochiSheetBackdrop` 根页面退后缩放、两段式软键盘让位或面板内 `MochiNavHost` 多页导航的模态流程。
- **选用 `MochiBlurSheet`**：适用于在页面 `Box` 内与 `Modifier.mochiBackdropSource(backdrop)` 同级叠放的内嵌抽屉（如播放队列、筛选抽屉或属性列表）。在 Android 12+（API 31+）下，后方全屏背景毛玻璃遮罩（`maxBackdropBlur = 20.dp`）的不透明度随面板高度分段插值（收起至 `Half` 对应 `0f..0.48f`，`Half` 至 `Expanded` 对应 `0.48f..1f`），固定头部的渐进边缘模糊（`maxHeaderBlur = 24.dp`）与 `30.dp` 平滑渐隐尾带则同时响应 `LazyColumn` 滚动深度（前 `56.dp` 滚动行程）与面板展开比例。Android 12 以下或未提供有效背景来源时，背景遮罩自动回退为 `colors.fallbackScrimColor`。
- **嵌套滚动与分级返回**：向上推动时先将面板推高至 `Expanded` 再滚动 `LazyColumn`，列表滚回首项顶部后继续下拉则直接拖动面板（切换档位时触发 `MochiSoundCue.Snap`）。按系统返回键时，处于 `Expanded` 先退回 `Half`，处于 `Half` 再收起隐藏。面板内部自动提供 `LocalMochiElevated = true`。

### 基本用法

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBlurSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBlurSheetState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

val backdrop = rememberMochiBackdrop()
val blurSheetState = rememberMochiBlurSheetState()
val listState = rememberLazyListState()

Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        MochiButton(onClick = { blurSheetState.showHalf() }) {
            Text("打开播放队列")
        }
    }

    MochiBlurSheet(
        state = blurSheetState,
        listState = listState,
        backdrop = backdrop,
        header = { _, _ ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("接下来播放", style = MochiTheme.textStyles.navTitle)
                    Text(
                        "共 24 首",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MochiButton(
                    onClick = { blurSheetState.hide() },
                    style = MochiButtonStyle.Tonal,
                    minHeight = 36.dp,
                ) {
                    Text("关闭")
                }
            }
        },
    ) {
        items(24, key = { it }) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(MochiRoundedRectangle(18.dp))
                    .background(MochiTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("曲目 ${index + 1}", style = MochiTheme.textStyles.body)
            }
        }
    }
}
```

### 状态、参数与默认值

`MochiBlurSheetDetent` 枚举值：

| 名称 | 值 | 说明 |
|---|---|---|
| `Hidden` | `0f` | 收起隐藏，落定动画结束后从组合中卸载。 |
| `Half` | `0.54f` | 半屏停靠档位（`MochiBlurSheetDefaults.HalfFraction`）。 |
| `Expanded` | `0.92f` | 全屏展开停靠档位（`MochiBlurSheetDefaults.ExpandedFraction`）。 |

`rememberMochiBlurSheetState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `initialDetent` | `MochiBlurSheetDetent` | `MochiBlurSheetDetent.Hidden` | 创建状态时的初始停靠档位。 |

`MochiBlurSheetState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `targetDetent` | `MochiBlurSheetDetent` | 当前目标停靠档位（`Hidden`、`Half` 或 `Expanded`）。 |
| `isVisible` | `Boolean` | 当 `targetDetent != MochiBlurSheetDetent.Hidden` 时返回 `true`。 |
| `moveTo(detent)` | `fun moveTo(detent: MochiBlurSheetDetent)` | 切换并动画过渡至指定 `detent`。 |
| `showHalf()` | `fun showHalf()` | `moveTo(MochiBlurSheetDetent.Half)` 的快捷方法。 |
| `expand()` | `fun expand()` | `moveTo(MochiBlurSheetDetent.Expanded)` 的快捷方法。 |
| `hide()` | `fun hide()` | `moveTo(MochiBlurSheetDetent.Hidden)` 的快捷方法。 |

`MochiBlurSheet` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiBlurSheetState` | 必填 | 毛玻璃面板状态控制器，由 `rememberMochiBlurSheetState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于全尺寸宿主容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否响应点击背景收起、头部与嵌套滚动拖拽及系统返回键。 |
| `listState` | `LazyListState` | `rememberLazyListState()` | 内部 `LazyColumn` 的滚动状态。 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Android 12+ 下在面板后方模糊采样的同级页面背景来源。 |
| `maxHeaderBlur` | `Dp` | `MochiBlurSheetDefaults.MaxHeaderBlurSigma` | 列表滚入固定头部下方时的头部最大渐进高斯模糊 sigma。 |
| `maxBackdropBlur` | `Dp` | `MochiBlurSheetDefaults.MaxBackdropBlurRadius` | Android 12+ 下后方页面背景毛玻璃的高斯模糊半径。 |
| `colors` | `MochiBlurSheetColors` | `MochiBlurSheetDefaults.colors()` | 面板表面、头部衬底、拖拽横条及背景遮罩配色。 |
| `heightFractionOverride` | `(() -> Float)?` | `null` | 可选的外部高度比例覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `header` | `(@Composable (expandFraction: Float, scrollFraction: Float) -> Unit)?` | `null` | 固定在顶部 `36.dp × 4.dp` 拖拽横条下方的头部插槽，传入量化后的 `expandFraction`（`Half` 至 `Expanded` 对应 `0f..1f`）与 `scrollFraction`（前 `56.dp` 列表滚动对应 `0f..1f`）。 |
| `content` | `LazyListScope.() -> Unit` | 必填 | 内部 `LazyColumn` 的列表内容构建块。 |

`MochiBlurSheetDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxHeaderBlurSigma` | `24.dp` | 面板头部渐进边缘模糊的最大高斯 sigma。 |
| `MaxBackdropBlurRadius` | `20.dp` | 后方页面背景毛玻璃的高斯模糊半径。 |
| `TopCornerRadius` | `28.dp` | 面板顶部左右 G2 连续圆角半径（底部两角为 `0.dp`）。 |
| `HalfFraction` | `0.54f` | `MochiBlurSheetDetent.Half` 对应的容器高度比例。 |
| `ExpandedFraction` | `0.92f` | `MochiBlurSheetDetent.Expanded` 对应的容器高度比例。 |

`MochiBlurSheetDefaults.colors(...)` 参数（返回 `@Immutable data class MochiBlurSheetColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `sheetContainerColor` | `Color` | `MochiDefaults.sheetBackground()` | 面板表面底色令牌。 |
| `headerTintColor` | `Color` | 深色 `sheetBackground` `90%` / 浅色 `lerp(sheetBackground, Color.White, 0.72f)` `90%` 不透明度 | 随 `scrollFraction` 渐显并向下延伸 `30.dp` 平滑渐隐尾带的半透明头部衬底色。 |
| `handleColor` | `Color` | `onSurfaceVariant`（`36%` 不透明度） | 顶部居中 `36.dp × 4.dp` 胶囊拖拽横条颜色。 |
| `frostedScrimColor` | `Color` | 深色 `scrim` `48%` / 浅色 `Color.White` `28%` 不透明度 | Android 12+ 背景毛玻璃生效时的背景遮罩色。 |
| `fallbackScrimColor` | `Color` | 深色 `scrim` `68%` / 浅色 `scrim` `44%` 不透明度 | Android 12 以下或无有效背景来源时的背景压暗遮罩色。 |
