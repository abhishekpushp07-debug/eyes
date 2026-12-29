# P33.05 · The minute hand

Run here with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc ../P33.04/RealtimeRun.kt *.kt -include-runtime -d /tmp/span-clock.jar
java -cp /tmp/span-clock.jar studio.ui.phone.SpanClockTestKt
java -cp /tmp/span-clock.jar studio.ui.phone.SpanClockShotsTestKt
```

Retain one SpanClock per visit. Pass the bound start epoch minute as a Long,
run.entered and the initial rate. Supply a localized description of both times and a shared Tick request. The owner
passes the span and rate from the same selected sample, including at edits, pause and
return. Null or zero remaining permanently closes this slot and restores the ordinary clock.

The original cap stays fixed. Current totalMs can include time spent at several rates.
Rounding the scaled remainder up preserves the director's whole-millisecond cue boundaries.
The host reads label for the status bar and accessible shade text. Put the small end time
beside the current time using the alert role only when alertEnd is true. Call draw inside
the clock slot. Untimed mode removes the arc and emphasis. Request ticks at 50, 40, 30,
20, 10 and 5 through 1 story seconds remaining. Sample at least once every story second
for all ten requests. A missed second never queues a late tick.

Synthetic JVM tests check label identity and arc commands. Compose recomposition counts,
Android screenshots, on-device haptics, screen reader output, durable recovery and product
integration remain open.
