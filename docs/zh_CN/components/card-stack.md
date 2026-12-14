# 堆叠卡片

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/card-stack.md)

位于 `ui.feice.mochi.basic` 包。仿 iOS 26 锁屏与通知中心的通知式堆叠卡片（`MochiCardStack`）：折叠态完整显示首张顶卡并在底部露出最多两层等比缩小的后层叠边；轻点堆叠后顶部平滑浮现分组标题与紧凑「收起」胶囊按钮，所有卡片沿纵向按统一间距排开。遵循正文材质规范，卡片固定采用 `MochiDefaults.groupedContainer()` 实色分组表面、`26.dp` G2 连续曲率圆角（`MochiRoundedRectangle`）与柔和阴影（`MochiTheme.shadows.raised`），不随浮层材质切换为液态玻璃。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiCardStack
import ui.feice.mochi.basic.Text

val notifications = remember {
    mutableStateListOf("设计评审改至 15:30", "包裹已投递至南门快递柜", "夜间增量备份已完成")
}
var expanded by rememberSaveable { mutableStateOf(false) }

MochiCardStack(
    items = notifications.toImmutableList(),
    expanded = expanded,
    onExpandedChange = { expanded = it },
    title = "通知中心",
    onCardClick = { item -> openNotification(item) },
    onDismiss = { item -> notifications.remove(item) },
    onDismissAll = {
        notifications.clear()
        expanded = false
    },
) { item ->
    Text(item)
}
```

## 参数与默认值

### `MochiCardStack`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<T>` | 必填 | 卡片数据列表，索引 `0` 为最顶层卡片；列表为空时占位高度为 `0`。 |
| `expanded` | `Boolean` | 必填 | 当前是否处于竖向展开态（`false` 为折叠堆叠态，`true` 为展开列表态）。 |
| `onExpandedChange` | `(Boolean) -> Unit` | 必填 | 点击折叠堆叠请求展开（`true`）或点击默认「收起」胶囊请求折回（`false`）时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 作用于堆叠外层容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否启用点击展开/收起、单卡点击与横向滑动移除手势。 |
| `key` | `((item: T) -> Any)?` | `null` | 每项数据的稳定唯一键提取函数，用于追踪顶部新卡进场与单卡滑删补位；为 `null` 时使用数据项自身作为键。 |
| `title` | `String?` | `null` | 展开态默认顶部分组标题文本；为 `null` 时仅在右侧显示「收起」胶囊按钮。 |
| `collapseLabel` | `String` | `"收起"` | 展开态默认右侧收起胶囊按钮的文字。 |
| `onCardClick` | `((item: T) -> Unit)?` | `null` | 展开态下轻点单张卡片时的回调。 |
| `onDismiss` | `((item: T) -> Unit)?` | `null` | 展开态横滑移除单张卡片时的回调；折叠态横滑且未提供 `onDismissAll` 时回退对顶层卡片触发该回调。 |
| `onDismissAll` | `(() -> Unit)?` | `null` | 折叠态整组横向滑出清除时的回调；未提供时回退对顶卡调用 `onDismiss`。 |
| `colors` | `MochiCardStackColors` | `MochiCardStackDefaults.colors()` | 卡片表面、后层叠边、分组标题与收起按钮配色。 |
| `cornerRadius` | `Dp` | `MochiCardStackDefaults.CornerRadius` | 卡片表面的 G2 连续曲率圆角半径。 |
| `maxVisibleBackCards` | `Int` | `MochiCardStackDefaults.MaxVisibleBackCards` | 折叠态顶卡后方最多露出的后层卡片数量。 |
| `peekOffset` | `Dp` | `MochiCardStackDefaults.PeekOffset` | 折叠态每层可见后卡自上一层底边向下露出的叠边高度。 |
| `cardSpacing` | `Dp` | `MochiCardStackDefaults.CardSpacing` | 展开态相邻两张卡片之间的垂直间距。 |
| `headerSpacing` | `Dp` | `MochiCardStackDefaults.HeaderSpacing` | 展开态顶部分组标题行与首张卡片之间的垂直间距。 |
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 横滑越过移除阈值与确认清除时的触觉反馈策略。 |
| `header` | `(@Composable (onCollapse: () -> Unit) -> Unit)?` | `null` | 可选的展开态顶部自定义头部插槽，参数传入收起回调 `onCollapse`；为 `null` 时使用内置标题与紧凑「收起」胶囊按钮。 |
| `content` | `@Composable (item: T) -> Unit` | 必填 | 单张卡片的内容插槽，自动通过 `LocalContentColor` 下发 `colors.contentColor`。 |

### `MochiCardStackDefaults` 与 `MochiCardStackColors`

