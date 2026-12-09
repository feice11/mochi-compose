# 顶部提示、横幅通知与顶部胶囊

位于 `ui.feice.mochi.basic` 包，提供三类锚定在页面顶部的反馈浮层：

- **横幅通知（`MochiNotificationHost`）**：窗口级宽幅顶部卡片（`MochiRoundedRectangle`，圆角 `24.dp`），左侧居中放置 `38.dp` 应用图标，右侧首行左对齐加粗标题与右对齐时间戳，其下依次排布加粗副标题与常规正文。
- **胶囊提示（`MochiToastHost`）**：窗口级紧凑型顶部胶囊提示（`MochiCapsule`），适用于操作完成或状态切换提示。
- **顶部毛玻璃胶囊（`MochiCapsuleHudHost`）**：页面层级内的可展开毛玻璃胶囊，在 `MochiBackdrop` 之上支持紧凑胶囊（圆角 `22.dp`）与展开操作卡片（圆角 `26.dp`）连续变形切换。

当主题材质配置了面板液态玻璃（`MochiTheme.materials.sheetGlass`）时，`MochiNotificationHost` 与 `MochiToastHost` 自动渲染为液态玻璃表面；未开启液态玻璃或处于低图形档位时，自动回退为实色主题表面与程序化投影。浮层仅激活表面自身接收触摸，其余位置的点击直接透传至下层页面。

## 基本用法

### 横幅通知

```kotlin
import ui.feice.mochi.basic.MochiNotificationHost
import ui.feice.mochi.basic.rememberMochiNotificationState

val notification = rememberMochiNotificationState()

MochiNotificationHost(state = notification)

notification.show(
    title = "提醒我",
    subtitle = "巡回演出日程",
    message = "检测到此页面有内容更新。",
    time = "现在",
    icon = { AppIcon() },
    onClick = { openDetailPage() },
)
```

### 胶囊提示

```kotlin
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiLucideIcon

val toast = rememberMochiToastState()

MochiToastHost(state = toast)

toast.show(
    title = "已拷贝",
    icon = { tint -> MochiLucideIcon("circle-check", tint = tint) },
)
```

## 参数与默认值

### `MochiNotificationHost`

`rememberMochiNotificationState()` 无参数，创建并记住 `MochiNotificationState` 实例。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiNotificationState` | 必填 | 横幅通知状态控制器，由 `rememberMochiNotificationState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层外框容器的修饰符。 |
| `colors` | `MochiNotificationColors` | `MochiNotificationDefaults.colors()` | 纯色模式背景、文本与按压高光配色；`MochiTheme.materials.sheetGlass` 开启且使用默认配色时自动切换为 `MochiGlassContent` 令牌。 |
| `topMargin` | `Dp` | `MochiNotificationDefaults.TopMargin` | 稳态下横幅距状态栏下沿的距离。 |

`MochiNotificationState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `isVisible` | `Boolean` | 当前是否有横幅通知处于请求显示状态。 |
| `show(...)` | `fun show(...)` | 显示横幅通知，或在已有通知显示时原地替换内容与尺寸。 |
| `dismiss()` | `fun dismiss()` | 收起当前显示的横幅通知。 |

`MochiNotificationState.show(...)` 参数（对应不可变快照 `@Immutable class MochiNotificationData` 的公开属性 `title`、`subtitle`、`message`、`time`、`icon`、`durationMillis`、`onClick` 与 `feedback`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 首行左侧加粗主标题（`subhead` Semibold，单行）。 |
| `subtitle` | `String?` | `null` | 第二行可选加粗副标题（`subhead` Semibold，单行）。 |
| `message` | `String?` | `null` | 底行可选常规正文说明（`subhead` Normal，最多两行）。 |
| `time` | `String?` | `null` | 首行右侧与 `title` 首行基线对齐的时间戳文本（`footnote`，如 `"现在"`）。 |
| `icon` | `(@Composable () -> Unit)?` | `null` | 左侧垂直居中的 `38.dp` 应用图标插槽。 |
| `durationMillis` | `Long` | `2800L` | 自动收起前的停留时长（毫秒）；按住期间暂停计时，松手后至少保留 `800ms`。 |
| `feedback` | `MochiFeedbackKind` | `MochiFeedbackKind.Subtle` | 弹出时的语义触感与音效等级（前 `120ms` 内发生过主动触摸震动时自动静默合并）。 |
| `onClick` | `(() -> Unit)?` | `null` | 轻点横幅时执行的回调，执行后收起；为 `null` 时轻点仅收起。 |

`MochiNotificationDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxWidth` | `400.dp` | 横幅最大宽度。 |
| `HorizontalMargin` | `12.dp` | 横幅距屏幕左右边缘留白。 |
| `TopMargin` | `8.dp` | 稳态下横幅距状态栏下沿留白。 |
| `CornerRadius` | `24.dp` | 连续曲率圆角半径。 |
| `IconSize` | `38.dp` | 左侧应用图标标准尺寸。 |

`MochiNotificationDefaults.colors(...)` 参数（返回 `@Immutable data class MochiNotificationColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | 深色 `surfaceContainerHigh` / 浅色 `surfaceContainerLowest` | 纯色模式下的卡片背景色。 |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | `title` 与 `subtitle` 文字颜色。 |
| `message` | `Color` | `onSurface`（`88%` 不透明度） | `message` 正文说明颜色。 |
| `time` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 右上角 `time` 时间戳文字颜色。 |
| `glow` | `Color` | 深色 `Color.White` `18%` / 浅色 `onSurface` `8%` 不透明度 | 纯色模式下按压时的指尖柔光颜色。 |

