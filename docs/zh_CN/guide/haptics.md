# 触感与音效反馈

统一感官反馈入口位于 `ui.feice.mochi.haptic`（`MochiFeedback`、`MochiHaptic`、`MochiSoundHaptics`），物理建模音效 API 位于 `ui.feice.mochi.sound`（`MochiSound`、`MochiSoundCue`、`MochiSoundSpec`），液态桥接追踪器位于 `ui.feice.mochi.effect.metaball`（`MochiLiquidBridgeTracker`），仅驱动震动的向后兼容句柄位于 `ui.feice.mochi.utils`（`MochiHaptics`）。

Mochi 按克制的语义层级组织触觉与声学输出：
- **日常交互轻重有别**：默认 `MochiHapticProfile.IosLike` 档位下，普通按钮、工具栏图标与列表跳转行轻点保持静默；分段控件、底栏标签、筛选芯片、日历与色板触发 `MochiSoundCue.Selection`；数字键盘、清除按钮与可移除芯片触发 `MochiSoundCue.Light`；开关、磁吸凹槽、手势阈值、长按浮起与拖拽落定各自采用独立的瞬态时序与包络。
- **高振幅冲击仅用于关键结果**：较高振幅与低频顿挫仅保留给 `MochiSoundCue.Error` 与 `MochiSoundCue.Destructive`。
- **起音点对齐的声震协同**：每个 `MochiSoundCue` 将原创物理模态合成音效（硼硅玻璃、硬木、聚碳酸酯/PBT 键帽材质，每档含 3 个不连播微变体）与 `MochiSoundHaptics` 中对齐起音时刻的触觉配方一一配对，通过 `MochiFeedback.perform(cue)` 同帧下发。

## 统一入口与主题配置

在根部 `MochiTheme` 配置 `hapticSpec` 与 `soundSpec`，在事件回调中通过 `MochiTheme.feedback` 或 `rememberMochiFeedback()` 触发反馈：

```kotlin
import ui.feice.mochi.haptic.MochiHapticScope
import ui.feice.mochi.haptic.MochiHapticSpec
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.sound.MochiSoundScope
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.theme.MochiTheme

MochiTheme(
    colors = colors,
    hapticSpec = MochiHapticSpec.Default,
    soundSpec = MochiSoundSpec.Default,
) {
    val feedback = MochiTheme.feedback
    // 在手势或点击回调中调用：
    // feedback.perform(MochiSoundCue.Selection)
    // feedback.toggle(checked = true)
    // feedback.wheelTick(itemsPerSec)

    // 在局部子树调整触感强度或关闭音效
    MochiHapticScope(spec = MochiHapticSpec.Gentle) {
        MochiSoundScope(spec = MochiSoundSpec.Off) {
            val scopedFeedback = rememberMochiFeedback()
            /* 子树组件自动读取局部作用域规格 */
        }
    }
}
```

## 触感与音效规格（`MochiHapticSpec` 与 `MochiSoundSpec`）

### `MochiHapticSpec`

`MochiHapticSpec`（`ui.feice.mochi.haptic`）通过 `LocalMochiHapticSpec` 与 `MochiHapticScope` 配置触感密度、振幅/锐度缩放及硬件后端策略。计算属性 `clampedIntensity`（`0.2f..1.5f`）、`clampedSharpnessBias`（`-0.5f..0.5f`）与 `effectiveProfile`（将 `Inherit` 解析为 `IosLike`）自动归一化越界输入。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `profile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | 触感密度档位：`IosLike`（普通轻点静默）、`Rich`（开启 `Tap`、连续微纹理及 `0.10f` 越界回弹阈值）、`Off` 或 `Inherit` |
| `intensityScale` | `Float` | `1.0f` | 全局振幅倍率，由 `clampedIntensity` 钳位至 `0.2f..1.5f` |
| `sharpnessBias` | `Float` | `0.0f` | 全局锐度偏置，由 `clampedSharpnessBias` 钳位至 `-0.5f..0.5f` |
| `liquidTension` | `Boolean` | `true` | 是否开启液态玻璃与融球桥接粘连（`LiquidCoalesce`）及拉断（`LiquidPinchOff`）张力反馈 |
| `continuousTexture` | `Boolean` | `false` | 是否在 `IosLike` 档位下也允许线性马达输出无刻度连续微纹理流（`updateContinuousTexture`） |
| `backendPolicy` | `MochiHapticBackend` | `MochiHapticBackend.Auto` | 硬件路由策略：`Auto`、`XiaomiCrisp`、`RichTap`、`Android16Envelope`、`AndroidComposition` 或 `SystemView` |
| `respectSystemSettings` | `Boolean` | `true` | 遵循系统「触感反馈」开关；应用内试听面板可设为 `false` |

`MochiHapticSpec` 预设常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiHapticSpec.Default` | `MochiHapticSpec()` | `IosLike` 档位，`1.0f` 强度，`0.0f` 锐度偏置，`liquidTension = true`，`continuousTexture = false` |
| `MochiHapticSpec.Rich` | `profile = Rich, continuousTexture = true` | 开启普通轻点 `Tap`、连续微纹理调制与更低阈值的越界回弹反馈 |
| `MochiHapticSpec.Mechanical` | `profile = IosLike, intensityScale = 1.08f, sharpnessBias = 0.20f` | 保持 `IosLike` 克制策略的同时略微提高力度与清脆度 |
| `MochiHapticSpec.Gentle` | `profile = IosLike, intensityScale = 0.72f, sharpnessBias = -0.18f` | 降低振幅并偏向柔和低频瞬态 |
| `MochiHapticSpec.Off` | `profile = Off, liquidTension = false, continuousTexture = false` | 关闭全部触觉震动输出 |

