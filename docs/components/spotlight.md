# Spotlight, Lightbox, and Focus Lens

In `ui.feice.mochi.basic`, providing three optical inspection surfaces that isolate a focal target against a blurred backdrop:

- **Spotlight stage (`MochiSpotlightStage` & `MochiSpotlightItem`)**: Lifts a tapped or long-pressed item above a frosted stage veil with an optional contextual detail callout and rubber-band drag-to-dismiss.
- **Lightbox (`MochiLightbox` & `Modifier.mochiLightboxSource`)**: Expands a registered thumbnail from its exact bounds and G2 corner radius into a centered media stage with continuous drag-to-dismiss, backdrop blur decay, and double-tap zoom/pan.
- **Focus lens (`MochiFocusLens`)**: Renders a sharp magnified aperture over a cached blurred recording of its child canvas, supporting press-to-activate inspection or a pinned draggable loupe.

## Backdrop Blur Architecture and Reduced Motion

- **Single-pass backdrop capture**: `MochiSpotlightStage` wraps its child canvas in an internal `rememberMochiBackdrop(backgroundColor)` and `Modifier.mochiBackdropSource(...)` automatically. `MochiLightbox` reads a sibling `MochiBackdrop` (`LocalMochiBackdrop.current` by default, or an explicit `rememberMochiBackdrop()` instance attached to the underlying page container via `Modifier.mochiBackdropSource(backdrop)`) so the page is recorded once per redraw and must be placed as a sibling *before* `MochiLightbox`, never inside it. `MochiFocusLens` records its own `content` directly into a sharp `GraphicsLayer` and derives a cached blurred outer layer from that single recording.
- **Downsampled Android 12+ hardware blur and API ≤ 30 fallback**: On Android 12+ (API 31+) when `MochiGraphics.blur` is active, backdrop blur runs through hardware `RenderEffect` (`Shader.TileMode.CLAMP`) on adaptively downsampled offscreen layers (`1×` / `2×` / `4×` depending on Gaussian radius) pre-filled with the opaque backdrop background color to prevent dark edge halos, reusing the baked blur texture across alpha and translation frames when the source generation is unchanged. On Android 11 (API 30) and below—or when blur is disabled or no live backdrop source is attached—all three components skip blur allocation and fall back to their higher-opacity `fallbackScrimColor`.
- **Reduced motion (`LocalMochiReduceMotion`)**: When system animations are disabled or `LocalMochiReduceMotion` is `true`, open and close transitions snap directly to `0f` or `1f` without springs, `MochiSpotlightStage` replaces rubber-band drag stretching with `0.35×` linear attenuation, and `MochiFocusLens` omits pop-in scaling and edge rubber-banding.

---

## Spotlight Stage (`MochiSpotlightStage` & `MochiSpotlightItem`)

### Usage

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSpotlightItem
import ui.feice.mochi.basic.MochiSpotlightStage
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiSpotlightState
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

val spotlightState = rememberMochiSpotlightState()
val tiles = remember {
    listOf("air" to "Living Room AC · 24°C", "lock" to "Front Door · Locked")
}

