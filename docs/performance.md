# Effects and frame timing

JankStats measures the active window while the activity is resumed. Each frame is
compared with the display interval. A three-second sliding window supplies a ratio
of frames over budget. The debug menu reports median, P95 and worst durations
for the current screen and surface, the current allowance and the last change.

| Allowance | Available work | Starting tier |
| --- | --- | --- |
| 4 | Animated grain and everything below | Reference |
| 3 | Depth parallax and everything below | Mid |
| 2 | Static backdrop blur and everything below | |
| 1 | Shader vignette where supported and permission for 3D idle motion | Floor |
| 0 | Static gradient and solid surfaces | |

Five optional features share four transitions. Going from 1 to 0 switches to a gradient
and stops 3D idle movement together. Each renderer can decline work earlier based on
device capability, motion preference, or its own budget. An unavailable shader always
falls back locally. The tier ceiling limits recovery.

The governor samples every 500 ms. Three sustained seconds above 8% late frames shed
one level. Moderate or worse thermal pressure requests the first step immediately and
another every three seconds while pressure persists. Normal thermal state and 30 clean
seconds recover one level. Light thermal pressure pauses recovery. A change waits for
navigation or 500 ms since touch release. A pointer held down always defers the change.
No frame callback runs to poll this policy.

Use `tools/device/bench-effects.sh` with a physical Floor and Reference phone. Scroll
P95 targets are 16.6 ms and 8.3 ms respectively. The device run reports on, off and
their difference for the 2,000-message conversation and the photograph.
