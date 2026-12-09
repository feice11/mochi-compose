# 聚光检视、图片灯箱与焦点镜头

位于 `ui.feice.mochi.basic` 包，提供三类基于背景虚化突出局部焦点的光学检视组件：

- **聚光检视舞台（`MochiSpotlightStage` 与 `MochiSpotlightItem`）**：轻点或长按已登记元素后，将其浮起放大至毛玻璃遮罩上方，支持附加详情浮层与橡皮筋拖拽释放收起。
- **图片灯箱（`MochiLightbox` 与 `Modifier.mochiLightboxSource`）**：从源缩略图的真实位置与 G2 圆角放大至全屏居中画幅，支持背景模糊与透明度随单指拖拽连续消退，以及双击放大与单指平移浏览。
- **焦点镜头（`MochiFocusLens`）**：单次录制子画布内容，外圈呈现缓存复用的散焦模糊层，镜头视窗内呈现锐利放大画面，支持按住激活与常驻拖动两种模式。

## 背景模糊架构与减弱动态效果

- **单次背景录制**：`MochiSpotlightStage` 内部自动为子画布创建 `rememberMochiBackdrop(backgroundColor)` 并挂载 `Modifier.mochiBackdropSource(...)`。`MochiLightbox` 读取同级页面容器提供的 `MochiBackdrop`（默认读取 `LocalMochiBackdrop.current`，也可显式传入挂载于底层页面的 `rememberMochiBackdrop()` 实例），底层页面每次重绘仅录制一次；`MochiLightbox` 必须作为背景来源容器的同级后置兄弟节点放置，不可嵌在背景来源内部。`MochiFocusLens` 直接将自身 `content` 单次录制进清晰 `GraphicsLayer`，并从同一份录制图层派生外圈缓存模糊层。
- **Android 12+ 降采样硬件模糊与 API ≤ 30 降级回退**：在 Android 12+（API 31+）且 `MochiGraphics.blur` 开启时，背景模糊按高斯半径自适应选择 `1×` / `2×` / `4×` 降采样离屏图层，预先铺满不透明背景底色后执行 `Shader.TileMode.CLAMP` 硬件 `RenderEffect` 模糊，避免边缘采样透明黑产生暗边；底层内容代次与半径不变时，透明度与位移过渡直接复用已烘焙的模糊纹理。在 Android 11（API 30）及以下版本、关闭模糊档位或未绑定有效背景来源时，三类组件均不分配模糊图层，自动切换为更高不透明度的 `fallbackScrimColor` 压暗遮罩。
- **减弱动态效果（`LocalMochiReduceMotion`）**：系统关闭动画或 `LocalMochiReduceMotion` 为 `true` 时，展开与收起进度直接跳变至 `0f` 或 `1f`，`MochiSpotlightStage` 将拖拽橡皮筋阻尼替换为 `0.35×` 线性衰减，`MochiFocusLens` 停用弹出缩放与边缘橡皮筋越界拉伸。

---

## 聚光检视舞台（`MochiSpotlightStage` 与 `MochiSpotlightItem`）

### 基本用法

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSpotlightItem
import ui.feice.mochi.basic.MochiSpotlightStage
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSpotlightState
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

val spotlightState = rememberMochiSpotlightState()
val tiles = remember {
    listOf("air" to "客厅空调：24°C 制冷", "lock" to "玄关门锁：已上锁")
}

