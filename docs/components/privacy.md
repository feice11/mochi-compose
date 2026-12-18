# Privacy Masking

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/privacy.md)

`Modifier.mochiPrivacy`, `MochiPrivacyBox`, `Modifier.mochiPrivacyOnBackground`, and `MochiPrivacyScreen` (`ui.feice.mochi.effect.privacy`) mask text, images, list rows, cards, or full screens, and can automatically cover an entire page when the app moves to the background.

Once settled in the hidden state, original content pixels are never drawn to the screen canvas. Masks are synthesized exclusively from an offscreen low-resolution color grid capped at `8×8` cells (with each cell spanning at least `18.dp`), harmonized with `MochiTheme.colorScheme`. Boosting screenshot contrast, applying deconvolution, or sampling pixels cannot recover the underlying text or details. While hidden, descendant accessibility semantics are cleared, and `MochiPrivacyBox` / `MochiPrivacyScreen` disable text selection and copy even inside an outer `SelectionContainer`.

## Usage

```kotlin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.privacy.MochiPrivacyBox
import ui.feice.mochi.effect.privacy.MochiPrivacyScreen
import ui.feice.mochi.effect.privacy.MochiPrivacyStyle
import ui.feice.mochi.effect.privacy.mochiPrivacy
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle

var balanceHidden by rememberSaveable { mutableStateOf(true) }
var noteHidden by rememberSaveable { mutableStateOf(true) }

// 1. Screen-scoped background masking: active only while this route is mounted
MochiPrivacyScreen(enabled = true) {
    // 2. Inline list value masking: tapping the row radiates a reveal wave from the touch point
    MochiListSection(header = "Account") {
        MochiListRow(
            title = "Available Balance",
            onClick = { balanceHidden = !balanceHidden },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    modifier = Modifier.mochiPrivacy(
                        hidden = balanceHidden,
                        style = MochiPrivacyStyle.Particles,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
    }
}

// 3. Box container: also blocks outer SelectionContainer text selection and copying
MochiPrivacyBox(
    hidden = noteHidden,
    style = MochiPrivacyStyle.Particles,
    onClick = { noteHidden = !noteHidden },
    hiddenContentDescription = "Masked note text, tap to reveal",
) {
    Text("Gate code 2408#, Wi-Fi passphrase K9m4-Qp72")
}
```

## Styles and Anti-Recovery Design

| Style | Behavior |
|---|---|
| `MochiPrivacyStyle.Particles` | Default style. Three rotated layers of anti-aliased particles drift along a low-frequency curl field and twinkle independently. Opaque media (such as photos) receives a smooth low-resolution color wash underneath; inline text and UI rows keep a light mist while particles take harmonized foreground colors. |
| `MochiPrivacyStyle.Frosted` | Applies smooth interpolation, cosine domain warping, and anti-banding dither over the `<= 8×8` harmonized color grid without sampling high-resolution content, preventing deconvolution recovery. |
| `MochiPrivacyStyle.Mosaic` | Renders approximately `13.dp` square mosaic tiles whose colors read only from the `<= 8×8` macro palette, removing glyph strokes and sharp contours. |
| `MochiPrivacyStyle.Redacted` | Covers the shape with an opaque continuous-corner block derived from the theme surface without reading any color from the underlying content. |

- **Macro cell floor**: Each sampled color cell spans at least `MochiPrivacyDefaults.MinSampleCellSize` (`18.dp`), capped at `8×8` cells, followed by a `3×3` neighborhood smoothing pass and 32-step channel quantization. Empty cells (such as trailing whitespace after short text) inherit the average foreground ink color so character counts and line lengths do not leak.
- **Wave transitions**: The modifier records the latest local press coordinate during `PointerEventPass.Initial` without consuming pointer events. Setting `hidden = false` expands a radial reveal wave from that point using `MochiMotionTokens.Page` (`0.42s`, critically damped); setting `hidden = true` collapses the wave with `MochiMotionTokens.Settle` (`0.28s`, critically damped). During transitions, original content outside the wave front is masked to zero alpha.
- **Reduced motion**: When system animations are disabled or `LocalMochiReduceMotion` is `true`, state changes settle immediately and particles render a static frame with no frame loop.

## Auto-Masking in Background and Platform Boundaries

`MochiPrivacyScreen` and `Modifier.mochiPrivacyOnBackground` observe host state while mounted with `enabled = true` and restore window flags via per-`Activity` reference counting when unmounted or disabled, leaving other screens unaffected.

| Platform / API | UI Masking Timing | Recents Thumbnail and Screenshot Boundaries |
|---|---|---|
| Android 13+ (API 33+) | Masks synchronously on `Lifecycle.Event.ON_PAUSE` without waiting for a spring, reveals on `ON_RESUME`, and pauses the particle loop after `ON_STOP`. | `MochiRecentsPolicy.Auto` (default) and `RecentsOnly` call `Activity.setRecentsScreenshotEnabled(false)` so the system Recents overview omits the live page thumbnail while normal foreground screenshots remain allowed. `SecureWindow` additionally blocks foreground screenshots and screen recording. |
| Android 6.0–12L (API 23–32) | Same immediate `ON_PAUSE` masking and invalidation, keeping split-screen unfocused windows and the first resumed frame masked. | `setRecentsScreenshotEnabled` is unavailable before API 33, and WindowManager may snapshot the previous buffer before an `onPause` frame commits. `Auto` (default) applies `FLAG_SECURE` while active to prevent cleartext Recents thumbnails (which also blocks foreground screenshots on that screen). Pass `RecentsOnly` if foreground screenshots must remain enabled on API 23–32 (Recents redraw is then best-effort). |
| Desktop (Skiko, Alpha) | Observes `WindowInfo.isWindowFocused`: losing focus or minimizing switches immediately to a static particle mask with zero background CPU/GPU frame ticks, and regaining focus reveals with a radial wave. | OS task-switcher thumbnails on desktop are managed by the host window manager; `MochiRecentsPolicy` performs no native window-flag calls on desktop. |