### `MochiSoundSpec`

`MochiSoundSpec`（`ui.feice.mochi.sound`）通过 `LocalMochiSoundSpec` 与 `MochiSoundScope` 配置界面音效播放。`clampedVolume` 将 `volumeScale` 钳位至 `0f..1f`，并与各档音效自身的 `baseGain`（`0.11f..0.34f`）相乘。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `enabled` | `Boolean` | `true` | 是否开启配套界面音效 |
| `volumeScale` | `Float` | `1.0f` | 全局音量倍率，钳位至 `0f..1f`（`clampedVolume`），叠加在各档 `0.11f..0.34f` 的 `baseGain` 之上 |
| `respectSystemSettings` | `Boolean` | `true` | 遵循系统「触摸提示音」（`SOUND_EFFECTS_ENABLED`）、静音/振动铃声模式与勿扰模式 |

`MochiSoundSpec` 预设常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiSoundSpec.Default` | `MochiSoundSpec()` | 开启音效且 `volumeScale = 1.0f`，遵循系统提示音与铃声模式设置 |
| `MochiSoundSpec.Gentle` | `MochiSoundSpec(volumeScale = 0.6f)` | 将全局音效增益降至 `60%`，同时遵循系统设置 |
| `MochiSoundSpec.Preview` | `MochiSoundSpec(volumeScale = 1.0f, respectSystemSettings = false)` | 绕过系统触摸提示音与静音门控，供应用内试听预览页使用 |
| `MochiSoundSpec.Off` | `MochiSoundSpec(enabled = false)` | 关闭全部界面音效播放 |

## 语义分档（`MochiSoundCue` 与 `MochiSoundHaptics`）

`MochiSoundCue`（`ui.feice.mochi.sound`）定义了 21 个声震协同语义档（含 `assetPrefix: String`、`0.11f..0.34f` 范围内的 `baseGain: Float` 及 `durationMillis: Int`）。滑块细调微颗粒 `MicroTick` 仅存在于纯触觉接口（`MochiHaptic.microTick()` / `MochiHapticEffect.MicroTick`，转子马达自动静默），不在 `MochiSoundCue` 中定义。

| 语义档（`MochiSoundCue`） | 基准增益 / 时长 | 配套 `MochiFeedback` 调用 | `Composition` 原语与起音时刻（API 30+） | 典型交互场景 |
|---|---|---|---|---|
| `Tap` | `0.11f` / `18ms` | `feedback.tap()`（仅 `Rich`） | `0ms: LOW_TICK(0.13)` | 普通按钮、顶栏图标、列表跳转行（仅在 `Rich` 档生效） |
| `Light` | `0.18f` / `22ms` | `feedback.perform(MochiSoundCue.Light)` | `0ms: TICK(0.21)` | 数字键盘按键、输入框清除、密码显隐切换、移除芯片 |
| `Selection` | `0.20f` / `26ms` | `feedback.perform(MochiSoundCue.Selection)` | `0ms: TICK(0.24)` | 分段控件、底栏标签、筛选芯片、日历选日、色板选色 |
| `Tick` | `0.13f` / `13ms` | `feedback.tick(v, s)` / `wheelTick` / `stepperTick` / `chargeTick` | `0ms: TICK(0.17)`（动态缩放） | 滚筒选择器、刻度滑块、步进器连发、字母索引条 |
| `SoftTick` | `0.11f` / `16ms` | `feedback.softTick(scale)` | `0ms: LOW_TICK(0.16)` | 图表取消选中、高速连发尾段、液桥初段拉伸 |
| `ToggleOn` | `0.24f` / `34ms` | `feedback.toggle(true)` | `0ms: LOW_TICK(0.14) -> 11ms: CLICK(0.33)` | `MochiSwitch`、`MochiCheckbox` 勾选开启 |
| `ToggleOff` | `0.19f` / `32ms` | `feedback.toggle(false)` | `0ms: TICK(0.22) -> 10ms: LOW_TICK(0.14)` | `MochiSwitch`、`MochiCheckbox` 取消关闭 |
| `Snap` | `0.22f` / `28ms` | `feedback.perform(MochiSoundCue.Snap)` | `0ms: CLICK(0.30)` | 滑块归中/磁吸刻度落槽、底部面板档位吸附 |
| `PullOut` | `0.15f` / `22ms` | `feedback.perform(MochiSoundCue.PullOut)` | `0ms: LOW_TICK(0.19)` | 拖离滑块磁吸刻度或面板吸附槽 |
| `ThresholdActivate` | `0.26f` / `44ms` | `feedback.threshold(true)` | `0ms: QUICK_RISE(0.23) -> 20ms: CLICK(0.37)` | 下拉刷新达标、左滑操作武装、下拉呼出搜索达标 |
| `ThresholdDeactivate` | `0.16f` / `24ms` | `feedback.threshold(false)` | `0ms: QUICK_FALL(0.19)` | 松手前拖回阈值线以内解除武装 |
| `Rise` | `0.24f` / `50ms` | `feedback.perform(MochiSoundCue.Rise)` | `0ms: QUICK_RISE(0.25) -> 20ms: TICK(0.33)` | 长按弹出上下文菜单、聚光舞台浮起、滚动条长按抓起 |
| `Pickup` | `0.21f` / `30ms` | `feedback.perform(MochiSoundCue.Pickup)` | `0ms: LOW_TICK(0.15) -> 9ms: TICK(0.27)` | 列表拖拽排序拾起、可拖拽元素抓起 |
| `Settle` | `0.22f` / `38ms` | `feedback.perform(MochiSoundCue.Settle)` | `0ms: TICK(0.17) -> 14ms: THUD(0.30)` | 拖拽松手落位、菜单项确认、发送操作、主操作确认 |
| `Boundary` | `0.21f` / `28ms` | `feedback.boundary(impact)` | `0ms: THUD(0.34)`（`0.55..1.25x`） | 滑块端点、步进器上下限、非循环滚筒触边 |
| `LiquidCoalesce` | `0.19f` / `32ms` | `feedback.coalesce(velocity)` | `0ms: THUD(0.26)`（`0.70..1.15x`） | 液态玻璃组与融球靠近粘连融合 |
| `LiquidPinchOff` | `0.21f` / `32ms` | `feedback.pinchOff(velocity)` | `0ms: LOW_TICK(0.15) -> 14ms: TICK(0.33)`（`0.72..1.17x`） | 液态玻璃组与融球拉开毛细崩断 |
| `Success` | `0.32f` / `210ms` | `feedback.perform(MochiSoundCue.Success)` / `arrival(Success)` | `0ms: LOW_TICK(0.24) -> 72ms: CLICK(0.46)` | 密码解锁通过、验证码输满、传输完成 |
| `Warning` | `0.30f` / `185ms` | `feedback.perform(MochiSoundCue.Warning)` / `arrival(Warning)` | `0ms: THUD(0.40) -> 96ms: THUD(0.46)` | 警告横幅与操作提醒弹窗 |
| `Error` | `0.34f` / `180ms` | `feedback.perform(MochiSoundCue.Error)` / `arrival(Error)` | `0ms: CLICK(0.58) -> 62ms: CLICK(0.45) -> 124ms: THUD(0.34)` | 密码错误抖动拒绝、表单校验失败 |
| `Destructive` | `0.32f` / `82ms` | `feedback.perform(MochiSoundCue.Destructive)` | `0ms: CLICK(0.54) -> 18ms: THUD(0.50)` | 破坏性删除确认、长按蓄力满格确认 |

### `MochiFeedback`、`MochiSound` 与 `MochiSoundHaptics` 接口

`rememberMochiFeedback(profile: MochiHapticProfile = MochiHapticProfile.Inherit)` 为当前 `View` 解析 `MochiFeedback` 实例，当 `profile != MochiHapticProfile.Inherit` 时局部覆盖 `LocalMochiHapticSpec.current.profile`。在非 Compose 场景中，可直接基于 Android `View` 调用 `MochiFeedback.perform(view, cue, hapticSpec, soundSpec, scale, rate)`。

| 名称 | 值 | 说明 |
|---|---|---|
| `feedback.haptic` / `feedback.sound` | `MochiHaptic` / `MochiSound` | 底层触觉与音效控制器（关闭或预览编辑模式下为 `NoOp`） |
| `feedback.perform(cue, scale = 1f, rate = 1f)` | `Unit` | 通过共享语义节流门控后，同帧下发 `MochiSoundHaptics.effectFor(cue, scale)` 与 `sound.play(cue, scale, rate)` |
| `feedback.tap()` | `Unit` | 仅当 `haptic.spec.effectiveProfile == MochiHapticProfile.Rich` 时触发 `MochiSoundCue.Tap` |
| `feedback.toggle(checked)` | `Unit` | `checked` 为 `true` 时触发 `ToggleOn`，为 `false` 时触发 `ToggleOff` |
| `feedback.threshold(activated)` | `Unit` | `activated` 为 `true` 时触发 `ThresholdActivate`，为 `false` 时触发 `ThresholdDeactivate` |
| `feedback.tick(velocity = 0.45f, sharpness = 0.52f)` | `Unit` | 触发 `Tick`，将 `scale` 映射至 `0.55f..1.15f`、音高 `rate` 映射至 `0.94f..1.06f` |
| `feedback.softTick(scale = 1f)` | `Unit` | 按指定动态 `scale` 触发 `SoftTick` |
| `feedback.wheelTick(itemsPerSec)` | `Unit` | 随滚筒角速度升高收敛振幅（`0.14f..0.50f`）并同步调节锐度 |
| `feedback.stepperTick(accelFraction)` | `Unit` | 随 `0f..1f` 长按连发加速逐步减轻刻度力度，超过 `0.84f` 后切换为 `softTick()` |
| `feedback.chargeTick(progress)` | `Unit` | 随 `0f..1f` 长按蓄力进度逐步抬升刻度力度与锐度 |
| `feedback.boundary(impact = 0.5f)` | `Unit` | 触发 `Boundary`，将撞击强度映射至 `0.55f..1.25f` |
| `feedback.coalesce(velocity = 0.5f)` | `Unit` | 触发 `LiquidCoalesce`（`0.70f..1.15f` 缩放）；`liquidTension` 为 `false` 时静默 |
| `feedback.pinchOff(velocity = 0.5f)` | `Unit` | 触发 `LiquidPinchOff`（`0.72f..1.17f` 缩放）；`liquidTension` 为 `false` 时静默 |
| `feedback.arrival(kind = Subtle, isBanner = false)` | `Unit` | 浮层被动到达反馈（`Toast`、`Notification`、`CapsuleHud`），详见下方 `MochiFeedbackKind` |
| `feedback.cancel()` | `Unit` | 清空排队中的触觉事件并停止当前震动 |
| `MochiFeedback.NoOp` | `MochiFeedback` | 封装 `MochiHaptic.NoOp` 与 `MochiSound.NoOp` 的静默实例 |
| `MochiFeedback.perform(view, cue, hapticSpec, soundSpec, scale, rate)` | `Unit` | 面向非 Compose 调用点的命令式 `View` 触发入口 |

`MochiFeedbackKind`（`ui.feice.mochi.haptic`）控制顶部提示、横幅通知与顶部胶囊弹出时的被动到达反馈：

| 名称 | 值 | 说明 |
|---|---|---|
| `MochiFeedbackKind.Subtle` | 轻柔到达 | 若过去 `120ms` 内刚触发过主动触摸震动则自动静默合并；否则在 `isBanner = true` 时触发 `MochiHapticEffect.Selection` + `MochiSoundCue.Selection`（`0.72f` 缩放），`isBanner = false` 时仅触发纯震动 `MochiHapticEffect.LowTick` |
| `MochiFeedbackKind.Success` | 结果到达 | 下发被动 `MochiSoundCue.Success` 声震反馈 |
| `MochiFeedbackKind.Warning` | 结果到达 | 下发被动 `MochiSoundCue.Warning` 声震反馈 |
| `MochiFeedbackKind.Error` | 结果到达 | 下发被动 `MochiSoundCue.Error` 声震反馈 |
| `MochiFeedbackKind.None` | 静默 | 弹出时不触发震动与音效 |

`ui.feice.mochi.sound` 与 `ui.feice.mochi.haptic` 中的独立音效及波形检视辅助接口：

| 名称 | 值 | 说明 |
|---|---|---|
| `rememberMochiSound(spec = LocalMochiSoundSpec.current)` | `MochiSound` | 记住独立音效控制器（`MochiTheme.sound`、`MochiSound.NoOp`） |
| `sound.play(cue, dynamicScale = 1f, rate = 1f)` | `Boolean` | 播放 `cue` 对应的 3 个不连播微变体之一，成功下发返回 `true` |
| `cue.waveformTrace(context, bins = 72)` | `ImmutableList<Float>` | 从 `mochi-sound/${assetPrefix}_1.wav` 解码归一化至 `-1f..1f` 的峰值波形采样柱（`bins` 钳位至 `16..256`） |
| `cue.durationMillis(context)` | `Long` | 返回解码后的 WAV 实际毫秒时长（失败时回退至 `cue.durationMillis`） |
| `MochiSoundHaptics.effectFor(cue, scale = 1f)` | `MochiHapticEffect` | 构建与 `cue` 起音点对齐的 `MochiHapticEffect.SoundPaired` 触觉配方（`scale` 钳位至 `0.25f..1.5f`） |
| `MochiSoundHaptics.onsetMillis(cue)` | `IntArray` | 返回 `cue` 各触觉脉冲对应的起音毫秒时刻数组 |

## 独立触觉控制器（`MochiHaptic`、`MochiHapticCapabilities` 与 `MochiHapticEffect`）

需要单独触发纯震动效果（`microTick()`、`startLongPressCharge()`、`overscrollBounce()`、`heartbeat()`）、连续滑块纹理调制、读取马达硬件能力或下发自定义 `.he` / 包络波形而不播放音效时，使用 `MochiTheme.haptic` 或 `rememberMochiHaptic(spec = LocalMochiHapticSpec.current)`。

### `MochiHaptic` 方法

| 名称 | 值 | 说明 |
|---|---|---|
| `haptic.spec` / `haptic.capabilities` | `MochiHapticSpec` / `MochiHapticCapabilities` | 当前触觉规格与探测到的马达能力（关闭时为 `MochiHaptic.NoOp`） |
| `haptic.perform(effect)` | `Unit` | 将任意 `MochiHapticEffect` 送入语义门控与分层硬件后端链执行 |
| `haptic.tapOpen()` / `lightClick()` / `selection()` | `Unit` | 离散轻触瞬态（`tapOpen()` 仅在 `MochiHapticProfile.Rich` 下生效） |
| `haptic.microTick()` / `lowTick()` / `originCross()` | `Unit` | 细调微颗粒（`MicroTick`）、低频轻顿（`LowTick`）与越过零点刻度（`Tick(0.34f, 0.62f)`） |
| `haptic.tick(velocity = 0.45f, sharpness = 0.52f)` | `Unit` | 带速度与锐度参数的离散刻度震动 |
| `haptic.wheelTick(itemsPerSec)` / `stepperRepeatTick(accelFraction)` / `chargeTick(progress)` | `Unit` | 滚筒滚动、步进器长按连发与长按蓄力进度的动态刻度曲线 |
| `haptic.confirm()` / `heavyConfirm()` | `Unit` | 触发 `MochiHapticEffect.Click` 或 `MochiHapticEffect.HeavyClick` |
| `haptic.toggle(checked)` / `thresholdActivate()` / `thresholdDeactivate()` | `Unit` | 开关/复选框拨动瞬态与手势阈值越界提示 |
| `haptic.detentSnapIn()` / `detentPullOut()` | `Unit` | 磁吸凹槽落锁（`DetentSnap`）与脱槽（`DetentPullOut`） |
| `haptic.boundaryHit(impactVelocity = 0.5f)` | `Unit` | 物理边界止挡撞击（`Boundary`） |
| `haptic.liquidCoalesce(velocityFraction = 0.5f)` / `liquidPinchOff(velocityFraction = 0.5f)` | `Unit` | 纯震动表面张力融合与拉断（`!spec.liquidTension` 或明确识别为转子马达时静默） |
| `haptic.startLongPressCharge(durationMillis = 360)` / `longPressPop()` | `Unit` | 长按确认的渐强蓄力斜坡（`80..2000ms`）与满格释放瞬态 |
| `haptic.dragPickup()` / `dragDrop()` | `Unit` | 拖拽拾起（`DragPickup`）与落位（`DragDrop`） |
| `haptic.overscrollBounce(velocityFraction)` | `Unit` | 仅在线性马达且速度比例达到 `0.10f`（`Rich`）或 `0.14f`（`IosLike`）以上时触发越界回弹脉冲 |
| `haptic.success()` / `warning()` / `reject()` / `destructive()` / `heartbeat()` | `Unit` | 结果状态反馈（`Success`、`Warning`、`Error`、`Destructive`）及双搏 `Heartbeat` |
| `haptic.feedbackArrival(kind = Subtle, isBanner = false)` | `Unit` | 带 `120ms` 主动触摸去重窗口的纯震动被动到达反馈 |
| `haptic.updateContinuousTexture(intensity, sharpness = 0.5f, force = false)` | `Unit` | 在线性马达且满足 `spec.continuousTexture`、`Rich` 或 `force = true` 时持续调制微纹理流（`intensity <= 0.02f` 自动停止） |
| `haptic.stopContinuousTexture()` / `cancel()` | `Unit` | 停止连续纹理调制，或清空队列并取消所有正在执行的震动 |

### `MochiHapticCapabilities`

`MochiHaptic.capabilities` 暴露每个应用上下文探测一次的硬件能力信息：

| 名称 | 值 | 说明 |
|---|---|---|
| `hasVibrator` / `hasVibratePermission` | `Boolean` | 设备是否具备振动器，以及是否已授予 `android.permission.VIBRATE` 权限 |
| `hasLinearActuator` / `hasAmplitudeControl` | `Boolean` | 是否为线性马达（非转子马达）以及是否支持可变幅度控制 |
| `activeBackend` | `MochiHapticBackend` | `Auto` 策略下选定的主后端（`RichTap`、`XiaomiCrisp`、`AndroidComposition`、`Android16Envelope` 或 `SystemView`） |
| `supportsXiaomiCrisp` | `Boolean` | 是否支持已校验的小米 / HyperOS 原生清脆反馈常量 |
| `supportsRichTap` / `richTapRealtimeLoop` | `Boolean` | 是否支持 RichTap `.he` 播放及实时循环调制 |
| `supportsAndroid16Envelope` / `supportsResonantSweep` | `Boolean` | 是否支持 Android 16+（`API 36+`）包络效果及谐振频率扫频 |
| `supportsComposition` / `supportedPrimitivesMask` | `Boolean` / `Int` | 是否支持 API 30+ `VibrationEffect.Composition` 及支持的原语位掩码（`1..8`，可通过 `supportsPrimitive(primitiveId)` 查询） |
| `resonantFrequencyHz` / `qFactor` / `minFrequencyHz` / `maxFrequencyHz` / `maxAccelerationGs` | `Float` | 马达频响参数指标（系统未上报时为 `Float.NaN`） |

### `MochiHapticEffect` 与包络采样

`MochiHapticEffect`（`ui.feice.mochi.haptic`）是密封接口，涵盖内置离散单例（`Tap`、`MicroTick`、`LightClick`、`Selection`、`LowTick`、`Click`、`HeavyClick`、`ToggleOn`、`ToggleOff`、`ThresholdActivate`、`ThresholdDeactivate`、`DetentSnap`、`DetentPullOut`、`LongPressPop`、`DragPickup`、`DragDrop`、`Success`、`Warning`、`Error`、`Destructive`、`Heartbeat`）、带参效果（`Tick(velocity = 0.45f, sharpness = 0.52f)`、`Boundary(impactVelocity = 0.5f)`、`LiquidCoalesce(velocity = 0.5f)`、`LiquidPinchOff(velocity = 0.5f)`、`LongPressCharge(durationMillis = 360)`、`OverscrollBounce(velocity = 0.5f)`、`ContinuousTexture(intensity, sharpness = 0.5f)`）、声震配对配方（`SoundPaired`，由 `MochiSoundHaptics.effectFor` 生成）及两类自定义波形：
- `MochiHapticEffect.CustomHe(heJson: String, amplitude: Int = 255, freqOffset: Int = 0)`：RichTap `.he` JSON 载荷（`amplitude` 钳位至 `1..255`，`freqOffset` 钳位至 `-50..50`）。
- `MochiHapticEffect.CustomEnvelope(initialSharpness: Float, controlPoints: ImmutableList<MochiEnvelopePoint>)`：分段包络，`initialSharpness` 位于 `0f..1f`，每个 `MochiEnvelopePoint(intensity: Float, sharpness: Float, durationMillis: Long)` 的 `intensity` 与 `sharpness` 位于 `0f..1f` 且 `durationMillis > 0`，最后一个控制点的 `intensity` 必须归零（`0f`）。
- `MochiHapticEffect.envelopeTrace(intensityScale: Float = 1f, sharpnessBias: Float = 0f): Pair<Float, ImmutableList<MochiEnvelopePoint>>`：计算任意内置、声震配对或自定义效果的 `(initialSharpness, controlPoints)` 包络轨迹，便于绘制可视化曲线或诊断。

### 向后兼容包装器（`MochiHaptics`）

`rememberMochiHaptics(profile: MochiHapticProfile = MochiHapticProfile.Inherit)`（`ui.feice.mochi.utils.MochiHaptics`）封装了 `MochiHaptic`（`delegate: MochiHaptic`、`MochiHaptics.NoOp`）。该句柄仅驱动马达震动，不播放音效，也不会委托至 `MochiFeedback`；需要声震同步反馈时应使用 `MochiTheme.feedback` 或 `rememberMochiFeedback()`。

## 分层硬件路由与语义节流

在 `MochiHapticBackend.Auto`（或显式指定 `backendPolicy`）下，`MochiHaptic` 按 5 层硬件链路下发效果：

1. **第 1 层 — `XiaomiCrisp`（主线程原生清脆直通）**：在已校验的小米 / HyperOS 线性马达设备上（非未挂载焦点弹窗视图），符合条件的离散效果直接在宿主 `View` 上调用出厂标定的 `MiuiHapticFeedbackConstants`（`MESH_LIGHT`、`TAP_LIGHT`、`FLICK_LIGHT`、`SWITCH`），不附加最小时长下限；不支持的效果立即向下层硬件后端回退。
2. **第 2 层 — `RichTap`（`.he` 单次波形与实时循环）**：在支持 RichTap 的设备上，`MochiSoundHaptics` 声震配对配方与纯 `MochiHapticEffect` / `CustomHe` 载荷均下发对齐起音时刻的 `.he` JSON 波形（带缩放幅度与频率偏移）；当 `richTapRealtimeLoop` 可用时，`ContinuousTexture` 以 `10ms` 最小间隔实时调制 `.he` 连续颗粒环。
3. **第 3 层 — `AndroidComposition`（`VibrationEffect.Composition`，API 30+）**：针对短促清脆瞬态（`SoundPaired` 脉冲与离散 `MochiHapticEffect`）及 `ContinuousTexture` 微颗粒（`26ms` 间隔），按硬件支持的原语（`PRIMITIVE_TICK`、`LOW_TICK`、`CLICK`、`THUD`、`SPIN`、`QUICK_RISE`、`SLOW_RISE`、`QUICK_FALL`）与对齐声学起音点的 `pauseMillis` 间隔组合下发；缺少所需原语时向下一层回退，不强行退化为粗硬的 `CLICK`。
4. **第 4 层 — `Android16Envelope`（`API 36+` 包络构建器）**：在支持 `supportsAndroid16Envelope` 的 Android 16+ 马达上，为 `CustomEnvelope`、`LongPressCharge`、`OverscrollBounce`、`Heartbeat`、编译后的 `CustomHe` 回退以及上层未接管的配方生成分段强度/锐度包络（`MochiEnvelopePoint`）。
5. **第 5 层 — `AmplitudeWaveform`（API 26+）与预设 / `SystemView` 兜底**：在具备幅度控制的马达上合成多段 `VibrationEffect.createWaveform(timings, amplitudes, -1)` 包络；无幅度控制或缺少 `VIBRATE` 权限时，回退至 `VibrationEffect.createPredefined`（`EFFECT_HEAVY_CLICK` 严格仅用于 `Destructive` 与 `HeavyClick`）及 `View.performHapticFeedback`。

**按语义节流**：
- **连续刻度（`10ms` 入口门控 + 优先级有界队列）**：`Tick`、`SoftTick`、`MicroTick`、`LowTick` 与 `ContinuousTexture` 共用 `10ms` 最小触发间隔和 8 槽后台工作队列（`RANK_CRITICAL > RANK_STANDARD > RANK_TICK`）；排队超过 `36ms` 的陈旧刻度自动丢弃以保证高速滚筒与滑块不拖尾，而高优先级离散事件会驱逐排队刻度而不被丢弃。
- **边界止挡不应期（`24ms`）**：`Boundary` 与 `OverscrollBounce` 设有 `24ms` 不应期，防止触边微抖连续触发撞击。
- **同毫秒离散去重（`1ms`）**：同一语义键在 `1ms` 内的重复调用自动合并为单次触发，但不会吞掉紧随其后的 `Snap` 或 `Boundary` 等不同语义事件。

## 自定义 .he 与液态桥接追踪

### 自定义 `.he` 波形 DSL（`mochiHeEffect`）

`mochiHeEffect`（`ui.feice.mochi.haptic`）在 Kotlin 中直接构建 RichTap Version 1 `.he` JSON 字符串，无需手写 JSON。将生成的字符串传入 `MochiHapticEffect.CustomHe` 后，在 RichTap 设备上由原生引擎直接播放；在非 RichTap 设备上由 `MochiHaptic` 自动编译为 `Android16Envelope`、`AndroidComposition` 原语序列或 `AmplitudeWaveform` 分段波形执行。

```kotlin
import ui.feice.mochi.haptic.MochiHapticEffect
import ui.feice.mochi.haptic.mochiHeEffect
import ui.feice.mochi.theme.MochiTheme

