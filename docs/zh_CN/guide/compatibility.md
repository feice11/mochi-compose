# Android 版本支持

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/compatibility.md)

四个发布模块均使用 `minSdk = 23` 和 `compileSdk = 36`。Mochi 运行时根据系统和硬件能力选择渲染与触觉反馈路径。

## 版本能力总览

| Android 版本 | 支持的原生能力与视觉效果 | 低版本回退策略 |
|---|---|---|
| **Android 14+**（API 34+） | 系统预测性返回进度与 `SEGMENT_TICK`、`GESTURE_THRESHOLD_ACTIVATE` 触觉反馈 | 旧系统使用应用内返回进度与较早的反馈常量 |
| **Android 13**（API 33） | 完整 AGSL 运行时着色器管线：三段式 `MochiGlass` 液态玻璃与多块光滑并集、融球颈部与色彩混合着色器、带抖动的解析圆角矩形高斯阴影着色器、单遍解析距离场主题揭开挖洞着色器（`MochiThemeRevealHost`）、顶栏滚动边缘模糊（`MochiScrollEdge` / `mochiScrollEdgeBlur` 均匀模糊与阴影边变半径模糊）、四边渐进模糊（`mochiProgressiveBlur`）、菜单透镜位移（`MenuLens`）及 `MochiIntensitySlider` 场着色器；`VibrationEffect.Composition` 硬件触觉原语（配 `USAGE_TOUCH`）；应用内预测性返回跟手动画 | 详见下方 API 31–32 分项回退 |
| **Android 12–12L**（API 31–32） | 硬件 `RenderEffect` 高斯模糊：内容模糊替换（`MochiBlurCrossfade`、`MochiBlurText`、`MochiCounterText`）、主题原位模糊切换（`MochiThemeRevealState.crossfade`）、共享顶栏过渡模糊、`MochiGlassGroup` 子项内容模糊及 `MochiVibrant` 背景模糊；`MochiGlass` 渲染系统模糊加配方浅/深色面色矩阵；Monet 壁纸动态取色（`ColorSchemeMode.Monet*`）；物理屏幕圆角（`WindowInsets.getRoundedCorner`） | `MochiGlass` 按融合后的矢量轮廓裁剪系统模糊，无折射；顶栏 `MochiScrollEdge` 回退为 `SolidFade`（不透明底色平滑渐隐），`mochiProgressiveBlur` 原样绘制；融球在 G2 轮廓之间绘制矢量连接；主题揭开回退为 G2 路径加 `BlurMaskFilter` 挖洞；圆角矩形阴影使用 `Paint.setShadowLayer`；触觉使用系统反馈常量 |
| **Android 9–11**（API 28–30） | 任意路径与圆角矩形硬件柔和阴影（`Paint.setShadowLayer`，API 28+）及面板透明导航栏分隔线（API 28+）；`MochiVibrant` 离屏色矩阵滤镜、线性扩展 sRGB 平滑渐变（`MochiSmoothGradient`）及关闭系统栏强制对比度遮罩（`mochiEnableEdgeToEdge`，API 29+）；`HapticFeedbackConstants.CONFIRM` 确认触感（API 30+） | `MochiGlass` 绘制 `fallbackColor` 纯色；内容模糊替换保留缩放、位移与淡入淡出（不模糊）；`Monet*` 模式使用 `ThemeController.keyColor`；无物理屏幕圆角时侧推与面板转场采用内置圆角（如 `28dp` / `32dp` / `24dp`） |
| **Android 6.0–8.1**（API 23–27） | Android 8.0+（API 26+）支持 `PixelCopy` 窗口截图主题揭开（`MochiThemeRevealHost`）、广色域窗口（`COLOR_MODE_WIDE_COLOR_GAMUT`）及 `MochiDate` / `MochiTime` 的 `java.time` 互转扩展 | API 28 以下 `drawMochiShadow` 用 4 圈由内向外渐淡的同心胶囊环模拟柔和投影；API 29 以下 `MochiVibrant` 按常规前景色绘制；API 26 以下 `MochiThemeRevealHost` 直接即时切换主题，`MochiDate` / `MochiTime` 独立运行无需 `java.time`；触觉使用 `LONG_PRESS`、`CLOCK_TICK`、`VIRTUAL_KEY` |