## Rendering Pipeline and Performance

- **Shader tiers**: Android 13+ hardware canvases use AGSL `RuntimeShader`; OpenGL ES 3 devices on Android 10–12L (or with `MochiGraphics.forceGlsl`) use GLSL hardware buffers; Desktop uses SkSL; Android 6.0–9, `MochiGraphicsLevel.Mid`, and software canvases fall back to native `Canvas` batch point drawing backed by pre-allocated `FloatArray` buffers (zero per-frame heap allocations).
- **Cached low-res sampling**: Offscreen `32×32` capture and `8×8` palette harmonization run once on initial hide, size change, or theme change. Particle drift updates only float uniforms without re-recording child content.
- **Offscreen culling and particle caps**: The frame loop runs only when `style == MochiPrivacyStyle.Particles`, the node is hidden or mid-transition, `boundsInWindow()` is non-empty (inside the visible viewport), the host is active, and reduced motion is off. Large areas exceeding `MaxParticleCount` (`4800`) automatically widen particle spacing; the Canvas fallback caps each node at `MaxFallbackParticles` (`400`) particles.

## Parameters

### `Modifier.mochiPrivacy`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `hidden` | `Boolean` | Required | Whether the content is masked. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Visual masking style (`Particles`, `Frosted`, `Mosaic`, or `Redacted`). |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | Clipping outline for the mask. |
| `onClick` | `(() -> Unit)?` | `null` | Handles taps on the mask when non-`null` while preserving ancestor scroll gestures. |
| `hiddenContentDescription` | `String?` | `null` | Replacement accessibility label exposed while hidden; hides the node from accessibility when `null` and `onClick` is `null`. |
| `blockTouchesWhenHidden` | `Boolean` | `false` | Intercepts pointer gestures targeting child controls while `hidden = true` and `onClick == null`. |
| `revealOrigin` | `Offset` | `Offset.Unspecified` | Local pixel origin for the reveal/hide wave; uses the latest touch point or bounds center when unspecified. |

### `MochiPrivacyBox`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `hidden` | `Boolean` | Required | Whether `content` is masked; wraps `content` in `DisableSelection` while `true`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the container. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Visual masking style. |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | Clipping outline for the mask. |
| `onClick` | `(() -> Unit)?` | `null` | Optional tap callback. |
| `hiddenContentDescription` | `String?` | `null` | Replacement accessibility label exposed while hidden. |
| `blockTouchesWhenHidden` | `Boolean` | `true` | Intercepts child touch input while `hidden = true` and `onClick == null`. |
| `contentAlignment` | `Alignment` | `Alignment.TopStart` | Alignment of children inside the box. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Protected content slot. |

### `MochiPrivacyScreen` and `Modifier.mochiPrivacyOnBackground`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `modifier` | `Modifier` | `Modifier` | Outer modifier for `MochiPrivacyScreen`. |
| `enabled` | `Boolean` | `true` | Enables automatic background masking and system Recents thumbnail protection. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Mask style used while backgrounded. |
| `recentsPolicy` | `MochiRecentsPolicy` | `MochiRecentsPolicy.Auto` | System Recents protection policy (`Auto`, `RecentsOnly`, `SecureWindow`, or `None`). |
| `shape` | `Shape` | `RectangleShape` | Mask outline shape on `mochiPrivacyOnBackground`. |
| `onBackgroundPrivacyChange` | `((Boolean) -> Unit)?` | `null` | Optional callback invoked when background masking activates or clears. |
| `content` | `@Composable BoxScope.() -> Unit` | Required | Screen content slot for `MochiPrivacyScreen`. |

## Defaults

### `MochiPrivacyDefaults`

| Name | Value | Description |
|---|---|---|
| `CornerRadius` | `8.dp` | Default corner radius for privacy masks. |
| `Shape` | `MochiRoundedRectangle(8.dp)` | Default G2 continuous-corner mask shape. |
| `MinSampleCellSize` | `18.dp` | Minimum width and height of each low-resolution sampled color cell. |
| `MaxSampleGrid` | `8` | Maximum sampled cells per axis (at most `8×8`). |
| `MaxParticleCount` | `4800` | Logical particle threshold above which shader particle spacing widens on large surfaces. |
| `MaxFallbackParticles` | `400` | Maximum particles drawn per node in the non-shader Canvas batch fallback. |
| `RevealFeather` | `28.dp` | Feather width along the expanding or collapsing wave front. |
| `redactedColor()` | Theme-derived `Color` | Opaque container fill used by `MochiPrivacyStyle.Redacted` in light and dark modes. |
