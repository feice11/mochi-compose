# Android 版本支持

Mochi 全模块（`mochi-compose`、`mochi-icons`、`mochi-ios`、`mochi-nothing`）统一要求 `minSdk = 23`（Android 6.0）、`compileSdk = 36`。所有组件、G2 连续曲率圆角、物理弹簧动画、手势交互、导航栈、面板与主题令牌在 API 23 及以上全部保持 100% 功能一致；依赖高版本图形、色彩或触觉接口的效果会在新系统上自动开启，并在旧系统上逐级回退，业务代码无需编写 `Build.VERSION.SDK_INT` 分支。

## 版本能力总览

| Android 版本 | 支持的原生能力与视觉效果 | 低版本回退策略 |
|---|---|---|
| **Android 16**（API 36） | `MochiHaptic` 原生包络触感引擎：`BasicEnvelopeBuilder` 分段线性强度/锐度包络、`VibratorEnvelopeEffectInfo` 动态控制点时长钳位、基于硬件真实谐振点 $f_0$ 的 `WaveformEnvelopeBuilder` 谐振扫频，以及多原语 `Composition.DELAY_TYPE_RELATIVE_START_OFFSET` 精确时间轴编排 | 若设备内置 RichTap / IEEE 2861.3 `HapticPlayer` 则优先直连 `.he` 引擎；其余 API 30–35 设备回退至扣减实测时长的 `VibrationEffect.Composition` |
| **Android 14–15**（API 34–35） | 预测性返回同时支持应用内跟手进度与系统级返回动画；线性马达谐振频率（`resonantFrequency`）与品质因数（`qFactor`）硬件遥测；视图触感回退补齐 `SEGMENT_TICK`、`SEGMENT_FREQUENT_TICK`、`TOGGLE_ON` / `TOGGLE_OFF`、`GESTURE_THRESHOLD_ACTIVATE` / `DEACTIVATE`、`DRAG_START` | API 33 保留应用内预测性返回跟手动画，视图触感回退至 API 30 标准常量 |
| **Android 13**（API 33） | 完整 AGSL 运行时着色器管线：三段式 `MochiGlass` 液态玻璃与多块光滑并集、融球颈部与色彩混合着色器（含单遍 `MOCHI_SINGLE_PASS_AGSL`）、带抖动的解析圆角矩形高斯阴影着色器、单遍解析距离场主题揭开挖洞着色器（`MochiThemeRevealHost`）、顶栏 `GradientBlur`（`mochiScrollEdgeBlur`）与四边渐进模糊（`mochiProgressiveBlur`）的多级 `ProgressivePyramid` 真实空间变半径模糊、菜单透镜位移（`MenuLens`）及 `MochiIntensitySlider` 场着色器；`Vibrator.vibrate(effect, VibrationAttributes)` 原生 `USAGE_TOUCH` 分发；应用内预测性返回跟手动画 | API 31–32 下 `GradientBlur` 与 `mochiProgressiveBlur` 改走 `RenderEffect` 模糊加平滑渐变遮罩，`MochiGlass` 使用 `RenderEffect` 模糊加面色矩阵（无折射与光滑并集），融球直接绘制清晰 G2 轮廓，主题揭开使用 G2 路径加 `BlurMaskFilter` 挖洞，圆角矩形阴影使用 `Paint.setShadowLayer` |
| **Android 12–12L**（API 31–32） | Monet 壁纸动态取色（`ColorSchemeMode.Monet*`）与硬件 `RenderEffect` 高斯模糊：`MochiScrollEdge` / `mochiScrollEdgeBlur`（`Frosted` 降采样 `RenderEffect` + 饱和度矩阵；`GradientBlur` `RenderEffect` + 平滑渐变遮罩）、`mochiProgressiveBlur`（`TileMode.CLAMP` `RenderEffect` + 平滑透明度遮罩）、内容过渡（`mochiBlur`、`mochiAxisBlur`、`MochiBlurCrossfade`、`MochiBlurText`、`MochiCounterText`、`MochiBlurPortal`、`MochiBlurRevealText`、`MochiMotionTicker`、`MochiProgressiveImage`）、`mochiVelocityBlur`、毛玻璃背景浮层（`MochiSpotlightStage`、`MochiLightbox`、`MochiFocusLens`、`MochiBlurSheet`、`MochiCapsuleHudHost`、`MochiDepthStack`、`MochiSearchOverlay`）、`MochiThemeRevealState.crossfade`、共享顶栏过渡模糊、`MochiGlassGroup` 子项内容模糊及 `MochiVibrant` 背景模糊；`MochiGlass` 系统模糊加浅/深色面色矩阵；物理屏幕圆角（`WindowInsets.getRoundedCorner`）；`VibratorManager` + `CombinedVibration` 携带 `USAGE_TOUCH` 的多原语组合及 `PRIMITIVE_LOW_TICK` / `THUD` / `SPIN` | Android 11 及以下（API <= 30）下顶栏 `MochiScrollEdge` 回退为 `MochiTopBarStyle.SolidFade`，`mochiProgressiveBlur` 与 `mochiVelocityBlur` 原样绘制，毛玻璃背景浮层回退为实色或半透明遮罩，`MochiGlass` 绘制 `fallbackColor` 纯色，内容过渡保留缩放/位移/淡入淡出（不模糊），`Monet*` 模式使用 `ThemeController.keyColor`，侧推与面板转场采用内置圆角（`28dp` / `32dp` / `24dp`） |
| **Android 9–11**（API 28–30） | 任意路径与圆角矩形硬件柔和阴影（`Paint.setShadowLayer`，API 28+）及面板透明导航栏分隔线（API 28+）；`MochiVibrant` 离屏色矩阵滤镜、线性扩展 sRGB 平滑渐变（`MochiSmoothGradient`）、`VibrationEffect.createPredefined`（API 29+）及关闭系统栏强制对比度遮罩（`mochiEnableEdgeToEdge`，API 29+）；基础 5 原语 `Composition` 与 `CONFIRM` / `REJECT` 视图触感（API 30+） | API 28 以下 `drawMochiShadow` 用 4 圈由内向外渐淡的同心胶囊环模拟柔和投影；API 29 以下 `MochiVibrant` 按常规前景色绘制且 `MochiSmoothGradient` 在标准 sRGB 插值；API 30 以下触感回退至 API 26–29 波形或视图常量 |
| **Android 6.0–8.1**（API 23–27） | 全部组件布局、连续圆角、物理弹簧、手势及合成界面音效（`MochiSound`，PCM `AudioTrack` 在全部 API 23+ 设备可用）100% 可用；Android 8.0+（API 26+）支持 `PixelCopy` 窗口截图主题揭开（`MochiThemeRevealHost`）、广色域窗口（`COLOR_MODE_WIDE_COLOR_GAMUT`）、线性马达幅度波形控制及 `MochiDate` / `MochiTime` 的 `java.time` 互转扩展 | API 26 以下 `MochiThemeRevealHost` 直接即时切换主题，`MochiDate` 与 `MochiTime` 独立运行无需 `java.time`，触觉使用 `LONG_PRESS`、`CLOCK_TICK`、`VIRTUAL_KEY` |

