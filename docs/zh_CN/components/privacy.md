# 隐私遮罩

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/privacy.md)

`Modifier.mochiPrivacy`、`MochiPrivacyBox`、`Modifier.mochiPrivacyOnBackground` 与 `MochiPrivacyScreen`（`ui.feice.mochi.effect.privacy` 包）用于遮盖界面中的文本、图片、列表行、卡片或完整页面，并在应用切入后台时自动对整页打码。

隐藏态落定后，组件不会向屏幕画布绘制任何原内容像素，仅从最高 `8×8`（单格跨度不小于 `18.dp`）的低分辨率离屏采样中提取区域平均色，并与当前 `MochiTheme.colorScheme` 调和后生成遮罩。对截图拉高对比度、反卷积或逐像素取色均无法还原原文。隐藏期间同时清除子树全部无障碍语义；`MochiPrivacyBox` 与 `MochiPrivacyScreen` 还会阻断外层 `SelectionContainer` 的文本选中和复制。

## 基本用法

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.effect.privacy.MochiPrivacyScreen
import ui.feice.mochi.effect.privacy.MochiPrivacyStyle
import ui.feice.mochi.effect.privacy.mochiPrivacy
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle

var balanceHidden by rememberSaveable { mutableStateOf(true) }
var noteHidden by rememberSaveable { mutableStateOf(true) }

