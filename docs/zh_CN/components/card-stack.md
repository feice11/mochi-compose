# 通知堆叠卡片与景深卡片堆叠

位于 `ui.feice.mochi.basic` 包，提供两类卡片堆叠容器：

- **通知堆叠卡片（`MochiCardStack`）**：仿 iOS 26 锁屏与通知中心的通知式堆叠卡片。折叠态完整显示首张顶卡并在底部露出最多两层等比缩小的后层叠边；轻点堆叠后顶部浮现分组标题与紧凑「收起」胶囊按钮，所有卡片沿纵向按统一间距排开。
- **光学景深卡片堆叠（`MochiDepthStack`）**：循环切换卡片组，最前层顶卡保持清晰锐利，后层卡片向上露边并逐层缩小、叠加空气透视雾化与 Android 12+ 高斯模糊，支持左右拖动、快甩或轻点连续前推切换。

遵循正文材质规范，两类组件均固定采用 `MochiDefaults.groupedContainer()` 实色分组表面、G2 连续曲率圆角（`MochiRoundedRectangle`）与柔和阴影（`MochiTheme.shadows.raised`），不随浮层材质切换为液态玻璃。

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
| `hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.Inherit` | 横滑越过移除阈值与确认清除时的触觉反馈策略。 |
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

---

## 光学景深卡片堆叠（MochiDepthStack）

`MochiDepthStack` 将 `ImmutableList<T>` 按 `activeIndex` 组织为带光学景深的循环卡片堆叠：

- **逐层景深衰减**：最前层顶卡（`isTop = true`）保持 `1.0f` 原尺寸清晰渲染；后方各可见层（总层数由 `visibleCount` 控制，内部截断在 `1..5`）以 `TransformOrigin(0.5f, 0f)` 为锚点逐层按 `scaleStep`（每层 `0.065f`，下限 `0.72f`）等比缩小、向上露出 `verticalOffset`（每层 `18.dp`）叠边，并按层深线性叠加 `colors.depthFogColor` 雾化遮罩（无硬件模糊时自动增强 `1.45×`）与 Android 12+ 连续高斯模糊（每层递增 `blurStep = 4.dp`）。每张卡片均采用 `28.dp` G2 连续圆角、`0.5.dp` `mochiBorder` 细描边与 `MochiTheme.shadows.raised` 投影。
- **横向拖甩与轻点前推切换**：水平拖动时 1:1 跟手平移顶卡（附带最大 `±5.2°` 倾角，纵向滑动自动放行给外层列表），并实时连续前推插值后方所有卡片的模糊半径、缩放比例与上移露边量。水平位移跨越堆叠宽度的 `34%` 时触发 `MochiFeedback.threshold(armed)`。松手超过 `34%` 宽度、水平甩动速度达到 `820.dp/s`（`MochiDepthStackDefaults.FlingVelocityThreshold`），或未拖动直接轻点（触发 `MochiSoundCue.Selection`）时，`activeIndex` 前进至 `(activeIndex + 1) % items.size`：原顶卡带渐进模糊滑出淡出，后方卡片从松手瞬间的实时深度平滑补位归零，无深度阶跃跳变。开启 `LocalMochiReduceMotion` 时直接切换不播放飞出动画。同时提供「下一张卡片」无障碍点击与「上一张卡片」自定义无障碍操作。

### 基本用法

```kotlin
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDepthStack
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

val cards = persistentListOf(
    "秋日枫林" to "魁北克",
    "清晨山谷" to "华盛顿州",
    "傍晚沙丘" to "纳米比亚",
)
var activeIndex by rememberSaveable { mutableIntStateOf(0) }

MochiDepthStack(
    items = cards,
    activeIndex = activeIndex,
    onActiveIndexChange = { activeIndex = it },
    key = { it.first },
) { (title, location), _ ->
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 20.dp),
    ) {
        Text(title, style = MochiTheme.textStyles.body)
        Text(
            location,
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
        )
    }
}
```

### 参数与默认值

`MochiDepthStack` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<T>` | 必填 | 卡片数据列表；为空时渲染空 `Spacer`。 |
| `activeIndex` | `Int` | 必填 | 当前位于最前方的清晰顶卡索引（内部对 `items.size` 取模循环）。 |
| `onActiveIndexChange` | `(Int) -> Unit` | 必填 | 切换顶层卡片时的目标循环索引回调。 |
| `modifier` | `Modifier` | `Modifier` | 作用于堆叠外层布局的修饰符。 |
| `enabled` | `Boolean` | `true` | 当 `items.size > 1` 时是否启用横向拖动/快甩、轻点切换及无障碍操作。 |
| `key` | `((item: T) -> Any)?` | `null` | 数据项的稳定唯一键提取函数；为 `null` 时使用列表索引作为键。 |
| `visibleCount` | `Int` | `MochiDepthStackDefaults.VisibleCount` | 包含顶卡在内的最大同时可见卡片层数（内部限制在 `1..5`）。 |
| `blurStep` | `Dp` | `MochiDepthStackDefaults.BlurStep` | Android 12+ 下每往后一层递增的高斯模糊半径。 |
| `scaleStep` | `Float` | `MochiDepthStackDefaults.ScaleStep` | 每往后一层的等比缩小步长。 |
| `verticalOffset` | `Dp` | `MochiDepthStackDefaults.VerticalOffset` | 每往后一层在顶卡上方露出的叠边间距。 |
| `cornerRadius` | `Dp` | `MochiDepthStackDefaults.CornerRadius` | 卡片表面的 G2 连续曲率圆角半径。 |
| `colors` | `MochiDepthStackColors` | `MochiDepthStackDefaults.colors()` | 卡片表面、前景色、景深雾化色与描边配色。 |
| `dragProgressOverride` | `(() -> Float)?` | `null` | 可选的外部归一化横向拖拽进度覆盖回调（`-1f..1f`），用于确定性帧采样测试。 |
| `content` | `@Composable (item: T, isTop: Boolean) -> Unit` | 必填 | 单张卡片内容插槽，传入数据项与 `isTop`（最前层顶卡为 `true`），并通过 `LocalContentColor` 下发 `colors.contentColor`。 |

`MochiDepthStackDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `VisibleCount` | `3` | 包含清晰顶卡在内的默认同时可见卡片层数。 |
| `BlurStep` | `4.dp` | Android 12+ 下每往后一层的高斯模糊半径增量。 |
| `ScaleStep` | `0.065f` | 每往后一层的等比缩小步长。 |
| `VerticalOffset` | `18.dp` | 每往后一层向上露出的叠边间距。 |
| `CornerRadius` | `28.dp` | 卡片默认 G2 连续圆角半径。 |
| `FlingVelocityThreshold` | `820.dp` | 横向快甩触发切换下一张卡片的每秒速度阈值。 |

`MochiDepthStackDefaults.colors(...)` 参数（返回 `@Immutable data class MochiDepthStackColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `containerColor` | `Color` | `MochiDefaults.groupedContainer()` | 卡片不透明表面底色。 |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 通过 `LocalContentColor` 下发的卡片默认前景色。 |
| `depthFogColor` | `Color` | 深色 `Color.Black` `28%` / 浅色 `surfaceContainerHighest` `34%` 不透明度 | 后层卡片随层深比例叠加的空气透视雾化色。 |
| `borderColor` | `Color` | 深色 `Color.White` `14%` / 浅色 `outlineVariant` `38%` 不透明度 | `0.5.dp` G2 连续圆角卡片边缘细描边颜色。 |
