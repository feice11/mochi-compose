# Haptics & Sound Feedback

Unified sensory feedback APIs live in `ui.feice.mochi.haptic` (`MochiFeedback`, `MochiHaptic`, `MochiSoundHaptics`), physical-modeling sound APIs live in `ui.feice.mochi.sound` (`MochiSound`, `MochiSoundCue`, `MochiSoundSpec`), the liquid bridge tracker lives in `ui.feice.mochi.effect.metaball` (`MochiLiquidBridgeTracker`), and the vibration-only compatibility handle lives in `ui.feice.mochi.utils` (`MochiHaptics`).

Mochi organizes tactile and acoustic output into restrained semantic tiers:
- **Differentiated daily interactions**: Under the default `MochiHapticProfile.IosLike` profile, ordinary buttons, toolbar icons, and navigation rows stay quiet on tap. Segmented switches, tab bars, filter chips, calendars, and color swatches emit `MochiSoundCue.Selection`; keypad digits, clear buttons, and removable chips emit `MochiSoundCue.Light`; switches, magnetic detents, gesture thresholds, long-press lifts, and drag settles each use distinct transient timings and envelopes.
- **High-amplitude impacts reserved for critical outcomes**: Stronger amplitudes and low-frequency thuds are reserved for `MochiSoundCue.Error` and `MochiSoundCue.Destructive`.
- **Onset-aligned sound & haptics**: Each `MochiSoundCue` pairs an acoustic asset family (borosilicate glass, hardwood, and polycarbonate/PBT keycap modal synthesis with 3 non-repeating micro-variants per cue) with an onset-matched haptic recipe in `MochiSoundHaptics`, dispatched together through `MochiFeedback.perform(cue)`.

## Unified entry point and theme setup

Configure `hapticSpec` and `soundSpec` on the root `MochiTheme`, and trigger feedback inside event callbacks through `MochiTheme.feedback` or `rememberMochiFeedback()`:

```kotlin
import ui.feice.mochi.haptic.MochiHapticScope
import ui.feice.mochi.haptic.MochiHapticSpec
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.sound.MochiSoundScope
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.theme.MochiTheme

MochiTheme(
    colors = colors,
    hapticSpec = MochiHapticSpec.Default,
    soundSpec = MochiSoundSpec.Default,
) {
    val feedback = MochiTheme.feedback
    // Inside gesture or click callbacks:
    // feedback.perform(MochiSoundCue.Selection)
    // feedback.toggle(checked = true)
    // feedback.wheelTick(itemsPerSec)

    // Locally retune haptics or mute sound in a subtree
    MochiHapticScope(spec = MochiHapticSpec.Gentle) {
        MochiSoundScope(spec = MochiSoundSpec.Off) {
            val scopedFeedback = rememberMochiFeedback()
            /* Descendant components read the scoped specs */
        }
    }
}
```

## Specs (`MochiHapticSpec` & `MochiSoundSpec`)

### `MochiHapticSpec`

