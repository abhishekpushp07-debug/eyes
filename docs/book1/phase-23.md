# Phase 23: Sound, touch and light: audio, haptics and 2D effects

**Goal.** Suspense is felt before it is read. Build the audio engine (interface cues, ambient beds, a tension layer), the haptic player, and a small stack of screen effects (vignette, grain, glass, depth in photographs, a fault in the signal), all driven by data the writer and binder control, all with honest fallbacks, and all governed so that no effect ever costs a frame.

**After this phase.** The phone sounds and feels alive: a message in the open chat ticks, one elsewhere chimes and nudges the hand, a pin lands with weight, a member's removal thuds into silence. A bed plays under a place, a tension layer creeps in where the binding says, the edges of the screen darken with it, and at the top of the curve the phone has a pulse. On a weak or hot device the effects step down by themselves and the frame rate holds.

**Exit gate**

- Every cue id resolves to a sound and a haptic or to an explicit "none" for every title in the repository (table test)
- Router test: one revealed item causes at most one sound and one haptic; nothing plays while paused; nothing plays twice after a restore
- Each effect has a fallback path exercised on simulated API 26 and API 31 (JVM)
- Governor: sustained jank or thermal throttling sheds effects in the stated order and restores them with hysteresis (virtual-time test)
- With all effects on, chat scroll P95 frame time stays within the Part 6 budget on both device classes (pending-device)
- A person has listened to and felt every cue on a phone and signed the sheet (pending-device)

**Owner.** Sound is the one thing here that code cannot make good by itself. This phase ships a plain generated cue set so the game is never silent, and the wiring for beds and a tension layer. What plays through that wiring (the notification tone people will remember, the room tone of a court corridor, the drone under a threat) should be commissioned from a sound designer using the list this phase produces.

**Reads.** Part 6 (budgets), docs/design.md, docs/notification-cues.md, docs/haptics.md, Law 5, Law 6

## P23.01 [U] :media: The audio engine: four buses, one owner

Depends on: P22.25, P19.08

Files:
- `media/src/main/kotlin/studio/media/audio/AudioEngine.kt`
- `media/src/main/kotlin/studio/media/audio/Bus.kt`
- `media/src/test/kotlin/studio/media/AudioEngineTest.kt`
- `docs/adr/0008-audio-stack.md`

One object owns all sound. Four buses with their own gain and mute: `ui` (interface cues), `clip` (voice notes and recorded speech, the player of P19.08), `ambient` (beds) and `tension` (one sustained layer), under a master gain. Gains change only through ramps (default 120 ms) so nothing clicks. The engine is created lazily on the first sound, releases every native resource when the title closes, and is silent in tests through a fake. Decision record: no native audio library (no Oboe, no FMOD): SoundPool for cues and Media3 for long audio are enough for a phone-format game and add nothing to the download. UI cues are Ogg Vorbis mono; voice and beds are Ogg Opus.

Contract:
```kotlin
interface AudioEngine { fun cue(id: String, gain: Float = 1f); fun bed(id: String?, fadeMs: Int = 1500); fun tension(level: Float); fun setBusGain(bus: Bus, gain: Float); fun pauseAll(); fun resumeAll(); fun release() }
```

Done when:
- [JVM] AudioEngineTest with fake outputs: bus gains multiply with master; a gain change produces a ramp, not a step; release frees every fake resource
- [DOC] ADR-0008 exists

## P23.02 [U] :media: Interface cues

Depends on: P23.01, P12.08

Files:
- `media/src/main/kotlin/studio/media/audio/CuePool.kt`
- `media/src/test/kotlin/studio/media/CuePoolTest.kt`

Short sounds play through one `SoundPool` (six streams, usage game, content sonification). When a title boots, load its cue files from the pack off the main thread; a cue requested before its load completes is dropped, never queued, because a late tick is worse than none. Each cue has a gain and a small random pitch spread (plus or minus 2 percent, from a non-story random source) so repeated ticks do not sound mechanical. The same cue id is rate-limited to one per 60 ms. Total decoded cue audio per title is capped at 1.5 MB; the loader refuses beyond that and reports which file broke the cap.

