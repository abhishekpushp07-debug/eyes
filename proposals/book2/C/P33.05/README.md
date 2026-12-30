# P33.05 · The minute hand

Run here with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc ../P33.04/RealtimeRun.kt *.kt -include-runtime -d /tmp/span-clock.jar
java -cp /tmp/span-clock.jar studio.ui.phone.SpanClockTestKt
java -cp /tmp/span-clock.jar studio.ui.phone.SpanClockShotsTestKt
```

For a visit with controller switches use SpanClock(firstMinute, run, describe, tick).
Keep one slot and the shared Tick sink across host changes. If a handoff replaces
the director, the lifecycle owner builds a new slot from RealtimeRun.resume before
advancing time. It silently adopts the current second and rate. After each edit
and restore call sample(host, run.checkpoint(), haptics) on the same UI path. The director
rejects withdrawn hosts and outdated checkpoints even when times match. A pause
freezes the slot until the selected host samples again. Zero remaining closes it.

For a single source the original constructor accepts the start epoch minute,
run.entered and initial rate. Only that form accepts direct span and rate samples,
including null to restore the ordinary clock. Keep formatting on the serial UI writer.

To reproduce a withdrawal, advance directly to 70 seconds of a two-minute span.
Pause from describe while formatting the new minute. The outer sample returns
false, leaves the previous label and arc in place and sends no tick. A nested
untimed return keeps its silent label. A muted resample of the same checkpoint
also takes precedence, so it cannot cause a second request on redraw.

The original cap stays fixed. Current totalMs can include time spent at several rates.
Rounding the scaled remainder up preserves the director's whole-millisecond cue boundaries.
The host reads label for the status bar and accessible shade text. Put the small end time
beside the current time using the alert role only when alertEnd is true. Call draw inside
the clock slot. Untimed mode removes the arc and emphasis. Request ticks at 50, 40, 30,
20, 10 and 5 through 1 story seconds remaining. Sample at least once every story second
for all ten requests. A missed second never queues a late tick.

The regression rebuilds on each tick across four rates, active and paused.
Before the fix, sampling the first replacement repeated the 50-second tick.
Synthetic JVM tests check label identity and arc commands. Compose recomposition counts,
Android screenshots, on-device haptics, screen reader output, durable recovery and product
integration remain open.
