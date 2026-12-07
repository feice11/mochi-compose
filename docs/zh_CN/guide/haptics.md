# 触感与音效反馈

统一感官反馈入口位于 `ui.feice.mochi.haptic`（`MochiFeedback`、`MochiHaptic`），原创物理建模音效引擎位于 `ui.feice.mochi.sound`（`MochiSound`），液态桥接追踪器位于 `ui.feice.mochi.effect.metaball`，兼容句柄位于 `ui.feice.mochi.utils`（`MochiHaptics`）。

Mochi 对标 iOS Taptic Engine 的克制分层手感：
- **日常操作轻巧有区分**：默认 `IosLike` 档位下，普通按钮、导航栏图标与列表跳转行保持安静，不发无脑短震；分段切换、标签栏切换、日历与色板选色触发轻盈的 `Selection`；数字键盘、清除输入与移除标签触发 `Light`；开关、吸附、手势阈值、长按起势与拖拽落定各自具备独立包络与原语组合。
- **强震仅留给关键时刻**：重振幅与低频冲击仅用于错误拒绝（`Error`）与破坏性确认（`Destructive`）。
- **声震同帧对齐**：每个语义档同时定义匹配的触感与原创材质音效（玻璃、硬木、聚碳酸酯键帽物理模态合成，每档内置 3 个不连播微变体），由 `MochiFeedback.perform(cue)` 同帧下发（触发时差 `< 1ms`），轻重与速度缩放保持一致。

## 统一入口与主题配置

在根部 `MochiTheme` 配置 `hapticSpec` 与 `soundSpec`，组件内统一调用 `MochiTheme.feedback.perform(...)` 或 `rememberMochiFeedback()`：

```kotlin
import ui.feice.mochi.haptic.MochiFeedback
import ui.feice.mochi.haptic.MochiHapticScope
import ui.feice.mochi.haptic.MochiHapticSpec
import ui.feice.mochi.sound.MochiSoundScope
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.theme.MochiTheme

MochiTheme(
    colors = colors,
    hapticSpec = MochiHapticSpec.Default,
    soundSpec = MochiSoundSpec.Default,
) {
    val feedback = MochiTheme.feedback
    feedback.perform(MochiFeedback.Selection)
    feedback.perform(MochiFeedback.toggle(checked = true))

    // 局部子树调整触感或静音音效
    MochiHapticScope(spec = MochiHapticSpec.Gentle) {
        MochiSoundScope(spec = MochiSoundSpec.Off) {
            /* 子树组件自动读取局部配置 */
        }
    }
}
```

## 触感规格（`MochiHapticSpec`）与音效规格（`MochiSoundSpec`）

| 规格与参数 | 默认值 | 说明 |
|---|---|---|
| `MochiHapticSpec.profile` | `MochiHapticProfile.IosLike` | `IosLike`（默认，普通轻点静默）、`Rich`（额外开启普通轻点 `Tap`、连续纹理与低阈值越界回弹）、`Off`、`Inherit` |
| `MochiHapticSpec.intensityScale` | `1.0f` | 全局振幅倍率，自动钳位至 `0.2f..1.5f` |
| `MochiHapticSpec.sharpnessBias` | `0.0f` | 全局锐度偏置，自动钳位至 `-0.5f..0.5f` |
| `MochiHapticSpec.liquidTension` | `true` | 是否开启液态玻璃与融球主动拖拽粘连（`Coalesce`）及拉断（`PinchOff`）反馈 |
| `MochiHapticSpec.continuousTexture` | `false` | 是否在线性马达上开启无刻度连续滑动微纹理 |
| `MochiHapticSpec.backendPolicy` | `MochiHapticBackend.Auto` | 后端策略：`Auto`、`XiaomiCrisp`、`RichTap`、`Android16Envelope`、`AndroidComposition`、`SystemView` |
| `MochiHapticSpec.respectSystemSettings` | `true` | 遵循系统触感反馈开关；试听实验室可置 `false` |
| `MochiSoundSpec.enabled` | `true` | 是否开启配套音效 |
| `MochiSoundSpec.volumeScale` | `1.0f` | 全局音量倍率，自动钳位至 `0f..1.5f`（叠加以各档克制的 `0.14..0.42` 基准增益） |
| `MochiSoundSpec.respectSystemSettings` | `true` | 自动遵循系统「触摸提示音」开关、静音/振动铃声模式与勿扰模式 |

## 统一语义分档（`MochiFeedbackCue`）