val customLatchHe = mochiHeEffect(description = "MagneticLatch") {
    continuous(relativeTimeMillis = 0, durationMillis = 24, intensity = 36, frequency = 42) {
        point(timeMillis = 14, intensity = 0.85f, frequencyOffset = 10)
    }
    transient(relativeTimeMillis = 26, intensity = 58, frequency = 64)
}

val haptic = MochiTheme.haptic
// 在手势回调中触发：
// haptic.perform(MochiHapticEffect.CustomHe(heJson = customLatchHe, amplitude = 220, freqOffset = 0))
```

`mochiHeEffect`、`MochiHeBuilderScope` 与 `MochiHeCurveScope` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `description` | `String` | `"MochiHaptic"` | 写入 `.he` Version 1 头部的描述元数据（`mochiHeEffect` 至少需包含一个事件） |
| `transient.relativeTimeMillis` | `Int` | `0` | 瞬态事件起始相对毫秒偏移（`>= 0`） |
| `transient.intensity` | `Int` | `70` | 瞬态强度（`0..100`） |
| `transient.frequency` | `Int` | `55` | 瞬态锐度/频率参数（`0..100`） |
| `continuous.relativeTimeMillis` | `Int` | `0` | 连续事件起始相对毫秒偏移（`>= 0`） |
| `continuous.durationMillis` | `Int` | 必填 | 连续包络时长（毫秒），自动钳位至 `15..5000` |
| `continuous.intensity` | `Int` | `65` | 连续事件基准强度（`0..100`） |
| `continuous.frequency` | `Int` | `45` | 连续事件基准频率（`0..100`） |
| `continuous.curve` | `(MochiHeCurveScope.() -> Unit)?` | `null` | 可选包络曲线构建块（自动归一化首尾点强度为 `0f`，控制点上限 16 个） |
| `point.timeMillis` | `Int` | 必填 | 控制点在 `0..durationMillis` 内的相对毫秒时刻 |
| `point.intensity` | `Float` | 必填 | 包络相对强度倍率（`0f..1f`） |
| `point.frequencyOffset` | `Int` | `0` | 相对频率偏移（`-100..100`） |

### 液态表面张力追踪器（`MochiLiquidBridgeTracker`）

`rememberMochiLiquidBridgeTracker`（`ui.feice.mochi.effect.metaball`）跨动画帧追踪圆角矩形对之间的液桥状态，内部自动将 `haptic` 与 `rememberMochiSound()` 组合为 `MochiFeedback`，同步驱动粘连（`coalesce`）、拉拽张力刻度与崩断（`pinchOff`）声震。请在手势协程或帧循环中调用 `onPairFrame`，勿在 `DrawScope` 内调用：

```kotlin
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import ui.feice.mochi.effect.metaball.rememberMochiLiquidBridgeTracker