## 按子系统划分的降级细节

### 材质、着色器与模糊（`MochiGlass`、`MochiScrollEdge`、`MochiGraphics`）

- **液态玻璃（`MochiGlass`）**：Android 13+（API 33+）运行完整 AGSL 三段管线（超圆 SDF、多项式光滑并集、13 点下采样模糊金字塔、内外折射、边缘渗色、描边与漫反射高光、染色及按压光晕）；Android 12（API 31–32）通过 `RenderEffect` 执行高斯模糊并叠加浅/深色面色矩阵（`MochiGlassBlobs` 按独立块分别绘制）；Android 11 及以下或未提供 `MochiBackdrop` 时统一绘制 `MochiGlass.fallbackColor(dark)` 纯色。
- **滚动边缘、渐进与内容模糊**：硬件 `RenderEffect` 模糊自 Android 12+（API 31+，后台通过 `MochiBlurWarmup` 预热）起全面启用，覆盖顶栏 `MochiScrollEdge` / `mochiScrollEdgeBlur`（`Frosted` 在 API 31+ 走降采样 `RenderEffect` + 饱和度矩阵；`GradientBlur` 在 API 33+ 走多级 `ProgressivePyramid` 真实空间变半径模糊，在 API 31–32 走 `RenderEffect` + 平滑渐变遮罩）、四边渐进模糊 `mochiProgressiveBlur`（API 33+ 走 `ProgressivePyramid`，API 31–32 走 `TileMode.CLAMP` `RenderEffect` + 平滑透明度遮罩）、内容过渡（`mochiBlur`、`mochiAxisBlur`、`MochiBlurCrossfade`、`MochiBlurVisibility`、`MochiBlurPortal`、`MochiBlurRevealText`、`MochiMotionTicker`、`MochiProgressiveImage`）、`mochiVelocityBlur`、`MochiVibrant`、`MochiThemeRevealState.crossfade`，以及毛玻璃背景浮层（`MochiSpotlightStage`、`MochiLightbox`、`MochiFocusLens`、`MochiBlurSheet`、`MochiCapsuleHudHost`、`MochiDepthStack`、`MochiSearchOverlay`）。在 Android 11 及以下（API <= 30），顶栏 `MochiScrollEdge` 自动回退至 `MochiTopBarStyle.SolidFade`，`mochiProgressiveBlur` 与 `mochiVelocityBlur` 原样绘制，毛玻璃浮层回退为实色或半透明遮罩。
- **全局图形档位联动（`MochiGraphics`）**：即使运行在 Android 13+ 上，将 `MochiGraphics.level` 设为 `MochiGraphicsLevel.Mid` 也会主动关闭 AGSL 着色器（液态玻璃与融球走纯色路径）并关闭主题揭开羽化，同时保留系统模糊与柔和阴影以降低功耗；系统版本本身不支持的能力不会因调高档位而强行开启。