### `MochiToastHost`

`rememberMochiToastState()` 无参数，创建并记住 `MochiToastState` 实例。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiToastState` | 必填 | 胶囊提示状态控制器，由 `rememberMochiToastState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于浮层外框容器的修饰符。 |
| `colors` | `MochiToastColors` | `MochiToastDefaults.colors()` | 纯色模式胶囊背景、主副文本与按压高光配色；`MochiTheme.materials.sheetGlass` 开启且使用默认配色时自动切换为 `MochiGlassContent` 令牌。 |

`MochiToastState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `show(...)` | `fun show(...)` | 显示胶囊提示，或在已有提示显示时原地变形切换至新内容。 |
| `dismiss()` | `fun dismiss()` | 收起当前显示的胶囊提示。 |

`MochiToastState.show(...)` 参数（对应不可变快照 `@Immutable class MochiToastData` 的公开属性 `title`、`subtitle`、`icon`、`durationMillis`、`onClick` 与 `feedback`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 单行主标题文本（`labelLarge` Semibold）。 |
| `subtitle` | `String?` | `null` | 单行副标题文本（`bodySmall`）。 |
| `icon` | `(@Composable (tint: Color) -> Unit)?` | `null` | 左侧同心正方形图标插槽，回调传入当前内容前景色 `tint`。 |
| `durationMillis` | `Long` | `2200` | 自动收起前的停留时长（毫秒）；按住期间暂停计时，松手后至少保留 `800ms`。 |
| `feedback` | `MochiFeedbackKind` | `MochiFeedbackKind.Subtle` | 弹出时的语义触感与音效等级（前 `120ms` 内发生过主动触摸震动时自动静默合并）。 |
| `onClick` | `(() -> Unit)?` | `null` | 轻点胶囊时执行的回调，执行后收起；为 `null` 时轻点仅收起。 |

`MochiToastDefaults` 几何常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `IslandWidth` | `120.dp` | 兼容保留的紧凑胶囊参考宽度（展开后最大宽度为 `360.dp`）。 |
| `IslandHeight` | `36.dp` | 兼容保留的紧凑胶囊参考高度。 |

`MochiToastDefaults.colors(...)` 参数（返回 `@Immutable data class MochiToastColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `container` | `Color` | `MochiTheme.colorScheme.inverseSurface` | 纯色模式下的胶囊背景色。 |
| `content` | `Color` | 基于 `container` 校验对比度的 `inverseOnSurface` | 主标题与图标前景色。 |
| `secondary` | `Color` | `content`（`86%` 不透明度） | 副标题文字颜色。 |
| `glow` | `Color` | `Color.White`（`22%` 不透明度） | 纯色模式下按压时的指尖柔光颜色。 |

## 动效、原地替换与手势

