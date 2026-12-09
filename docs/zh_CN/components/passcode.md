# MochiPasscodeField 与 MochiKeypad

位于 `ui.feice.mochi.basic` 包。本页包含密码状态 `MochiPasscodeState`、密码圆点指示器 `MochiPasscodeField`、3×4 圆形数字键盘 `MochiKeypad`，以及按锁屏间距组合三者的 `MochiPasscodePad`。圆点与按键尺寸、间距、按压淡回和输错抖动节奏均取自 iOS 锁屏密码页与电话拨号盘的近似值。在主题实色表面与卡片内采用纯色或半透明填充绘制，不使用液态玻璃材质；压在壁纸或照片上时可通过 `MochiKeypadVibrancy` 启用单层背景活力混合。

## 基本用法

使用 `rememberMochiPasscodeState` 管理输入位数并在 `onComplete` 中校验密码，配合 `MochiPasscodePad` 组合标题、圆点与键盘：

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiPasscodePad
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiPasscodeState
import ui.feice.mochi.effect.content.MochiBlurVisibility

var unlocked by remember { mutableStateOf(false) }
val passcode = rememberMochiPasscodeState(length = 4) { code ->
    if (code == "1234") {
        unlocked = true
    } else {
        reject()
    }
}

MochiPasscodePad(
    state = passcode,
    enabled = !unlocked,
    title = { Text(if (unlocked) "已解锁" else "输入密码") },
    bottomEnd = {
        MochiBlurVisibility(!unlocked && passcode.code.isNotEmpty() && !passcode.isRejecting) {
            MochiButton(
                onClick = { passcode.deleteLast() },
                style = MochiButtonStyle.Text,
            ) {
                Text("删除")
            }
        }
    },
)
```

独立用作电话拨号键盘时，直接调用 `MochiKeypad`，开启 `showPlus = true` 并接入 `onDigitLongPress`：

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ui.feice.mochi.basic.MochiKeypad

var number by remember { mutableStateOf("") }

MochiKeypad(
    onDigit = { number += ('0' + it) },
    showPlus = true,
    onDigitLongPress = { digit ->
        if (digit == 0 && number.endsWith("0")) {
            number = number.dropLast(1) + "+"
        }
    },
)
```

## 交互与布局细节

- **圆点填充与回弹**：未输入的圆点绘制 `1.25dp` 空心描边；输入一位时实心圆按 `MochiMotionTokens.Bounce` 从圆心放大填满并轻微过冲，过冲阶段自动隐藏底层描边以避免双层抗锯齿重影；删除一位时按 `MochiMotionTokens.Settle` 临界阻尼原路缩回。连续快速输入时各圆点动画独立运行，互不打断。
- **输错抖动与清空**：调用 `MochiPasscodeState.reject()` 后，先等待 `120ms` 让最后一位圆点填满看清，随后在 `500ms` 内执行 `4` 次往复的指数衰减正弦横向抖动（起始振幅 `24dp`），同步触发两轻一重的错误触感序列，动画结束后自动清空已输入数字。抖动期间忽略新输入，开启系统「减弱动态效果」时跳过位移动画，仅保留触感与清空。已输入的密码不写入 `Saveable`，避免进程重建后残留敏感输入。
- **硬件键盘与无障碍**：`enabled` 且 `hardwareKeyboard = true` 时，`MochiPasscodeField` 可获取焦点并响应物理数字键与 `Backspace` / `Delete` 键；全屏密码页可传 `autoFocus = true` 进入即获焦，列表内默认不自动抢占焦点。无障碍语义播报「密码」及已输入位数与总位数。
- **按键触摸节奏与淡回**：数字键在按下瞬间立即切换至 `pressedContainer` 并触发 `onDigit` 与轻刻度触感，松手后经 `420ms` 缓动淡回常态底色；位于滚动容器内时接入 `awaitMochiPress`，先等待 `90ms` 确认未发生外层滚动才触发输入与高亮，快速轻点仍补齐 `90ms` 高亮脉冲。传入 `onDigitLongPress` 时，按住达到系统长按阈值额外触发长按触感与回调（按下时已先触发一次 `onDigit`）。
- **自适应网格与大字号**：3×4 网格默认按键直径 `78dp`、列距 `26dp`、行距 `16dp`。可用宽度不足时按键直径与间距按比例收缩（直径不低于 `56dp`），字号保持主题 `displaySmall` 与 `labelSmall` 不缩小；系统开启超大字号时圆键随文字固有高度撑大，防止裁切底部字母。数字 `1` 与 `0` 同样保留底部字母行高占位，确保全部数字基线对齐。左下 `bottomStart` 与右下 `bottomEnd` 插槽最大宽度可扩展至 `按键直径 + 列距`，提供 `body` 字阶与 `colors.content` 前景色。
- **纯色与壁纸活力**：`MochiKeypadDefaults.colors()` 使用 `MochiDefaults.fill()` 半透明前景圆底，适配浅色与深色实色表面；`wallpaperColors()` 提供半透明白色圆底与纯白文字。传入 `MochiKeypadVibrancy(backdrop, matrix, blur)` 时，10 枚数字圆键共用单个 `MochiVibrant` 离屏层采样 `backdrop` 背景并应用模糊与 4×5 色彩矩阵（如 `mochi-ios` 的 `IosVibrancy.fill`），Android 10（API 29）以下自动回退为普通底色。

