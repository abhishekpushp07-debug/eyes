# P33.23 · Stream access

Run the combined synthetic probes from this directory with Bash, Kotlin/JVM 2.x and a JDK.

```sh
kotlinc ../P33.04/RealtimeRun.kt ../P33.05/SpanClock.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.09/{StreamPlugin,StreamPage}.kt ../P33.10/{FloatDock,FloatingStream}.kt \
  ../P33.11/StreamEffects.kt ../P33.13/FuseChoice.kt *.kt -include-runtime -d /tmp/stream-access.jar
java -cp /tmp/stream-access.jar studio.apps.stream.StreamA11yTestKt
java -cp /tmp/stream-access.jar studio.apps.stream.StreamShotsTestKt
```

Retain one StreamA11y per visit. Attach the selected serial host and pause it on departure.
Feed ordered committed occurrences, starting at zero per channel across all openings.
Give each caption beat its own ordinal even for equal text. The latest selector snapshot
alone loses intermediate occurrences. Supply lexicon words and one ordered polite sink
outside the floating layer. Bind a single merged window button and clear it when hidden.
Use the selected story-minute boundary and formatted end from the director's clock.

Use fuseAt for a semantics action. Bind only the decision labels. Capture the
selected director host, item and reader setting. Pass prompt(now, item).initialMs
for the original announcement, resample prompt(at, item)?.ageMs on activation
and call choose(at, item, option) at the same instant. Null requests the timeout
branch even when cues remain. Keep letPass for advancing an untimed cue group.
If announcing the length causes a synchronous rebind or dismissal, the outer
bind returns empty. Keep the newest rows. The return tests check both pass modes,
option zero, an expiry tie and a reader change during the announcement.

For the line sample the selected director's fuse(at, item). Feed its prompt.ageMs,
remainingUnits, durationUnits and prompt.untimed to FuseChoice.Sample. Change
a 1,000 ms fuse to Extended at 200 ms. The line remains at 80 percent. Pause at
1,199 ms and return ten minutes later. The line remains at 46.7 percent and
the reader must wait one more foreground millisecond to select an option.

For plain physical touch use the selected FuseChoice.bind(reader) host. Update
from each selected director sample even when a down is ignored. Pass separate
down and up events, pause both hosts on departure and rebind on return. The
probe rejects an early down released at 1,200 ms, then takes a fresh semantics
action at the same age. One receipt closes both sets of rows. For a custom
confirmation flow use fuse with an explicit Press. Keep one confirmation owner.
Return false while arming, refresh the labels, and return true only on terminal
acceptance. Dismiss rows on outside exit.

Only the combined tests access the other proposals' internals. The 24 plans cover 12
states per theme for PhoneSmall at 1.3. The tray reserves a synthetic 144 dp below the
usable chat. Actual font layout, Android SHOTs, polite delivery, durable restore,
product host wiring, real controls and device checks remain open.