`MochiHapticSpec` (`ui.feice.mochi.haptic`) configures tactile density, amplitude/sharpness scaling, and backend selection via `LocalMochiHapticSpec` and `MochiHapticScope`. Its computed properties `clampedIntensity` (`0.2f..1.5f`), `clampedSharpnessBias` (`-0.5f..0.5f`), and `effectiveProfile` (`Inherit` resolved to `IosLike`) normalize out-of-range inputs.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `profile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Tactile density tier: `IosLike` (ordinary taps stay silent), `Rich` (enables `Tap`, continuous texture, and `0.10f` overscroll bounce threshold), `Off`, or `Inherit` |
| `intensityScale` | `Float` | `1.0f` | Global amplitude multiplier, clamped to `0.2f..1.5f` via `clampedIntensity` |
| `sharpnessBias` | `Float` | `0.0f` | Global sharpness offset, clamped to `-0.5f..0.5f` via `clampedSharpnessBias` |
| `liquidTension` | `Boolean` | `true` | Enables active liquid-glass and metaball bridge coalescence (`LiquidCoalesce`) and separation (`LiquidPinchOff`) feedback |
| `continuousTexture` | `Boolean` | `false` | Enables stepless continuous micro-texture streams (`updateContinuousTexture`) on linear actuators even when `profile` is `IosLike` |
| `backendPolicy` | `MochiHapticBackend` | `MochiHapticBackend.Auto` | Hardware routing policy: `Auto`, `XiaomiCrisp`, `RichTap`, `Android16Envelope`, `AndroidComposition`, or `SystemView` |
| `respectSystemSettings` | `Boolean` | `true` | Honors the system Touch Feedback toggle; set `false` for in-app preview labs |

`MochiHapticSpec` presets:

| Name | Value | Description |
|---|---|---|
| `MochiHapticSpec.Default` | `MochiHapticSpec()` | `IosLike` profile at `1.0f` intensity, `0.0f` sharpness bias, `liquidTension = true`, `continuousTexture = false` |
| `MochiHapticSpec.Rich` | `profile = Rich, continuousTexture = true` | Enables `Tap` on ordinary presses, continuous micro-texture modulation, and lower-threshold overscroll bounce |
| `MochiHapticSpec.Mechanical` | `profile = IosLike, intensityScale = 1.08f, sharpnessBias = 0.20f` | Slightly firmer, crisper transients while keeping `IosLike` tap restraint |
| `MochiHapticSpec.Gentle` | `profile = IosLike, intensityScale = 0.72f, sharpnessBias = -0.18f` | Reduced amplitude and softer, lower-frequency transients |
| `MochiHapticSpec.Off` | `profile = Off, liquidTension = false, continuousTexture = false` | Disables all haptic output |

### `MochiSoundSpec`

`MochiSoundSpec` (`ui.feice.mochi.sound`) configures UI sound playback via `LocalMochiSoundSpec` and `MochiSoundScope`. `clampedVolume` clamps `volumeScale` to `0f..1f` and multiplies each cue's `baseGain` (`0.11f..0.34f`).

| Parameter | Type | Default | Description |
|---|---|---|---|
| `enabled` | `Boolean` | `true` | Enables paired UI sound playback |
| `volumeScale` | `Float` | `1.0f` | Global volume multiplier, clamped to `0f..1f` (`clampedVolume`) and applied over `0.11f..0.34f` per-cue `baseGain` |
| `respectSystemSettings` | `Boolean` | `true` | Honors system Touch Sounds (`SOUND_EFFECTS_ENABLED`), Silent/Vibrate ringer modes, and Do Not Disturb |

`MochiSoundSpec` presets:

| Name | Value | Description |
|---|---|---|
| `MochiSoundSpec.Default` | `MochiSoundSpec()` | Enabled at `volumeScale = 1.0f`, honoring system sound and ringer settings |
| `MochiSoundSpec.Gentle` | `MochiSoundSpec(volumeScale = 0.6f)` | Scales UI sound gain to `60%` while honoring system settings |
| `MochiSoundSpec.Preview` | `MochiSoundSpec(volumeScale = 1.0f, respectSystemSettings = false)` | Bypasses system Touch Sounds and ringer mute gates for preview screens |
| `MochiSoundSpec.Off` | `MochiSoundSpec(enabled = false)` | Disables all UI sound playback |

## Semantic cues (`MochiSoundCue` & `MochiSoundHaptics`)

`MochiSoundCue` (`ui.feice.mochi.sound`) defines the 21 sound-and-haptic semantic cues (`assetPrefix: String`, `baseGain: Float` in `0.11f..0.34f`, `durationMillis: Int`). Ultra-fine slider grain `MicroTick` is vibration-only (`MochiHaptic.microTick()` / `MochiHapticEffect.MicroTick`, muted on ERM rotors) and does not have a `MochiSoundCue` entry.

| Cue (`MochiSoundCue`) | Gain / Duration | Paired `MochiFeedback` trigger | `Composition` pulses & onsets (API 30+) | Typical interactions |
|---|---|---|---|---|
| `Tap` | `0.11f` / `18ms` | `feedback.tap()` (`Rich` only) | `0ms: LOW_TICK(0.13)` | Ordinary buttons, bar icons, navigation rows (active only under `Rich`) |
| `Light` | `0.18f` / `22ms` | `feedback.perform(MochiSoundCue.Light)` | `0ms: TICK(0.21)` | Keypad digits, text clear button, password visibility toggle, removable chips |
| `Selection` | `0.20f` / `26ms` | `feedback.perform(MochiSoundCue.Selection)` | `0ms: TICK(0.24)` | Segmented controls, tab bars, filter chips, calendar days, color swatches |
| `Tick` | `0.13f` / `13ms` | `feedback.tick(v, s)` / `wheelTick` / `stepperTick` / `chargeTick` | `0ms: TICK(0.17)` (scaled) | Wheel pickers, stepped sliders, auto-repeat steppers, index bars |
| `SoftTick` | `0.11f` / `16ms` | `feedback.softTick(scale)` | `0ms: LOW_TICK(0.16)` | Chart deselection, high-speed auto-repeat tail, initial liquid stretch |
| `ToggleOn` | `0.24f` / `34ms` | `feedback.toggle(true)` | `0ms: LOW_TICK(0.14) -> 11ms: CLICK(0.33)` | `MochiSwitch`, `MochiCheckbox` checked |
| `ToggleOff` | `0.19f` / `32ms` | `feedback.toggle(false)` | `0ms: TICK(0.22) -> 10ms: LOW_TICK(0.14)` | `MochiSwitch`, `MochiCheckbox` unchecked |
| `Snap` | `0.22f` / `28ms` | `feedback.perform(MochiSoundCue.Snap)` | `0ms: CLICK(0.30)` | Magnetic slider origin/detents, sheet detent snap |
| `PullOut` | `0.15f` / `22ms` | `feedback.perform(MochiSoundCue.PullOut)` | `0ms: LOW_TICK(0.19)` | Pulling out of a magnetic slider or sheet detent |
| `ThresholdActivate` | `0.26f` / `44ms` | `feedback.threshold(true)` | `0ms: QUICK_RISE(0.23) -> 20ms: CLICK(0.37)` | Pull-to-refresh armed, swipe action armed, pull-down search armed |
| `ThresholdDeactivate` | `0.16f` / `24ms` | `feedback.threshold(false)` | `0ms: QUICK_FALL(0.19)` | Dragging back below an armed gesture threshold before release |
| `Rise` | `0.24f` / `50ms` | `feedback.perform(MochiSoundCue.Rise)` | `0ms: QUICK_RISE(0.25) -> 20ms: TICK(0.33)` | Context menu pop, spotlight lift, scrollbar scrub activation |
| `Pickup` | `0.21f` / `30ms` | `feedback.perform(MochiSoundCue.Pickup)` | `0ms: LOW_TICK(0.15) -> 9ms: TICK(0.27)` | Reorderable list item pickup, draggable token pickup |
| `Settle` | `0.22f` / `38ms` | `feedback.perform(MochiSoundCue.Settle)` | `0ms: TICK(0.17) -> 14ms: THUD(0.30)` | Reorder drop, menu item commit, send action, primary confirmation |
| `Boundary` | `0.21f` / `28ms` | `feedback.boundary(impact)` | `0ms: THUD(0.34)` (`0.55..1.25x`) | Slider ends, stepper limits, non-looping wheel boundaries |
| `LiquidCoalesce` | `0.19f` / `32ms` | `feedback.coalesce(velocity)` | `0ms: THUD(0.26)` (`0.70..1.15x`) | Active liquid-glass and metaball bridge fusion |
| `LiquidPinchOff` | `0.21f` / `32ms` | `feedback.pinchOff(velocity)` | `0ms: LOW_TICK(0.15) -> 14ms: TICK(0.33)` (`0.72..1.17x`) | Active liquid-glass and metaball bridge separation |
| `Success` | `0.32f` / `210ms` | `feedback.perform(MochiSoundCue.Success)` / `arrival(Success)` | `0ms: LOW_TICK(0.24) -> 72ms: CLICK(0.46)` | Passcode unlock, OTP completion, completed transfer |
| `Warning` | `0.30f` / `185ms` | `feedback.perform(MochiSoundCue.Warning)` / `arrival(Warning)` | `0ms: THUD(0.40) -> 96ms: THUD(0.46)` | Warning banners and caution alerts |
| `Error` | `0.34f` / `180ms` | `feedback.perform(MochiSoundCue.Error)` / `arrival(Error)` | `0ms: CLICK(0.58) -> 62ms: CLICK(0.45) -> 124ms: THUD(0.34)` | Passcode rejection shake, validation failure |
| `Destructive` | `0.32f` / `82ms` | `feedback.perform(MochiSoundCue.Destructive)` | `0ms: CLICK(0.54) -> 18ms: THUD(0.50)` | Destructive confirmation, hold-to-confirm completion |

### `MochiFeedback`, `MochiSound`, and `MochiSoundHaptics` APIs

`rememberMochiFeedback(profile: MochiHapticProfile = MochiHapticProfile.Inherit)` resolves a `MochiFeedback` instance for the current `View`, overriding `LocalMochiHapticSpec.current.profile` when `profile != MochiHapticProfile.Inherit`. Outside Compose, `MochiFeedback.perform(view, cue, hapticSpec, soundSpec, scale, rate)` dispatches directly against an Android `View`.

| Name | Value | Description |
|---|---|---|
| `feedback.haptic` / `feedback.sound` | `MochiHaptic` / `MochiSound` | Underlying haptic and sound controllers (each `NoOp` when disabled or in edit mode) |
| `feedback.perform(cue, scale = 1f, rate = 1f)` | `Unit` | Acquires the shared semantic throttle gate and dispatches `MochiSoundHaptics.effectFor(cue, scale)` and `sound.play(cue, scale, rate)` on the same frame |
| `feedback.tap()` | `Unit` | Emits `MochiSoundCue.Tap` only when `haptic.spec.effectiveProfile == MochiHapticProfile.Rich` |
| `feedback.toggle(checked)` | `Unit` | Emits `ToggleOn` when `checked` is `true`, or `ToggleOff` when `false` |
| `feedback.threshold(activated)` | `Unit` | Emits `ThresholdActivate` when `activated` is `true`, or `ThresholdDeactivate` when `false` |
| `feedback.tick(velocity = 0.45f, sharpness = 0.52f)` | `Unit` | Emits `Tick` with `scale` mapped to `0.55f..1.15f` and pitch `rate` mapped to `0.94f..1.06f` |
| `feedback.softTick(scale = 1f)` | `Unit` | Emits `SoftTick` at the given dynamic `scale` |
| `feedback.wheelTick(itemsPerSec)` | `Unit` | Attenuates amplitude at high angular speed (`0.14f..0.50f`) while adjusting sharpness for scrolling wheels |
| `feedback.stepperTick(accelFraction)` | `Unit` | Steps down tick weight across `0f..1f` auto-repeat acceleration, switching to `softTick()` above `0.84f` |
| `feedback.chargeTick(progress)` | `Unit` | Ramps tick velocity and sharpness upward across `0f..1f` hold progress |
| `feedback.boundary(impact = 0.5f)` | `Unit` | Emits `Boundary` with `scale` mapped to `0.55f..1.25f` |
| `feedback.coalesce(velocity = 0.5f)` | `Unit` | Emits `LiquidCoalesce` (`0.70f..1.15f` scale); muted when `liquidTension` is `false` |
| `feedback.pinchOff(velocity = 0.5f)` | `Unit` | Emits `LiquidPinchOff` (`0.72f..1.17f` scale); muted when `liquidTension` is `false` |
| `feedback.arrival(kind = Subtle, isBanner = false)` | `Unit` | Passive overlay arrival feedback (`Toast`, `Notification`, `CapsuleHud`); see `MochiFeedbackKind` below |
| `feedback.cancel()` | `Unit` | Clears queued haptic events and stops active vibration |
| `MochiFeedback.NoOp` | `MochiFeedback` | Silent instance wrapping `MochiHaptic.NoOp` and `MochiSound.NoOp` |
| `MochiFeedback.perform(view, cue, hapticSpec, soundSpec, scale, rate)` | `Unit` | Imperative `View`-based entry point for non-Compose call sites |

`MochiFeedbackKind` (`ui.feice.mochi.haptic`) controls passive arrival feedback for toasts, banners, and HUD capsules:

| Name | Value | Description |
|---|---|---|
| `MochiFeedbackKind.Subtle` | Passive arrival | Skipped if an active touch haptic fired within the last `120ms`; otherwise triggers `MochiHapticEffect.Selection` + `MochiSoundCue.Selection` (`0.72f` scale) when `isBanner = true`, or vibration-only `MochiHapticEffect.LowTick` when `isBanner = false` |
| `MochiFeedbackKind.Success` | Outcome arrival | Dispatches passive `MochiSoundCue.Success` haptics and sound |
| `MochiFeedbackKind.Warning` | Outcome arrival | Dispatches passive `MochiSoundCue.Warning` haptics and sound |
| `MochiFeedbackKind.Error` | Outcome arrival | Dispatches passive `MochiSoundCue.Error` haptics and sound |
| `MochiFeedbackKind.None` | Silent | Emits neither haptics nor sound on arrival |

Standalone sound and acoustic inspection helpers in `ui.feice.mochi.sound` and `ui.feice.mochi.haptic`:

| Name | Value | Description |
|---|---|---|
| `rememberMochiSound(spec = LocalMochiSoundSpec.current)` | `MochiSound` | Remembers a standalone sound controller (`MochiTheme.sound`, `MochiSound.NoOp`) |
| `sound.play(cue, dynamicScale = 1f, rate = 1f)` | `Boolean` | Plays one of the 3 non-repeating micro-variants for `cue`, returning `true` if dispatched |
| `cue.waveformTrace(context, bins = 72)` | `ImmutableList<Float>` | Decodes normalized `-1f..1f` peak waveform bins (`bins` clamped to `16..256`) from `mochi-sound/${assetPrefix}_1.wav` |
| `cue.durationMillis(context)` | `Long` | Returns the decoded WAV duration in milliseconds (falling back to `cue.durationMillis`) |
| `MochiSoundHaptics.effectFor(cue, scale = 1f)` | `MochiHapticEffect` | Builds the onset-aligned `MochiHapticEffect.SoundPaired` recipe (`scale` clamped to `0.25f..1.5f`) |
| `MochiSoundHaptics.onsetMillis(cue)` | `IntArray` | Returns the pulse onset timestamps in milliseconds for `cue` |

## Vibration-only controller (`MochiHaptic`, `MochiHapticCapabilities`, & `MochiHapticEffect`)

Use `MochiTheme.haptic` or `rememberMochiHaptic(spec = LocalMochiHapticSpec.current)` when you need vibration-only triggers (`microTick()`, `startLongPressCharge()`, `overscrollBounce()`, `heartbeat()`), continuous slider texture modulation, hardware capability inspection, or custom `.he` / envelope effects without playing audio.

### `MochiHaptic` methods

| Name | Value | Description |
|---|---|---|
| `haptic.spec` / `haptic.capabilities` | `MochiHapticSpec` / `MochiHapticCapabilities` | Current spec and probed actuator capabilities (`MochiHaptic.NoOp` when disabled) |
| `haptic.perform(effect)` | `Unit` | Dispatches any `MochiHapticEffect` through the semantic gate and hardware backend chain |
| `haptic.tapOpen()` / `lightClick()` / `selection()` | `Unit` | Discrete light transients (`tapOpen()` fires only under `MochiHapticProfile.Rich`) |
| `haptic.microTick()` / `lowTick()` / `originCross()` | `Unit` | Fine slider grain (`MicroTick`), soft low-frequency tick (`LowTick`), and zero-origin cross tick (`Tick(0.34f, 0.62f)`) |
| `haptic.tick(velocity = 0.45f, sharpness = 0.52f)` | `Unit` | Velocity- and sharpness-parameterized discrete tick |
| `haptic.wheelTick(itemsPerSec)` / `stepperRepeatTick(accelFraction)` / `chargeTick(progress)` | `Unit` | Dynamic tick curves for wheel pickers, auto-repeat steppers, and hold-to-confirm progress |
| `haptic.confirm()` / `heavyConfirm()` | `Unit` | Emits `MochiHapticEffect.Click` or `MochiHapticEffect.HeavyClick` |
| `haptic.toggle(checked)` / `thresholdActivate()` / `thresholdDeactivate()` | `Unit` | Switch/checkbox latch transients and gesture threshold cross cues |
| `haptic.detentSnapIn()` / `detentPullOut()` | `Unit` | Magnetic detent lock (`DetentSnap`) and release (`DetentPullOut`) |
| `haptic.boundaryHit(impactVelocity = 0.5f)` | `Unit` | Physical stop impact (`Boundary`) |
| `haptic.liquidCoalesce(velocityFraction = 0.5f)` / `liquidPinchOff(velocityFraction = 0.5f)` | `Unit` | Vibration-only surface-tension merge and separation (muted when `!spec.liquidTension` or on explicit ERM rotors) |
| `haptic.startLongPressCharge(durationMillis = 360)` / `longPressPop()` | `Unit` | Rising ramp (`80..2000ms`) and completion pop for hold-to-confirm gestures |
| `haptic.dragPickup()` / `dragDrop()` | `Unit` | Drag lift (`DragPickup`) and settle (`DragDrop`) |
| `haptic.overscrollBounce(velocityFraction)` | `Unit` | Linear-actuator-only rebound pulse above `0.10f` (`Rich`) or `0.14f` (`IosLike`) velocity fraction |
| `haptic.success()` / `warning()` / `reject()` / `destructive()` / `heartbeat()` | `Unit` | Outcome notifications (`Success`, `Warning`, `Error`, `Destructive`) and double-pulse `Heartbeat` |
| `haptic.feedbackArrival(kind = Subtle, isBanner = false)` | `Unit` | Vibration-only passive arrival cue with `120ms` active-touch coalescing |
| `haptic.updateContinuousTexture(intensity, sharpness = 0.5f, force = false)` | `Unit` | Streams continuous micro-texture on linear actuators when `spec.continuousTexture`, `Rich`, or `force = true` (`intensity <= 0.02f` stops the stream) |
| `haptic.stopContinuousTexture()` / `cancel()` | `Unit` | Stops continuous modulation or cancels all queued and active vibrations |

### `MochiHapticCapabilities`

`MochiHaptic.capabilities` reports hardware features probed once per application context:

| Name | Value | Description |
|---|---|---|
| `hasVibrator` / `hasVibratePermission` | `Boolean` | Whether a vibrator is present and `android.permission.VIBRATE` is granted |
| `hasLinearActuator` / `hasAmplitudeControl` | `Boolean` | Whether an LRA (non-rotor) actuator and variable amplitude control are available |
| `activeBackend` | `MochiHapticBackend` | Primary backend selected under `Auto` (`RichTap`, `XiaomiCrisp`, `AndroidComposition`, `Android16Envelope`, or `SystemView`) |
| `supportsXiaomiCrisp` | `Boolean` | Whether verified Xiaomi / HyperOS crisp feedback constants are available |
| `supportsRichTap` / `richTapRealtimeLoop` | `Boolean` | Whether RichTap `.he` playback and real-time loop modulation are supported |
| `supportsAndroid16Envelope` / `supportsResonantSweep` | `Boolean` | Whether Android 16+ (`API 36+`) envelope effects and frequency sweeps are supported |
| `supportsComposition` / `supportedPrimitivesMask` | `Boolean` / `Int` | Whether API 30+ `VibrationEffect.Composition` is available and bitmask of supported primitive IDs (`1..8`), queryable via `supportsPrimitive(primitiveId)` |
| `resonantFrequencyHz` / `qFactor` / `minFrequencyHz` / `maxFrequencyHz` / `maxAccelerationGs` | `Float` | Actuator frequency-response profile metrics (`Float.NaN` when unreported by the OS) |

### `MochiHapticEffect` & envelope tracing

`MochiHapticEffect` (`ui.feice.mochi.haptic`) is a sealed interface covering built-in discrete data objects (`Tap`, `MicroTick`, `LightClick`, `Selection`, `LowTick`, `Click`, `HeavyClick`, `ToggleOn`, `ToggleOff`, `ThresholdActivate`, `ThresholdDeactivate`, `DetentSnap`, `DetentPullOut`, `LongPressPop`, `DragPickup`, `DragDrop`, `Success`, `Warning`, `Error`, `Destructive`, `Heartbeat`), parameterized effects (`Tick(velocity = 0.45f, sharpness = 0.52f)`, `Boundary(impactVelocity = 0.5f)`, `LiquidCoalesce(velocity = 0.5f)`, `LiquidPinchOff(velocity = 0.5f)`, `LongPressCharge(durationMillis = 360)`, `OverscrollBounce(velocity = 0.5f)`, `ContinuousTexture(intensity, sharpness = 0.5f)`), sound-paired recipes (`SoundPaired`, created via `MochiSoundHaptics.effectFor`), and custom waveforms:
- `MochiHapticEffect.CustomHe(heJson: String, amplitude: Int = 255, freqOffset: Int = 0)`: RichTap `.he` JSON payload (`amplitude` clamped to `1..255`, `freqOffset` clamped to `-50..50`).
- `MochiHapticEffect.CustomEnvelope(initialSharpness: Float, controlPoints: ImmutableList<MochiEnvelopePoint>)`: Piecewise envelope where `initialSharpness` is in `0f..1f`, each `MochiEnvelopePoint(intensity: Float, sharpness: Float, durationMillis: Long)` has `intensity` and `sharpness` in `0f..1f` and `durationMillis > 0`, and the final point ends at `intensity == 0f`.
- `MochiHapticEffect.envelopeTrace(intensityScale: Float = 1f, sharpnessBias: Float = 0f): Pair<Float, ImmutableList<MochiEnvelopePoint>>`: Evaluates `(initialSharpness, controlPoints)` for any built-in, sound-paired, or custom effect for preview curves and diagnostics.

### Compatibility wrapper (`MochiHaptics`)

`rememberMochiHaptics(profile: MochiHapticProfile = MochiHapticProfile.Inherit)` (`ui.feice.mochi.utils.MochiHaptics`) wraps `MochiHaptic` (`delegate: MochiHaptic`, `MochiHaptics.NoOp`). It is vibration-only and does not play audio or delegate to `MochiFeedback`; use `MochiTheme.feedback` / `rememberMochiFeedback()` whenever paired UI sound should accompany haptics.

## Layered hardware routing & semantic throttling

Under `MochiHapticBackend.Auto` (or when pinned to a specific `backendPolicy`), `MochiHaptic` dispatches across 5 hardware tiers:

1. **Tier 1 — `XiaomiCrisp` (Main-thread direct crisp)**: On verified Xiaomi / HyperOS linear actuators outside unattached popup windows, eligible discrete effects invoke factory-calibrated `MiuiHapticFeedbackConstants` (`MESH_LIGHT`, `TAP_LIGHT`, `FLICK_LIGHT`, `SWITCH`) directly on the host `View` without duration floors; unsupported effects fall through immediately to hardware tiers.
2. **Tier 2 — `RichTap` (`.he` one-shot & real-time loop)**: On RichTap-capable devices, both `MochiSoundHaptics` sound-paired cues and pure `MochiHapticEffect` / `CustomHe` payloads dispatch onset-aligned `.he` JSON patterns with scaled amplitude and frequency offset, while `ContinuousTexture` modulates a real-time `.he` grain loop (`10ms` interval) when `richTapRealtimeLoop` is available.
3. **Tier 3 — `AndroidComposition` (`VibrationEffect.Composition`, API 30+)**: For short crisp transients (`SoundPaired` pulses and discrete `MochiHapticEffect` cues) and `ContinuousTexture` micro-grains (`26ms` interval), composes hardware primitives (`PRIMITIVE_TICK`, `LOW_TICK`, `CLICK`, `THUD`, `SPIN`, `QUICK_RISE`, `SLOW_RISE`, `QUICK_FALL`) with exact inter-primitive `pauseMillis` delays matching acoustic onsets. Recipes whose required primitives lack clean hardware support yield to lower tiers rather than collapsing into coarse `CLICK` pulses.
4. **Tier 4 — `Android16Envelope` (`API 36+` envelope builder)**: On Android 16+ actuators reporting `supportsAndroid16Envelope`, synthesizes piecewise intensity/sharpness curves (`MochiEnvelopePoint`) for `CustomEnvelope`, `LongPressCharge`, `OverscrollBounce`, `Heartbeat`, compiled `CustomHe` fallbacks, and unhandled discrete recipes.
5. **Tier 5 — `AmplitudeWaveform` (API 26+) & Predefined / `SystemView` fallback**: Synthesizes multi-segment `VibrationEffect.createWaveform(timings, amplitudes, -1)` envelopes on amplitude-capable motors; when amplitude control or `VIBRATE` permission is unavailable, falls back to `VibrationEffect.createPredefined` (`EFFECT_HEAVY_CLICK` reserved strictly for `Destructive` and `HeavyClick`) and `View.performHapticFeedback`.

**Semantic throttling**:
- **Continuous ticks (`10ms` gate + bounded priority queue)**: `Tick`, `SoftTick`, `MicroTick`, `LowTick`, and `ContinuousTexture` share a `10ms` intake gate and an 8-slot worker queue (`RANK_CRITICAL > RANK_STANDARD > RANK_TICK`); queued ticks older than `36ms` drop automatically so rapid wheel or slider motion never lags behind the finger, while higher-rank cues evict queued ticks rather than being dropped.
- **Boundary refractory (`24ms`)**: `Boundary` and `OverscrollBounce` enforce a `24ms` refractory window against contact bounce chatter.
- **Same-instant discrete deduplication (`1ms`)**: Identical discrete keys within `1ms` coalesce into a single trigger without blocking distinct subsequent cues such as `Snap` or `Boundary`.

## Custom .he DSL & liquid bridge tracking

### Custom `.he` waveform DSL (`mochiHeEffect`)

`mochiHeEffect` (`ui.feice.mochi.haptic`) builds RichTap Version 1 `.he` JSON strings in Kotlin without hand-writing JSON. Pass the resulting string to `MochiHapticEffect.CustomHe`: on RichTap hardware it plays natively, and on non-RichTap devices `MochiHaptic` automatically compiles the `.he` events into `Android16Envelope`, `AndroidComposition` primitives, or `AmplitudeWaveform` segments.

```kotlin
import ui.feice.mochi.haptic.MochiHapticEffect
import ui.feice.mochi.haptic.mochiHeEffect
import ui.feice.mochi.theme.MochiTheme