Done when:
- [JVM] CuePoolTest with a fake pool: preload of 13 cues; rate limit drops the second of two requests 20 ms apart; a request before load completes plays nothing and logs once; the cap is enforced

## P23.03 [S] :script:compiler: Sound as title data

Depends on: P23.02, P06.10

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/SoundsBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SoundsBindingTest.kt`
- `titles/tareekh/sounds.toml`
- `titles/_template/sounds.toml`

Add `sounds.toml` to the title format: for each cue id a file and gain; for each bed id a file, gain and loop points; one tension layer file; and optional per-contact notification tones. A title that omits the file, or any entry, inherits the studio default set. The compiler checks that files exist, are the right container and codec for their bus, are within size limits (cue 60 KB, bed 700 KB, tension 500 KB), and that every cue id used by any binding of the title resolves. Unknown ids are errors, so a typo cannot become silence.

Done when:
- [JVM] SoundsBindingTest: Tareekh with an empty `sounds.toml` resolves all 13 default cues; a binding that uses an undefined cue id is `BIND_CUE_UNKNOWN`; an oversized bed is `ASSET_AUDIO_TOO_LARGE`

## P23.04 [S] tools: A default cue set, generated

Depends on: P23.03

Files:
- `tools/assets/tones.py`
- `media/src/main/assets/cues/README.md`
- `docs/assets.md`

The studio ships its own neutral cue set so that no title is ever silent and no sound is borrowed from anywhere. `tools/assets/tones.py` synthesises the 13 interface cues from short sine and filtered-noise bursts with envelopes (parameters in a table at the top of the script: pitch, length, attack, decay), writes WAV, and encodes Ogg Vorbis with ffmpeg. The files are committed under the media module's assets, beside a README naming the script and its parameters, so the build does not need Python. They are plain on purpose. Each is at most 400 ms and 12 KB. None imitates a known messaging app's tone.

Done when:
- [SIM] running the tool regenerates 13 files byte-identical to the committed ones
- [JVM] every default cue file is under 12 KB and decodes

## P23.05 [U] :media: Beds that loop without a seam

Depends on: P23.01

Files:
- `media/src/main/kotlin/studio/media/audio/BedPlayer.kt`
- `media/src/test/kotlin/studio/media/BedPlayerTest.kt`

An ambient bed is a long loop under a place or a stretch of story. Play it with two alternating Media3 players: before the loop point the second starts from the loop start and the two cross with an equal-power curve over the bed's declared overlap (default 2 seconds), so there is no gap and no click whatever the decoder does at the file's end. Changing bed crosses the old and new over the requested fade. `bed(null)` with a fade of zero is the cut: instant silence, which the story uses as an event. At most one bed plays; players are created on first use and released after 30 seconds of silence.

Done when:
- [JVM] BedPlayerTest with fake players and virtual time: gains across a loop sum to constant power within 1 percent; a bed change crosses over the fade; a zero-fade cut silences both players in the same tick; idle release after 30 seconds

## P23.06 [U] :media: Tension: one number the whole phone listens to

Depends on: P23.01, P09.16

Files:
- `media/src/main/kotlin/studio/media/tension/TensionState.kt`
- `media/src/test/kotlin/studio/media/TensionStateTest.kt`

The director publishes `Tension(level)` from 0 to 1 when a binding changes it. `TensionState` turns those steps into a smooth value everything else reads: it rises toward a higher target over 4 seconds and falls over 8, because dread should build faster than it leaves; a binding may give its own ramp. It maps the smoothed value to the gain of the tension layer on a curve that stays silent below 0.15. It exposes the value as a state readable in the draw phase (for effects) and as a coarse band of four steps (for haptics and logic), so consumers that only care about bands are not woken by every small change. Tension resets to the episode's opening value on load.

Contract:
```kotlin
class TensionState { val level: FloatState; val band: StateFlow<Band>; fun target(level: Float, rampMs: Int? = null) }
```

Done when:
- [JVM] TensionStateTest in virtual time: rise and fall times; band changes fire once per crossing with hysteresis of 0.05; the layer gain is zero below 0.15

## P23.07 [S] :media: Ducking, focus and interruptions

Depends on: P23.05, P23.06

Files:
- `media/src/main/kotlin/studio/media/audio/FocusPolicy.kt`
- `media/src/test/kotlin/studio/media/FocusPolicyTest.kt`

Rules in one place. While a voice note or recorded speech plays, the bed and the tension layer duck by 12 dB with 200 ms ramps and return after it ends. Interface cues never duck anything. On transient loss of audio focus (a real call, another app) everything pauses and resumes with a 300 ms ramp; on permanent loss it stops until the player returns. Headphones unplugged: the clip pauses, the rest continues at the device speaker only if the player's setting allows. When the app goes to the background all buses pause within one frame; on return they resume where the story is now, not where they were.

Done when:
- [JVM] FocusPolicyTest: the five situations produce the stated bus states and ramps with a fake focus source

## P23.08 [S] :ui:hub: Sound and vibration settings

Depends on: P23.01, P13.12

Files:
- `ui/hub/src/main/kotlin/studio/ui/hub/settings/SoundSettings.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/SoundSettingsTest.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/SoundSettingsShotsTest.kt`

In settings: a master sound switch, sliders for interface, voices, and atmosphere (bed and tension together), a vibration switch with an intensity of light or full, and a "play in silence" explanation: with sound off every voice note opens with its transcript shown and every cue that matters has a visual or haptic twin. Each slider plays its bus's sample on release. Values are stored in app settings, not per title, and apply at once through the engine. The game uses the media volume; it never changes the ringer and never plays through the notification stream.

Done when:
- [JVM] SoundSettingsTest: changing a slider calls `setBusGain` once with the mapped value; master off mutes all buses and leaves haptics as set
- [SHOT] `SoundSettingsShots`: the section in both themes

## P23.09 [U] :media: The haptic player

Depends on: P12.07

Files:
- `media/src/main/kotlin/studio/media/haptics/HapticPlayer.kt`
- `media/src/main/kotlin/studio/media/haptics/Capabilities.kt`
- `media/src/test/kotlin/studio/media/HapticPlayerTest.kt`

Play a `HapticSpec`. At start-up read what the device can do: whether it has a vibrator, amplitude control, and which composition primitives it supports. With primitives available (API 30 and later, device permitting) play the spec's primitive list; otherwise play its fallback waveform, flattening amplitudes to on and off when amplitude control is missing; with no vibrator do nothing. Respect the system's touch-feedback setting and the game's own switch and intensity. One haptic at a time: a new request replaces a running one only if its priority is higher (`ring` over `heartbeat` over the rest). Never vibrate while the screen is off.

Done when:
- [JVM] HapticPlayerTest across four fake capability sets: primitives, waveform with amplitude, waveform without, none; priority replacement; the system setting off silences everything

## P23.10 [S] :media: A pulse at the top of the curve

Depends on: P23.06, P23.09

Files:
- `media/src/main/kotlin/studio/media/haptics/Heartbeat.kt`
- `media/src/test/kotlin/studio/media/HeartbeatTest.kt`

In the highest tension band the phone gets a heartbeat: the `heartbeat` pattern repeated with a period that shortens from 1100 ms to 750 ms as tension rises within the band. It yields at once to any other haptic and while the player's finger is down (a pulse under a drag feels like a fault). It runs for at most 20 seconds per rise and then fades by skipping beats, because a pulse that never stops becomes an irritation and a battery cost. A title can disable it or reserve it for bound moments only.

Done when:
- [JVM] HeartbeatTest in virtual time: period at band entry and at level 1; silence while a touch is down; stop after 20 seconds; another haptic interrupts and the pulse resumes on the beat

## P23.11 [U] :app: One router for every cue

Depends on: P23.02, P23.09, P14.19, P15.09, P18.19

Files:
- `app/src/main/kotlin/studio/app/cues/CueRouter.kt`
- `app/src/test/kotlin/studio/app/CueRouterTest.kt`

Everything that wants a sound or a touch already asks by cue id: the director's cue flow, the shell, notifications, conversations, evidence. `CueRouter` is the single place that turns an id into at most one sound and one haptic, using the title's sound map and the tables of P14.19 and P15.09. It deduplicates by revealed item (an item that reaches the router by two paths sounds once), drops everything while the session is paused or restoring, applies the attention rules (a cue for the focused chat is the soft one), and logs unresolved ids once each in debug builds. It also forwards bed and tension changes to the engine. This replaces the logging stub that has stood behind `PhoneHost.cue` since Phase 14.

Done when:
- [JVM] CueRouterTest: a message revealed in the focused chat causes one tick and no vibration; the same item arriving by notice and by row sounds once; a restore of 200 items causes zero cues; an unknown id logs once

## P23.12 [U] :platform: Knowing the device

Depends on: P13.03

Files:
- `platform/src/main/kotlin/studio/platform/device/DeviceTierProbe.kt`
- `platform/src/test/kotlin/studio/platform/DeviceTierProbeTest.kt`
- `docs/device-tiers.md`

Classify the device once at start-up into `Floor`, `Mid` or `Reference` and provide it as `LocalDeviceTier`. Inputs, all cheap: API level, memory class and low-RAM flag, total RAM, the platform's media performance class where reported, core count, and display refresh rate. The rules are a small table in `docs/device-tiers.md` (for example: low-RAM flag or under 4 GB is Floor; performance class 13 or later with 8 GB or more is Reference). The debug menu can force a tier. The probe must take under 2 ms and allocate nothing that outlives it. Tiers gate effects and cache sizes only, never story content.

Done when:
- [JVM] DeviceTierProbeTest: twelve fake device descriptions map to the documented tiers; a forced tier overrides the probe
- [DOC] the table is in `docs/device-tiers.md`

## P23.13 [U] :render:fx: The effect contract

Depends on: P23.12, P12.17

Files:
- `render/fx/src/main/kotlin/studio/render/fx/Fx.kt`
- `render/fx/src/main/kotlin/studio/render/fx/FxRegistry.kt`
- `render/fx/src/main/kotlin/studio/render/fx/FxLocal.kt`
- `render/fx/src/test/kotlin/studio/render/fx/FxRegistryTest.kt`
- `docs/architecture/modules.toml`

`:render:fx` may depend on `:kernel` and `:ui:kit` only; record the edge. An effect is a small object: an id, the lowest API level and tier it needs, a cost class (free, cheap, heavy), a `Modifier` factory for its full form, and a mandatory fallback factory that works on API 26 and on the Floor tier (the fallback may be "nothing"). UI code asks for an effect by id through `Modifier.fx(id, params)` and never checks API levels or tiers itself; the registry picks the form from the device tier, the governor's current allowance and the reduce-motion setting. Shaders are compiled once per process and cached; a shader that fails to compile disables that effect for the session and logs once.

Contract:
```kotlin
interface Fx { val id: String; val minApi: Int; val minTier: DeviceTier; val cost: Cost; fun full(params: FxParams): Modifier; fun fallback(params: FxParams): Modifier }
```

Done when:
- [JVM] FxRegistryTest: on simulated API 26 every registered effect resolves to its fallback; a compile failure disables one effect and leaves the others; `checkModuleGraph` passes with the new edge

## P23.14 [S] :render:fx: The grade: vignette and grain

Depends on: P23.13, P23.06

Files:
- `render/fx/src/main/kotlin/studio/render/fx/grade/TensionGrade.kt`
- `render/fx/src/main/kotlin/studio/render/fx/grade/grade.agsl`
- `render/fx/src/test/kotlin/studio/render/fx/TensionGradeTest.kt`
- `render/fx/src/test/kotlin/studio/render/fx/TensionGradeShotsTest.kt`

One overlay drawn above the phone and below system sheets, driven by the tension level read in the draw phase. Full form (API 33 and later, Mid tier and above): a runtime shader used as a brush that draws darkened edges and fine animated grain; it does not sample the screen, so it needs no offscreen layer. Edge darkness goes from 0 at tension 0.2 to 38 percent at 1; grain from 0 to 4 percent, updated at most 24 times a second. Fallback: a static radial gradient with the same edge darkness and no grain. The overlay never covers text contrast below AA: its centre 70 percent is untouched at every level. A title may tint the vignette.

Done when:
- [JVM] TensionGradeTest: at simulated API 31 the gradient path is used; uniform values for four tension levels; grain frame updates are capped
- [SHOT] `TensionGradeShots`: levels 0, 0.5 and 1 over a conversation, full and fallback forms

## P23.15 [S] :ui:kit: Glass, for real

Depends on: P23.12, P12.17

Files:
- `ui/kit/src/main/kotlin/studio/ui/kit/effects/Glass.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/GlassImplTest.kt`
- `ui/kit/src/test/kotlin/studio/ui/kit/GlassShotsTest.kt`

Replace the trivial body of `Modifier.glass` with the real one. On API 31 and later and Mid tier or above: a blur render effect applied to the layer behind the surface, with radius by level (8, 16, 24 dp) and a tinted scrim on top; the blurred layer is the static backdrop only (wallpaper, the app beneath a sheet), captured when the sheet settles, never a live scrolling list. Otherwise: the solid surface with scrim defined in Phase 12. Used by the notification shade, sheets, the lock screen and the question bar. The choice is made once per composition.

Done when:
- [JVM] GlassImplTest: API 30 and Floor tier take the solid path; the blur layer is not invalidated by a scroll in the content beneath
- [SHOT] `GlassShots`: the shade and a sheet over a wallpaper, blurred and solid forms

## P23.16 [U] :render:fx: Depth in a photograph

Depends on: P23.13, P19.05, P06.05

Files:
- `render/fx/src/main/kotlin/studio/render/fx/depth/DepthParallax.kt`
- `render/fx/src/main/kotlin/studio/render/fx/depth/parallax.agsl`
- `render/fx/src/test/kotlin/studio/render/fx/DepthParallaxTest.kt`

A photograph whose binding supplies a depth map can move as the phone tilts, as if the picture had space in it, which makes people look longer at exactly the images that hold clues. Full form (API 33 and later, Reference tier, or Mid when the governor allows): a shader samples the image with an offset proportional to depth times tilt, at most 1.2 percent of the image width, clamped at the edges with a slight overscan so borders never show. Fallback: the whole image shifts by up to 6 dp with tilt; on the Floor tier, nothing. Parallax runs only in the full-screen viewer at zoom 1 and on the lock-screen wallpaper, pauses during any gesture, and must never move a region's hit area: hit-testing uses the untilted image.

Done when:
- [JVM] DepthParallaxTest: offsets are zero at zero tilt and clamped at the maximum; hit-testing is unchanged by tilt; zooming past 1 disables the effect; simulated API 31 takes the shift path

## P23.17 [S] :platform: Tilt, gently

Depends on: P23.12

Files:
- `platform/src/main/kotlin/studio/platform/device/TiltSource.kt`
- `platform/src/test/kotlin/studio/platform/TiltSourceTest.kt`

Provide device tilt as two small numbers from minus 1 to 1 for effects. Use the game rotation vector sensor at about 30 samples a second, low-pass filtered (time constant 120 ms), re-centred slowly so that whatever angle the player holds the phone at becomes neutral within three seconds. Register the listener only while something visible is using it and the app is resumed; unregister at once otherwise. With no sensor, or with reduce motion on, the source reports zero forever. The values are read in the draw phase and cause no recomposition.

Done when:
- [JVM] TiltSourceTest with a fake sensor: filter response to a step; re-centring; zero subscribers means zero listener registrations; reduce motion yields zeros

## P23.18 [S] :render:fx: A fault in the signal

Depends on: P23.13

Files:
- `render/fx/src/main/kotlin/studio/render/fx/fault/Glitch.kt`
- `render/fx/src/main/kotlin/studio/render/fx/fault/Shake.kt`
- `render/fx/src/main/kotlin/studio/render/fx/fault/glitch.agsl`
- `render/fx/src/test/kotlin/studio/render/fx/FaultTest.kt`

Two bound effects for moments when the phone itself seems to flinch. `fx.glitch`: for 180 to 240 ms a target (one bubble, one banner, or the whole phone) is drawn with horizontal band displacement and a slight channel split; full form is a runtime shader on a temporary layer for that target only; fallback is three frames of horizontal jitter. `fx.shake`: the phone frame translates on a damped spring, 6 dp at most, used with `thud`. Both are triggered by cue id from a `[[stage]]` binding, never automatically. Safety limits are built in: no more than one glitch per two seconds, no full-screen luminance change above 10 percent, and neither effect runs under reduce motion.

Done when:
- [JVM] FaultTest: a second glitch within two seconds is dropped; the temporary layer is released after the effect; reduce motion disables both; simulated API 31 uses jitter

## P23.19 [S] :render:fx: Watching frames

Depends on: P13.03

Files:
- `render/fx/src/main/kotlin/studio/render/fx/watch/FrameWatch.kt`
- `render/fx/src/test/kotlin/studio/render/fx/FrameWatchTest.kt`
- `docs/adr/0009-frame-metrics.md`

Wrap the Jetpack frame-metrics library (JankStats, stable since 1.0.0; add it to the catalog under this decision record) behind `FrameWatch`: started with the activity's window, tagged with the current screen and open surface as state, and reduced on a background thread to a ring of the last 600 frames per state with counts over 1x, 2x and 4x the frame budget. No frame data leaves the device in Book 1. A debug overlay shows the current state's P50, P95 and worst frame. `FrameWatch` also exposes a rolling "jank ratio over the last 3 seconds" that the governor reads.

Done when:
- [JVM] FrameWatchTest with a fake frame source: state tags follow navigation; the ring holds 600; the 3-second ratio is correct for a scripted series
- [DOC] ADR-0009 exists

## P23.20 [U] :render:fx: The governor

Depends on: P23.13, P23.19, P23.12

Files:
- `render/fx/src/main/kotlin/studio/render/fx/governor/Governor.kt`
- `render/fx/src/test/kotlin/studio/render/fx/GovernorTest.kt`
- `docs/performance.md`

Effects are a privilege the device keeps only while it can afford them. The governor holds an allowance from 0 to 4. It lowers the allowance by one step when the jank ratio exceeds 8 percent for 3 seconds or the system reports thermal throttling of moderate or worse, and raises it by one step after 30 clean seconds with normal thermal state. Each step sheds one thing in a fixed order: grain, depth parallax, glass blur, the shader vignette (to its gradient), 3D idle animation. Changes apply at the next screen change or after 500 ms without touch, never mid-gesture, so the player does not see a pop. The Floor tier starts at allowance 1, Mid at 3, Reference at 4. The current allowance and the reason for the last change are visible in the debug overlay.

Done when:
- [JVM] GovernorTest in virtual time: a jank burst lowers one step after 3 seconds and not before; thermal moderate lowers immediately at the next safe point; recovery takes 30 clean seconds; shedding order is as documented; no change is applied while a touch is down

## P23.21 [S] :render:fx: Asking for the right frame rate

Depends on: P23.13

Files:
- `render/fx/src/main/kotlin/studio/render/fx/rate/FrameRateIntent.kt`
- `render/fx/src/test/kotlin/studio/render/fx/FrameRateIntentTest.kt`

On displays that vary their refresh rate, say what each kind of motion needs instead of holding the panel at its maximum. Scrolling, gestures and transitions are left to the system's own boost. Small continuous motions (typing dots, waveform progress, the vignette's grain, the lock-screen clock) request a normal or low rate through Compose's preferred-frame-rate modifier where the platform supports it (Android 15 and later), and are simply drawn on older versions. A static reading screen requests nothing and animates nothing, so the panel can drop to its lowest rate. Put the mapping in one table of motion kind to rate category.

Done when:
- [JVM] FrameRateIntentTest: the table maps each motion kind to a category; on simulated API 34 the modifier is a no-op; a screen with no running animation registers zero frame callbacks over 2 seconds

## P23.22 [S] :render:fx: Effects that harm no one

Depends on: P23.14, P23.16, P23.18, P23.08

Files:
- `render/fx/src/main/kotlin/studio/render/fx/Safety.kt`
- `render/fx/src/test/kotlin/studio/render/fx/FxSafetyTest.kt`
- `docs/accessibility.md`

Rules checked by test. Reduce motion (the system setting or the game's own): no parallax, no glitch, no shake, no grain animation; the vignette remains because it does not move. Photosensitivity: no effect may change full-screen luminance by more than 10 percent more than three times in any second; the test drives every effect at its maximum and samples a rendered strip. Hearing: every cue that carries information (arrival, removal, pin saved, reminder, call) has a visible counterpart on screen at the same moment. Touch: no information is carried by vibration alone. Record the four rules in `docs/accessibility.md`.

Done when:
- [JVM] FxSafetyTest: the luminance rule holds for all registered effects at maximum parameters; with reduce motion on, the four moving effects resolve to none; a table test pairs each informative cue with its visual

## P23.23 [U] titles: Episode 1, scored

Depends on: P23.11, P23.14, P06.06, P22.21

Files:
- `titles/tareekh/seasons/s1/e1.bind.toml`
- `titles/tareekh/builders/staging-e1.md`
- `app/src/test/kotlin/studio/app/E1StagingTest.kt`

Write Episode 1's staging as data and nothing else: `[[stage]]` blocks that set the bed for each stretch (a neutral room tone id by default, a crowd bed for the evening at the venue), a tension curve of at most eight changes across the episode, holds before the three lines that should land hardest, and the bound cues (`thud` and the cut to silence at the removal, `fx.shake` with it). Use only default sound ids so the episode plays today. Write `builders/staging-e1.md`: a table of each staging decision, its script line and the reason in one sentence, for the owner and a future sound designer to argue with. No story text changes; the staging must not make any route longer than 25 percent over its unstaged length.

Done when:
- [JVM] E1StagingTest: the episode compiles with staging; the three routes of P22.21 still match their engine-only hashes; route lengths in virtual time are within 25 percent of unstaged; tension returns to at most 0.3 before the final lock line only if the binding says so (asserted against the file)

## P23.24 [S] :benchmark: Everything on, measured

Depends on: P23.20, P17.21

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/EffectsBenchmark.kt`
- `tools/device/bench-effects.sh`
- `tools/device/feel-sheet.md`

