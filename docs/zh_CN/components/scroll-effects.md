# 滚动指示器、滚动过渡与弹性头图

滚动指示器、视口边缘滚动过渡与顶部弹性头图位于 `ui.feice.mochi.effect.scroll` 包。滚动指示器默认根据当前浅色或深色 `MochiTheme.colorScheme.onSurface` 自动适配对比度，不使用液态玻璃材质；三个组件的逐帧位置、缩放与进度均在布局放置、图形图层或绘制阶段读取，滚动期间零重组。开启系统「减弱动态效果」或通过 `LocalMochiReduceMotion` 停用动态时，越界压缩、边缘缩放位移与头图拉伸视差自动关闭，基础滚动与顶栏显隐照常工作。

## 滚动指示器

`Modifier.mochiScrollIndicator` 参照 UIKit `UIScrollView` 滚动条指标实现，支持任意 `ScrollableState`（并提供 `ScrollState`、`LazyListState`、`LazyGridState`、`LazyStaggeredGridState` 与 `PagerState` 便捷重载），以及无状态几何计算函数 `calculateMochiScrollIndicator` 和纯绘制修饰符 `Modifier.drawMochiScrollIndicator`。将其挂在静止视口修饰符上（对于 `verticalScroll` / `horizontalScroll` 置于滚动修饰符之前，切勿挂在随内容平移的子层上）：

```kotlin
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.mochiScrollIndicator

val listState = rememberLazyListState()
val overscroll = rememberMochiOverscrollEffect()

LazyColumn(
    modifier = Modifier.mochiScrollIndicator(
        state = listState,
        insets = PaddingValues(top = 56.dp, bottom = 24.dp),
        overscroll = overscroll,
    ),
    state = listState,
    overscrollEffect = overscroll,
) {
    items(items) { item ->
        RowContent(item)
    }
}
```

### 绘制与交互机制

- **G2 胶囊与自动显隐**：指示器默认采用 `MochiCapsule` G2 连续曲率胶囊绘制（静止粗细 `3.dp`，距视口贴靠边与轨道首尾各留 `3.dp`；竖向位于阅读方向末端，横向位于底部）。可见比例 `viewport / content > 0.99` 时不显示；开始滚动或发生越界时立即显现（`fadeInMillis = 0`），停止滚动保持 `1000ms` 后在 `250ms` 内淡出，淡出途中再次滚动会从当前不透明度平滑反转。完全淡出后不再读取滚动度量，静止列表零重绘开销。
- **橡皮筋越界压短与拖拽联动**：传入与滚动容器共享的 `overscroll`（或通用重载的 `overscrollEffect`）后，越界拉动会将胶囊贴靠在拉伸端，并随真实越界像素将长度压短至不低于 `MochiScrollIndicatorDefaults.MinimumOverscrollLength`（`7.dp`）。长按拖拽滑块越过两端时，指针像素直接送入 `overscrollEffect.applyToScroll` 拉出同款橡皮筋拉伸，并在松手后自动触发弹簧回弹。
- **仅占滑块热区的长按变粗与增量拖拽（`draggable = true`）**：仅在可见滑块及其外扩 `dragHitSlop`（`12.dp`）范围内于 `PointerEventPass.Initial` 预留按下事件，空白轨道永不拦截列表点击；未满 `250ms` 即移动手指时平滑交还列表自身滚动。按满阈值后触发一次长按触感反馈，滑块在 `200ms` 内展宽至 `8.dp`，随后按 `pointerDelta * content / track` 增量映射滚动距离——即使未测量行修正了预估总长，静止手指下的内容也绝不跳动。松手后滑块在 `300ms` 内收回原粗细。
- **行高累加精确度量（`AccumulatedLayoutMetrics`）**：`LazyListState` 与 `LazyGridState` 将滚过的每一行（列表每项、网格同行最大主轴尺寸）缓存为有序前缀和，已滚过区间完全精确；跳页或快速惯性跳过的未测量区间仅局部插入估算间隙，检测到条目总数、间距或键值变化（筛选 / 重排）时自动重置。

### 参数与默认值

