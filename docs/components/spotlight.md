# Lightbox and Focus Lens

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/spotlight.md)

In `ui.feice.mochi.basic`. Two inspection components that show a focused area against a blurred backdrop:

- **Lightbox (`MochiLightbox` & `Modifier.mochiLightboxSource`)**: Expands a registered thumbnail from its on-screen bounds and G2 corner radius into a centered media stage with continuous drag-to-dismiss, backdrop blur decay, and double-tap zoom/pan.
- **Focus lens (`MochiFocusLens`)**: Renders a sharp magnified aperture over a cached blurred recording of its child canvas, supporting press-to-activate inspection or a pinned draggable loupe.

## Backdrop Blur Architecture and Reduced Motion

- **Single-pass backdrop capture**: `MochiLightbox` reads a sibling `MochiBackdrop` (`LocalMochiBackdrop.current` by default, or an explicit `rememberMochiBackdrop()` instance attached to the underlying page container via `Modifier.mochiBackdropSource(backdrop)`) so the page is recorded once per redraw. Place the backdrop source as a sibling before `MochiLightbox`; never put `MochiLightbox` inside it. `MochiFocusLens` records its own `content` directly into a sharp `GraphicsLayer` and derives a cached blurred outer layer from that single recording.
- **Downsampled Android 12+ hardware blur and API ≤ 30 fallback**: On Android 12+ (API 31+) when `MochiGraphics.blur` is active, backdrop blur runs through hardware `RenderEffect` (`Shader.TileMode.CLAMP`) on adaptively downsampled offscreen layers (`1×` / `2×` / `4×` depending on Gaussian radius) pre-filled with the opaque backdrop background color to prevent dark edge halos, reusing the baked blur texture across alpha and translation frames when the source generation is unchanged. On Android 11 (API 30) and below, when blur is disabled, or when no live backdrop source is attached, both components skip blur allocation and fall back to their higher-opacity `fallbackScrimColor`.
- **Reduced motion (`LocalMochiReduceMotion`)**: When system animations are disabled or `LocalMochiReduceMotion` is `true`, open and close transitions snap directly to `0f` or `1f` without springs, and `MochiFocusLens` omits pop-in scaling and edge rubber-banding.

---

## Lightbox (`MochiLightbox` & `Modifier.mochiLightboxSource`)

### Usage

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle

val backdrop = rememberMochiBackdrop()
val lightboxState = rememberMochiLightboxState()

