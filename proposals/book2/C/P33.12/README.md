# P33.12 · Stream bed selection

Run here with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/stream-bed.jar
java -jar /tmp/stream-bed.jar
```

At 5318a2bc BedPlayer owns one bed. Use this selection inside the existing
ambient writer after PlaceBeds (F c1614789) resolves the current place and
settings. Replace its final bed and ambient writes with this step. Do not run
both writers. Wire change to AudioEngine.bed and ambient to AMBIENT gain.
Tension, speech ducking, focus and pause remain with their current owners.
Call only when resumed using fresh values, including the current base and
an opening-scoped mute. Use the stream place and scene place keys, never spots.

This assumes one bed slot. A remote stream temporarily replaces the base.
Mute, same-place, end and cut stop it immediately and restore the latest base.
Provisional linear gains are half on page, quarter floating, halved again
for lights down. Retain dim and cut for their bound lifetimes. The fake sink
tests commands only. Live arbitration, gain ramps, real focus changes, asset
and caption parity, listening checks and title-level controls remain open.
