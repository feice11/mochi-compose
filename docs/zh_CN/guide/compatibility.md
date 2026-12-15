# Android 版本支持

[指南](../../../README.zh-CN.md#指南)  /  [English](../../guide/compatibility.md)

`mochi-compose` 有两个渲染目标。AndroidX 目标使用 `minSdk = 23` 和 `compileSdk = 36`。desktop JVM 目标使用 Skiko。[Mochi Skia](mochi-skia.md) 默认在 API 28–32 选择 desktop 目标，其他版本使用 AndroidX。[单独使用 Hiro 的应用](hiro.md) 从 API 28 起使用 desktop 目标。下表适用于 AndroidX。

## 版本能力总览

| AndroidX 所在系统 | 可用能力 | 回退方式 |
|---|---|---|
| Android 14+（API 34+） | 系统预测性返回进度和 `GESTURE_THRESHOLD_ACTIVATE` 触感 | 旧系统使用应用内手势与较早的反馈常量 |
| Android 13+（API 33+） | AGSL `RuntimeShader` 绘制玻璃折射与融合、融球、圆角阴影、主题揭开遮罩、`MenuLens` 和 `MochiIntensitySlider` 流光场 | 缺少运行时着色器时，玻璃无折射，各形状分开绘制，强度滑条的流光场改用静态渐变 |
| Android 12–12L（API 31–32） | `RenderEffect` 支持内容过渡、共享顶栏、`MochiVibrant`、滚动边缘和渐进模糊。可读取 Monet 壁纸色和物理圆角。 | 玻璃使用系统模糊加面色矩阵。主题揭开使用 G2 路径和 `BlurMaskFilter`，圆角阴影使用 `Paint.setShadowLayer`。 |
| Android 9–11（API 28–30） | API 28 起支持 `Paint.setShadowLayer` 和面板导航栏透明分隔线。API 29 起支持 `MochiVibrant` 色矩阵、线性 sRGB 渐变和系统栏对比度控制。API 30 起支持 `HapticFeedbackConstants.CONFIRM`。 | 玻璃绘制纯色 `fallbackColor`。过渡保留缩放、位移与透明度，不模糊。Monet 使用 `ThemeController.keyColor`。导航与面板使用内置圆角（`28dp` / `32dp` / `24dp`）。 |
| Android 6.0–8.1（API 23–27） | API 26+ 支持主题截图所用的 `PixelCopy`、广色域窗口和 `MochiDate`、`MochiTime` 的 `java.time` 互转 | API 28 以下阴影绘制四圈渐淡的环。API 26 以下直接切换主题。日期和时间类型可独立于 `java.time` 使用。 |

## 按子系统划分的降级细节

### 材质、着色器与模糊（`MochiGlass`、`MochiScrollEdge`、`MochiGraphics`）

- Skiko 用 `RuntimeEffect` 编译 SkSL，通过 `ImageFilter.makeRuntimeShader` 给图层应用着色器。AndroidX 在 API 33+ 使用 AGSL。提供背景源并选择 `High` 或 `Extra` 时，两条路径都支持玻璃折射、光滑并集与高光。AndroidX API 31–32 使用模糊和着色。在 AndroidX API 30 及以下、缺少背景源或使用 `Mid` 时，玻璃绘制实色表面。
- Skiko 和 AndroidX API 31+ 支持内容模糊、`mochiScrollEdgeBlur`（`Frosted` 和 `GradientBlur`）与 `mochiProgressiveBlur`。Skiko 使用 Skia 图像滤镜。AndroidX API 30 及以下的顶栏模糊样式回退为 `SolidFade`，模糊修饰符原样绘制内容。
- 两端的 `MochiGraphicsLevel.Mid` 都关闭 `MochiGraphics.shaders` 和主题揭开羽化，保留平台支持的模糊与阴影。默认档位为 `High`。`Extra` 将 `blurScale` 设为 `1.5f`，仅 AndroidX 请求提高屏幕刷新率。`MenuLens` 位移和 `MochiIntensitySlider` 流光场直接检查平台是否支持运行时着色器（Skiko 或 AndroidX API 33+）。
- `MochiThemeRevealHost` 在 Skiko 上截取自身录制的 `GraphicsLayer`，在 AndroidX API 26+ 通过 `PixelCopy` 截取窗口区域。自适应玻璃在 Skiko 上从 Compose 背景源取色，在 AndroidX 上从窗口取色。

### 阴影与广色域（`MochiShadows`）

- Skiko 的 `drawMochiShadow` 用 SkSL 解析着色器绘制圆角矩形和胶囊阴影，用 Skia `MaskFilter.makeBlur` 绘制任意路径阴影。AndroidX 按 API 版本选择实现。
  - **API 33+**：圆角矩形与胶囊阴影由单遍 AGSL 着色器计算「圆角矩形卷积高斯」解析近似并叠加 `±0.5/255` 抖动消除色带，尺寸与圆角逐帧变化时零纹理分配。
  - **API 28–32**（以及 API 33+ 上的任意 `Path` 重载）：使用硬件加速 `Paint.setShadowLayer` 绘制双层环境影与接触影。
  - **API 23–27**：按外接矩形绘制 4 层外扩渐淡的胶囊环，保证开关拇指、标签栏与菜单面板仍具备清晰层次。
- Skiko 的窗口色彩模式由宿主管理。AndroidX API 26+ 的设置见[广色域](theme.md#广色域)。

### 屏幕圆角、返回手势与触觉反馈（`MochiScreenCorners`、`MochiHaptics`）

- AndroidX 在 API 31+ 通过 `WindowInsets.getRoundedCorner` 读取物理圆角。较低版本和 Skiko 返回 `MochiScreenCorners.None`，页面转场和面板使用内置圆角。Skiko 接收宿主的 Compose 返回事件，跟手预览需要宿主提供手势进度。
- `MochiHaptics` 在 AndroidX 上调用 `View.performHapticFeedback`，在 Skiko 上使用 `LocalHapticFeedback`。实际反馈取决于宿主和设备。

## API 静态检查

修改 AndroidX 平台调用后，检查 `minSdk = 23` 下的 `NewApi` 报告。在 `androidMain` 中通过 `SDK_INT` 判断与 `@RequiresApi` 隔离高版本 Android API。

```bash
./gradlew :mochi-compose:lintDebug
```