MochiSpotlightStage(
    state = spotlightState,
    modifier = Modifier
        .fillMaxWidth()
        .height(240.dp),
    backgroundColor = MochiDefaults.groupedBackground(),
    detail = { key ->
        val summary = tiles.firstOrNull { it.first == key }?.second.orEmpty()
        Box(
            Modifier
                .clip(MochiRoundedRectangle(16.dp))
                .background(MochiTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(summary, style = MochiTheme.textStyles.footnote)
        }
    },
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for ((id, label) in tiles) {
            MochiSpotlightItem(
                state = spotlightState,
                key = id,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MochiTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp),
                ) {
                    Text(label, style = MochiTheme.textStyles.subhead)
                }
            }
        }
    }
}
```

### 交互与几何行为

- **轻点与长按浮起**：`MochiSpotlightItem` 默认同时响应轻点（`activateOnTap = true`，触发 `MochiFeedback.tap()`）与长按（`activateOnLongPress = true`，触发 `MochiSoundCue.Rise`）调用 `state.focus(key)`。浮层克隆体通过 `MochiMotionTokens.Pop` 放大至 `1.06f`（`MochiSpotlightDefaults.FocusScale`）并绘制 `MochiTheme.shadows.floating` 投影；靠近舞台四边的元素自动向内预留 `16.dp` 安全边距，防止放大后被舞台边界裁切。
- **原位隐藏防毛玻璃重影**：焦点项浮起及退场回落期间，底层原位 `MochiSpotlightItem` 自动将 `graphicsLayer` 透明度设为 `0f`，避免背景毛玻璃层中透出双份叠影。
- **橡皮筋拖拽与释放收起**：按住浮起卡片向任意方向拖动时施加 `56.dp` 上限的橡皮筋阻尼，背景遮罩随拖动距离最多淡出 `65%`。拖动距离跨越 `MochiSpotlightDefaults.DismissDragThreshold`（`92.dp`）时触发 `MochiFeedback.threshold(armed)` 阈值反馈；松手时若位移达到 `92.dp`，或未拖动直接轻点浮起卡片与背景遮罩，均调用 `state.dismiss()` 收起；未达阈值松手则按 `MochiMotionTokens.Control` 弹回原位。
- **附属详情插槽（`detail`）**：提供 `detail` 时，浮层默认锚定在放大卡片下方 `14.dp`（底部剩余空间不足 `120.dp` 时自动改排至卡片上方），在聚焦后半程从 `8.dp` 模糊渐显至清晰，并按 `35%` 比例跟随卡片纵向拖拽位移。

### 状态与参数

`rememberMochiSpotlightState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `initialKey` | `Any?` | `null` | 创建状态时默认聚焦的子项键；为 `null` 时初始不聚焦。 |

`MochiSpotlightState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `activeKey` | `Any?` | 当前聚焦的子项键；为 `null` 表示未聚焦。 |
| `focus(key)` | `fun focus(key: Any)` | 聚焦并浮起指定 `key` 的已登记子项。 |
| `dismiss()` | `fun dismiss()` | 退出当前聚焦状态并将浮起项收回原位。 |

`MochiSpotlightStage` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSpotlightState` | 必填 | 舞台状态控制器，由 `rememberMochiSpotlightState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于舞台外层容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否允许点击背景遮罩或拖拽/点击浮起卡片收起。 |
| `blurRadius` | `Dp` | `MochiSpotlightDefaults.BlurRadius` | Android 12+ 下背景毛玻璃高斯模糊半径。 |
| `backgroundColor` | `Color` | `MochiDefaults.groupedBackground()` | 背景录制层预铺的不透明底色，用于消除边缘模糊暗边。 |
| `colors` | `MochiSpotlightColors` | `MochiSpotlightDefaults.colors()` | 毛玻璃模式与无模糊回退模式下的遮罩配色。 |
| `progressOverride` | `(() -> Float)?` | `null` | 可选的外部聚焦进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `detail` | `(@Composable (key: Any) -> Unit)?` | `null` | 可选的焦点项附属详情插槽，自动排布在焦点项下方或上方。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 舞台画布内容，内部通过 `MochiSpotlightItem` 登记可聚焦元素。 |

`MochiSpotlightItem` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiSpotlightState` | 必填 | 所属 `MochiSpotlightStage` 的状态控制器。 |
| `key` | `Any` | 必填 | 当前可聚焦子项在 `state` 中的唯一标识。 |
| `modifier` | `Modifier` | `Modifier` | 作用于子项容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否启用轻点/长按激活手势及无障碍按钮语义。 |
| `cornerRadius` | `Dp` | `20.dp` | 原位子项与浮层克隆体共用的 G2 连续圆角半径（`MochiRoundedRectangle`）。 |
| `activateOnTap` | `Boolean` | `true` | 轻点是否触发聚焦。 |
| `activateOnLongPress` | `Boolean` | `true` | 长按是否触发聚焦。 |
| `content` | `@Composable () -> Unit` | 必填 | 子项主体内容，同时用于常态展示与浮层克隆渲染。 |

`MochiSpotlightDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `BlurRadius` | `18.dp` | 舞台背景毛玻璃目标高斯半径。 |
| `FocusScale` | `1.06f` | 聚焦元素的浮起放大比例。 |
| `DismissDragThreshold` | `92.dp` | 拖拽松手触发退出的位移阈值。 |

`MochiSpotlightDefaults.colors(...)` 参数（返回 `@Immutable data class MochiSpotlightColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `scrimColor` | `Color` | 深色 `scrim` `44%` 不透明度 / 浅色 `Color.White` `30%` 不透明度 | 背景毛玻璃生效时叠加的遮罩色。 |
| `fallbackScrimColor` | `Color` | 深色 `scrim` `66%` 不透明度 / 浅色 `scrim` `44%` 不透明度 | Android 12 以下或模糊未启用时的背景压暗遮罩色。 |