- **进出场轨迹**：`MochiToastHost` 与 `MochiNotificationHost` 共用欠阻尼进场弹簧（`response = 0.57s`，阻尼比 `0.64`），底边自窗口顶边（`y = 0`）滑入并伴随横向展开（`42%` 至 `100%`）与纵向挤压回弹（`182%` 至 `100%`），不透明度在前 `30%` 进度内显满；退场通过 `280ms` 对称曲线沿原轨迹收回，途中再次调用 `show(...)` 时从当前帧反向恢复。
- **原地内容替换**：显示状态下调用 `show(...)` 时，外层边界原地变形至新内容尺寸，内部标题通过 `MochiBlurText`、其余图文插槽通过 `MochiBlurCrossfade` 过渡。
- **手势交互**：按住期间暂停自动收起计时，点亮指尖光晕并将 `MochiToastHost` 放大至 `1.04f`、`MochiNotificationHost` 放大至 `1.028f`（`MochiMotionTokens.PressDown` / `PressRelease`）；向上拖动越过阈值（胶囊提示 `24.dp`、横幅通知 `28.dp`）或轻甩速度超过 `600 px/s` 时承接末速度（`MochiMotionTokens.Settle`）收起，向下拖动受橡皮筋阻尼约束（胶囊提示 `14.dp`、横幅通知 `16.dp`）。

---

## 顶部毛玻璃胶囊（MochiCapsuleHudHost）

`MochiCapsuleHudHost` 在页面 `Box` 内状态栏下方渲染可展开的毛玻璃胶囊，默认取样同级页面背景来源 `MochiBackdrop`（`LocalMochiBackdrop.current`）：

- **紧凑态与展开态连续变形**：在同一布局轮次同时测量紧凑胶囊行（`22.dp` G2 圆角：`leading`、`title`、`trailingText`）与展开卡片（`26.dp` G2 圆角，最大宽度 `400.dp`：`leading`、`title`、`subtitle`、`trailingText` 及底部 `expandedContent`），通过 `MochiMotionTokens.Present` / `Settle` 插值尺寸，并在变形中段施加峰值 `5.dp` 的正弦模糊与错峰淡入淡出，避免两套文案重叠叠印。提供 `expandedContent` 时轻点胶囊切换展开/收起（触发 `MochiSoundCue.Selection`），未提供时轻点直接关闭（触发 `MochiSoundCue.Light`）。
- **自动收起暂停与上滑消失**：自动收起倒计时（默认 `3200ms`）在手指按住期间或处于展开态（`state.expanded == true`）时自动暂停，松手或折回紧凑态后至少保留 `1200ms`–`1600ms`。向上拖动超过 `26.dp` 或上甩速度超过 `600 px/s` 时携带初速度（`MochiMotionTokens.Settle`）收起，退场前段先将内部文字施加 `10.dp` 模糊淡出、期间毛玻璃底板保持不透明，防止文字与底层页面叠字；向下拉动受 `18.dp` 橡皮筋阻尼约束。
- **Android 12+ 毛玻璃与低版本回退**：在 Android 12+（API 31+）开启 `MochiGraphics.blur` 且存在有效 `MochiBackdrop` 时，胶囊对背景执行 `24.dp`（`MochiCapsuleHudDefaults.SurfaceBlurRadius`）毛玻璃模糊，叠加 `colors.frostedContainerColor`、`0.75.dp` `mochiBorder` 描边与 `MochiTheme.shadows.floating` 投影；Android 12 以下或无背景来源时自动回退为 `colors.solidContainerColor` 实色底板。

### 基本用法

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCapsuleHudHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiCapsuleHudState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.icons.MochiLucideIcon