val customLatchHe = mochiHeEffect(description = "MagneticLatch") {
    continuous(relativeTimeMillis = 0, durationMillis = 24, intensity = 36, frequency = 42) {
        point(timeMillis = 14, intensity = 0.85f, frequencyOffset = 10)
    }
    transient(relativeTimeMillis = 26, intensity = 58, frequency = 64)
}

val haptic = MochiTheme.haptic
// Inside a gesture callback:
// haptic.perform(MochiHapticEffect.CustomHe(heJson = customLatchHe, amplitude = 220, freqOffset = 0))
```

`mochiHeEffect`, `MochiHeBuilderScope`, and `MochiHeCurveScope` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `description` | `String` | `"MochiHaptic"` | Metadata description written into the `.he` Version 1 header (`mochiHeEffect` requires at least one event) |
| `transient.relativeTimeMillis` | `Int` | `0` | Event start offset in milliseconds (`>= 0`) |
| `transient.intensity` | `Int` | `70` | Transient intensity (`0..100`) |
| `transient.frequency` | `Int` | `55` | Transient sharpness/frequency parameter (`0..100`) |
| `continuous.relativeTimeMillis` | `Int` | `0` | Continuous event start offset in milliseconds (`>= 0`) |
| `continuous.durationMillis` | `Int` | Required | Continuous envelope duration in milliseconds, clamped to `15..5000` |
| `continuous.intensity` | `Int` | `65` | Base continuous intensity (`0..100`) |
| `continuous.frequency` | `Int` | `45` | Base continuous frequency (`0..100`) |
| `continuous.curve` | `(MochiHeCurveScope.() -> Unit)?` | `null` | Optional envelope curve block (auto-normalized so endpoints have `0f` intensity and at most 16 points) |
| `point.timeMillis` | `Int` | Required | Control point timestamp within `0..durationMillis` |
| `point.intensity` | `Float` | Required | Relative envelope multiplier (`0f..1f`) |
| `point.frequencyOffset` | `Int` | `0` | Relative frequency offset (`-100..100`) |

### Liquid surface tension tracker (`MochiLiquidBridgeTracker`)

`rememberMochiLiquidBridgeTracker` (`ui.feice.mochi.effect.metaball`) tracks pairwise rounded-rectangle liquid necks across animation frames and automatically pairs `haptic` with `rememberMochiSound()` into `MochiFeedback` to emit `coalesce`, progressive stretch ticks, and `pinchOff` cues. Call `onPairFrame` from a gesture coroutine or frame loop rather than inside `DrawScope`:

```kotlin
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import ui.feice.mochi.effect.metaball.rememberMochiLiquidBridgeTracker