## MochiPasscodeState 与 rememberMochiPasscodeState

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `length` | `Int` | `4` | 密码总位数（需大于 `0`）；位数变化时创建新的空状态 |
| `onComplete` | `MochiPasscodeState.(String) -> Unit` | `{}` | 输满最后一位时同步触发的回调，接收者为当前 `MochiPasscodeState`，可直接调用 `reject()` 或 `clear()` |

`MochiPasscodeState` 公开成员：`length: Int`（总位数）、`code: String`（当前已输入数字串）、`isComplete: Boolean`（是否已输满）、`isRejecting: Boolean`（是否处于输错抖动中）、`append(digit: Int): Boolean`、`deleteLast(): Boolean`、`clear()`、`reject()`。

## MochiPasscodeField 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiPasscodeState` | 必填 | 密码输入状态 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用；为 `false` 时圆点透明度乘以 `0.4f` 并停用硬件键盘输入 |
| `colors` | `MochiPasscodeColors` | `MochiPasscodeDefaults.colors()` | 实心圆（`fill`）与空心描边（`outline`）配色 |
| `dotSize` | `Dp` | `MochiPasscodeDefaults.DotSize` | 单个圆点直径 |
| `spacing` | `Dp` | `MochiPasscodeDefaults.DotSpacing` | 相邻圆点间距 |
| `hardwareKeyboard` | `Boolean` | `true` | 是否可获取焦点并接收硬件键盘数字与退格输入 |
| `autoFocus` | `Boolean` | `false` | 首次进入组合时是否自动请求键盘焦点 |

## MochiPasscodeDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `DotSize` | `13.dp` | 圆点默认直径（近似 iOS 锁屏 `13pt`） |
| `DotSpacing` | `16.dp` | 相邻圆点默认间距 |
| `OutlineWidth` | `1.25.dp` | 未输入空心圆的描边线宽 |
| `ShakeAmplitude` | `24.dp` | 输错横向抖动的起始包络振幅 |
| `ShakeMillis` | `500` | 输错横向抖动持续时长（毫秒） |
| `ShakeCycles` | `4` | 抖动周期内的正弦往复次数 |
| `RejectDelayMillis` | `120L` | 最后一位圆点填满到启动抖动的等待时长（毫秒） |
| `TitleSpacing` | `20.dp` | `MochiPasscodePad` 中标题到圆点行的间距 |
| `KeypadSpacing` | `52.dp` | `MochiPasscodePad` 中圆点行到数字键盘首行的间距 |
| `colors(...)` | `MochiPasscodeColors` | 创建面向主题实色表面的密码圆点配色 |
| `wallpaperColors(...)` | `MochiPasscodeColors` | 创建面向壁纸、照片或深色底图的纯白锁屏圆点配色 |

### MochiPasscodeColors

通过 `MochiPasscodeDefaults.colors(...)` 或 `MochiPasscodeDefaults.wallpaperColors(...)` 获取实例：

| 名称 | 默认值（`colors()` / `wallpaperColors()`） | 说明 |
|---|---|---|
| `fill` | `MochiTheme.colorScheme.onSurface` / `Color.White` | 已输入位数的实心圆颜色 |
| `outline` | `MochiTheme.colorScheme.onSurface` / `Color.White` | 未输入位数的 `1.25.dp` 空心圆环描边颜色 |