## 按子系统划分的降级细节

### 材质、着色器与模糊（`MochiGlass`、`MochiScrollEdge`、`MochiGraphics`）

- **液态玻璃（`MochiGlass`）**：Android 13+（API 33+）运行完整 AGSL 三段管线（超圆 SDF、多项式光滑并集、13 点下采样模糊金字塔、内外折射、边缘渗色、描边与漫反射高光、染色及按压光晕）；Android 12（API 31–32）通过 `RenderEffect` 执行高斯模糊并叠加浅/深色面色矩阵（`MochiGlassBlobs` 将各块和融球颈合并后统一裁剪）；Android 11 及以下或未提供 `MochiBackdrop` 时统一绘制 `MochiGlass.fallbackColor(dark)` 纯色。
- **滚动边缘与内容模糊**：内容过渡（`MochiBlurCrossfade`、`MochiBlurVisibility`）、`MochiVibrant` 背景模糊与主题 `crossfade` 从 Android 12（API 31+）起启用硬件 `RenderEffect` 模糊（后台通过 `MochiBlurWarmup` 预编译着色器）。顶栏滚动边缘模糊（`mochiScrollEdgeBlur`，含 `Frosted` 均匀模糊与 `GradientBlur` 变半径模糊）及四边渐进模糊（`mochiProgressiveBlur`）基于 API 33 图层管线实现，在 Android 12 及以下顶栏自动回退至 `MochiTopBarStyle.SolidFade`。
- **全局图形档位联动（`MochiGraphics`）**：即使运行在 Android 13+ 上，将 `MochiGraphics.level` 设为 `MochiGraphicsLevel.Mid` 也会主动关闭 AGSL 着色器并关闭主题揭开羽化，同时保留系统模糊与柔和阴影以降低功耗；系统版本本身不支持的能力不会因调高档位而强行开启。

### 阴影与广色域（`MochiShadows`）

- **三级阴影渲染（`drawMochiShadow`）**：
  - **API 33+**：圆角矩形与胶囊阴影由单遍 AGSL 着色器计算「圆角矩形卷积高斯」解析近似并叠加 `±0.5/255` 抖动消除色带，尺寸与圆角逐帧变化时零纹理分配。
  - **API 28–32**（以及 API 33+ 上的任意 `Path` 重载）：使用硬件加速 `Paint.setShadowLayer` 绘制双层环境影与接触影。
  - **API 23–27**：按外接矩形绘制 4 层外扩渐淡的胶囊环，保证开关拇指、标签栏与菜单面板仍具备清晰层次。
- **广色域**。API 26 及以上的窗口设置见[主题指南](theme.md#广色域)。

### 屏幕圆角、返回手势与触觉反馈（`MochiScreenCorners`、`MochiHaptics`）

- **屏幕物理圆角**：Android 12+（API 31+）通过 `WindowInsets.getRoundedCorner` 读取设备四个角的真实物理像素半径（横竖屏旋转自动刷新），供页面转场、半屏悬浮面板与 `MochiThemeRevealHost` 揭开洞口 生成同心 G2 轮廓；API 30 及以下返回 `MochiScreenCorners.None`，导航与面板转场自动采用内置圆角半径。
- **触觉反馈（`MochiHaptics`）**：Android 13+（API 33+）在应用声明 `VIBRATE` 权限且马达支持对应原语时，采用 `VibrationEffect.Composition`（`PRIMITIVE_TICK`、`PRIMITIVE_LOW_TICK`、`PRIMITIVE_CLICK` 搭配 `VibrationAttributes.USAGE_TOUCH`，自动跟随系统触摸反馈强度设置）；权限缺失、硬件不支持原语或在旧系统上运行时，自动回退至 `View.performHapticFeedback`（API 34+ 使用 `SEGMENT_TICK` / `GESTURE_THRESHOLD_ACTIVATE`，API 30+ 使用 `CONFIRM`，API 23–29 使用 `LONG_PRESS` / `CLOCK_TICK` / `VIRTUAL_KEY`）。

## API 静态检查

修改平台 API 调用后，运行以下命令检查 `minSdk = 23` 下的 `NewApi` 报告。版本受限的调用应通过 `SDK_INT` 判断与 `@RequiresApi` 隔离。

```bash
./gradlew :mochi-compose:lintDebug
```