val bridgeTracker = rememberMochiLiquidBridgeTracker()

LaunchedEffect(dragging) {
    var prevNanos = 0L
    while (dragging) {
        withFrameNanos { nowNanos ->
            val dtSec = if (prevNanos == 0L) 0f else (nowNanos - prevNanos) / 1_000_000_000f
            prevNanos = nowNanos
            bridgeTracker.onPairFrame(
                a = blobARect,
                radiusA = blobARect.height * 0.5f,
                b = blobBRect,
                radiusB = 20.dp.value * density,
                fusePx = fuseRadiusPx,
                dtSec = dtSec,
            )
        }
    }
    bridgeTracker.reset()
}
```

`rememberMochiLiquidBridgeTracker` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `maxItems` | `Int` | `12` | Maximum tracked items in the topology bitset (clamped internally to `2..16`) |
| `haptic` | `MochiHaptic` | `rememberMochiHaptic()` | Haptic controller paired with `rememberMochiSound()` inside the tracker |

`MochiLiquidBridgeTracker` methods:

| Name | Value | Description |
|---|---|---|
| `onPairFrame(a, radiusA, b, radiusB, fusePx, dtSec)` | `Unit` | Evaluates the quadratic `smin` saddle distance between rounded rects `a` and `b`, triggering `coalesce` below `-1.0dp`, progressive stretch ticks across the neck tension zone, and `pinchOff` above `+1.5dp` (`> 48dp` single-frame jumps re-latch silently; `28ms` minimum event gap) |
| `invalidateItem(index, count)` | `Unit` | Clears initialization state for all pairs involving `index` among `count` items after reorder or removal |
| `reset()` | `Unit` | Resets all tracked pair initialization and bridge bits |
