# 下拉刷新、空状态与加载进度

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/refresh.md)

告诉用户正在加载、加载到哪里，或者没有内容。

- 下拉刷新：页面骨架直接传 `onRefresh`，其他滚动内容用 `MochiPullToRefreshBox`。
- 没有内容：`MochiEmptyState`。
- 不知道要多久：`MochiActivityIndicator`，或不断变形的 [`M3LoadingIndicator`](m3-controls.md#m3loadingindicator)。
- 知道进度：`MochiProgressBar`、`MochiProgressRing`，或带波浪的 [`M3WavyProgressBar`](m3-controls.md#m3wavyprogressbar)。

## 下拉刷新

标题骨架直接传 `onRefresh` 就能使用。其他滚动内容用 `MochiPullToRefreshBox`，或自己组合下面这些部分。

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiRefreshIndicator
import ui.feice.mochi.basic.mochiRefreshHold
import ui.feice.mochi.basic.rememberMochiRefreshState
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect

val overscroll = rememberMochiOverscrollEffect()
val listState = rememberLazyListState()
val refresh = rememberMochiRefreshState(overscroll, listState) {
    reloadFeed() // suspend 函数，返回即结束刷新
}

Box {
    LazyColumn(
        modifier = Modifier.mochiRefreshHold(refresh),
        state = listState,
        overscrollEffect = overscroll,
    ) {
        items(articles, key = { it.id }) { article ->
            ArticleRow(article)
        }
    }
    MochiRefreshIndicator(
        state = refresh,
        modifier = Modifier.align(Alignment.TopCenter),
    )
}
```

### 手势与驻留动效

手指下拉时，转圈的 8 根胶囊辐条从 12 点钟方向按 `pullFraction()`（`0f..1f`）顺时针逐根显出，整体透明度在空隙高度 `8dp` 至 `28dp` 之间渐变。

- **触发**：下拉超过 `96.dp` 就会开始刷新，不需要等松手。快速滚到顶部不会触发。
- **刷新中**：松手后内容停在下方 `56.dp` 处，`onRefresh` 执行完后恢复原位。
- **防重复触发（`16dp`）**：越界位移回落至 `MochiRefreshDefaults.Rearm`（`16.dp`）以内后才会重新进入待命状态；若 `onRefresh` 结束时手指仍拉在下方，不会紧接着触发第二次刷新。

### 列表接入要点

- **刷新 `LazyColumn` 时传入 `listState`**：否则新增在开头的内容会留在屏幕上方，用户看不到。请在 `onRefresh` 返回前更新数据。用户已经往下滚动时，会保留当前位置。
- **可滚动高度**：Compose 1.7 起，内容未超出视口的滚动容器不会派发越界事件，因此手动接线的独立 `LazyColumn` 或 `Column` 需保证内容高度大于视口才能拉动刷新（Mochi 的大标题与紧凑标题骨架已内置 `1px` 短页补位，不满一屏时仍可回弹与下拉刷新）。
- **指示器的位置**：`MochiRefreshIndicator` 与滚动内容顶部对齐。`onRefresh` 传 `null` 可以关闭下拉刷新，`state.isRefreshing` 表示是否正在刷新。

### 参数与默认值

`rememberMochiRefreshState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `overscroll` | `MochiOverscrollEffect` | 必填 | 与目标滚动容器共享的越界回弹实例 |
| `listState` | `LazyListState?` | `null` | 懒加载列表状态；传入后在刷新结束且仍处顶部时钉住第 `0` 项 |
| `onRefresh` | `(suspend () -> Unit)?` | 必填 | 挂起刷新回调，函数返回即结束刷新；传 `null` 禁用触发 |

`MochiRefreshIndicator` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiRefreshState` | 必填 | 下拉刷新状态（暴露 `isRefreshing`、`pullFraction()`、`hold()` 与 `gap()`） |
| `modifier` | `Modifier` | `Modifier` | 修饰符，通常对齐容器 `Alignment.TopCenter` |
| `color` | `Color` | `MochiProgressDefaults.activityColor()` | 辐条颜色 |

`MochiRefreshState` 成员：

| 名称 | 值 | 说明 |
|---|---|---|
| `isRefreshing` | `val isRefreshing: Boolean` | `onRefresh` 当前是否正在执行 |
| `pullFraction()` | `fun pullFraction(): Float` | 相对 `MochiRefreshDefaults.Trigger` 的下拉比例（`0f..1f`） |
| `hold()` | `fun hold(): Float` | 刷新驻留与弹簧收回期间在布局顶边下方额外让出的高度（px） |
| `gap()` | `fun gap(): Float` | 转圈所在的实时空隙高度（px，即 `overscroll.offset.y.coerceAtLeast(0f) + hold()`） |

`Modifier.mochiRefreshHold` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiRefreshState` | 必填 | 下拉刷新状态，在布局摆放阶段按 `state.hold()` 动态下移滚动内容 |

`MochiRefreshDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `Trigger` | `96.dp` | 触发刷新的下拉距离阈值 |
| `Hold` | `56.dp` | 刷新进行中由 `Modifier.mochiRefreshHold` 让出的驻留高度 |
| `Rearm` | `16.dp` | 允许再次触发刷新前需回落到的最大越界距离 |
| `IndicatorSize` | `24.dp` | `MochiRefreshIndicator` 转圈直径 |

## 空状态

没有内容时显示的说明，适合空列表、搜索无结果和没有网络的情况。

```kotlin
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon

MochiEmptyState(
    title = "没有笔记",
    message = "新建的笔记会显示在这里。",
    icon = { MochiLucideIcon("file-text", size = 48.dp) },
    action = {
        MochiButton(onClick = { createNote() }, style = MochiButtonStyle.Tonal) {
            Text("新建笔记")
        }
    },
)
```

- **居中排版**：图标、主标题（`22sp` Bold、行高 `28sp`、`onSurface`）、说明文字（`subhead`、`onSurfaceVariant`）与可选操作按钮整体水平居中，外围留有横向 `32dp`、纵向 `24dp` 内边距。
- **图标着色与尺寸**：`icon` 置于 `MochiEmptyStateDefaults.IconSize`（`56.dp`）居中槽位内，默认通过 `LocalContentColor` 提供次要文字色 `onSurfaceVariant`。
- **入场过渡**：首次组合时通过 `MochiBlurVisibility` 模糊淡入。

### 参数与默认值

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 空状态主标题 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `message` | `String?` | `null` | 补充说明文字 |
| `icon` | `(@Composable () -> Unit)?` | `null` | 顶部图标插槽（容器尺寸 `MochiEmptyStateDefaults.IconSize`，即 `56.dp`） |
| `action` | `(@Composable () -> Unit)?` | `null` | 底部操作插槽，通常放置 `MochiButton` |

`MochiEmptyStateDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `IconSize` | `56.dp` | `icon` 插槽的居中容器尺寸 |

## 加载与进度指示

换成 Material 3 外观后，转圈图标、进度条和整圈的进度环会一起换，占位不变。带开口的圆环保持原样。见 [一次换成 Material 3 样式](m3-controls.md#一次换成-material-3-样式)。

### 转圈加载（MochiActivityIndicator）

不知道要等多久时使用的转圈图标。系统减弱动态效果时不转动，读屏会读出正在加载。

```kotlin
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.theme.MochiTheme

MochiActivityIndicator()
MochiActivityIndicator(size = 28.dp, color = MochiTheme.colorScheme.primary)
```

列表单行局部加载可直接向 `MochiListRow` 传 `loading = true`，见[列表](list.md)。

### 进度条与环形进度（MochiProgressBar、MochiProgressRing）

- **`MochiProgressBar`**：默认高 `6.dp`，铺满父容器宽度。
  - 传入 `progress`（`0f..1f`）时显示实际进度，变化时平滑过渡。
  - 总量未知时调用 `MochiProgressBar()`。圆头线段沿阅读方向扫过轨道，减弱动态效果时停在中间。无障碍服务读取到不确定进度。
- **`MochiProgressRing`**：圆头描边（`StrokeCap.Round`）环形进度指示器（默认直径 `28.dp`、线宽 `3.dp`）：
  - **确定进度**（传入 `0f..1f` 的 `Float`）：从顶部顺时针绘制进度弧并随数值弹簧过渡，中心 `content` 插槽可放置停止方块或百分比文本。
  - **不确定进度**（传入 `progress = null`）：`90°` 四分之一圆弧以 `900ms` 周期连续旋转，对应等待或连接阶段；系统开启减弱动态效果时停在顶部。
  - **开口圆弧**（`sweep < 360f`）：缺口朝下居中，轨道与进度均限制在 `sweep` 角度范围内。

两种进度组件的轨道颜色默认取进度色透明度的 `30%`（`MochiProgressDefaults.TrackAlpha`）。

```kotlin
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme

MochiProgressBar() // 等待文件大小
MochiProgressBar(progress = 0.68f)

MochiProgressRing(progress = null) // 不确定等待态
MochiProgressRing(progress = downloadProgress, size = 56.dp, strokeWidth = 6.dp) {
    Text("${(downloadProgress * 100).roundToInt()}%", style = MochiTheme.textStyles.footnote)
}
```

按钮里需要显示下载进度时，用[下载按钮](button.md)；显示电量、容量时用[仪表](badge.md)。

### 骨架占位（MochiSkeleton）

用真实内容的尺寸显示占位。`loading` 为 `true` 时隐藏 `content` 并显示占位块，变为 `false` 后平滑换成真实内容，布局不会跳动。

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSkeleton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiTheme

Row(verticalAlignment = Alignment.CenterVertically) {
    MochiSkeleton(loading = isLoading, shape = MochiCapsule) {
        Box(Modifier.size(40.dp).background(MochiTheme.colorScheme.primaryContainer, MochiCapsule))
    }
    Spacer(Modifier.width(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MochiSkeleton(loading = isLoading) {
            Text(user?.name ?: "示例用户名", style = MochiTheme.textStyles.body)
        }
        MochiSkeleton(loading = isLoading) {
            Text(user?.bio ?: "这是一段占位的个人简介文字", style = MochiTheme.textStyles.footnote)
        }
    }
}
```

- **动态文本宽度**：最终文本尚未返回时，向 `content` 传入一段长度相近的示例文本来撑出灰块宽高（加载期间该文本不显示）；圆形头像或单行胶囊占位可传 `shape = MochiCapsule`。
- **配合导航转场**：侧推新页面后延迟加载重数据时，可搭配 `rememberMochiNavSettled()`（`ui.feice.mochi.navigation`）在页面转场落定后再启动请求并切换 `loading`。

### 参数与默认值

`MochiActivityIndicator` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `size` | `Dp` | `20.dp` | 转圈整体宽高 |
| `color` | `Color` | `MochiProgressDefaults.activityColor()` | 辐条基准颜色（旋转时在基准透明度上乘 `0.3..1.0`，`reveal` 静态模式下乘 `0.55`） |
| `reveal` | `(() -> Float)?` | `null` | 非 `null` 时停止旋转，按返回值（`0f..1f`）从顶部顺时针静态显出对应根数的辐条 |

`MochiProgressBar` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `Float` | 仅确定进度重载必填 | 限制在 `0f..1f`，省略参数使用不确定进度重载 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `color` | `Color` | `MochiTheme.colorScheme.primary` | 进度填充颜色 |
| `trackColor` | `Color` | `color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha)` | 轨道背景色 |
| `height` | `Dp` | `MochiProgressDefaults.BarHeight` | 进度条高度 |

`MochiProgressRing` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `progress` | `Float?` | 必填 | `0f..1f` 为确定进度；`null` 为连续旋转的不确定进度 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `size` | `Dp` | `MochiProgressDefaults.RingSize` | 圆环外径 |
| `strokeWidth` | `Dp` | `MochiProgressDefaults.RingStrokeWidth` | 圆弧线宽 |
| `color` | `Color` | `MochiTheme.colorScheme.primary` | 进度圆弧颜色 |
| `trackColor` | `Color` | `color.copy(alpha = color.alpha * MochiProgressDefaults.TrackAlpha)` | 轨道圆弧颜色 |
| `sweep` | `Float` | `360f` | 圆弧总跨度角度；小于 `360f` 时缺口朝下居中 |
| `content` | `(@Composable () -> Unit)?` | `null` | 圆环中心内容插槽 |

`MochiSkeleton` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `loading` | `Boolean` | 必填 | 为 `true` 时显示扫光占位块；变为 `false` 时淡出占位块并淡入真实内容 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `shape` | `Shape` | `MochiRoundedRectangle(8.dp)` | 占位块的轮廓形状 |
| `color` | `Color` | `MochiDefaults.fill()` | 占位块底色 |
| `content` | `@Composable () -> Unit` | 必填 | 参与实际排版的真实内容或等长占位组件 |

`MochiProgressDefaults` 常量与函数：

| 名称 | 值 | 说明 |
|---|---|---|
| `TrackAlpha` | `0.3f` | 进度条与环形进度轨道相对进度色的默认透明度比例 |
| `BarHeight` | `6.dp` | 水平进度条高度 |
| `RingSize` | `28.dp` | 进度环外径 |
| `RingStrokeWidth` | `3.dp` | 进度环线宽 |
| `activityColor()` | 浅色 `Black 60%` / 深色 `White 80%` | `MochiActivityIndicator` 与 `MochiRefreshIndicator` 的默认辐条颜色 |
