# Notification vibration review

These are the proposed device patterns for the five tokens selected by the [notification table](notification-cues.md).
The media adapter and a phone audition are pending. A dash in the cue table means there is no vibration request.

Use a composition only when all of its primitives are supported. Each delay is measured from the end of the preceding
primitive. On a device without amplitude control, keep the delays and use the device default for every nonzero pulse.
The waveform columns give matching duration and amplitude arrays, including the initial zero-delay entry.

| Token | Intended feel | Primitive, scale and delay | Waveform duration in ms | Amplitude, 0–255 |
| --- | --- | --- | --- | --- |
| Soft | A light fingertip tap | TICK 0.35 | 0, 16 | 0, 54 |
| Long soft | A slightly longer tap | LOW_TICK 0.45, wait 14 ms, TICK 0.20 | 0, 32 | 0, 66 |
| Pair | Two small taps | TICK 0.40, wait 68 ms, TICK 0.40 | 0, 18, 68, 18 | 0, 64, 0, 64 |
| Knock | A firm knock | CLICK 0.55 | 0, 34 | 0, 110 |
| Thud | A low, dull impact | THUD 0.65 | 0, 52 | 0, 145 |

Play once. Respect the phone's vibration preference and the ringer policy. Do not simulate a stronger pulse by
repeating the whole pattern. Use the [device review sheet](../tools/device/haptics-demo.md) to decide which
patterns need a change. The numbers above remain candidates until the real media implementation is compared.
