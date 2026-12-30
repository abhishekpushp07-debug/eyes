# P48.05 · Frame clock and exact seeks

Isolated Kotlin/JVM draft. Zero-based constant-rate playback uses the frame already visible
at a whole millisecond. The inverse gives its first whole millisecond. Both clamp to the
clip. Rates above 1,000 fps cannot have unique milliseconds. Validate binding times before
clamping. Supply sorted key frames from zero with intervals of at most half a second.

Use one serialized ExactSeek per paused clip, starting at the displayed frame. During a drag
call seekTo(frame, dragging = true), then finishDrag() on lift. Poll whenever the host can
take work. Replace earlier work, decode forward from keyFrame and publish only when accept
returns true for that same request and decoded frame. A host with scrubbing support should
enable it only for previews. Apply speed and pitch together.

On lease loss call `retire()` before any fallible decoder refund. Dropping the host's
reference alone leaves pending handlers able to publish. Retirement is permanent and
repeatable. It clears pending work and preserves the displayed frame. A queued lift,
step, speed change or exact completion cannot wake the retired owner. After recovery
create a fresh owner at the displayed frame. For example, if 27 was visible and 39
was pending, only the fresh request can publish 39, even on the same surface.

For a lease-backed viewer, capture the unique viewer instance for that open in
`ExactSeek(clock, keys, at) { lease.active === viewer && !lease.releasePending }`.
This predicate must be pure and nonthrowing. It reads only identity and refund
state, never polls playback and never retries a refund. The first mismatch
permanently retires the seek. The default assumes direct caller retirement.

To exercise the P48.04 fake, replace a playing viewer at 1,125 ms and 24 fps.
In its Paused(27) observer try completing a pending seek to 39 before the
decoder refund begins. Open again there and fail the final picture sample.
While the 512-byte pin remains, try the late completion again. Both must fail
without another sample. The outer open returns a frozen viewer. Repair the
meter, open again on the same surface and confirm 39 only on a fresh request.

Run with JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars in lib/ and a fresh output.

```sh
mkdir -p build/k2
bash proposals/book2/K/P48.05/run.sh lib build/k2/clock
```

P48.04 host integration, player scrubbing, decoding and pitch remain unverified. The phone
check of 50 random seeks against printed frame numbers is pending-device. Preserve level 0,
2D fallback, CAST-01, P25.25, Book 1 GO, approved immutable P26.01 and P42.25 GO. No acceptance.