Box(Modifier.fillMaxSize()) {
    // 1. Underlying page recorded into backdrop
    Box(
        Modifier
            .fillMaxSize()
            .mochiBackdropSource(backdrop),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for ((id, bitmap) in photos) {
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .mochiLightboxSource(lightboxState, key = id, cornerRadius = 16.dp)
                        .clip(MochiRoundedRectangle(16.dp))
                        .clickable { lightboxState.open(id) },
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    // 2. Sibling full-screen lightbox overlay
    MochiLightbox(
        state = lightboxState,
        backdrop = backdrop,
        caption = { key ->
            Text(text = titles[key].orEmpty(), color = Color.White)
        },
    ) { key ->
        val bitmap: ImageBitmap? = photos[key]
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
```

### Morphing, Drag-to-Dismiss, and Zoom

- **Source-thumbnail geometry morph**: `Modifier.mochiLightboxSource` tracks each thumbnail's root coordinates and corner radius, hiding the source (`alpha = 0f`) whenever `state.isItemHidden(key)` is `true` (during inspection and the whole return animation), so the thumbnail does not appear twice or flash back on the first frame of dismissal. Opening interpolates bounds and G2 corner radius (`cornerRadius` to `4.dp`) into a centered `targetAspectRatio` rectangle fitted within `72%` of the host height (`MochiMotionTokens.Present`).
- **Continuous drag-to-dismiss and velocity handoff**: At resting zoom (`1×`), dragging in any direction translates the media stage 1:1 while shrinking it down to `0.66×`, restoring `75%` of the source corner radius, fading the `44.dp` top-end close button and bottom `caption`, and decaying backdrop blur and scrim alpha continuously with vertical displacement. Crossing `MochiLightboxDefaults.DismissDragThreshold` (`104.dp`) vertically triggers `haptics.threshold()`. Releasing past `104.dp` vertical offset or `880.dp/s` (`MochiLightboxDefaults.DismissVelocityThreshold`) vertical fling velocity locks the card rectangle at the release frame and hands vertical velocity into `MochiMotionTokens.Settle` to shrink back into the origin thumbnail without snapping back to full screen first; smaller drags spring back to center. Tapping outside the media bounds (at `1×` zoom), tapping the top-end close button, or pressing system Back also dismisses.
- **Double-tap zoom and pan**: Double-tapping zooms to `2.2f` (`MochiLightboxDefaults.DoubleTapZoom`) biased toward the tap location with `MochiMotionTokens.Pop`, or resets to `1f` when already zoomed. While zoomed in, single-finger drag pans within the expanded media bounds instead of dragging to dismiss.

### State and Parameters

`rememberMochiLightboxState()` takes no parameters and returns a remembered `MochiLightboxState`.

`MochiLightboxState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `activeKey` | `Any?` | Currently open media key, or `null` when closed. |
| `open(key)` | `fun open(key: Any)` | Opens the media item matching `key` (resuming in place if called mid-close on the same key). |
| `dismiss()` | `fun dismiss()` | Closes the active media viewer and morphs back to its registered source thumbnail. |
| `isItemHidden(key)` | `fun isItemHidden(key: Any): Boolean` | Returns `true` while `key` is actively displayed or animating back to its source thumbnail. |

`Modifier.mochiLightboxSource` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiLightboxState` | Required | Target `MochiLightbox` state controller. |
| `key` | `Any` | Required | Unique media identifier matching `state.open(key)`. |
| `cornerRadius` | `Dp` | `16.dp` | Source thumbnail G2 corner radius used as the start/end radius of the morph. |

`MochiLightbox` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiLightboxState` | Required | Lightbox state controller created via `rememberMochiLightboxState()`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the full-screen viewer host. |
| `backdrop` | `MochiBackdrop?` | `LocalMochiBackdrop.current` | Sibling page backdrop blurred behind the media stage on Android 12+. |
| `blurRadius` | `Dp` | `MochiLightboxDefaults.BlurRadius` | Full-screen backdrop Gaussian blur radius. |
| `targetAspectRatio` | `Float` | `4f / 3f` | Width-to-height aspect ratio of the centered full-screen media stage (clamped to `>= 0.2f`). |
| `colors` | `MochiLightboxColors` | `MochiLightboxDefaults.colors()` | Scrim, close-button container, and foreground chrome colors. |
| `dragProgressOverride` | `(() -> Float)?` | `null` | Optional normalized downward drag progress override (`0f..1f`) for deterministic frame testing. |
| `caption` | `(@Composable (key: Any) -> Unit)?` | `null` | Optional bottom caption slot inset by navigation bars, provided with `colors.chromeContentColor`. |
| `content` | `@Composable (key: Any) -> Unit` | Required | Media rendering slot for the active `key`. |

`MochiLightboxDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `BlurRadius` | `24.dp` | Full-screen backdrop Gaussian blur radius. |
| `DismissDragThreshold` | `104.dp` | Vertical drag distance required to commit dismissal on release. |
| `DismissVelocityThreshold` | `880.dp` | Vertical fling velocity per second required to commit dismissal on release. |
| `DoubleTapZoom` | `2.2f` | Target zoom multiplier on double tap. |

`MochiLightboxDefaults.colors(...)` parameters (returns `@Immutable data class MochiLightboxColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `frostedScrimColor` | `Color` | `Color(0xFF0E1015)` at `72%` alpha (dark) / `56%` alpha (light) | Scrim tint drawn over an active frosted backdrop. |
| `fallbackScrimColor` | `Color` | `Color(0xFF0E1015)` at `92%` alpha | High-opacity scrim used below Android 12 or without a live backdrop source. |
| `chromeContainerColor` | `Color` | `Color.White` at `16%` alpha | Circular background color of the `44.dp` top-end close button. |
| `chromeContentColor` | `Color` | `Color.White` | Foreground color of the close glyph and bottom `caption` slot. |

---

## Focus Lens (`MochiFocusLens`)

### Usage

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.shape.MochiRoundedRectangle

val lensState = rememberMochiFocusLensState(pinned = false)

MochiFocusLens(
    state = lensState,
    modifier = Modifier
        .fillMaxWidth()
        .height(236.dp)
        .clip(MochiRoundedRectangle(28.dp)),
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            bitmap = photoBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
```

### Optical Pipeline and Modes

- **Single recording with cached outer blur**: When inactive (`presence <= 0.002f`), `MochiFocusLens` releases its offscreen layers and draws `content` directly. While active, `content` is recorded once into a sharp `GraphicsLayer`; the outer canvas renders a downsampled (`2×` when scaled blur radius `>= 8px`) `TileMode.Clamp` blurred `GraphicsLayer` whose `BlurEffect` instance is cached while the radius stays constant, so moving the lens does not rebuild the blur each frame. Inside the G2 continuous-corner aperture, the sharp recording is filled over `colors.lensBackgroundColor`, scaled by `magnification` (`1.65f` default) around the focal center, and framed by `MochiTheme.shadows.floating`, a `1.dp` outer rim, and a `1.25.dp`-inset inner Fresnel rim.
- **Press-to-activate vs. pinned draggable loupe**:
  - **Press-to-activate (`pinned = false`)**: Touching down sets `state.pressing = true`, pops the aperture from `0.62×` to `1×` (`MochiMotionTokens.Pop`), and shifts the lens center upward by `fingerOffset` (`52.dp`) so the finger does not cover the magnified view. Lifting the finger settles the lens back out (`MochiMotionTokens.Settle`).
  - **Pinned loupe (`pinned = true`)**: The lens remains visible on the canvas (`initialCenter = Offset.Unspecified` defaults to the container center) and tracks pointer deltas 1:1 without applying `fingerOffset`; touching more than `64.dp` away from the current lens center jumps focus to the touch position immediately. Near canvas boundaries, the center soft-clamps with a `24.dp` rubber band during drag and clamps inside safe margins on release.

### State and Parameters

`rememberMochiFocusLensState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `pinned` | `Boolean` | `false` | Whether the lens starts pinned on the canvas (`true`) or activates only while pressed (`false`). |
| `initialCenter` | `Offset` | `Offset.Unspecified` | Initial focal center in container pixels; resolves to the container center when unspecified. |

`MochiFocusLensState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `pinned` | `Boolean` | Mutable flag controlling whether the lens stays persistently visible as a draggable loupe. |
| `pressing` | `Boolean` | Read-only flag indicating whether an active press gesture is holding the lens open. |
| `center` | `Offset` | Target focal center in container pixel coordinates. |
| `isVisible` | `Boolean` | Computed visibility (`pinned \|\| pressing`). |
| `focusAt(position, keepPinned)` | `fun focusAt(position: Offset, keepPinned: Boolean = pinned)` | Moves `center` to `position` and activates the lens (`pinned = true` if `keepPinned`, else `pressing = true`). |
| `dismiss()` | `fun dismiss()` | Hides the lens, clearing both `pressing` and `pinned`. |

`MochiFocusLens` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiFocusLensState` | Required | Focus lens state controller created via `rememberMochiFocusLensState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the lens host container. |
| `enabled` | `Boolean` | `true` | Enables press and drag pointer gestures on the canvas. |
| `lensSize` | `DpSize` | `MochiFocusLensDefaults.LensSize` | Aperture viewport width and height (clamped to `85%` of host dimensions). |
| `cornerRadius` | `Dp` | `MochiFocusLensDefaults.CornerRadius` | G2 continuous corner radius of the lens aperture (half of `136.dp` forms a circle by default). |
| `magnification` | `Float` | `MochiFocusLensDefaults.Magnification` | Zoom factor applied to the sharp content inside the aperture (clamped to `>= 1f`). |
| `backdropBlur` | `Dp` | `MochiFocusLensDefaults.BackdropBlur` | Gaussian blur radius applied to the defocused outer canvas. |
| `fingerOffset` | `Dp` | `MochiFocusLensDefaults.FingerOffset` | Upward offset from the touch point to the lens center in press-to-activate mode (`pinned = false`). |
| `colors` | `MochiFocusLensColors` | `MochiFocusLensDefaults.colors()` | Lens backing, inner/outer rim, and defocused backdrop scrim colors. |
| `progressOverride` | `(() -> Float)?` | `null` | Optional external activation progress override (`0f..1f`) for deterministic frame testing. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Inspected canvas content recorded once per frame while active. |

`MochiFocusLensDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `LensSize` | `DpSize(136.dp, 136.dp)` | Default lens aperture width and height. |
| `CornerRadius` | `68.dp` | Default aperture corner radius (circular at `136.dp × 136.dp`). |
| `Magnification` | `1.65f` | Default focal magnification inside the lens aperture. |
| `BackdropBlur` | `10.dp` | Default Gaussian blur radius for the defocused outer canvas. |
| `FingerOffset` | `52.dp` | Default upward finger clearance offset in press-to-activate mode. |

`MochiFocusLensDefaults.colors(...)` parameters (returns `@Immutable data class MochiFocusLensColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `lensBackgroundColor` | `Color` | `MochiDefaults.groupedContainer()` | Opaque backing fill inside the aperture so translucent content does not bleed blurred pixels through. |
| `innerRimColor` | `Color` | `Color.White` at `42%` alpha (dark) / `85%` alpha (light) | Inner `1.25.dp` inset Fresnel highlight stroke color. |
| `outerRimColor` | `Color` | `Color.White` at `18%` alpha (dark) / `Color.Black` at `12%` alpha (light) | Outer `1.dp` boundary stroke color separating the lens from the defocused backdrop. |
| `scrimColor` | `Color` | `Color.Black` at `24%` alpha (dark) / `surface` at `12%` alpha (light) | Light tint overlaid on the blurred outer canvas. |
| `fallbackScrimColor` | `Color` | `Color.Black` at `50%` alpha (dark) / `28%` alpha (light) | Outer spotlight dimming scrim used below Android 12 or when blur is disabled. |