## MochiKeypad 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `onDigit` | `(Int) -> Unit` | 必填 | 按下数字键（`0`–`9`）时的回调 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否启用数字按键；为 `false` 时数字与副标透明度乘以 `0.4f` 且不响应按压 |
| `colors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | 按键常态底色、按下底色、数字色与副标文字色 |
| `showLetters` | `Boolean` | `true` | 是否在数字下方显示字母副标（`ABC`、`DEF` 等） |
| `showPlus` | `Boolean` | `false` | `showLetters = true` 时是否在 `0` 下方显示 `+` 号 |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | 可选背景活力配置（含 `backdrop`、20 元色彩矩阵 `matrix` 与可选 `blur`） |
| `haptics` | `Boolean` | `true` | 按下与长按时是否触发触觉反馈 |
| `onDigitLongPress` | `((Int) -> Unit)?` | `null` | 按住数字键达到系统长按阈值时的回调；传 `null` 不启用长按 |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | 第四行左侧插槽 |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | 第四行右侧插槽 |

### MochiKeypadVibrancy

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `backdrop` | `MochiBackdrop` | 必填 | 10 枚数字圆键采样的底层背景源（数字键盘自身不可置于该背景源内部） |
| `matrix` | `List<Float>` | 必填 | 行主序 20 元 4×5 色彩矩阵（第 5 列为 `0..1` 偏移量，如 `IosVibrancy.fill(level, isDark)`） |
| `blur` | `Dp` | `0.dp` | 背景通过 `matrix` 前施加的模糊半径 |

## MochiKeypadDefaults

| 名称 | 值 | 说明 |
|---|---|---|
| `KeySize` | `78.dp` | 圆形按键自然直径（近似 iOS 锁屏与拨号盘 `78pt`） |
| `HorizontalSpacing` | `26.dp` | 同行按键自然水平间距 |
| `VerticalSpacing` | `16.dp` | 相邻行按键自然垂直间距 |
| `MinKeySize` | `56.dp` | 窄容器收缩时的最小按键直径下限 |
| `ReleaseFadeMillis` | `420` | 松手后按键底色从按下态淡回常态的时长（毫秒） |
| `Letters` | `ImmutableList<String>` | `0`–`9` 对应的字母副标列表（`2`–`9` 为 `ABC` 至 `WXYZ`，`0` 与 `1` 为空串） |
| `colors(...)` | `MochiKeypadColors` | 创建面向主题实色表面的数字键盘配色 |
| `wallpaperColors(...)` | `MochiKeypadColors` | 创建面向壁纸与照片的半透明白色数字键盘配色 |

### MochiKeypadColors

通过 `MochiKeypadDefaults.colors(...)` 或 `MochiKeypadDefaults.wallpaperColors(...)` 获取实例：

| 名称 | 默认值（`colors()` / `wallpaperColors()`） | 说明 |
|---|---|---|
| `container` | `MochiDefaults.fill()` / `Color.White.copy(alpha = 0.2f)` | 按键常态圆底填充颜色（在 Android 10+ 启用 `vibrancy` 时跳过绘制） |
| `pressedContainer` | `onSurface`（浅色 `0.28f`、深色 `0.45f`） / `Color.White.copy(alpha = 0.62f)` | 按键按下时的圆底颜色（松手后按 `ReleaseFadeMillis` 淡回，启用 `vibrancy` 时叠加在活力层上方） |
| `content` | `MochiTheme.colorScheme.onSurface` / `Color.White` | 主数字文字颜色（同时作为 `bottomStart`、`bottomEnd` 与 `MochiPasscodePad` `title` 的默认前景色） |
| `secondaryContent` | `MochiTheme.colorScheme.onSurface` / `Color.White` | 数字下方的字母副标（`ABC`、`DEF` 等）与 `+` 号颜色 |

## MochiPasscodePad 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `state` | `MochiPasscodeState` | 必填 | 密码输入状态，键盘按下时自动调用 `state.append` |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `enabled` | `Boolean` | `true` | 是否同时启用标题强调、密码圆点与数字键盘 |
| `keypadColors` | `MochiKeypadColors` | `MochiKeypadDefaults.colors()` | 数字键盘配色（标题默认继承 `keypadColors.content`） |
| `fieldColors` | `MochiPasscodeColors` | `MochiPasscodeDefaults.colors()` | 密码圆点配色 |
| `vibrancy` | `MochiKeypadVibrancy?` | `null` | 透传给 `MochiKeypad` 的背景活力配置 |
| `showLetters` | `Boolean` | `true` | 是否显示按键下方的字母副标 |
| `autoFocus` | `Boolean` | `false` | 是否为 `MochiPasscodeField` 自动请求硬件键盘焦点 |
| `title` | `(@Composable () -> Unit)?` | `null` | 圆点上方的可选标题插槽（默认提供 `titleLarge` 字阶） |
| `bottomStart` | `(@Composable BoxScope.() -> Unit)?` | `null` | 透传给 `MochiKeypad` 的左下插槽 |
| `bottomEnd` | `(@Composable BoxScope.() -> Unit)?` | `null` | 透传给 `MochiKeypad` 的右下插槽 |
