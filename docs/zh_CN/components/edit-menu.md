# 编辑菜单与文本工具栏

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/edit-menu.md)

位于 `ui.feice.mochi.basic` 包。包含仿 iOS `UIEditMenuInteraction` 的横向胶囊编辑菜单（`MochiEditMenu`、`Modifier.mochiEditMenu`、`MochiEditMenuBox`），以及接管文本选区上下文菜单的工具栏桥接（`ProvideMochiTextToolbar`、`rememberMochiTextToolbar`、`MochiTextToolbar`）。主题开启菜单玻璃（`MochiTheme.materials.menuGlass`）且有背景取样源时，胶囊渲染为液态玻璃，前景与分隔线按玻璃调整对比度；纯色模式下为 G2 连续曲率胶囊加双层浮动投影（`MochiTheme.shadows.floating`）。

## 文本选区工具栏

用 `ProvideMochiTextToolbar`（仅 Android 目标 `androidMain` 提供；`MochiEditMenu`、`Modifier.mochiEditMenu` 与 `MochiEditMenuBox` 为 `commonMain` 跨平台可用）包裹输入框或可选文本区域后，双击选词、长按选区时弹出的系统浮动操作栏会换成 Mochi 横向胶囊编辑菜单：

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.ProvideMochiTextToolbar

var text by rememberSaveable { mutableStateOf("双击选词或拖拽水滴把手体验横向编辑菜单。") }

ProvideMochiTextToolbar {
    MochiTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = false,
    )
}
```

- **同时接管新旧两套上下文菜单管线**：Compose Foundation 1.10 默认开启了 `LocalTextContextMenuToolbarProvider`，`BasicTextField` 与 `SelectionContainer` 会优先调用该接口，仅在未走新管线时才回退调用 `LocalTextToolbar`。`ProvideMochiTextToolbar` 在原页面同一棵布局树内记录锚点 `LayoutCoordinates`，同时提供 `LocalTextContextMenuToolbarProvider` 与 `LocalTextToolbar`，自动将选区局部边界换算为窗口坐标并将 `TextContextMenuItem` 映射为横向菜单项。
- **不阻挡选区把手拖拽**：文本工具栏模式下胶囊外侧区域不拦截触摸（`dismissOnOutsideTap = false`），菜单展开期间用户可直接拖动底层的选区水滴把手、点按其他文本位置移动光标或滚动页面，胶囊位置与可用动作随选区实时更新。

## 元素长按与受控弹出

对聊天气泡、注释卡片等非输入元素挂载 `Modifier.mochiEditMenu`（或包裹 `MochiEditMenuBox`），长按后在该元素的窗口边界处弹出横向编辑菜单；也可直接传入窗口坐标矩形受控调用 `MochiEditMenu`：

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiEditMenuItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiEditMenu
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

val actions = persistentListOf(
    MochiEditMenuItem("拷贝") { copyMessage() },
    MochiEditMenuItem("回复") { replyMessage() },
    MochiEditMenuItem("转发") { forwardMessage() },
    MochiEditMenuItem("收藏") { favoriteMessage() },
    MochiEditMenuItem("翻译") { translateMessage() },
    MochiEditMenuItem("删除", destructive = true) { deleteMessage() },
)

Box(
    Modifier
        .mochiEditMenu(items = actions)
        .background(MochiTheme.colorScheme.primary, MochiRoundedRectangle(18.dp))
        .padding(horizontal = 14.dp, vertical = 10.dp),
) {
    Text("长按这条消息打开横向菜单", color = MochiTheme.colorScheme.onPrimary)
}
```

### 交互与排版机制

