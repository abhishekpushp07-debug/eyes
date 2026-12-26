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

## What to check on the phone

The ordinary game can ask Android for a system tick without vibration permission.
That tick cannot verify a pattern’s timing or strength.

Only the separate private `.audition` build requests vibration permission. To rate all ten
patterns, turn on **Haptics** in that copy, set the phone to vibrate and hold three fingers
on the screen. In **Studio tools**, choose **Vibration samples**. The separate **Sounds and touch**
screen has only the seven shared patterns.

Tap one sample at a time. The vibration sample buttons suppress their own tick. On Android 12 and later the
audition uses **Primitives** if the phone supports every step. Otherwise it uses the **Fallback**
waveform. Without amplitude control, every nonzero segment uses the device default.
Record the displayed path and what you felt on the [phone review sheet](../tools/device/haptics-demo.md).
If you feel nothing, record the message on the screen and leave the rating pending.

Switch to silent and tap a sample again. Check for **Silent mode** and no vibration.
Restore the phone's original settings.