val bridgeTracker = rememberMochiLiquidBridgeTracker()

LaunchedEffect(dragging) {
    var prevNanos = 0L
    while (dragging) {
        withFrameNanos { nowNanos ->
            val dtSec = if (prevNanos == 0L) 0f else (nowNanos - prevNanos) / 1_000_000_000f
            prevNanos = nowNanos
            bridgeTracker.onPairFrame(
                a = blobARect,
                radiusA = blobARect.height * 0.5f,
                b = blobBRect,
                radiusB = 20.dp.value * density,
                fusePx = fuseRadiusPx,
                dtSec = dtSec,
            )
        }
    }
    bridgeTracker.reset()
}
```

`rememberMochiLiquidBridgeTracker` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `maxItems` | `Int` | `12` | 拓扑位图追踪的最大元素数量（内部钳位至 `2..16`） |
| `haptic` | `MochiHaptic` | `rememberMochiHaptic()` | 在追踪器内部与 `rememberMochiSound()` 配对的触觉控制器 |

`MochiLiquidBridgeTracker` 方法：

| 名称 | 值 | 说明 |
|---|---|---|
| `onPairFrame(a, radiusA, b, radiusB, fusePx, dtSec)` | `Unit` | 计算圆角矩形 `a` 与 `b` 之间的二次多项式 `smin` 鞍点有向距离：靠近越过 `-1.0dp` 触发 `coalesce`，液颈拉伸区间内随张力递增输出渐密刻度，拉开越过 `+1.5dp` 触发 `pinchOff`（单帧 `> 48dp` 布局跳变自动静默重锁；事件最小间隔 `28ms`） |
| `invalidateItem(index, count)` | `Unit` | 元素重排或移除后，清除 `count` 个元素中与 `index` 关联的所有配对初始化状态 |
| `reset()` | `Unit` | 重置全部配对的初始化位与液桥连接位 |
