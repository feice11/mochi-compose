# Haptics & Sound Feedback

Unified sensory feedback APIs live in `ui.feice.mochi.haptic` (`MochiFeedback`, `MochiHaptic`), original physical-modeling sound APIs live in `ui.feice.mochi.sound` (`MochiSound`), the liquid bridge tracker lives in `ui.feice.mochi.effect.metaball`, and the backwards-compatible handle lives in `ui.feice.mochi.utils` (`MochiHaptics`).

Mochi follows a restrained, layered tactile model inspired by iOS Taptic Engine:
- **Light, differentiated daily interactions**: Under the default `IosLike` profile, ordinary buttons, toolbar icons, and navigation rows stay quiet rather than buzzing on every tap. Segmented switches, tab bars, chips, calendars, and swatches emit a delicate `Selection` cue; keypad digits, clear icons, and removable chips emit `Light`; switches, magnetic detents, gesture thresholds, long-press lifts, and drag settles each carry distinct envelopes and primitive pairs.
- **Strong haptics reserved for critical moments**: Higher amplitudes and low-frequency impacts are reserved strictly for `Error` and `Destructive` confirmations.
- **Frame-aligned sound & haptics**: Every semantic cue pairs its haptic recipe with an original physically modeled acoustic cue (borosilicate glass, hardwood, polycarbonate/PBT keycap modal synthesis with 3 non-repeating micro-variants per cue), dispatched on the same frame via `MochiFeedback.perform(cue)` (`< 1ms` delta) with matched dynamic weight.

## Unified entry point and theme setup