MochiSpotlightStage(
    state = spotlightState,
    modifier = Modifier
        .fillMaxWidth()
        .height(240.dp),
    backgroundColor = MochiDefaults.groupedBackground(),
    detail = { key ->
        val summary = tiles.firstOrNull { it.first == key }?.second.orEmpty()
        Box(
            Modifier
                .clip(MochiRoundedRectangle(16.dp))
                .background(MochiTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(summary, style = MochiTheme.textStyles.footnote)
        }
    },
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for ((id, label) in tiles) {
            MochiSpotlightItem(
                state = spotlightState,
                key = id,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MochiTheme.colorScheme.surfaceContainerLow)
                        .padding(14.dp),
                ) {
                    Text(label, style = MochiTheme.textStyles.subhead)
                }
            }
        }
    }
}
```

### Interaction and Geometry

- **Tap and long-press lift**: `MochiSpotlightItem` triggers `state.focus(key)` on tap (`activateOnTap = true`, emitting `MochiFeedback.tap()`) and/or long press (`activateOnLongPress = true`, emitting `MochiSoundCue.Rise`). The focused clone scales to `1.06f` (`MochiSpotlightDefaults.FocusScale`) with `MochiMotionTokens.Pop`, casts `MochiTheme.shadows.floating`, and nudges inward by a `16.dp` safe margin when registered near the stage boundary so the enlarged card is not clipped.
- **Source-hiding against double-vision**: While an item is lifted or settling back into place, the underlying in-place `MochiSpotlightItem` sets its `graphicsLayer` alpha to `0f` so the blurred stage backdrop never shows a duplicate ghost behind the floating clone.
- **Rubber-band drag and dismiss**: Dragging the lifted card applies `56.dp` rubber-band resistance in all directions and fades the backdrop veil by up to `65%`. Crossing `MochiSpotlightDefaults.DismissDragThreshold` (`92.dp`) fires `MochiFeedback.threshold(armed)`. Releasing at or beyond `92.dp`—or tapping the lifted card or backdrop scrim without dragging—calls `state.dismiss()`; releasing inside `92.dp` springs back to center via `MochiMotionTokens.Control`.
- **Contextual `detail` callout**: When `detail` is supplied, it anchors `14.dp` below the enlarged item (or switches above it automatically when fewer than `120.dp` remain below), sharpening from `8.dp` blur to `0.dp` over the upper half of focus progress while tracking `35%` of vertical drag offset.

### State and Parameters

`rememberMochiSpotlightState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `initialKey` | `Any?` | `null` | Key of the item initially focused when the state is created, or `null` when idle. |

`MochiSpotlightState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `activeKey` | `Any?` | Currently focused item key, or `null` when no item is focused. |
| `focus(key)` | `fun focus(key: Any)` | Focuses and lifts the registered item matching `key`. |
| `dismiss()` | `fun dismiss()` | Exits the current spotlight focus and settles the active item back to its origin. |

`MochiSpotlightStage` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSpotlightState` | Required | Stage state controller created via `rememberMochiSpotlightState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the outer stage container. |
| `enabled` | `Boolean` | `true` | Enables backdrop-tap dismissal and floating-card drag/tap dismissal. |
| `blurRadius` | `Dp` | `MochiSpotlightDefaults.BlurRadius` | Gaussian blur radius applied to the stage backdrop on Android 12+. |
| `backgroundColor` | `Color` | `MochiDefaults.groupedBackground()` | Opaque base color recorded behind stage content for blur edge clamping. |
| `colors` | `MochiSpotlightColors` | `MochiSpotlightDefaults.colors()` | Scrim colors overlaid above the blurred or unblurred stage. |
| `progressOverride` | `(() -> Float)?` | `null` | Optional external focus progress override (`0f..1f`) for deterministic frame sampling. |
| `detail` | `(@Composable (key: Any) -> Unit)?` | `null` | Optional accessory callout rendered below or above the focused item. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Stage canvas content containing registered `MochiSpotlightItem` targets. |

`MochiSpotlightItem` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiSpotlightState` | Required | Enclosing `MochiSpotlightStage` state controller. |
| `key` | `Any` | Required | Unique identifier for this focusable item within `state`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the item container. |
| `enabled` | `Boolean` | `true` | Enables tap/long-press activation and button accessibility semantics. |
| `cornerRadius` | `Dp` | `20.dp` | G2 continuous corner radius (`MochiRoundedRectangle`) shared by the item and its lifted clone. |
| `activateOnTap` | `Boolean` | `true` | Focuses this item on single tap. |
| `activateOnLongPress` | `Boolean` | `true` | Focuses this item on long press. |
| `content` | `@Composable () -> Unit` | Required | Item body rendered both at rest and inside the floating spotlight overlay. |

`MochiSpotlightDefaults` constants:

| Name | Value | Description |
|---|---|---|
| `BlurRadius` | `18.dp` | Target Gaussian blur radius for the stage backdrop. |
| `FocusScale` | `1.06f` | Uniform scale factor of the lifted focal item. |
| `DismissDragThreshold` | `92.dp` | Drag distance threshold required to dismiss on release. |

