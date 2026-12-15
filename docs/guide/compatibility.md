# Android version support

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/compatibility.md)

The four published modules target `minSdk = 23` and build with `compileSdk = 36`. Mochi selects rendering and haptic fallbacks at runtime.

## Platform capability matrix

| Android Release | Active Platform Capabilities | Fallback on Earlier Releases |
|---|---|---|
| **Android 14+** (API 34+) | System predictive back progress and `SEGMENT_TICK` / `GESTURE_THRESHOLD_ACTIVATE` feedback | Earlier releases use in-app progress and older feedback constants |
| **Android 13** (API 33) | Full AGSL `RuntimeShader` pipeline: three-pass `MochiGlass` liquid glass with smooth union, metaball neck and color-blending shaders, analytic dithered rounded-rect Gaussian shadow shader, single-pass SDF cutout shader for `MochiThemeRevealHost`, top-bar scroll-edge blur (`MochiScrollEdge` / `mochiScrollEdgeBlur` uniform and variable blur), four-edge progressive blur (`mochiProgressiveBlur`), `MenuLens` displacement, and `MochiIntensitySlider` field shader; `VibrationEffect.Composition` touch primitives (`USAGE_TOUCH`); in-app predictive back gestures | See API 31–32 fallbacks below |
| **Android 12–12L** (API 31–32) | Hardware `RenderEffect` blur: content blur transitions (`MochiBlurCrossfade`, `MochiBlurText`, `MochiCounterText`), `MochiThemeRevealState.crossfade`, shared toolbar transition blur, `MochiGlassGroup` item content blur, and `MochiVibrant` backdrop blur; `MochiGlass` applies system blur plus the light/dark face color matrix; Monet wallpaper seed colors (`ColorSchemeMode.Monet*`); physical display corner radii (`WindowInsets.getRoundedCorner`) | `MochiGlass` clips system blur to a merged vector path without refraction; top-bar `MochiScrollEdge` falls back to `SolidFade` (opaque fade) and `mochiProgressiveBlur` draws unblurred; metaballs use vector necks between G2 paths; `MochiThemeRevealHost` falls back to a G2 `Path` plus `BlurMaskFilter` cutout; rounded-rect shadows use `Paint.setShadowLayer`; haptics use system feedback constants |
| **Android 9–11** (API 28–30) | Hardware-accelerated arbitrary-path and rounded-rect soft shadows via `Paint.setShadowLayer` (API 28+) and transparent sheet navigation bar dividers (API 28+); `MochiVibrant` offscreen color-matrix compositing, linear extended-sRGB smooth gradients (`MochiSmoothGradient`), and disabling enforced system bar contrast scrims (`mochiEnableEdgeToEdge`, API 29+); `HapticFeedbackConstants.CONFIRM` (API 30+) | `MochiGlass` draws its solid `fallbackColor`; content blur transitions animate scale, slide, and opacity without blur; `Monet*` modes use `ThemeController.keyColor`; without physical screen corners, page and sheet transitions use built-in corner radii (`28dp` / `32dp` / `24dp`) |
| **Android 6.0–8.1** (API 23–27) | Android 8.0+ (API 26+) adds `PixelCopy` window capture for `MochiThemeRevealHost`, wide-gamut windows (`COLOR_MODE_WIDE_COLOR_GAMUT`), and `java.time.LocalDate` / `LocalTime` converters on `MochiDate` and `MochiTime` | Below API 28, `drawMochiShadow` renders 4 concentric translucent capsule rings; below API 29, `MochiVibrant` draws normal foreground colors; below API 26, `MochiThemeRevealHost` switches themes immediately without `PixelCopy`, and `MochiDate` / `MochiTime` operate standalone without `java.time`; haptics use `LONG_PRESS`, `CLOCK_TICK`, and `VIRTUAL_KEY` |

## Subsystem fallback details

### Materials, shaders, and blur (`MochiGlass`, `MochiScrollEdge`, `MochiGraphics`)

- **Liquid glass (`MochiGlass`)**: Android 13+ (API 33+) runs the full three-pass AGSL pipeline (supercircle SDF, polynomial smooth union, 13-tap blur pyramid, inner/outer refraction, edge bleed, stroke and diffuse highlights, tinting, and press glow). Android 12 (API 31–32) applies system `RenderEffect` blur plus the recipe's face color matrix (`MochiGlassBlobs` uses one merged clip including the necks). Android 11 and below, and any version without a `MochiBackdrop`, draw the solid `MochiGlass.fallbackColor(dark)`.
- **Scroll-edge and content blur**: Content transitions (`MochiBlurCrossfade`, `MochiBlurVisibility`), `MochiVibrant` backdrop blur, and theme `crossfade` use hardware `RenderEffect` blur starting on Android 12 (API 31+, pre-warmed in the background by `MochiBlurWarmup`). Top-bar scroll-edge blur (`mochiScrollEdgeBlur` for `Frosted` uniform blur and `GradientBlur` variable blur) and four-edge progressive blur (`mochiProgressiveBlur`) run on API 33+; on Android 12 and below, top bars fall back automatically to `MochiTopBarStyle.SolidFade`.
- **Graphics tier interaction (`MochiGraphics`)**: Even on Android 13+, setting `MochiGraphics.level = MochiGraphicsLevel.Mid` disables AGSL shaders and disables reveal feathering while keeping system blur and soft shadows to reduce power draw. Capabilities unsupported by the OS remain off regardless of tier.

### Shadows and wide color gamut (`MochiShadows`)

- **Three-tier shadow rendering (`drawMochiShadow`)**:
  - **API 33+**: Rounded-rectangle and capsule shadows evaluate an analytic Gaussian convolution in a single AGSL pass with `±0.5/255` dithering to eliminate 8-bit banding and avoid per-frame mask texture allocations during animations.
  - **API 28–32** (and arbitrary `Path` overloads on API 33+): Uses hardware-accelerated `Paint.setShadowLayer` for both ambient and contact layers.
  - **API 23–27**: Draws 4 outward-fading concentric capsule rings around the shape bounds so switch thumbs, floating bars, and menus retain clear elevation cues.
- **Wide color gamut**. See [window configuration](theme.md#wide-color-gamut) for API 26+ displays.

### Screen corners, back gestures, and haptics (`MochiScreenCorners`, `MochiHaptics`)

- **Physical screen corners**: Android 12+ (API 31+) reads hardware corner radii via `WindowInsets.getRoundedCorner` (updating on rotation) so page transitions, floating sheets, and `MochiThemeRevealHost` masks match the device bezel with G2 continuity. API 30 and below return `MochiScreenCorners.None`, and navigation and sheet transitions use their built-in fallback radii.
- **Haptic feedback (`MochiHaptics`)**: Android 13+ (API 33+) plays `VibrationEffect.Composition` primitives (`PRIMITIVE_TICK`, `PRIMITIVE_LOW_TICK`, `PRIMITIVE_CLICK` with `VibrationAttributes.USAGE_TOUCH`, respecting the user's system touch-feedback intensity) whenever `VIBRATE` permission is granted and the actuator supports the primitive. Without permission, actuator support, or API 33, haptics fall back automatically to `View.performHapticFeedback` (`SEGMENT_TICK` / `GESTURE_THRESHOLD_ACTIVATE` on API 34+, `CONFIRM` on API 30+, and `LONG_PRESS` / `CLOCK_TICK` / `VIRTUAL_KEY` on API 23–29).

## Static API verification

After changing platform calls, check the `NewApi` report for `minSdk = 23`. Guard newer calls with `SDK_INT` checks and `@RequiresApi`.

```bash
./gradlew :mochi-compose:lintDebug
```
