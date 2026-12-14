# MochiComposerBar

[组件](../../../README.zh-CN.md#组件)  /  [English](../../components/composer-bar.md)

位于 `ui.feice.mochi.basic` 包。对齐 iOS 26 信息（Messages）与对话工作台的底部输入坞组件，支持多行同心自动增高、引用回复横幅、待发送附件预览行、旋转 `+` 扩展附件面板以及发送 / 次要动作弹性切换。

- **同心自动增高胶囊与液态玻璃**：中心输入容器单行最小高度为 `42.dp`，连续曲率圆角半径固定为 `21.dp`（单行时即为标准 G2 胶囊；换行、插入引用回复横幅 `replyBanner` 或附件行 `attachmentsRow` 时经 `mochiAnimateHeight` 平滑增高为同心连续圆角矩形）。当主题启用控件或底栏液态玻璃且提供有效 `backdrop`（如放入 `MochiToolbarScaffold`）时，输入胶囊与左侧展开圆钮实时折射底层滚动气泡并自动适配前景对比度；纯色模式下回退为带细描边的实色底栏表面。
- **底部对齐与焦点互斥编排**：左、右 `38.dp` 圆形按钮与输入胶囊底部对齐并保留 `2.dp` 光学基线内缩，单行时与 `42.dp` 胶囊中心重合，多行时稳固停留在右下与左下角。点击左侧 `+` 圆钮时，图标按 `MochiMotionTokens.Control` 旋转 `45°` 变为 `×`，同时主动收起软键盘并展开底部 `attachmentTray`；点击输入框获焦或按系统返回键时自动收起已展开的附件面板。
- **IME 组合态保护与发送按钮弹出**：内部封装 `ProvideMochiTextToolbar`（接管横向胶囊选词菜单）与中文拼音等 IME 组合态安全选区维护。当 `canSend` 为 `true` 时，右侧槽位通过 `MochiBlurCrossfade` 与 `MochiMotionTokens.Pop` 弹簧切换为主强调色上箭头发送圆钮，点击或触发软键盘「发送」时伴随确认触觉反馈执行 `onSend`；不可发送时平滑切换至 `secondaryAction`（如语音按钮）或 `0.38f` 透明度的禁用发送圆钮。
- **内置引用回复横幅**：配套提供 `MochiComposerReplyBanner`，包含左侧 `3.dp` 主色胶囊竖条、发送者与摘要文案以及右侧取消引用按钮，业务侧无需手拼引用条。

## 基本用法

```kotlin
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiChipGroup
import ui.feice.mochi.basic.MochiComposerBar
import ui.feice.mochi.basic.MochiComposerIconButton
import ui.feice.mochi.basic.MochiComposerReplyBanner
import ui.feice.mochi.basic.MochiRemovableChip
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.icons.MochiLucideIcon

var text by rememberSaveable { mutableStateOf("") }
var trayExpanded by rememberSaveable { mutableStateOf(false) }
var replying by rememberSaveable { mutableStateOf(true) }
var attachments by rememberSaveable { mutableStateOf(listOf("样张.JPG")) }

MochiToolbarScaffold(
    modifier = Modifier.fillMaxSize(),
    toolbar = {
        MochiComposerBar(
            value = text,
            onValueChange = { text = it },
            onSend = {
                sendMessage(text, attachments)
                text = ""
                attachments = emptyList()
                replying = false
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            canSend = text.isNotBlank() || attachments.isNotEmpty(),
            trayExpanded = trayExpanded,
            onTrayExpandedChange = { trayExpanded = it },
            replyBanner = if (replying) {
                {
                    MochiComposerReplyBanner(
                        sender = "林知夏",
                        previewText = "请确认底部输入坞圆角对齐",
                        onDismiss = { replying = false },
                    )
                }
            } else {
                null
            },
            attachmentsRow = if (attachments.isNotEmpty()) {
                {
                    MochiChipGroup(contentPadding = PaddingValues(0.dp)) {
                        attachments.forEach { name ->
                            MochiRemovableChip(
                                label = name,
                                onRemove = { attachments = attachments - name },
                            )
                        }
                    }
                }
            } else {
                null
            },
            secondaryAction = {
                MochiComposerIconButton(onClick = { /* 开始语音输入 */ }) {
                    MochiLucideIcon("mic", contentDescription = "语音输入")
                }
            },
            attachmentTray = {
                /* 相册 / 拍摄 / 文件扩展网格 */
            },
        )
    },
) {
    LazyColumn(Modifier.fillMaxSize()) {
        /* 消息气泡列表 */
    }
}
```

## 参数

### `MochiComposerBar`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `String` | 必填 | 当前输入文本。 |
| `onValueChange` | `(String) -> Unit` | 必填 | 文本变更回调（保留未上屏的 IME 拼音组合态与选区）。 |
| `onSend` | `() -> Unit` | 必填 | 点击发送圆钮或触发软键盘 `ImeAction.Send` 时调用。 |
| `modifier` | `Modifier` | `Modifier` | 作用于输入坞外层容器的修饰符（内部自动挂载 `mochiNavOccluder()`，并避让系统导航栏与 `WindowInsets.ime`）。 |
| `enabled` | `Boolean` | `true` | 是否启用输入与两侧按钮交互；为 `false` 时输入坞整体不透明度降为 `0.4f`（`MochiDefaults.DisabledAlpha`）。 |
| `placeholder` | `String` | `"发消息…"` | 输入框为空时的渐变占位文案。 |
| `maxLines` | `Int` | `6` | 输入框最大可见行数。 |
| `canSend` | `Boolean` | `value.isNotBlank()` | 当前是否处于可发送状态（存在独立附件时可传 `value.isNotBlank() \|\| attachments.isNotEmpty()`）。 |
| `trayExpanded` | `Boolean` | `false` | 底部附件面板是否展开。 |
| `onTrayExpandedChange` | `((Boolean) -> Unit)?` | `null` | 附件面板展开状态切换回调；非空且未提供 `leadingButton` 时显示默认旋转 `+` 圆钮。 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | 液态玻璃采样的底层内容背景源。 |
| `colors` | `MochiComposerBarColors` | `MochiComposerBarDefaults.colors()` | 输入坞各表面、文字与发送按钮颜色配置。 |
| `replyBanner` | `(@Composable () -> Unit)?` | `null` | 输入胶囊顶端同心内嵌的引用回复横幅插槽（经 `MochiBlurVisibility` 显隐）。 |
| `attachmentsRow` | `(@Composable () -> Unit)?` | `null` | 输入胶囊内部的待发送附件预览行插槽（经 `MochiBlurVisibility` 显隐）。 |
| `leadingButton` | `(@Composable () -> Unit)?` | `null` | 自定义左侧按钮插槽；为空时按 `onTrayExpandedChange` 渲染默认 `+` 圆钮。 |
| `secondaryAction` | `(@Composable () -> Unit)?` | `null` | `canSend` 为 `false` 时右侧展示的次要操作（如语音按钮）；为空时显示 `0.38f` 透明度的禁用发送键。 |
| `attachmentTray` | `(@Composable () -> Unit)?` | `null` | 输入行下方经 `mochiAnimateHeight` + `MochiBlurVisibility` 平滑展开的扩展面板内容。 |

### `MochiComposerReplyBanner`

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `sender` | `String` | 必填 | 被引用消息的发送者名称（单行主色半粗体）。 |
| `previewText` | `String` | 必填 | 被引用消息的单行摘要文案（超长尾部省略）。 |
| `onDismiss` | `() -> Unit` | 必填 | 点击右侧关闭按钮取消引用时的回调。 |
| `modifier` | `Modifier` | `Modifier` | 作用于横幅容器的修饰符。 |

### `MochiComposerIconButton`

专为 `leadingButton` 与 `secondaryAction` 槽位设计的 `38.dp` 圆形图标按钮，在玻璃模式下通过 `MochiGlassSurface` 与中心输入胶囊共享实时液态玻璃折射，纯色模式下回退为实色底栏圆钮与按压柔光：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onClick` | `() -> Unit` | 必填 | 点击回调（触发轻点触觉反馈）。 |
| `modifier` | `Modifier` | `Modifier` | 作用于圆钮的修饰符。 |
| `enabled` | `Boolean` | `true` | 是否允许点击与按压形变。 |
| `size` | `Dp` | `MochiComposerBarDefaults.ButtonSize` | 圆钮直径（默认 `38.dp`）。 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | 开启控件或栏液态玻璃时采样的背景源。 |
| `colors` | `MochiComposerBarColors` | `MochiComposerBarDefaults.colors()` | 纯色回退模式下的容器、图标、细描边与按压柔光配色。 |
| `content` | `@Composable () -> Unit` | 必填 | 居中渲染的图标内容（内部自动注入对比度适配的 `LocalContentColor`）。 |

## 默认值（`MochiComposerBarDefaults`）

| 名称 | 值 | 说明 |
|---|---|---|
| `ButtonSize` | `38.dp` | 左右两侧圆形展开按钮与发送按钮直径。 |
| `PlatterMinHeight` | `42.dp` | 中心输入容器单行最小高度。 |
| `PlatterCornerRadius` | `21.dp` | 中心输入容器固定 G2 连续圆角半径（`PlatterMinHeight / 2`）。 |
| `BannerInset` | `6.dp` | 引用回复横幅距输入胶囊边缘的同心内缩（内圆角 `15.dp`）。 |
| `HorizontalPadding` | `12.dp` | 输入坞整体左右内边距。 |
| `VerticalPadding` | `8.dp` | 输入坞整体上下内边距。 |
| `ItemSpacing` | `8.dp` | 左侧按钮、中心输入胶囊与右侧动作槽之间的间距。 |
| `colors(...)` | `MochiComposerBarColors` | 从 `MochiTheme.colorScheme`、`MochiDefaults` 与 `MochiButtonDefaults.barColors()` 解析默认配色。 |

### `MochiComposerBarColors`

通过 `MochiComposerBarDefaults.colors(...)` 获取实例：

| 名称 | 默认值 | 说明 |
|---|---|---|
| `platterContainer` | `MochiButtonDefaults.barColors().container` | 纯色模式下中心输入胶囊容器底色。 |
| `buttonContainer` | `MochiButtonDefaults.barColors().container` | 纯色模式下左侧展开圆钮与 `MochiComposerIconButton` 底色。 |
| `buttonContent` | `MochiTheme.colorScheme.onSurface` | 纯色模式下左侧展开圆钮与 `MochiComposerIconButton` 图标着色。 |
| `text` | `MochiTheme.colorScheme.onSurface` | 输入正文文字颜色（保持默认 `onSurface` 且启用玻璃时自动切换为 `MochiGlassContent.label`）。 |
| `placeholder` | `MochiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)` | 占位提示文字颜色（`text` 保持默认 `onSurface` 且启用玻璃时自动切换为 `MochiGlassContent.secondary`）。 |
| `cursor` | `MochiTheme.colorScheme.primary` | 光标与文本选区把手颜色。 |
| `sendContainer` | `MochiTheme.colorScheme.primary` | 可发送状态下右侧发送圆钮的强调底色。 |
| `sendContent` | `MochiTheme.colorScheme.onPrimary` | 可发送状态下右侧发送圆钮的箭头颜色。 |
| `disabledSendContainer` | `MochiDefaults.fill()` | `secondaryAction` 为 `null` 且不可发送时的右侧发送圆钮底色。 |
| `disabledSendContent` | `MochiTheme.colorScheme.onSurfaceVariant` | `secondaryAction` 为 `null` 且不可发送时的右侧发送圆钮箭头颜色。 |
| `bannerContainer` | 浅色 `MochiDefaults.fill().copy(alpha = 0.10f)` / 深色 `0.22f` | 输入胶囊内部引用回复横幅的内嵌底色。 |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)` | 引用横幅分隔线与纯色模式 `0.5.dp` 细描边基色。 |
| `glow` | 浅色 `Color.White.copy(alpha = 0.28f)` / 深色 `0.18f` | 纯色圆形按钮按下时的指尖径向柔光颜色。 |