---

## 图片灯箱（`MochiLightbox` 与 `Modifier.mochiLightboxSource`）

### 基本用法

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle

val backdrop = rememberMochiBackdrop()
val lightboxState = rememberMochiLightboxState()

Box(Modifier.fillMaxSize()) {
    // 1. 底层页面内容录制进 backdrop
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for ((id, bitmap) in photos) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .mochiLightboxSource(lightboxState, key = id, cornerRadius = 16.dp)
                        .clip(MochiRoundedRectangle(16.dp))
                        .clickable { lightboxState.open(id) },
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    // 2. 同级后置的全屏灯箱浮层
    MochiLightbox(
        state = lightboxState,
        backdrop = backdrop,
        caption = { key ->
            Text(text = titles[key].orEmpty(), color = Color.White)
        },
    ) { key ->
        val bitmap: ImageBitmap? = photos[key]
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
```

### 几何变形、拖拽归位与双击缩放

- **源缩略图矩形与圆角插值**：`Modifier.mochiLightboxSource` 记录缩略图在根坐标中的边界与圆角，并在 `state.isItemHidden(key)` 为 `true` 期间（涵盖打开展示态与关闭缩回动画全程）将原位缩略图透明度置为 `0f`，避免背景重影或点击关闭首帧原位缩略图提前闪回。打开时按 `MochiMotionTokens.Present` 将矩形与 G2 圆角（从源 `cornerRadius` 插值至 `4.dp`）连续过渡至容器居中、最高占 `72%` 容器高度的 `targetAspectRatio` 目标画幅。
- **跟手拖拽消退与速度交接**：未放大状态（`1×`）下向任意方向单指拖动时，媒体卡片 1:1 跟手平移并按纵向位移比例最多缩小至 `0.66×`、圆角恢复至源圆角的 `75%`，同时右上角 `44.dp` 关闭按钮、底部 `caption` 图注以及背景毛玻璃与遮罩不透明度连续消退。纵向位移跨越 `MochiLightboxDefaults.DismissDragThreshold`（`104.dp`）时触发 `MochiFeedback.threshold(armed)`。松手时若纵向偏移达到 `104.dp` 或纵向轻甩速度达到 `880.dp/s`（`MochiLightboxDefaults.DismissVelocityThreshold`），组件直接锁住松手帧的卡片实时矩形并将纵向速度交给 `MochiMotionTokens.Settle` 缩回源缩略图，不会先弹回全屏再缩回；未达阈值松手则弹回居中。`1×` 状态下点击图片外部空白、点击右上角关闭按钮或触发系统返回键均可关闭查看器。
- **双击局部放大与平移**：双击画面按点击坐标偏移以 `MochiMotionTokens.Pop` 放大至 `2.2f`（`MochiLightboxDefaults.DoubleTapZoom`），已放大时再次双击复位至 `1f`。处于放大态时，单指拖动切换为在放大画幅边界内平移浏览细节，不会误触拖拽关闭。

### 状态与参数

`rememberMochiLightboxState()` 无参数，创建并记住 `MochiLightboxState` 实例。

`MochiLightboxState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `activeKey` | `Any?` | 当前打开展示的媒体键；为 `null` 表示已关闭。 |
| `open(key)` | `fun open(key: Any)` | 打开指定 `key` 的媒体检视（同一 `key` 关闭途中再次调用时原地平滑恢复）。 |
| `dismiss()` | `fun dismiss()` | 关闭当前媒体检视并缩回已登记的源缩略图。 |
| `isItemHidden(key)` | `fun isItemHidden(key: Any): Boolean` | 返回指定 `key` 是否正由灯箱展示或处于缩回动画途中（原位缩略图应隐藏）。 |

`Modifier.mochiLightboxSource` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiLightboxState` | 必填 | 绑定的 `MochiLightbox` 状态控制器。 |
| `key` | `Any` | 必填 | 与 `state.open(key)` 对应的媒体唯一标识。 |
| `cornerRadius` | `Dp` | `16.dp` | 源缩略图的 G2 连续圆角半径，作为展开与归位插值的起止圆角。 |

`MochiLightbox` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiLightboxState` | 必填 | 灯箱状态控制器，由 `rememberMochiLightboxState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于全屏查看器宿主容器的修饰符。 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Android 12+ 下在媒体画幅后方模糊采样的同级页面背景来源。 |
| `blurRadius` | `Dp` | `MochiLightboxDefaults.BlurRadius` | 全屏背景毛玻璃高斯模糊半径。 |
| `targetAspectRatio` | `Float` | `4f / 3f` | 全屏居中展示画幅的目标宽高比（宽 / 高，内部下限 `0.2f`）。 |
| `colors` | `MochiLightboxColors` | `MochiLightboxDefaults.colors()` | 背景遮罩、右上角关闭按钮底色与前景色配置。 |
| `dragProgressOverride` | `(() -> Float)?` | `null` | 可选的外部归一化向下拖拽进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `caption` | `(@Composable (key: Any) -> Unit)?` | `null` | 可选的底部图注插槽（自动避让底部导航栏并通过 `LocalContentColor` 提供 `colors.chromeContentColor`）。 |
| `content` | `@Composable (key: Any) -> Unit` | 必填 | 当前激活 `key` 的媒体内容渲染插槽。 |

`MochiLightboxDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `BlurRadius` | `24.dp` | 全屏背景毛玻璃高斯模糊半径。 |
| `DismissDragThreshold` | `104.dp` | 拖拽松手触发归位关闭的纵向位移阈值。 |
| `DismissVelocityThreshold` | `880.dp` | 轻甩松手触发归位关闭的纵向速度阈值（每秒）。 |
| `DoubleTapZoom` | `2.2f` | 双击放大的目标倍率。 |

`MochiLightboxDefaults.colors(...)` 参数（返回 `@Immutable data class MochiLightboxColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `frostedScrimColor` | `Color` | `Color(0xFF0E1015)`（深色 `72%` / 浅色 `56%` 不透明度） | 背景毛玻璃生效时的遮罩色。 |
| `fallbackScrimColor` | `Color` | `Color(0xFF0E1015)`（`92%` 不透明度） | Android 12 以下或无有效背景来源时的高不透明度遮罩色。 |
| `chromeContainerColor` | `Color` | `Color.White`（`16%` 不透明度） | 右上角 `44.dp` 圆形关闭按钮的底色。 |
| `chromeContentColor` | `Color` | `Color.White` | 关闭按钮图标与底部 `caption` 图注的前景色。 |

---

## 焦点镜头（`MochiFocusLens`）

### 基本用法

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.shape.MochiRoundedRectangle

val lensState = rememberMochiFocusLensState(pinned = false)

MochiFocusLens(
    state = lensState,
    modifier = Modifier
        .fillMaxWidth()
        .height(236.dp)
        .clip(MochiRoundedRectangle(28.dp)),
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = photoBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
```

### 光学渲染管线与交互模式

- **单次内容录制与外圈模糊缓存**：未激活（`presence <= 0.002f`）时，`MochiFocusLens` 释放全部离屏图层并直接绘制 `content`。激活期间每帧将 `content` 单次录制到清晰 `GraphicsLayer`；外圈画布在模糊半径达到 `8px` 时按 `2×` 降采样录制 `TileMode.Clamp` 模糊 `GraphicsLayer`，在模糊半径恒定的拖动游走期间直接复用同一 `BlurEffect` 实例，零逐帧模糊着色器重建。镜头 G2 连续圆角孔径内先铺 `colors.lensBackgroundColor` 衬底，再围绕焦点中心按 `magnification`（默认 `1.65f`）放大回放清晰录制层，外侧依次绘制 `MochiTheme.shadows.floating` 投影、`1.dp` 外轮廓线与内缩 `1.25.dp` 的内圈菲涅尔高光线。
- **按住激活与常驻拖动两种模式**：
  - **按住激活（`pinned = false`）**：手指按下时触发 `MochiSoundCue.Light`，置 `state.pressing = true`，镜头从 `0.62×` 弹出至 `1×`（`MochiMotionTokens.Pop`），且镜头中心相对触点向上偏移 `fingerOffset`（默认 `52.dp`）以避免手指遮挡放大视野；松手后按 `MochiMotionTokens.Settle` 收起。
  - **常驻放大镜（`pinned = true`）**：镜头常驻在画布上（`initialCenter = Offset.Unspecified` 时默认居中），拖动时按指针增量 1:1 移动且不叠加 `fingerOffset`；点击距当前镜头中心超过 `64.dp` 的位置时直接移焦至触点并开始跟手。靠近画布边缘时以 `24.dp` 橡皮筋柔和限位，松手后收敛至安全边界内。

### 状态与参数

`rememberMochiFocusLensState` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `pinned` | `Boolean` | `false` | 初始是否常驻显示在画布上（`true` 为常驻拖动模式，`false` 为按住激活模式）。 |
| `initialCenter` | `Offset` | `Offset.Unspecified` | 初始镜头中心像素坐标；未指定时默认取容器中心。 |

`MochiFocusLensState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `pinned` | `Boolean` | 可读写属性，控制镜头是否作为常驻放大镜保持可见。 |
| `pressing` | `Boolean` | 只读属性，当前是否处于手指按住激活态。 |
| `center` | `Offset` | 镜头在容器像素坐标系中的目标中心位置。 |
| `isVisible` | `Boolean` | 当前镜头是否应显示（`pinned \|\| pressing`）。 |
| `focusAt(position, keepPinned)` | `fun focusAt(position: Offset, keepPinned: Boolean = pinned)` | 将 `center` 移至 `position` 并显示镜头（`keepPinned` 为 `true` 时置 `pinned = true`，否则置 `pressing = true`）。 |
| `dismiss()` | `fun dismiss()` | 收起镜头（同时将 `pressing` 与 `pinned` 置为 `false`）。 |

`MochiFocusLens` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiFocusLensState` | 必填 | 镜头状态控制器，由 `rememberMochiFocusLensState` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于镜头宿主容器的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否响应画布上的按压与拖动触摸手势。 |
| `lensSize` | `DpSize` | `MochiFocusLensDefaults.LensSize` | 镜头视窗宽高尺寸（上限为宿主宽高的 `85%`）。 |
| `cornerRadius` | `Dp` | `MochiFocusLensDefaults.CornerRadius` | 镜头孔径的 G2 连续曲率圆角半径（默认 `136.dp` 边长配 `68.dp` 即为正圆）。 |
| `magnification` | `Float` | `MochiFocusLensDefaults.Magnification` | 镜头孔径内的清晰画面放大倍率（内部下限 `1f`）。 |
| `backdropBlur` | `Dp` | `MochiFocusLensDefaults.BackdropBlur` | 镜头外圈画布的散焦高斯模糊半径。 |
| `fingerOffset` | `Dp` | `MochiFocusLensDefaults.FingerOffset` | 按住激活模式（`pinned = false`）下镜头中心相对触点向上的避让距离。 |
| `colors` | `MochiFocusLensColors` | `MochiFocusLensDefaults.colors()` | 镜头衬底、内外圈描边及外圈散焦遮罩配色。 |
| `progressOverride` | `(() -> Float)?` | `null` | 可选的外部激活进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 被检视的画布内容，激活期间每帧单次录制。 |

`MochiFocusLensDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `LensSize` | `DpSize(136.dp, 136.dp)` | 默认镜头视窗宽高尺寸。 |
| `CornerRadius` | `68.dp` | 默认镜头孔径圆角半径（在 `136.dp × 136.dp` 下为正圆）。 |
| `Magnification` | `1.65f` | 默认镜头内部放大倍率。 |
| `BackdropBlur` | `10.dp` | 默认外圈散焦高斯模糊半径。 |
| `FingerOffset` | `52.dp` | 按住激活模式下默认的指尖向上避让距离。 |

`MochiFocusLensDefaults.colors(...)` 参数（返回 `@Immutable data class MochiFocusLensColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `lensBackgroundColor` | `Color` | `MochiDefaults.groupedContainer()` | 镜头孔径内部的不透明衬底色，防止半透明子内容透出后方散焦层。 |
| `innerRimColor` | `Color` | `Color.White`（深色 `42%` / 浅色 `85%` 不透明度） | 内缩 `1.25.dp` 的内圈菲涅尔高光描边色。 |
| `outerRimColor` | `Color` | 深色 `Color.White` `18%` / 浅色 `Color.Black` `12%` 不透明度 | 镜头外边缘 `1.dp` 轮廓分隔描边色。 |
| `scrimColor` | `Color` | 深色 `Color.Black` `24%` / 浅色 `surface` `12%` 不透明度 | 外圈模糊激活时叠加的轻微遮罩色。 |
| `fallbackScrimColor` | `Color` | `Color.Black`（深色 `50%` / 浅色 `28%` 不透明度） | Android 12 以下或关闭模糊时外圈叠加的聚光压暗遮罩色。 |
