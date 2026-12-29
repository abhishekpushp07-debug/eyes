# P48.05 · Frame clock and exact seeks

Isolated Kotlin/JVM draft. Zero-based constant-rate playback uses the frame already visible
at a whole millisecond. The inverse gives its first whole millisecond. Both clamp to the
clip. Rates above 1,000 fps cannot have unique milliseconds. Validate binding times before
clamping. Supply sorted key frames from zero with intervals of at most half a second.

Use one serialized ExactSeek per paused clip, starting at the displayed frame. During a drag
call seekTo(frame, dragging = true), then finishDrag() on lift. Poll whenever the host can
take work. Replace earlier work, decode forward from keyFrame and publish only when accept
returns true for that same request and decoded frame. A host with scrubbing support should
enable it only for previews. Apply speed and pitch together. Discard the owner on lease loss.

Run with JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars in lib/ and a fresh output.

```sh
mkdir -p build/k2
bash proposals/book2/K/P48.05/run.sh lib build/k2/clock
```

P48.04 host integration, player scrubbing, decoding and pitch remain unverified. The phone
check of 50 random seeks against printed frame numbers is pending-device. Preserve level 0,
2D fallback, CAST-01, P25.25, Book 1 GO, approved immutable P26.01 and P42.25 GO. No acceptance.
