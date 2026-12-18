# Privacy Masking

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/privacy.md)

`Modifier.mochiPrivacy`, `MochiPrivacyBox`, `Modifier.mochiPrivacyOnBackground`, and `MochiPrivacyScreen` (`ui.feice.mochi.effect.privacy`) mask text, images, list rows, cards, or full screens, and can automatically cover an entire page when the app moves to the background.

Once settled in the hidden state, original content pixels are never drawn to the screen canvas. Masks are synthesized exclusively from an offscreen low-resolution grid capped at `16×16` cells (with each cell spanning at least `14.dp`) and pre-filtered with multi-pass Gaussian smoothing. Boosting screenshot contrast, applying deconvolution, or sampling pixels cannot recover the underlying text or details. While hidden, descendant accessibility semantics are cleared, and `MochiPrivacyBox` / `MochiPrivacyScreen` disable text selection and copy even inside an outer `SelectionContainer`.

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

var codeHidden by rememberSaveable { mutableStateOf(true) }
var balanceHidden by rememberSaveable { mutableStateOf(true) }
var noteHidden by rememberSaveable { mutableStateOf(true) }

// 1. Screen-scoped background masking: active only while this route is mounted
MochiPrivacyScreen(enabled = true) {
    // 2. Inline list rows with distinct styles and style-specific transitions
    MochiListSection(header = "Account") {
        MochiListRow(
            title = "Verification Code",
            onClick = { codeHidden = !codeHidden },
            trailing = {
                Text(
                    text = "492 817",
                    modifier = Modifier.mochiPrivacy(
                        hidden = codeHidden,
                        style = MochiPrivacyStyle.Particles,
                        shape = MochiRoundedRectangle(6.dp),
                    ),
                )
            },
        )
        MochiListRow(
            title = "Available Balance",
            onClick = { balanceHidden = !balanceHidden },
            trailing = {
                Text(
                    text = "¥ 128,450.00",
                    modifier = Modifier.mochiPrivacy(
                        hidden = balanceHidden,
                        style = MochiPrivacyStyle.Frosted,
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

## Styles, Transitions, and Anti-Recovery Design

| Style | Appearance | Interruptible Spring Transition |
|---|---|---|
| `MochiPrivacyStyle.Particles` | Default style modeled after Telegram spoilers. Sparse fine particles perform independent slow random walks with fade-in / fade-out respawn lifecycles. Text and inline UI render monochrome particles matching the content ink without a background box; photos and opaque media render a smooth deep-blurred color backdrop topped with light particles. | Expands from the tap point, pushing and scattering particles outward as they shrink and fade out; gathers back when re-hidden. |
| `MochiPrivacyStyle.Frosted` | Evaluates 4-tap cubic B-spline interpolation, vibrancy boost, and triangular anti-banding dither over the Gaussian-preblurred low-resolution grid, producing smooth frosted glass with no grid blocks, no color banding, and no glyph detail. | Uniformly retracts the optical Gaussian blur radius from `24.dp` down to `0.dp` as content focuses into clarity; blurs back out when re-hidden. |
| `MochiPrivacyStyle.Redacted` | Covers the shape with an opaque continuous-corner block derived from the theme surface without reading any color from the underlying content. | Wipes open horizontally from the leading edge (left-to-right in LTR, right-to-left in RTL) like erasing a strip; wipes back across when re-hidden. |

- **Macro cell floor**: Each sampled color cell spans at least `MochiPrivacyDefaults.MinSampleCellSize` (`14.dp`), capped at `16×16` cells, followed by 64-step channel quantization and multi-pass separable Gaussian-approximate smoothing. Empty trailing cells on short text are equalized toward mean coverage so character counts and line lengths do not leak.
- **Interruptible springs**: Setting `hidden = false` animates with `MochiMotionTokens.Page` (`0.42s`, critically damped); setting `hidden = true` animates with `MochiMotionTokens.Settle` (`0.28s`, critically damped). Mid-flight taps preserve current progress and spring velocity. During `Particles` scatter and `Redacted` side-wipe transitions, original content in the covered region is masked to zero alpha.
- **Reduced motion**: When system animations are disabled or `LocalMochiReduceMotion` is `true`, state changes settle immediately and particles render a static frame with no frame loop.

## Auto-Masking in Background and Platform Boundaries

`MochiPrivacyScreen` and `Modifier.mochiPrivacyOnBackground` observe host state while mounted with `enabled = true` and restore window flags via per-`Activity` reference counting when unmounted or disabled, leaving other screens unaffected.

| Platform / API | UI Masking Timing | Recents Thumbnail and Screenshot Boundaries |
|---|---|---|
| Android 13+ (API 33+) | Masks synchronously on `Lifecycle.Event.ON_PAUSE` without waiting for a spring, reveals on `ON_RESUME` using the active style's spring transition, and pauses the particle loop after `ON_STOP`. | `MochiRecentsPolicy.Auto` (default) and `RecentsOnly` call `Activity.setRecentsScreenshotEnabled(false)` so the system Recents overview omits the live page thumbnail while normal foreground screenshots remain allowed. `SecureWindow` additionally blocks foreground screenshots and screen recording. |
| Android 6.0–12L (API 23–32) | Same immediate `ON_PAUSE` masking and invalidation, keeping split-screen unfocused windows and the first resumed frame masked. | `setRecentsScreenshotEnabled` is unavailable before API 33, and WindowManager may snapshot the previous buffer before an `onPause` frame commits. `Auto` (default) applies `FLAG_SECURE` while active to prevent cleartext Recents thumbnails (which also blocks foreground screenshots on that screen). Pass `RecentsOnly` if foreground screenshots must remain enabled on API 23–32 (Recents redraw is then best-effort). |
| Desktop (Skiko, Alpha) | Observes `WindowInfo.isWindowFocused`: losing focus or minimizing switches immediately to a static mask with zero background CPU/GPU frame ticks, and regaining focus reveals smoothly. | OS task-switcher thumbnails on desktop are managed by the host window manager; `MochiRecentsPolicy` performs no native window-flag calls on desktop. |

## Rendering Pipeline and Performance

- **Shader tiers**: Android 13+ hardware canvases use AGSL `RuntimeShader`; OpenGL ES 3 devices on Android 10–12L (or with `MochiGraphics.forceGlsl`) use GLSL hardware buffers; Desktop uses SkSL; Android 6.0–9, `MochiGraphicsLevel.Mid`, and software canvases fall back to native `Canvas` batch point drawing and high-quality filtered bitmaps backed by pre-allocated `FloatArray` buffers (zero per-frame heap allocations).
- **Cached low-res sampling**: Offscreen `48×48` capture and `<= 16×16` pre-smoothed buffer generation run once on initial hide, size change, or theme change. Particle motion updates only float uniforms without re-recording child content.
- **Offscreen culling and particle caps**: The frame loop runs only when `style == MochiPrivacyStyle.Particles`, the node is hidden or mid-transition, `boundsInWindow()` is non-empty (inside the visible viewport), the host is active, and reduced motion is off. Particle spacing widens sub-linearly on large areas and obeys `MaxParticleCount` (`1800`); the Canvas fallback caps each node at `MaxFallbackParticles` (`220`) particles.

## Parameters

### `Modifier.mochiPrivacy`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `hidden` | `Boolean` | Required | Whether the content is masked. |
| `style` | `MochiPrivacyStyle` | `MochiPrivacyStyle.Particles` | Visual masking style (`Particles`, `Frosted`, or `Redacted`). |
| `shape` | `Shape` | `MochiPrivacyDefaults.Shape` | Clipping outline for the mask. |
| `onClick` | `(() -> Unit)?` | `null` | Handles taps on the mask when non-`null` while preserving ancestor scroll gestures. |
| `hiddenContentDescription` | `String?` | `null` | Replacement accessibility label exposed while hidden; hides the node from accessibility when `null` and `onClick` is `null`. |
| `blockTouchesWhenHidden` | `Boolean` | `false` | Intercepts pointer gestures targeting child controls while `hidden = true` and `onClick == null`. |
| `revealOrigin` | `Offset` | `Offset.Unspecified` | Local pixel origin for the `Particles` scatter transition; uses the latest touch point or bounds center when unspecified. |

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
| `MinSampleCellSize` | `14.dp` | Minimum width and height of each low-resolution sampled color cell. |
| `MaxSampleGrid` | `16` | Maximum macro grid cells per axis (at most `16×16`). |
| `MaxParticleCount` | `1800` | Logical particle threshold above which shader particle spacing widens on large surfaces. |
| `MaxFallbackParticles` | `220` | Maximum particles drawn per node in the non-shader Canvas batch fallback. |
| `RevealFeather` | `32.dp` | Feather width along the expanding or collapsing particle scatter front. |
| `FrostedBlurRadius` | `24.dp` | Peak optical Gaussian blur radius during `Frosted` reveal and hide transitions. |
| `RedactedWipeFeather` | `14.dp` | Feather width along the leading erase edge of `Redacted` side-wipe transitions. |
| `redactedColor()` | Theme-derived `Color` | Opaque container fill used by `MochiPrivacyStyle.Redacted` in light and dark modes. |
