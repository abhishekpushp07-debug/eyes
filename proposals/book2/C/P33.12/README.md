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

For handoffs, keep one StreamSound on the serial ambient writer. Call
attach(Opening()) for a new live occurrence, retaining that token through
controller replacement. Capture the returned Host in callbacks. Supply its
update with ordered, committed session active milliseconds, including while
muted or bedless. No local timer or speed adjustment runs here. Equal times
are allowed for an ordered mix change. Pass null on end and for subsequent
base updates. Cut and end reject further live samples on that occurrence.
On returning idle after a pause and end, attach a fresh token for base-only
updates with null live. Use a new token again when the next stream opens.
Use the direct update only before the first attach.

Pause the host on departure. Pause, replacement and opening switches cancel
the outgoing stream fade immediately. Reattach only after any recap and
notice. Supply the fresh mix immediately, using the same foreground clock.
A switch may reuse an asset identifier. The fake sink checks the cancel before
the restart. Actual mixer cancellation, seek position and persistence are open.