### 阴影与广色域色彩（`MochiShadows`）

- **三级阴影渲染（`drawMochiShadow`）**：
  - **API 33+**：圆角矩形与胶囊阴影由单遍 AGSL 着色器计算「圆角矩形卷积高斯」解析近似并叠加 `±0.5/255` 抖动消除色带，尺寸与圆角逐帧变化时零纹理分配。
  - **API 28–32**（以及 API 33+ 上的任意 `Path` 重载）：使用硬件加速 `Paint.setShadowLayer` 绘制双层环境影与接触影。
  - **API 23–27**：按外接矩形绘制 4 层外扩渐淡的胶囊环，保证开关拇指、标签栏与菜单面板仍具备清晰层次。
- **广色域与抗色带平滑渐变**：API 26+ 默认在支持的广色域屏幕上启用 `COLOR_MODE_WIDE_COLOR_GAMUT` 保留 Display P3 内容色彩；API 29+ `MochiSmoothGradient` 的 16 段色标在 `LinearExtendedSrgb` 空间插值，消除 8 位量化折线。

### 屏幕圆角、返回手势与自适应触感（`MochiScreenCorners`、`MochiHaptic`）

- **屏幕物理圆角**：Android 12+（API 31+）通过 `WindowInsets.getRoundedCorner` 读取设备四个角的真实物理像素半径（横竖屏旋转自动刷新），供页面转场、半屏悬浮面板与 `MochiThemeRevealHost` 揭开洞口生成同心 G2 轮廓；API 30 及以下返回 `MochiScreenCorners.None`，导航与面板转场自动采用内置圆角半径。
- **五层自适应触感（`MochiHaptic`）**：按硬件能力自动匹配五层驱动链路——（1）小米 MIUI / HyperOS 线性马达免权限直通 `MiuiHapticFeedbackConstants` 静态高清常量（速度调制与自定义强度/锐度偏置自动让渡给动态引擎）；（2）系统内置 IEEE 2861.3 `android.os.HapticPlayer`（覆盖澎湃 MiHaptic、OPPO/一加 O-Haptics、vivo OriginOS）或宿主 `RichTapUtils` 播放 `.he` 动态包络；（3）Android 16（API 36）`BasicEnvelopeBuilder` 与 `WaveformEnvelopeBuilder` 谐振扫频；（4）Android 11+（API 30–36）多原语 `VibrationEffect.Composition`（API 31–32 通过 `VibratorManager` 补齐 `USAGE_TOUCH`，自动绕开魅族 Flyme `mEngine` 虚报原语）及 API 26–29 预置/短波形；（5）未声明 `VIBRATE` 权限或旧设备回退至 `View.performHapticFeedback`，并在无幅度控制的转子马达上自动静默 `MicroTick`、`OverscrollBounce` 与连续纹理。详见 [触感反馈](haptics.md)。

## API 静态检查

所有高版本平台调用通过 `SDK_INT` 判断与 `@RequiresApi` 隔离，在 `minSdk = 23` 下 Android Lint 的 `NewApi` 检查保持零告警。修改涉及平台 API 的代码后，可执行以下命令验证：

```bash
./gradlew :mochi-compose:lintRelease
```
