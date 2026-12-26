# Vibration guide

The seven shared patterns come from [Haptics](../ui/kit/src/main/kotlin/studio/ui/kit/tokens/Haptics.kt).
[NotificationHaptics](../ui/phone/src/main/kotlin/studio/ui/phone/notify/NotificationHaptics.kt)
adds three patterns. The [arrival table](notification-cues.md) selects five of the ten.

A scale of 1 uses the primitive's full strength. Each delay starts after the previous primitive ends.
Fallback waveforms pair each duration with one amplitude, from 0 for silence to 255 for full strength.
The first duration starts immediately.

| Sample | Intended feel | Primitives, scales and delays | Durations in ms | Amplitudes |
| --- | --- | --- | --- | --- |
| Tick | A fingertip tap | Tick 0.55 | 12 | 74 |
| Soft | A light tap | Click 0.30 | 18 | 48 |
| Long soft | A light tap with a tail | Click 0.30, wait 14 ms, Tick 0.20 | 32 | 66 |
| Pair | Two light taps | Click 0.30, wait 68 ms, Click 0.30 | 18, 68, 18 | 48, 0, 48 |
| Knock | A firm knock | Click 0.55 | 34 | 110 |
| Confirm | A decisive click | Click 0.72 | 28 | 145 |
| Reject | A sharp double tap | Tick 0.95, wait 14 ms, Tick 0.78 | 16, 14, 16 | 170, 0, 150 |
| Thud | A dull impact | Thud 0.88 | 80 | 205 |
| Heartbeat | Two unequal beats | Click 0.65, wait 105 ms, Click 0.42 | 35, 105, 28 | 150, 0, 105 |
| Ring | Two short swells | QuickRise 0.90, QuickFall 0.75, wait 130 ms, QuickRise 0.90, QuickFall 0.75 | 70, 80, 130, 70, 80 | 150, 205, 0, 150, 205 |

The separate [debug audition](../tools/device/haptics-demo.md) checks every primitive on Android 12 and later. Earlier releases and devices missing a
primitive use the waveform. Without amplitude control, every nonzero segment uses the device default.
Samples play once. The audition respects the game preference and silent mode and suppresses the button's
own tap feedback. Use the [phone review sheet](../tools/device/haptics-demo.md) to rate these patterns.
During normal play, PhoneFeedback sends enabled patterns to DeviceHaptics. Without vibration
permission the player asks Android for a system tick. Use the separate audition to rate all ten
patterns. A tick from the normal app cannot verify the timing or strength of a waveform.