- **定位、翻转与安全区夹紧**：菜单挂在窗口级 `InWindowOverlay` 上，按 `WindowInsets.safeDrawing` 避让状态栏、刘海挖孔、导航栏和软键盘。默认放在锚点上方（间距 `10.dp`），上方空间不足时翻到锚点下方；多行大段全选使锚点同时贴近上下边界时，夹紧在安全区顶部内侧。水平方向对准锚点中心，左右至少留 `12.dp`；拖动选区把手时以 `0.12s` 临界阻尼弹簧跟随。
- **水滴生长与内部透镜**：进场从朝向锚点一端的圆形水滴种子（`min(30.dp, rowHeight * 0.68)`）出发，沿空间弹簧（`stiffness = 400, dampingRatio = 0.76`）按真实像素宽高长成胶囊，高度先于宽度鼓起，并叠加 `4.5.dp` 的离锚起伏。每一帧端头半径都等于 `min(width, height) * 0.5`，不做非均匀矩阵缩放，端头和描边不会被压扁。外轮廓、高光边和投影保持清晰。Skiko 和 AndroidX API 29+（API 29–32 需 GLSL 和 `MochiGraphics.legacyFullLiquidGlass = true`）开启 `MochiGraphics.shaders` 时，内部透镜只作用于裁切区内的前景，合成边缘内向折射、五点模糊（`4.5.dp -> 0.dp`）和焦距收拢（`1.16x -> 1.0x`）。无透镜且 `MochiGraphics.blur` 可用时仅做模糊。停稳后释放离屏缓冲。收起沿 `0.26s, ζ = 0.92` 弹簧单调缩回 `0.85x` 的锚点水滴，前景在 `95ms` 内离焦淡出；中途反向打断时位置与速度连续。进入关闭状态后，`InWindowOverlay(leaving = ...)` 立即让新的触摸穿透到底层页面。
- **多页滑移、宽度弹簧与透镜脉冲**：操作项总宽超出窗口可用宽度时，预先测量并拆分为多页（不做子组合重排），在两端显示紧凑翻页箭头（`‹` / `›`）。翻页时外层胶囊宽度按弹簧（`0.30s, ζ = 0.86`）伸缩，旧页滑出 `18.dp`、新页从 `12.dp` 处滑入，带逐项微错峰和 `6.dp` 模糊；同时由 `MochiSpringState.pulse` 驱动峰值约 `0.45` 的透镜折射。连续翻页可以中途打断。
- **滑选高亮、分隔线淡出与越界橡皮筋**：可以直接轻点，也可以按下后在同页各项间横向滑动、松手确认。按住某项时绘制内缩 `4.dp` 的同心 G2 高亮胶囊（靠近外胶囊端头时变为半圆端头；玻璃模式下用浅色 `38%` / 深色 `20%` 的顶光白色填充，加一圈清晰的镜面内细边）。滑到相邻项时，前沿（`0.15s`）比后沿（`0.25s`）快，高亮会被拉长，两侧细竖线按距离淡出。跨项触发 `tick` 轻震，松手确认触发 `confirm` 触感。按住时手指滑出胶囊任一侧，整个胶囊经 `rememberMochiRubberBandState`（上限 `26.dp`，朝锚点方向 `0.45x` 阻力）被橡皮筋式拉动，松手后回弹。
- **主题材质与圆肩尖角**：开启菜单玻璃时，玻璃厚度、配方短边与外投影随展开进度 `settled` 增长，并响应指尖光晕；纯色模式下按实时像素矩形绘制 G2 连续曲率胶囊、可选的等宽 `1.dp` 描边（`border`，默认 `Color.Transparent` 不绘制）、按压光晕与双层浮动投影。`arrow = true` 时，两种模式都会在朝向锚点一侧随展开进度（`smoothstep(0.35, 0.90, settled)`）长出圆肩气泡尖角。

## API 参考

### MochiEditMenu

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `visible` | `Boolean` | 必填 | 编辑菜单是否可见 |
| `onDismissRequest` | `() -> Unit` | 必填 | 请求关闭菜单的回调（点击动作项后、点击外部或按返回键时调用） |
| `anchorBoundsInWindow` | `Rect` | 必填 | 锚点在当前窗口坐标系下的矩形边界（如 `LayoutCoordinates.boundsInWindow()`） |
| `items` | `ImmutableList<MochiEditMenuItem>` | 必填 | 横向操作项列表（使用 `persistentListOf(...)` 构建） |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层内胶囊本体的修饰符 |
| `arrow` | `Boolean` | `false` | 是否在朝向锚点的一侧融合绘制指向锚点中心的气泡小尖角（纯色与液态玻璃模式均支持） |
| `dismissOnOutsideTap` | `Boolean` | `true` | 点击胶囊外部空白处是否拦截手势并关闭菜单；文本选区工具栏传 `false` |
| `dismissOnBack` | `Boolean` | `true` | 按系统返回键时是否拦截并关闭菜单 |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | 纯色底板、文字、破坏性强调色、按压高亮、分隔线与阴影配色 |

### Modifier.mochiEditMenu 与 MochiEditMenuBox

`MochiEditMenuBox` 为包裹 `Box(modifier.mochiEditMenu(...))` 的容器形式，除增加 `modifier: Modifier = Modifier` 与尾随 `content: @Composable BoxScope.() -> Unit` 插槽外，其余参数与 `Modifier.mochiEditMenu` 一致：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `items` | `ImmutableList<MochiEditMenuItem>` | 必填 | 长按弹出的横向操作项列表；为空时禁用长按手势 |
| `enabled` | `Boolean` | `true` | 是否启用长按呼出；变为 `false` 时自动收起已打开的菜单 |
| `arrow` | `Boolean` | `false` | 是否绘制指向锚点的气泡小尖角 |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | 编辑菜单配色 |

### ProvideMochiTextToolbar 与 rememberMochiTextToolbar（仅 Android）

`@Composable fun rememberMochiTextToolbar(arrow: Boolean = false, colors: MochiEditMenuColors = MochiEditMenuDefaults.colors()): MochiTextToolbar`（`androidMain`）返回实现 `androidx.compose.ui.platform.TextToolbar` 的实例并在当前组合位置挂载浮层。在 Android 上推荐直接使用 `ProvideMochiTextToolbar` 同时覆盖新旧文本菜单管线：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | 作用于锚点坐标跟踪容器的修饰符 |
| `arrow` | `Boolean` | `false` | 是否绘制指向文本选区的气泡小尖角 |
| `colors` | `MochiEditMenuColors` | `MochiEditMenuDefaults.colors()` | 编辑菜单配色 |
| `content` | `@Composable () -> Unit` | 必填 | 需要接管文本选区工具栏的子树内容 |