通用重载 `Modifier.mochiScrollIndicator` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `ScrollableState` | 必填 | 目标滚动容器状态（自动识别 `LazyListState`、`LazyGridState`、`LazyStaggeredGridState`、`PagerState` 与 `ScrollState`） |
| `orientation` | `Orientation` | `Orientation.Vertical` | 滚动轴向（各具体状态便捷重载自动从布局或 `vertical` 参数解析） |
| `spec` | `MochiScrollIndicatorSpec` | `MochiScrollIndicatorSpec.Default` | 几何尺寸、边距、显隐时序与拖拽配置 |
| `reverseScrolling` | `Boolean?` | `null` | 是否反向滚动；为 `null` 时自动读取懒加载状态的 `reverseLayout` |
| `overscroll` | `(() -> Float)?` | `null` | 自定义越界平移像素回调；为 `null` 且 `overscrollEffect` 为 `MochiOverscrollEffect` 时自动读取其主轴 `offset` |
| `overscrollEffect` | `OverscrollEffect?` | `null` | 容器共用的越界回弹实例，使滑块拖过两端时同步拉出越界并在松手后回弹 |
| `onDraggingChanged` | `(Boolean) -> Unit` | `{}` | 长按滑块直接拖拽状态变化回调 |

便捷重载（`ScrollState` / `LazyListState` / `LazyGridState` / `LazyStaggeredGridState` / `PagerState`）参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | 对应状态类型 | 必填 | 目标滚动容器的状态实例 |
| `vertical` | `Boolean` | `true` | 仅 `ScrollState` 重载提供：`true` 为竖向，`false` 为横向 |
| `insets` | `PaddingValues` | `PaddingValues()` | 在默认 `3.dp` 边距基础上附加的轨道内缩边距，用于避开浮动顶栏、底栏与安全区 |
| `overscroll` | `MochiOverscrollEffect?` | `null` | 与滚动容器共享的越界回弹实例 |
| `interactive` | `Boolean` | `true` | 是否允许长按滑块直接拖拽定位 |
| `color` | `Color` | `Color.Unspecified` | 指示器颜色；为 `Color.Unspecified` 时取 `MochiTheme.colorScheme.onSurface` 乘以 `Alpha` |

`MochiScrollIndicatorSpec` 与 `MochiScrollIndicatorDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `Shape` | `MochiCapsule` | 默认 G2 连续胶囊轮廓，展宽过程中始终保持半圆端头 |
| `Thickness` | `3.dp` | 常规滚动时的指示器粗细 |
| `ExpandedThickness` | `8.dp` | 长按抓住直接操控时的指示器粗细 |
| `StartPadding` / `EndPadding` | `3.dp` | 轨道首尾两端默认留白 |
| `EdgePadding`（`EdgeInset`） | `3.dp` | 指示器距视口贴靠边缘的默认间距 |
| `Insets` | `PaddingValues(3.dp)` | 四边等距内缩快捷值（传入 `spec.insets` 时整体替代 `StartPadding` / `EndPadding` / `EdgePadding`） |
| `DragHitSlop` | `12.dp` | 围绕可见滑块外扩的长按拖拽命中半径 |
| `MinimumLength`（`MinLength`） | `36.dp` | 常规滚动时的最短胶囊长度 |
| `MinimumOverscrollLength`（`CompressedMinLength`） | `7.dp` | 橡皮筋越界压短时的最短胶囊长度 |
| `Alpha` | `0.35f` | 默认颜色相对 `onSurface` 的不透明度 |
| `FadeInMillis` | `0` | 开始滚动时的淡入时长（毫秒，`0` 为立即显示） |
| `AutoHideMillis`（`HideDelayMillis`） | `1000L` | 停止滚动后保持可见的静置时长（毫秒） |
| `FadeOutMillis` | `250` | 静置结束后的淡出时长（毫秒） |
| `LongPressMillis` | `250L` | 触发滑块直接拖拽所需的按住静止时长（毫秒） |
| `ExpandMillis` / `RetractMillis` | `200` / `300` | 抓住与松开滑块时的粗细过渡时长（毫秒） |

## 滚动过渡

`Modifier.mochiScrollTransition` 参照 SwiftUI `scrollTransition` 设计：在懒加载列表项每次放置时计算其相对于视口可见范围的越界相位 `phase`，并在同一帧更新硬件图形图层属性。将该修饰符挂在 `LazyColumn`、`LazyRow`、`LazyGrid` 或 `Pager` 子项的**最外层**组件上（不支持不会逐帧重新放置子项的普通 `Column + verticalScroll`）：

```kotlin
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.scroll.MochiScrollTransitions
import ui.feice.mochi.effect.scroll.mochiScrollTransition

LazyRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
    items(cards, key = { it.id }) { card ->
        PostcardView(
            card = card,
            modifier = Modifier.mochiScrollTransition(
                orientation = Orientation.Horizontal,
                insets = PaddingValues(horizontal = 16.dp),
                transition = MochiScrollTransitions.carousel(),
            ),
        )
    }
}
```

### 相位定义与内置预设

传入 `transition` 的 `phase` 取值范围为 `-1f..1f`：

- `0f`：整项完全位于去除 `insets` 后的可见视口内，保持默认恒等状态；
- `-1f..0f`：正在越过开头侧边缘（竖向为顶边，横向为阅读方向起始边，RTL 下自动翻转），绝对值表示超出边界占自身主轴尺寸的比例；
- `0f..1f`：正在越过末尾侧边缘，数值表示超出末尾边界的比例。

`MochiScrollTransitions` 提供三种预设转换函数：

- **`edgeFade(minScale, minAlpha)`**：越过首尾边缘时以中心为原点等比缩小并淡出，适用于竖向或横向列表。
- **`carousel(minScale, minAlpha)`**：越过左右边缘时以靠近视口内侧的边为缩放中心轻微缩小并降低不透明度，使两侧卡片向视口内侧自然收拢。
- **`parallax(maxOffset, minScale, minAlpha, orientation)`**：越过边缘时沿滚动轴向视口内侧滞留微移，同时伴随轻度缩放与淡出。

### 参数与默认值

`Modifier.mochiScrollTransition` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `orientation` | `Orientation` | `Orientation.Vertical` | 宿主懒加载容器的滚动方向 |
| `insets` | `PaddingValues` | `PaddingValues()` | 可见视口范围的内缩边距（如浮动顶栏高度或轮播水平内边距），越过内缩边才开始变换 |
| `transition` | `GraphicsLayerScope.(phase: Float) -> Unit` | 必填 | 根据当前相位配置缩放、透明度、位移或旋转的图层回调 |

`MochiScrollTransitions` 预设参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `edgeFade: minScale` | `Float` | `0.92f` | 完全越出可见边缘时的缩放比例 |
| `edgeFade: minAlpha` | `Float` | `0f` | 完全越出可见边缘时的不透明度 |
| `carousel: minScale` | `Float` | `0.9f` | 完全越出两侧边缘时的缩放比例 |
| `carousel: minAlpha` | `Float` | `0.6f` | 完全越出两侧边缘时的不透明度 |
| `parallax: maxOffset` | `Dp` | `20.dp` | 完全越出边缘时朝视口内侧补偿的最大位移 |
| `parallax: minScale` | `Float` | `0.95f` | 完全越出边缘时的缩放比例 |
| `parallax: minAlpha` | `Float` | `0.75f` | 完全越出边缘时的不透明度 |
| `parallax: orientation` | `Orientation` | `Orientation.Horizontal` | 视差补偿位移的轴向 |

## 弹性头图

`MochiStretchyHeader`（及底层修饰符 `Modifier.mochiStretchyHeader`）参照 iOS App Store 与 Apple Music 详情页头图设计，作为全屏或局部滚动容器的首项放置，可与 `MochiTitleBar` 和 `mochiScrollEdgeBlur` 零重组联动：

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.scroll.MochiStretchyHeader
import ui.feice.mochi.effect.scroll.MochiStretchyHeaderDefaults
import ui.feice.mochi.effect.scroll.rememberMochiStretchyHeaderState
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults

val listState = rememberLazyListState()
val headerState = rememberMochiStretchyHeaderState(listState)
val barBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height
val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
val barAlpha = MochiStretchyHeaderDefaults.barProgress(headerState, barBottom)
val backdrop = rememberMochiBarBackdrop()

Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop)
            .mochiScrollEdgeBlur(top = barBottom, alpha = barAlpha),
        state = listState,
        contentPadding = PaddingValues(bottom = navBottom + 24.dp),
    ) {
        item(key = "header") {
            MochiStretchyHeader(
                height = 320.dp,
                state = headerState,
            ) {
                Image(
                    painter = painterResource(R.drawable.album_cover),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        /* 下方分组列表项 */
    }

    MochiTitleBar(
        title = "极光纪事",
        navigationIcon = { MochiBackButton() },
        titleProgress = barAlpha,
        backgroundProgress = barAlpha,
        backdrop = backdrop,
    )
}
```

### 拉伸、视差与顶栏联动

