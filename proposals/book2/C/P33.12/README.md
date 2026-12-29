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

## Ownership during return

Keep one StreamSound on the serial ambient writer. The two output callbacks
must be synchronous, non-reentrant command sinks. Retain one Opening per
occurrence. Only the lifecycle writer attaches hosts. For a timed visit,
capture the selected director host in each new binding.

```kotlin
val audio = sound.attach(opening, { director.sample(owner) }, Checkpoint::activeMs)
    ?: return
val sample = director.sample(owner) ?: return
audio.update(sample, base, scene, live, fadeMs)
```

Use a read-only latest lookup and time property. Send the exact checkpoint
used to prepare the mix, including when muted or bedless. A later checkpoint
at the same active time invalidates it. Ordered changes on one checkpoint
are allowed. Attachment or update returns null or false on a stale request.
The caller owns the trusted link between each occurrence and its director.
The one-argument attach accepts ordered active milliseconds for callers
without a director. Never mix binding modes within an occurrence. Direct
update without a host works only before the first attach.

For a view change or immediate foreground controller transfer, keep the
same opening and attach again with the current owner. Immediately send
the fresh mix. The old host cannot pause or end playback. A continuing
bed keeps playing through the change. A refused controller transfer leaves
the previous binding usable. No timer, speed conversion or history lives
here. The director retains its clock and speed edits.

On a real departure, call audio.pause() **before** pausing or retiring the
director. A retired host can no longer cancel playback. This stops a stream
immediately. Keep focus and base pause with the ambient writer. Reattach
after recap and notice, then send the fresh mix. Send null live for end,
or a cut flag, before closing or finishing the director. Either event
restores the latest base and rejects further live samples. If already
paused or the controller was lost, the lifecycle writer switches to a fresh
base-only opening with null live. That switch also cancels any outgoing
stream. Use a new opening for a new path, even with the same bed identifier.
Actual mixer cancellation, seek position and durable identity remain open.
