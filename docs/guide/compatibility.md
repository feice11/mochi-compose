# Android version support

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/compatibility.md)

`mochi-compose` has two rendering targets. The AndroidX target uses `minSdk = 23` and `compileSdk = 36`. The desktop JVM target uses Skiko. [Mochi Skia](mochi-skia.md) selects the desktop target on API 28–32 and AndroidX elsewhere by default. [Hiro-only apps](hiro.md) use the desktop target on API 28+. The table below covers AndroidX.

## Platform capability matrix

| AndroidX on Android | Available capabilities | Fallback |
|---|---|---|
| Android 14+ (API 34+) | System predictive back progress and `GESTURE_THRESHOLD_ACTIVATE` | Earlier versions use in-app gestures and older feedback constants |
| Android 13+ (API 33+) | AGSL `RuntimeShader` for glass refraction and fusion, metaballs, rounded shadows, reveal masks, `MenuLens` and `MochiIntensitySlider` | Without runtime shaders, glass has no refraction, shapes draw separately and the intensity field uses a static gradient |
| Android 12–12L (API 31–32) | `RenderEffect` for content transitions, shared toolbars, `MochiVibrant`, scroll edges and progressive blur. Monet wallpaper colors and physical corner radii are available. | Glass uses system blur and a face color matrix. Theme reveals use a G2 path with `BlurMaskFilter`. Rounded shadows use `Paint.setShadowLayer`. |
| Android 9–11 (API 28–30) | API 28 adds `Paint.setShadowLayer` and transparent sheet navigation bar dividers. API 29 adds `MochiVibrant` color matrices, linear sRGB gradients and system bar contrast control. API 30 adds `HapticFeedbackConstants.CONFIRM`. | Glass uses a solid `fallbackColor`. Transitions keep scale, movement and opacity without blur. Monet uses `ThemeController.keyColor`. Navigation and sheets use built-in corners (`28dp` / `32dp` / `24dp`). |
| Android 6.0–8.1 (API 23–27) | API 26+ adds `PixelCopy` for theme snapshots, wide-gamut windows and `java.time` conversions for `MochiDate` and `MochiTime` | Below API 28 shadows use four fading rings. Below API 26 theme changes apply immediately. The date and time types work without `java.time`. |

## Subsystem fallback details

### Materials, shaders, and blur (`MochiGlass`, `MochiScrollEdge`, `MochiGraphics`)

- Skiko compiles SkSL with `RuntimeEffect` and applies layer shaders with `ImageFilter.makeRuntimeShader`. AndroidX uses AGSL on API 33+. With a backdrop and `High` or `Extra`, both paths support glass refraction, smooth unions and highlights. AndroidX API 31–32 uses blur and tint. Glass uses a solid fill on AndroidX API 30 and below, at `Mid` or without a backdrop.
- Content blur, `mochiScrollEdgeBlur` (`Frosted` and `GradientBlur`) and `mochiProgressiveBlur` work on Skiko and AndroidX API 31+. Skiko uses Skia image filters. On AndroidX API 30 and below, blur styles fall back to `SolidFade` on top bars and the blur modifiers draw unblurred content.
- On both targets, `MochiGraphicsLevel.Mid` turns off `MochiGraphics.shaders` and reveal feathering while retaining supported blur and shadows. `High` is the default. `Extra` sets `blurScale` to `1.5f`. Only AndroidX requests a higher display refresh rate. The `MenuLens` displacement and `MochiIntensitySlider` field check runtime shader support directly (Skiko or AndroidX API 33+).
- `MochiThemeRevealHost` captures its recorded `GraphicsLayer` on Skiko and the window region via `PixelCopy` on AndroidX API 26+. Adaptive glass uses the Compose backdrop on Skiko and window samples on AndroidX.

### Shadows and wide color gamut (`MochiShadows`)

- On Skiko, `drawMochiShadow` uses an analytic SkSL shader for rounded rectangles and capsules, and Skia `MaskFilter.makeBlur` for arbitrary paths. AndroidX selects the implementation by API level.
  - **API 33+**: Rounded-rectangle and capsule shadows evaluate an analytic Gaussian convolution in a single AGSL pass with `±0.5/255` dithering to eliminate 8-bit banding and avoid per-frame mask texture allocations during animations.
  - **API 28–32** (and arbitrary `Path` overloads on API 33+): Uses hardware-accelerated `Paint.setShadowLayer` for both ambient and contact layers.
  - **API 23–27**: Draws 4 outward-fading concentric capsule rings around the shape bounds so switch thumbs, floating bars, and menus retain clear elevation cues.
- On Skiko, the host manages window color mode. For AndroidX API 26+, see [wide color gamut](theme.md#wide-color-gamut).

### Screen corners, back gestures, and haptics (`MochiScreenCorners`, `MochiHaptics`)

- AndroidX reads physical corners with `WindowInsets.getRoundedCorner` on API 31+. Earlier versions and Skiko return `MochiScreenCorners.None`, so page transitions and sheets use built-in radii. Skiko uses the host’s Compose back events. Interactive previews require progress events from the host.
- `MochiHaptics` calls `View.performHapticFeedback` on AndroidX and `LocalHapticFeedback` on Skiko. Feedback depends on the host and device.

## Static API verification

After changing AndroidX platform calls, check the `NewApi` report for `minSdk = 23`. Guard newer Android APIs in `androidMain` with `SDK_INT` checks and `@RequiresApi`.

```bash
./gradlew :mochi-compose:lintDebug
```