Configure `hapticSpec` and `soundSpec` on the root `MochiTheme`, and trigger feedback inside components through `MochiTheme.feedback.perform(...)` or `rememberMochiFeedback()`:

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

    // Locally retune haptics or mute sound in a subtree
    MochiHapticScope(spec = MochiHapticSpec.Gentle) {
        MochiSoundScope(spec = MochiSoundSpec.Off) {
            /* Descendant components read the scoped specs */
        }
    }
}
```

## Specs (`MochiHapticSpec` & `MochiSoundSpec`)

| Property | Default | Description |
|---|---|---|
| `MochiHapticSpec.profile` | `MochiHapticProfile.IosLike` | `IosLike` (default; ordinary taps stay silent), `Rich` (enables subtle `Tap`, continuous texture, and lower-threshold overscroll bounce), `Off`, `Inherit` |
| `MochiHapticSpec.intensityScale` | `1.0f` | Global amplitude multiplier, clamped to `0.2f..1.5f` |
| `MochiHapticSpec.sharpnessBias` | `0.0f` | Global sharpness offset, clamped to `-0.5f..0.5f` |
| `MochiHapticSpec.liquidTension` | `true` | Enables active liquid-glass and metaball bridge coalescence (`Coalesce`) and neck snap (`PinchOff`) feedback |
| `MochiHapticSpec.continuousTexture` | `false` | Enables stepless continuous micro-texture streams on linear actuators |
| `MochiHapticSpec.backendPolicy` | `MochiHapticBackend.Auto` | Backend policy: `Auto`, `XiaomiCrisp`, `RichTap`, `Android16Envelope`, `AndroidComposition`, `SystemView` |
| `MochiHapticSpec.respectSystemSettings` | `true` | Honors the system Touch Feedback toggle; set `false` in preview labs |
| `MochiSoundSpec.enabled` | `true` | Enables paired UI sound effects |
| `MochiSoundSpec.volumeScale` | `1.0f` | Global volume multiplier, clamped to `0f..1.5f` (applied over restrained `0.14..0.42` per-cue base gains) |
| `MochiSoundSpec.respectSystemSettings` | `true` | Honors system Touch Sounds (`SOUND_EFFECTS_ENABLED`), Silent/Vibrate ringer modes, and Do Not Disturb |

## Semantic tiers (`MochiFeedbackCue`)

| Cue | Shortcut / factory | Composition primitives (API 30+) | Acoustic material | Typical components |
|---|---|---|---|---|
| `Tap` | `MochiFeedback.Tap` | `TICK(0.18)` (`Rich` only) | Soft matte keycap micro-tap | Ordinary buttons, bar icons, navigation rows |
| `Selection` | `MochiFeedback.Selection` | `TICK(0.22)` | Warm hardwood click | Segmented controls, tab bars, filter chips, calendar days, color swatches |
| `Light` | `MochiFeedback.Light` | `TICK(0.24)` | Crisp short PBT keycap transient | Keypad digits, text clear icon, password eye toggle, removable chips |
| `Micro` | `MochiFeedback.Micro` | `LOW_TICK(0.14)` | Ultra-fine pick grain | Fine slider texture (muted on ERM rotors) |
| `Tick(v, s)` | `MochiFeedback.tick` / `wheelTick` / `stepperTick` | `LOW_TICK` or `TICK(0.16..0.34)` | Hardwood ratchet tick | Wheel pickers, step sliders, auto-repeat steppers, index bars, slide-select |
| `SoftTick` | `MochiFeedback.SoftTick` | `LOW_TICK(0.18)` | Warm low-frequency tick | Chart deselection, fast repeat tail |
| `ToggleOn` | `MochiFeedback.ToggleOn` | `LOW_TICK(0.20) -> 16ms -> CLICK(0.32)` | Two-note ascending latch | `MochiSwitch`, `MochiCheckbox` on |
| `ToggleOff` | `MochiFeedback.ToggleOff` | `TICK(0.22) -> 14ms -> LOW_TICK(0.18)` | Two-note descending release | `MochiSwitch`, `MochiCheckbox` off |
| `Snap` | `MochiFeedback.Snap` | `LOW_TICK(0.18) -> 12ms -> TICK(0.30)` | Magnetic detent lock | Slider origin/detents, sheet detents |
| `PullOut` | `MochiFeedback.PullOut` | `TICK(0.20)` | Subtle detent release | Pulling out of a magnetic detent |
| `ThresholdActivate` | `MochiFeedback.ThresholdActivate` | `QUICK_RISE(0.30) -> 18ms -> CLICK(0.36)` | Rising commit threshold | Pull-to-refresh ready, swipe action armed, pull-down search |
| `ThresholdDeactivate` | `MochiFeedback.ThresholdDeactivate` | `LOW_TICK(0.18)` | Descending disarm | Retreating back below commit threshold |
| `Rise` | `MochiFeedback.Rise` | `QUICK_RISE(0.34) -> 20ms -> CLICK(0.38)` | Borosilicate harmonic lift | Context menu pop, spotlight lift, scrollbar scrub grab |
| `Pickup` | `MochiFeedback.Pickup` | `QUICK_RISE(0.30)` | Light upward lift | Reorderable list pickup, metaball pickup |
| `Settle` | `MochiFeedback.Settle` | `LOW_TICK(0.24) -> 16ms -> TICK(0.20)` | Warm damped settle | Reorder drop, menu item commit, send message, primary dialog confirm |
| `Boundary(v)` | `MochiFeedback.boundary(v)` | `THUD(0.20..0.52) + TICK` | Damped shell stop | Slider ends, stepper bounds, non-looping wheel edges |
| `Coalesce(v)` | `MochiFeedbackCue.Coalesce(v)` | `THUD(0.24..0.44) -> LOW_TICK` | Upward surface-tension droplet merge | Active liquid-glass and metaball fusion |
| `PinchOff(v)` | `MochiFeedbackCue.PinchOff(v)` | `QUICK_FALL(0.26..0.46) -> CLICK` | Capillary neck snap | Active liquid-glass and metaball separation |
| `Success` | `MochiFeedback.Success` | `TICK(0.26) -> 68ms -> CLICK(0.38)` | Clear glass ascending fifth | Passcode unlock, OTP completion, download complete |
| `Warning` | `MochiFeedback.Warning` | `CLICK(0.36) -> 86ms -> CLICK(0.32)` | Double wood alert | Warning banners and alerts |
| `Error` | `MochiFeedback.Error` | `CLICK(0.54) -> CLICK(0.42) -> LOW_TICK(0.28)` | Three-pulse descending staccato | Passcode reject shake, validation failure |
| `Destructive` | `MochiFeedback.Destructive` | `THUD(0.58) -> 24ms -> QUICK_FALL(0.52)` | Deep damped impact | Destructive row/dialog confirm, hold-to-confirm completion |

## Layered hardware fallback & semantic throttling

1. **Xiaomi / HyperOS Direct Crisp**: Under `Auto` at normal intensity, Xiaomi linear actuators invoke factory-calibrated `MiuiHapticFeedbackConstants` (`MESH_LIGHT`, `TAP_LIGHT`, `FLICK_LIGHT`, `SWITCH`) directly without minimum duration floors or coarse buzz fallbacks.
2. **Android 11+ `VibrationEffect.Composition`**: Uses supported `PRIMITIVE_TICK / LOW_TICK / CLICK / THUD / SPIN / QUICK_RISE / SLOW_RISE / QUICK_FALL` with true inter-primitive pauses (`pauseMillis`); recipes requiring unsupported `THUD` or `QUICK_FALL` yield to Tier 2 amplitude waveforms rather than collapsing into `CLICK`.
3. **API 26+ `AmplitudeWaveform`**: Synthesizes short multi-segment `VibrationEffect.createWaveform(timings, amplitudes, -1)` envelopes on amplitude-capable motors lacking composition primitives.
4. **Predefined & View Fallback**: Falls back to `VibrationEffect.createPredefined` (`EFFECT_HEAVY_CLICK` reserved strictly for `Destructive` / `HeavyClick`) and crisp `View.performHapticFeedback` chains only when amplitude control is absent.
5. **Semantic Throttling**: Continuous `Tick` streams use a single `10ms` intake gate plus an 8-slot bounded worker queue so wheel and slider steps track 1:1 without dropping ticks; same-millisecond duplicate discrete triggers coalesce without swallowing subsequent `Snap` or `Boundary` cues.

## Custom `.he` DSL & liquid bridge tracking

For continuous micro-texture or custom RichTap `.he` waveforms, use `MochiTheme.haptic` and `mochiHeEffect`. For custom liquid-glass or metaball pairs, `rememberMochiLiquidBridgeTracker()` routes coalescence and pinch-off events through `MochiFeedback` automatically. `rememberMochiHaptics()` remains available as a delegating compatibility wrapper over `MochiFeedback`.