`MochiSpotlightDefaults.colors(...)` parameters (returns `@Immutable data class MochiSpotlightColors`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `scrimColor` | `Color` | `scrim` at `44%` alpha (dark) / `Color.White` at `30%` alpha (light) | Veil tint drawn over the active backdrop blur. |
| `fallbackScrimColor` | `Color` | `scrim` at `66%` alpha (dark) / `44%` alpha (light) | Scrim tint used below Android 12 or when blur is unavailable. |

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

- **Source-thumbnail geometry morph**: `Modifier.mochiLightboxSource` tracks each thumbnail's root coordinates and corner radius, hiding the source (`alpha = 0f`) whenever `state.isItemHidden(key)` is `true`—covering both active inspection and the return flight so the thumbnail never appears twice or flashes early on the first frame of dismissal. Opening interpolates bounds and G2 corner radius (`cornerRadius` to `4.dp`) into a centered `targetAspectRatio` rectangle fitted within `72%` of the host height (`MochiMotionTokens.Present`).
- **Continuous drag-to-dismiss and velocity handoff**: At resting zoom (`1×`), dragging in any direction translates the media stage 1:1 while shrinking it down to `0.66×`, restoring `75%` of the source corner radius, fading the `44.dp` top-end close button and bottom `caption`, and decaying backdrop blur and scrim alpha continuously with vertical displacement. Crossing `MochiLightboxDefaults.DismissDragThreshold` (`104.dp`) vertically triggers `MochiFeedback.threshold(armed)`. Releasing past `104.dp` vertical offset or `880.dp/s` (`MochiLightboxDefaults.DismissVelocityThreshold`) vertical fling velocity locks the exact release frame rectangle and hands vertical velocity into `MochiMotionTokens.Settle` to shrink back into the origin thumbnail without snapping back to full screen first; smaller drags spring back to center. Tapping outside the media bounds (at `1×` zoom), tapping the top-end close button, or pressing system Back also dismisses.
- **Double-tap zoom and pan**: Double-tapping zooms to `2.2f` (`MochiLightboxDefaults.DoubleTapZoom`) biased toward the tap location with `MochiMotionTokens.Pop`, or resets to `1f` when already zoomed. While zoomed in, single-finger drag pans within the expanded media bounds instead of dragging to dismiss.

### State and Parameters

`rememberMochiLightboxState()` takes no parameters and returns a remembered `MochiLightboxState`.

`MochiLightboxState` members:

| Name | Type / Signature | Description |
|---|---|---|
| `activeKey` | `Any?` | Currently open media key, or `null` when closed. |
| `open(key)` | `fun open(key: Any)` | Opens the media item matching `key` (resuming smoothly if called mid-close on the same key). |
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

- **Single recording with cached outer blur**: When inactive (`presence <= 0.002f`), `MochiFocusLens` releases its offscreen layers and draws `content` directly. While active, `content` is recorded once into a sharp `GraphicsLayer`; the outer canvas renders a downsampled (`2×` when scaled blur radius `>= 8px`) `TileMode.Clamp` blurred `GraphicsLayer` whose `BlurEffect` instance is cached while radius stays constant—incurring zero per-frame blur recomputation as the lens moves. Inside the G2 continuous-corner aperture, the sharp recording is filled over `colors.lensBackgroundColor`, scaled by `magnification` (`1.65f` default) around the focal center, and framed by `MochiTheme.shadows.floating`, a `1.dp` outer rim, and a `1.25.dp`-inset inner Fresnel rim.
- **Press-to-activate vs. pinned draggable loupe**:
  - **Press-to-activate (`pinned = false`)**: Touching down fires `MochiSoundCue.Light`, sets `state.pressing = true`, pops the aperture from `0.62×` to `1×` (`MochiMotionTokens.Pop`), and shifts the lens center upward by `fingerOffset` (`52.dp`) so the finger does not cover the magnified view. Lifting the finger settles the lens back out (`MochiMotionTokens.Settle`).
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
| `scrimColor` | `Color` | `Color.Black` at `24%` alpha (dark) / `surface` at `12%` alpha (light) | Subtle atmospheric tint overlaid on the blurred outer canvas. |
| `fallbackScrimColor` | `Color` | `Color.Black` at `50%` alpha (dark) / `28%` alpha (light) | Outer spotlight dimming scrim used below Android 12 or when blur is disabled. |