val backdrop = rememberMochiBackdrop()
val hudState = rememberMochiCapsuleHudState()

Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        MochiButton(
            onClick = {
                hudState.show(
                    title = "耳机已连接",
                    subtitle = "剩余电量 92%",
                    trailingText = "降噪",
                    leading = { MochiLucideIcon("volume-2", size = 18.dp) },
                    expandedContent = {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MochiButton(
                                onClick = { hudState.dismiss() },
                                modifier = Modifier.weight(1f),
                                style = MochiButtonStyle.Tonal,
                                minHeight = 36.dp,
                            ) { Text("通透") }
                            MochiButton(
                                onClick = { hudState.dismiss() },
                                modifier = Modifier.weight(1f),
                                minHeight = 36.dp,
                            ) { Text("降噪") }
                        }
                    },
                )
            },
        ) {
            Text("弹出顶部胶囊")
        }
    }

    MochiCapsuleHudHost(
        state = hudState,
        backdrop = backdrop,
    )
}
```

### 状态、参数与默认值

`rememberMochiCapsuleHudState()` 无参数，创建并记住 `MochiCapsuleHudState` 实例。

`MochiCapsuleHudState` 成员：

| 名称 | 类型 / 签名 | 说明 |
|---|---|---|
| `current` | `MochiCapsuleHudData?` | 当前展示的胶囊数据快照；为 `null` 表示已收起。 |
| `expanded` | `Boolean` | 可读写属性，当前是否处于展开态（仅在 `expandedContent != null` 时生效）。 |
| `show(...)` | `fun show(...)` | 显示新的顶部胶囊或原地更新当前胶囊内容。 |
| `toggleExpanded()` | `fun toggleExpanded()` | 当 `current?.expandedContent != null` 时切换紧凑态与展开态。 |
| `dismiss()` | `fun dismiss()` | 收起当前胶囊并将 `expanded` 重置为 `false`。 |

`MochiCapsuleHudState.show(...)` 参数（对应不可变快照 `@Immutable class MochiCapsuleHudData` 的公开属性 `title`、`subtitle`、`leading`、`trailingText`、`expandedContent` 与 `durationMillis`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `title` | `String` | 必填 | 主标题文本，同时显示于紧凑态（`subhead` Semibold）与展开态（`body` Semibold）。 |
| `subtitle` | `String?` | `null` | 展开态下显示在 `title` 下方的可选副标题（`footnote`）。 |
| `trailingText` | `String?` | `null` | 右侧可选状态文本，在紧凑态与展开态均会显示（`footnote`）。 |
| `expanded` | `Boolean` | `false` | 为 `true` 且 `expandedContent != null` 时直接以展开态弹出。 |
| `durationMillis` | `Long` | `3200L` | 自动收起前的停留时长（毫秒，按住或展开期间自动暂停）。 |
| `leading` | `(@Composable () -> Unit)?` | `null` | 左侧可选图标或状态指示插槽，自动通过 `LocalContentColor` 提供 `colors.contentColor`。 |
| `expandedContent` | `(@Composable () -> Unit)?` | `null` | 展开态底部可选操作或详情插槽，非空时启用紧凑态与展开态变形切换。 |

`MochiCapsuleHudHost` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiCapsuleHudState` | 必填 | 顶部胶囊状态控制器，由 `rememberMochiCapsuleHudState()` 创建。 |
| `modifier` | `Modifier` | `Modifier` | 作用于全尺寸宿主容器的修饰符。 |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Android 12+ 下在胶囊后方模糊采样的同级页面背景来源。 |
| `applyStatusBarPadding` | `Boolean` | `true` | 是否在 `topMargin` 之前自动叠加 `statusBarsPadding()`。 |
| `topMargin` | `Dp` | `MochiCapsuleHudDefaults.TopMargin` | 距顶部状态栏安全区下沿的外边距（同时限制向上进出场位移范围）。 |
| `colors` | `MochiCapsuleHudColors` | `MochiCapsuleHudDefaults.colors()` | 毛玻璃底色、实色回退底色、文字前景色与描边配色。 |
| `presenceOverride` | `(() -> Float)?` | `null` | 可选的外部显示进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |
| `expandOverride` | `(() -> Float)?` | `null` | 可选的外部展开进度覆盖回调（`0f..1f`），用于确定性帧采样测试。 |

`MochiCapsuleHudDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `SurfaceBlurRadius` | `24.dp` | Android 12+ 下胶囊背景毛玻璃的高斯模糊半径。 |
| `CompactCornerRadius` | `22.dp` | 紧凑胶囊态的 G2 连续圆角半径。 |
| `ExpandedCornerRadius` | `26.dp` | 展开卡片态的 G2 连续圆角半径。 |
| `TopMargin` | `10.dp` | 默认距状态栏下沿外边距。 |

`MochiCapsuleHudDefaults.colors(...)` 参数（返回 `@Immutable data class MochiCapsuleHudColors`）：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `frostedContainerColor` | `Color` | 深色 `surfaceContainerHigh` `84%` / 浅色 `Color.White` `84%` 不透明度 | Android 12+ 背景毛玻璃生效时的半透明胶囊底色。 |
| `solidContainerColor` | `Color` | 深色 `surfaceContainerHigh` / 浅色 `surface` | Android 12 以下或无有效背景来源时的不透明回退底色。 |
| `contentColor` | `Color` | `MochiTheme.colorScheme.onSurface` | 主文字、`leading` 与 `expandedContent` 插槽前景色。 |
| `secondaryColor` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | 副标题与 `trailingText` 辅助文字颜色。 |
| `borderColor` | `Color` | 深色 `Color.White` `16%` / 浅色 `outlineVariant` `45%` 不透明度 | `0.75.dp` G2 连续圆角描边颜色。 |