| 语义档 | 快捷常量 / 工厂 | 触感原语组合（API 30+） | 配套音效材质 | 典型交互组件 |
|---|---|---|---|---|
| `Tap` | `MochiFeedback.Tap` | `TICK(0.18)`（仅 `Rich` 档生效） | 轻哑光键帽微触 | 普通按钮、导航栏按钮、普通列表行 |
| `Selection` | `MochiFeedback.Selection` | `TICK(0.22)` | 温润硬木轻叩 | 分段控件、底栏标签、筛选芯片、日历选日、色板选色 |
| `Light` | `MochiFeedback.Light` | `TICK(0.24)` | 清脆 PBT 键帽短促瞬态 | 数字键盘按键、输入框清除、密码显隐、移除芯片 |
| `Micro` | `MochiFeedback.Micro` | `LOW_TICK(0.14)` | 极轻拨片微响 | 滑块细调纹理（转子马达静默） |
| `Tick(v, s)` | `MochiFeedback.tick` / `wheelTick` / `stepperTick` | `LOW_TICK` 或 `TICK(0.16..0.34)` | 硬木棘轮轻拨 | 滚筒选择器、刻度滑块、步进器连发、索引条、按住滑选 |
| `SoftTick` | `MochiFeedback.SoftTick` | `LOW_TICK(0.18)` | 低频木质轻顿 | 图表取消选中、高速连发尾段 |
| `ToggleOn` | `MochiFeedback.ToggleOn` | `LOW_TICK(0.20) -> 16ms -> CLICK(0.32)` | 双音上扬机械拨入 | `MochiSwitch`、`MochiCheckbox` 开启 |
| `ToggleOff` | `MochiFeedback.ToggleOff` | `TICK(0.22) -> 14ms -> LOW_TICK(0.18)` | 双音下行松脱回落 | `MochiSwitch`、`MochiCheckbox` 关闭 |
| `Snap` | `MochiFeedback.Snap` | `LOW_TICK(0.18) -> 12ms -> TICK(0.30)` | 磁吸落槽轻扣 | 滑块刻度归中、面板档位停靠 |
| `PullOut` | `MochiFeedback.PullOut` | `TICK(0.20)` | 轻微脱槽分离 | 滑块脱离吸附凹槽 |
| `ThresholdActivate` | `MochiFeedback.ThresholdActivate` | `QUICK_RISE(0.30) -> 18ms -> CLICK(0.36)` | 上行蓄势越界 | 下拉刷新达标、左滑操作武装、下拉呼出搜索 |
| `ThresholdDeactivate` | `MochiFeedback.ThresholdDeactivate` | `LOW_TICK(0.18)` | 下行退回取消 | 未松手拖回安全区解除阈值 |
| `Rise` | `MochiFeedback.Rise` | `QUICK_RISE(0.34) -> 20ms -> CLICK(0.38)` | 玻璃谐振轻浮起势 | 长按呼出上下文菜单、聚光浮起、滚条抓起 |
| `Pickup` | `MochiFeedback.Pickup` | `QUICK_RISE(0.30)` | 轻盈拾起泛音 | 列表拖拽排序抓起、融球拖拽抓起 |
| `Settle` | `MochiFeedback.Settle` | `LOW_TICK(0.24) -> 16ms -> TICK(0.20)` | 温润落槽安顿 | 拖拽松手入位、菜单项确认、消息发送、主操作确认 |
| `Boundary(v)` | `MochiFeedback.boundary(v)` | `THUD(0.20..0.52) + TICK` | 阻尼壳体止挡 | 滑块两端、步进器上下限、非循环滚筒触顶底 |
| `Coalesce(v)` | `MochiFeedbackCue.Coalesce(v)` | `THUD(0.24..0.44) -> LOW_TICK` | 水滴表面张力上掠融合 | 液态玻璃组与融球主动靠近粘连 |
| `PinchOff(v)` | `MochiFeedbackCue.PinchOff(v)` | `QUICK_FALL(0.26..0.46) -> CLICK` | 液颈毛细回弹拉断 | 液态玻璃组与融球主动拉开分离 |
| `Success` | `MochiFeedback.Success` | `TICK(0.26) -> 68ms -> CLICK(0.38)` | 清透硼硅玻璃五度双音 | 密码解锁通过、验证码输满、下载完成 |
| `Warning` | `MochiFeedback.Warning` | `CLICK(0.36) -> 86ms -> CLICK(0.32)` | 木质双拍警示 | 警告横幅与操作提醒 |
| `Error` | `MochiFeedback.Error` | `CLICK(0.54) -> CLICK(0.42) -> LOW_TICK(0.28)` | 短促三连下行阻尼顿挫 | 密码错误摇头、校验拒绝 |
| `Destructive` | `MochiFeedback.Destructive` | `THUD(0.58) -> 24ms -> QUICK_FALL(0.52)` | 低沉干脆确认落锤 | 删除行/对话框破坏性按钮、长按蓄力满格确认 |

## 分层硬件回退与语义节流

1. **小米 / HyperOS 原生清脆直通**：在小米线性马达真机（`Auto` 模式、常规强度）下直接调用 `MiuiHapticFeedbackConstants` 原生清脆效果（如 `MESH_LIGHT`、`TAP_LIGHT`、`FLICK_LIGHT`、`SWITCH`），不加时长下限、不加粗震兜底。
2. **Android 11+ `VibrationEffect.Composition`**：优先按硬件支持的 `PRIMITIVE_TICK / LOW_TICK / CLICK / THUD / SPIN / QUICK_RISE / SLOW_RISE / QUICK_FALL` 与精确原语间隔（`pauseMillis`）组合下发；不支持 `THUD` / `QUICK_FALL` 时绝不硬塞 `CLICK`，而是回退到下一层幅度波形。
3. **API 26+ `AmplitudeWaveform`**：在支持幅度控制但缺少对应原语的马达上，使用短促分段 `VibrationEffect.createWaveform(timings, amplitudes, -1)` 还原包络层次。
4. **预设与系统视图兜底**：仅在无幅度控制时回退 `VibrationEffect.createPredefined`（`EFFECT_HEAVY_CLICK` 严格只留给 `Destructive` / `HeavyClick`）及 `View.performHapticFeedback` 清脆常量链。
5. **按语义节流**：连续 `Tick`（滑块、滚筒、索引条）采用单一 `10ms` 入口门控 + 8 槽有界队列，保证连续拨动 1:1 跟手不丢步；同一毫秒重复离散触发自动合并去重，但绝不吞掉紧随其后的 `Snap` 或 `Boundary`。

## 自定义 `.he` 与液态桥接追踪

需要单独控制连续纹理或自定义 RichTap `.he` 波形时，仍可访问 `MochiTheme.haptic` 与 `mochiHeEffect` DSL；自定义液态玻璃或融球交互可使用 `rememberMochiLiquidBridgeTracker()`，自动通过 `MochiFeedback` 同步驱动粘连与拉断声震。向后兼容句柄 `rememberMochiHaptics()` 完整保留，底层统一委托至 `MochiFeedback`。