### MochiTextToolbar

`MochiTextToolbar` 实现 `androidx.compose.ui.platform.TextToolbar`，提供 `status: TextToolbarStatus`、`hide()` 以及 `showMenu(...)`（同时实现 5 参数重载与带自动填充的 6 参数重载；按顺序将非空回调组装为本地化的「剪切、复制、粘贴、全选、自动填充」菜单项，全部为空时自动隐藏，点击任意项执行后自动收起）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `rect` | `Rect` | 必填 | 选区在宿主 `View` 坐标系下的矩形边界（内部自动换算为窗口坐标） |
| `onCopyRequested` | `(() -> Unit)?` | 必填 | 复制动作回调；为 `null` 时不展示该项 |
| `onPasteRequested` | `(() -> Unit)?` | 必填 | 粘贴动作回调；为 `null` 时不展示该项 |
| `onCutRequested` | `(() -> Unit)?` | 必填 | 剪切动作回调；为 `null` 时不展示该项 |
| `onSelectAllRequested` | `(() -> Unit)?` | 必填 | 全选动作回调；为 `null` 时不展示该项 |
| `onAutofillRequested` | `(() -> Unit)?` | `null`（5 参数重载） | 自动填充动作回调；为 `null` 时不展示该项 |

### MochiEditMenuItem

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `label` | `String` | 必填 | 操作项单行标题文本 |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 可选前置图标插槽（默认槽位尺寸 `17.dp`，`MochiEditMenuDefaults.IconSize`） |
| `destructive` | `Boolean` | `false` | 是否为删除等破坏性操作（文字与图标使用警示红色） |
| `enabled` | `Boolean` | `true` | 是否可点击；为 `false` 时乘以 `MochiDefaults.DisabledAlpha` 且忽略点按 |
| `onClick` | `() -> Unit` | 必填 | 选中该项时执行的回调（随后自动触发 `onDismissRequest`） |

### MochiEditMenuDefaults 与 MochiEditMenuColors

`MochiEditMenuDefaults` 尺寸常量与配色工厂：

| 名称 | 值 | 说明 |
|---|---|---|
| `MinHeight` | `46.dp` | 胶囊最小高度（大字号下随文字行高增高） |
| `ItemHorizontalPadding` | `16.dp` | 单个操作项左右内边距 |
| `ItemVerticalPadding` | `11.dp` | 单个操作项上下内边距 |
| `IconSize` | `17.dp` | 操作项前置图标默认尺寸 |
| `IconSpacing` | `7.dp` | 操作项前置图标与标题之间的间距 |
| `ChevronWidth` | `40.dp` | 多页切换时左 / 右翻页箭头格宽度 |
| `HighlightInset` | `4.dp` | 按住或滑选时内缩同心高亮胶囊距外层边缘的留白 |
| `DividerVerticalInset` | `11.dp` | 相邻操作项之间细竖向分隔线的上下内缩留白 |
| `AnchorGap` | `10.dp` | 胶囊边缘与锚点矩形之间的垂直间距 |
| `ScreenMargin` | `12.dp` | 胶囊距窗口安全区域边缘的最小边距 |
| `ArrowHeight` | `6.5.dp` | 可选气泡小尖角高度 |
| `ArrowHalfWidth` | `6.5.dp` | 可选气泡小尖角底边半宽 |
| `AnchorPressScale` | `0.97f` | `mochiEditMenu` 长按蓄力阶段锚点元素的缩放比例 |
| `colors(...)` | `MochiEditMenuColors` | 基于当前 `MochiTheme.colorScheme` 构建编辑菜单配色 |

`MochiEditMenuColors`（`MochiEditMenuDefaults.colors(...)`）：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `container` | 浅色 `surfaceContainerLowest` / 深色 `surfaceContainerHigh` | 未启用菜单玻璃时的纯色胶囊实底色 |
| `content` | `MochiTheme.colorScheme.onSurface` | 普通操作项的文字与图标颜色（启用玻璃时切换为 `MochiGlassContent.label`） |
| `destructive` | `MochiTheme.colorScheme.error` | 破坏性操作项的文字与图标颜色（启用玻璃时经 `MochiGlassContent.accent` 适配） |
| `highlight` | 浅色 `onSurface.copy(alpha = 0.08f)` / 深色 `0.14f` | 纯色模式下按住或滑选时的内缩同心高亮胶囊底色 |
| `divider` | 浅色 `outlineVariant.copy(alpha = 0.56f)` / 深色 `0.42f` | 纯色模式下相邻操作项之间的内缩细竖向分隔线颜色 |
| `shadow` | `MochiTheme.colorScheme.shadow` | 纯色模式下的双层浮动胶囊投影基色 |
| `border` | `Color.Transparent` | 可选纯色胶囊描边色（纯色浮层默认不画装饰描边） |