几何与交互常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxVisibleBackCards` | `2` | 折叠态顶卡后方最多露出的后层卡片数（共 3 层可见，更深层隐藏于末层位置且不透明度为 `0`）。 |
| `ScaleStep` | `0.05f` | 折叠态每往后一层卡片的等比缩小步长（近似 iOS 26 比例：`1.0f`、`0.95f`、`0.90f`）。 |
| `BackAlphaStep` | `0f` | 折叠态每往后一层可见卡片的不透明度递减步长（默认 `0f`：可见后层保持满不透明度，仅通过 `backContainerColor` 区分前后层深，避免静止态常驻离屏缓冲）。 |
| `PeekOffset` | `9.dp` | 折叠态每层可见后卡在上一层底边下方露出的叠边高度（近似 iOS 26 通知堆叠的 `8–10dp` 露边）。 |
| `CardSpacing` | `10.dp` | 展开态下相邻两张卡片之间的垂直间距。 |
| `HeaderSpacing` | `10.dp` | 展开态下顶部分组标题行与首张卡片之间的垂直间距。 |
| `CornerRadius` | `26.dp` | 卡片默认 G2 连续圆角半径（与分组列表卡片 `MochiListDefaults.SectionCorner` 一致）。 |
| `CollapseButtonHeight` | `32.dp` | 展开态默认「收起」胶囊按钮的视觉高度（触摸热区自动外扩至不少于 `44.dp`）。 |
| `CollapseButtonPadding` | `PaddingValues(horizontal = 14.dp, vertical = 4.dp)` | 展开态默认「收起」胶囊按钮的内容内边距。 |
| `DismissThresholdFraction` | `0.36f` | 横向拖动触发移除的位移占卡片宽度比例阈值。 |
| `DismissVelocityThreshold` | `480.dp` | 横向快甩触发移除的每秒位移速度阈值。 |
| `PressScale` | `0.97f` | 按压卡片时的轻微下沉缩放比例。 |
| `PressFollow` | `3.dp` | 按压卡片时的跟手形变最大偏移。 |

`MochiCardStackDefaults.colors(...)` 参数（返回不可变类 `MochiCardStackColors`，支持 `copy(...)`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `containerColor` | `Color` | `MochiDefaults.groupedContainer()` | 顶层卡片及展开态各卡片的实色表面底色（位于 `MochiSheet` 内时自动跟随 `LocalMochiElevated` 抬升一档）。 |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 卡片内容的默认前景色。 |
| `backContainerColor` | `Color` | 在 `containerColor` 上叠加柔和暗化（浅色 `8%` 黑、深色 `34%` 黑） | 折叠态最深可见后层卡片的表面底色，保持当前主题表面色相并拉开前后层边界。 |
| `headerTitleColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 展开态顶部分组标题文字颜色。 |
| `collapseContainerColor` | `Color` | `MochiDefaults.fill()` | 展开态右侧紧凑「收起」胶囊按钮的背景色。 |
| `collapseContentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 展开态右侧紧凑「收起」胶囊按钮的前景色。 |
| `glowColor` | `Color` | 浅色 `28%` 白 / 深色 `18%` 白 | 按压卡片时的指尖柔光颜色。 |

## 几何、动效与手势

### 折叠叠边与不等高测量

- **实测总高与防穿模**：所有卡片在相同水平宽度约束下独立测量真实高度，缩放仅作用于图层而不引发重排换行。折叠态以底边中心（`TransformOrigin(0.5f, 1f)`）为缩放锚点，总占位高度严格等于「顶卡实测高度 + 可见后层露边之和」。当后方卡片高于顶卡时，折叠态自动沿顶卡上沿平滑收敛其可见上边界（保持完整 G2 圆角与投影），防止高卡片从顶卡上方穿出；后层内部图文在折叠态自动隐去，避免末行笔划在 `9.dp` 叠边缝隙中露出碎边。
- **单时钟连续开合**：展开采用 `MochiMotionTokens.Present` 弹簧，收起采用临界阻尼 `MochiMotionTokens.Settle`。顶部分组标题行、每张卡片的纵坐标、缩放比例、不透明度以及外层容器布局高度均由同一进度连续插值，无需也不应在外层额外叠加 `animateContentSize` 或 `mochiAnimateHeight`。开合途中再次点击时直接从当前位置与速度无缝反向。

### 横滑清除、新卡进场与无障碍

- **单条与整组横滑**：水平拖动越过 `touchSlop` 后 1:1 跟手平移（纵向滚动优先放行给外层列表）；越过 `36%` 宽度阈值瞬间触发一次轻触觉反馈（`rememberMochiHaptics`）。展开态松手超过距离或速度阈值后，单张卡片承接手速滑出并同步收起占位高度，下方卡片平滑补位后回调 `onDismiss`；折叠态松手超过阈值后整组滑出并回调 `onDismissAll`（未传 `onDismissAll` 时对顶卡调用 `onDismiss`）。未提供移除回调时横向拉动受橡皮筋阻尼约束并在松手后回弹。
- **顶部新卡进场与按压反馈**：组件挂载后向列表顶部插入新键值项时，新卡片自动从 `92%` 缩放、`-12.dp` 上移与透明态平滑落位，同时连续推深后层卡片（开启系统或局部「减弱动态效果」时直接到位）。交互卡片内置 `mochiPressDeform` 与 `mochiPressGlow`，柔和阴影独立于卡片半透明裁剪层绘制，淡入淡出期间外扩投影不会被裁出直角硬边。折叠态下后层被遮挡卡片自动清除无障碍语义（`clearAndSetSemantics`），顶层堆叠与展开态单卡均注册无障碍点击与移除自定义操作。