// 1. 页面级后台自动打码：仅在当前页面挂载期间生效
MochiPrivacyScreen(enabled = true) {
    // 2. 列表行尾数值遮盖：点按整行时从触点扩散波纹揭开或重新遮盖
    MochiListSection(header = "账户") {
        MochiListRow(
            title = "可用余额",
            onClick = { balanceHidden = !balanceHidden },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    modifier = Modifier.mochiPrivacy(
                        hidden = balanceHidden,
                        style = MochiPrivacyStyle.Particles,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
    }
}

// 3. 容器级遮盖：一并禁用外层 SelectionContainer 选词拷贝
MochiPrivacyBox(
    hidden = noteHidden,
    style = MochiPrivacyStyle.Particles,
    onClick = { noteHidden = !noteHidden },
    hiddenContentDescription = "已隐藏备忘文本，点按查看",
) {
    Text("门禁密码 2408#，无线接入密钥 K9m4-Qp72")
}
```

## 遮罩样式与防还原机制

| 样式 | 行为说明 |
|---|---|
| `MochiPrivacyStyle.Particles` | 默认样式。3 层不同倾角与尺度的抗锯齿圆点在区域内按低频旋度场缓慢漂移并独立闪烁。照片等高覆盖率内容自动铺设低清柔和底色洗染层；文字与行内控件保持轻薄底雾，粒子颜色取自低清调和色块。 |
| `MochiPrivacyStyle.Frosted` | 对最高 `8×8` 的调和色块施加平滑插值、余弦域偏移与防色带抖动，不采样高频原图，避免常规高斯模糊被反卷积还原。 |
| `MochiPrivacyStyle.Mosaic` | 按约 `13.dp` 的近似正方形网格分块着色，每格颜色仅从 `8×8` 宏观调色板读取，抹除笔画与边缘。 |
| `MochiPrivacyStyle.Redacted` | 使用与主题表面调和的连续圆角实色块完全覆盖，不读取原内容的任何颜色信息。 |

- **宏观网格下限**：单格采样跨度不小于 `MochiPrivacyDefaults.MinSampleCellSize`（`18.dp`），总格数不超过 `8×8`，随后执行 `3×3` 邻域平滑与 32 级色阶量化。短文本末尾的空白格自动填充整块平均前景色，不暴露字数与行长。
- **波纹过渡**：节点在 `PointerEventPass.Initial` 记录最近一次触点而不消费事件。`hidden` 变为 `false` 时以 `MochiMotionTokens.Page`（`0.42s` 临界阻尼）从触点向外扩散揭示波；变为 `true` 时以 `MochiMotionTokens.Settle`（`0.28s` 临界阻尼）收拢。过渡期间波纹外侧区域的原内容像素通过径向遮罩擦除为零。
- **减弱动态效果**：系统关闭动画或 `LocalMochiReduceMotion` 为 `true` 时，显隐状态直接切换，点云保持静止帧，不启动连续帧循环。

## 后台自动打码与平台边界

`MochiPrivacyScreen` 与 `Modifier.mochiPrivacyOnBackground` 在组件挂载且 `enabled = true` 期间监听宿主状态，卸载或关闭开关时自动按引用计数恢复窗口标志，不影响其他页面。

| 平台与版本 | 界面遮盖时机 | 最近任务缩略图与截屏边界 |
|---|---|---|
| Android 13+（API 33+） | `Lifecycle.Event.ON_PAUSE` 同步一步到位切换为点云遮盖（不等弹簧），`ON_RESUME` 波纹揭开；`ON_STOP` 后停止粒子帧循环。 | `MochiRecentsPolicy.Auto`（默认）与 `RecentsOnly` 调用 `Activity.setRecentsScreenshotEnabled(false)`，系统最近任务概览不显示页面缩略图，前台仍可正常截屏；选 `SecureWindow` 时额外禁止前台截屏与录屏。 |
| Android 6.0–12L（API 23–32） | 同上，`ON_PAUSE` 立即同步遮盖并请求重绘，分屏失焦与回前台首帧均处于打码态。 | 系统缺少 `setRecentsScreenshotEnabled`，WindowManager 可能在 `onPause` 新帧合成前抓取旧缓冲。`Auto`（默认）在生效期间启用 `FLAG_SECURE` 以保证最近任务缩略图不泄密（同时会拦截该页的前台截屏）；若业务需在低版本保留前台截屏，可改传 `RecentsOnly`（此时系统缩略图仅作尽力重绘，不保证绝对拦截）。 |
| Desktop（Skiko，Alpha） | 监听 `WindowInfo.isWindowFocused`：窗口失焦或最小化时立即切换为静止点云遮盖并暂停帧循环（后台零 CPU/GPU 占用），重获焦点时扩散揭开。 | 桌面操作系统任务视图缩略图由宿主窗口管理器控制，`MochiRecentsPolicy` 在桌面端无额外系统标志操作。 |

## 渲染管线与性能

- **着色器分级**：Android 13+ 硬件画布使用 AGSL `RuntimeShader`；支持 OpenGL ES 3 的 Android 10–12L（或开启 `MochiGraphics.forceGlsl`）走 GLSL 硬件缓冲；Desktop 使用 SkSL；Android 6.0–9、图形档位 `MochiGraphicsLevel.Mid` 或软件画布自动回退为预分配 `FloatArray` 的原生 `Canvas` 批量点绘制（每帧零对象分配）。
- **低清采样缓存**：`32×32` 离屏采样与 `8×8` 调色板仅在首次隐藏、尺寸变化或主题色板变化时执行一次；粒子漂移期间每帧只更新 `uParams` 时间参数，不重复录制子组件。
- **离屏与上限控制**：点云帧循环仅在 `style == MochiPrivacyStyle.Particles`、处于隐藏或过渡态、`boundsInWindow()` 非空（位于可见滚动视口内）、宿主处于前台且未开启减弱动态效果时运行。大面积遮罩超出 `MaxParticleCount`（`4800`）时自动放宽粒子间距；Canvas 回退路径单节点最多绘制 `MaxFallbackParticles`（`400`）颗粒子。

## 参数

### `Modifier.mochiPrivacy`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `hidden` | `Boolean` | 必填 | 是否处于隐私遮盖状态。 |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | 遮罩视觉样式（`Particles`、`Frosted`、`Mosaic`、`Redacted`）。 |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | 遮罩裁剪轮廓（G2 连续圆角或其他 `Shape`）。 |
| `onClick` | `(() -> Unit)?` | `null` | 非空时由遮罩拦截轻点（不阻断外层列表滚动）并触发回调。 |
| `hiddenContentDescription` | `String?` | `null` | 隐藏态替代子树暴露给读屏服务的说明；为 `null` 且无 `onClick` 时对无障碍隐藏。 |
| `blockTouchesWhenHidden` | `Boolean` | `false` | `hidden = true` 且 `onClick == null` 时是否拦截投向内部子控件的手势。 |
| `revealOrigin` | `Offset` | `Offset.Unspecified` | 波纹圆心（局部像素坐标）；未指定时优先取最近触点，否则取中心。 |

### `MochiPrivacyBox`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `hidden` | `Boolean` | 必填 | 是否处于隐私遮盖状态；为 `true` 时同步挂载 `DisableSelection` 禁止跨节点选词复制。 |
| `modifier` | `Modifier` | `Modifier` | 外层修饰符。 |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | 遮罩视觉样式。 |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | 遮罩裁剪轮廓。 |
| `onClick` | `(() -> Unit)?` | `null` | 可选点击回调。 |
| `hiddenContentDescription` | `String?` | `null` | 隐藏态无障碍替代文本。 |
| `blockTouchesWhenHidden` | `Boolean` | `true` | `hidden = true` 且 `onClick == null` 时是否拦截内部子控件触摸。 |
| `contentAlignment` | `Alignment` | `Alignment.TopStart` | 容器内子元素对齐方式。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | 被保护的内容插槽。 |

### `MochiPrivacyScreen` 与 `Modifier.mochiPrivacyOnBackground`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | `MochiPrivacyScreen` 外层修饰符。 |
| `enabled` | `Boolean` | `true` | 是否启用退后台自动打码与系统最近任务缩略图保护。 |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | 后台遮罩样式。 |
| `recentsPolicy` | `MochiRecentsPolicy` | `MochiRecentsPolicy.Auto` | 最近任务缩略图保护策略（`Auto`、`RecentsOnly`、`SecureWindow`、`None`）。 |
| `shape` | `Shape` | `RectangleShape` | `mochiPrivacyOnBackground` 的遮罩轮廓形状。 |
| `onBackgroundPrivacyChange` | `((Boolean) -> Unit)?` | `null` | 后台遮盖状态变化时的可选通知回调。 |
| `content` | `@Composable BoxScope.() -> Unit` | 必填 | `MochiPrivacyScreen` 的页面内容插槽。 |

## 默认值

### `MochiPrivacyDefaults`

| 名称 | 值 | 说明 |
|---|---|---|
| `CornerRadius` | `8.dp` | 默认遮罩圆角半径。 |
| `Shape` | `MochiRoundedRectangle(8.dp)` | 默认 G2 连续曲率圆角遮罩形状。 |
| `MinSampleCellSize` | `18.dp` | 低分辨率颜色采样的最小单格宽高。 |
| `MaxSampleGrid` | `8` | 低分辨率调色板单边最大采样格数（最高 `8×8`）。 |
| `MaxParticleCount` | `4800` | 着色器路径大面积自适应间距的逻辑粒子数上限。 |
| `MaxFallbackParticles` | `400` | 无着色器 Canvas 批量点回退路径的单节点粒子数上限。 |
| `RevealFeather` | `28.dp` | 揭示与遮盖波纹边缘的羽化宽度。 |
| `redactedColor()` | 主题派生 `Color` | `Redacted` 实色涂抹块随深浅色模式计算的容器填充色。 |