- **下拉越界无缝放大**：在顶部向下拉动越界时，头图顶边锚定在滚动视口顶边（`y = 0`），可见高度随越界距离实时增至 `height + pull`，背景 `content` 以底边水平中心为原点等比放大 `(height + pull) / height`，底边始终紧贴下方列表首行而不留缝隙。在应用根部已包裹 `ProvideMochiOverscroll` 的情况下，组件会自动从滚动视口外框坐标差同帧读取越界像素位移，无需手动透传 `overscroll`；也可显式传入 `overscroll` 实例。
- **上滑视差与底边裁切**：向上正常滚动时，背景层按 `parallaxRatio`（默认 `0.5f` 半速）平滑滞后上移，并在头图自身槽位底边整齐裁齐，不会渗入下方分组卡片的圆角外侧或左右边距。需要将文字标题、暗角遮罩或操作按钮叠在头图底部时，放入 `overlay` 插槽可保持 `1:1` 原始字号随列表移动，既不被下拉放大拉伸，也不会被上滑视差裁切。
- **折叠进度与回收保持**：`rememberMochiStretchyHeaderState(listState)`（或 `scrollState` 重载）暴露整体折叠进度 `state.progress`（`0f` = 展开，`1f` = 滚过头图底边）以及面向浮动顶栏的 `MochiStretchyHeaderDefaults.barProgress(state, barBottom, fadeSpan)`。绑定列表状态后，即使头图项在长列表中滚出屏幕被销毁回收，或屏幕旋转后直接在列表半中间恢复，顶栏进度仍稳定保持为 `1f`。

### 参数与默认值

`MochiStretchyHeader` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 应用于头图外层容器的修饰符 |
| `height` | `Dp` | `MochiStretchyHeaderDefaults.Height` | 未拉伸时的头图基准高度 |
| `state` | `MochiStretchyHeaderState?` | `null` | 可选状态对象，向外暴露折叠进度与实时几何读数 |
| `overscroll` | `MochiOverscrollEffect?` | `null` | 可选的显式越界回弹实例；为 `null` 时自动读取 `ProvideMochiOverscroll` 产生的视口坐标位移 |
| `parallaxRatio` | `Float` | `MochiStretchyHeaderDefaults.ParallaxRatio` | 向上正常滚动时的视差系数（`0f..1f`，`0f` 无视差，`0.5f` 半速上移，`1f` 固定于顶部） |
| `contentAlignment` | `Alignment` | `Alignment.Center` | 背景 `content` 在容器内的对齐方式 |
| `overlay` | `(@Composable BoxScope.() -> Unit)?` | `null` | 可选的前景叠加层，保持 `1:1` 尺寸随列表移动，不参与背景放大与视差偏移 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 参与越界放大与上滑视差的背景媒体插槽 |

`Modifier.mochiStretchyHeader` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiStretchyHeaderState?` | `null` | 可选状态对象，向外暴露折叠进度与实时几何读数 |
| `overscroll` | `MochiOverscrollEffect?` | `null` | 可选的显式越界回弹实例 |
| `parallaxRatio` | `Float` | `MochiStretchyHeaderDefaults.ParallaxRatio` | 向上正常滚动时的视差系数（`0f..1f`） |

`rememberMochiStretchyHeaderState` 与 `MochiStretchyHeaderDefaults.barProgress` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `listState` / `scrollState` | `LazyListState` / `ScrollState` | 可选重载 | 绑定的宿主滚动状态；无参重载仅依赖头图挂载期间的实测视口坐标 |
| `headerIndex` | `Int` | `0` | `LazyListState` 重载中头图所在的列表项索引 |
| `state` | `MochiStretchyHeaderState` | 必填 | `barProgress` 读取的头图状态实例 |
| `barBottom` | `Dp` | 必填 | 顶栏下沿距滚动容器顶边的距离 |
| `fadeSpan` | `Dp` | `MochiStretchyHeaderDefaults.BarFadeSpan` | 头图底边触及 `barBottom` 前平滑淡入顶栏的滚动跨度 |

`MochiStretchyHeaderDefaults` 常量与 `MochiStretchyHeaderState` 读数：

| 名称 | 值 | 说明 |
|---|---|---|
| `Height` | `280.dp` | 头图默认基准高度 |
| `ParallaxRatio` | `0.5f` | 向上正常滚动时的默认半速视差系数 |
| `BarFadeSpan` | `36.dp` | 顶栏标题与滚动边缘渐隐在头图收起末尾的默认过渡距离 |
| `state.progress` | `() -> Float`（`0f..1f`） | 无参折叠进度回调（`0f` 为展开，`1f` 为滚过头图底边） |
| `state.collapseProgress(collapsedInsetPx)` | `0f..1f` | 扣除顶部预留像素高度后的折叠进度 |
| `state.heightPx` / `pullPx` / `scrollPx` | `Float`（px） | 实测基准高度、当前下拉拉伸量与向上滚动距离（仅限布局或绘制阶段读取） |