Two device procedures. Benchmark: the 2,000-message scroll of P17.21 and the photo viewer with parallax, each with tension forced to 1 (vignette, grain, heartbeat) and with effects off; report frame timing for both and the difference; then force thermal status in the emulator or by developer option and record the governor's steps. Feel sheet: a one-page checklist a person fills in on a real phone, playing a debug screen that fires each cue and haptic in turn and the first ten minutes of Episode 1: can each be heard, felt, told apart, and is any of them annoying by the tenth time.

Done when:
- [BUILD] the benchmark compiles and the debug cue screen opens on the JVM
- [DEV] benchmark figures against budget and the signed feel sheet (pending-device)

## P23.25 [S] :media: Phase 23 gate

Depends on: P23.22, P23.23, P23.24

Files:
- `docs/book1/phase-23-report.md`
- `docs/sound-brief.md`
- `docs/ledger.csv`

Report: the cue table with resolved sounds and haptics; effect list with full form, fallback and cost class; governor test results; download size added by this phase (default cue set and shaders; expected under 250 KB). Write `docs/sound-brief.md` for a sound designer: the 13 cue ids with what each means in play and its length limit, the beds and tension layer Episode 1's staging asks for, the file formats and loudness target (cues peak-normalised, beds at about minus 23 LUFS), and the rule that nothing may resemble a real messaging app's sounds.

Done when:
- [BUILD] `gate` green
- [DEV] benchmark and feel sheet (pending-device)
- [DOC] report and sound brief exist with the figures
