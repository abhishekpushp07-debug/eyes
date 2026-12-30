# P33.23 · Stream access

Run the combined synthetic probes from this directory with Bash, Kotlin/JVM 2.5 and a JDK.
Set TECH to the unmodified technical tree used by P33.06 at 5318a2bce38e7d2a08aaed51390d89613e977155.

```sh
kernel=("$TECH"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt)
kotlinc "${kernel[@]}" ../P33.04/RealtimeRun.kt ../P33.05/SpanClock.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.09/{StreamPlugin,StreamPage}.kt ../P33.10/{FloatDock,FloatingStream}.kt \
  ../P33.11/StreamEffects.kt ../P33.13/FuseChoice.kt ../P41.12/HoldTwin.kt \
  *.kt -include-runtime -d /tmp/stream-access.jar
java -cp /tmp/stream-access.jar studio.apps.stream.StreamA11yTestKt
java -cp /tmp/stream-access.jar studio.apps.stream.StreamShotsTestKt
```

Retain one StreamA11y per visit. Attach the selected serial host and pause it on departure.
Feed ordered committed occurrences, starting at zero per channel across all openings.
Give each caption beat its own ordinal even for equal text. The latest selector snapshot
alone loses intermediate occurrences. Supply lexicon words and one ordered polite sink
outside the floating layer. Bind a single merged window button and clear it when hidden.
Use the selected story-minute boundary and formatted end from the director's clock.

When the controller changes, call replace with the new polite sink on the
lifecycle writer. This preserves the per-channel announcement positions and
resolved prompt, with no attached window or actions. Lexicon functions must
be independent of the host. A transfer during a submission or from a retired
controller returns null. Do not use the old controller again. Attach to the
successor, replay the ordered committed prefix and bind fresh buttons.

Use fuseAt for a semantics action. Bind only the decision labels. Capture the
selected director host, item and reader setting. Pass prompt(now, item).initialMs
for the original announcement. Supply prompt(at, item)?.ageMs for both binding
and activation. An absent prompt leaves the current buttons and announcement
position untouched. Call choose(at, item, option) at the activation instant.
A null option requests the timeout branch even when cues remain. Keep letPass
for advancing an untimed cue group. If sampling the prompt or announcing its
length causes a synchronous rebind or dismissal, the outer bind returns empty.
On a reader change bind fresh buttons and discard the previous ones.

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

For two presses, use fuseFaces with a distinct immutable face per option
and a separate pass face. Dispatch the captured face by identity. Reusing
one instance for two exits clears the buttons. Equal labels are safe.
The positional fuse and fuseAt overloads remain available, including the
variants that take an explicit passLabel.

With clocks off, P41.12 FusePresses includes the sheet's final pass row.
With clocks on, all sheet rows are real choices. Give the semantics-only
pass action its own target in the same HoldTwin as the choices. Never use
the final timed row for pass. Refresh the confirmation owner with the
active age before pressing and rebuild the targets when the mode changes.
Recreate the owner after transfer so a pending press cannot carry over.

Four probes transfer the director after Standard, DoubleTime and Untimed,
then resume ten minutes later. Two stay untimed. Two restore Extended
at 1,200 foreground milliseconds with 45,300 sixths of a millisecond left.
The last choice and pass share the same label in the timed cases. Old
confirmations cannot submit, even when the same words appear again.
Two fresh presses deliver either option 1 or deliberate timeout once.

On a paused replacement, wait for the recap, resume notice and heading to
finish before restoring the director. Transfer the sampled FuseChoice with
replace and bind it with the current reader setting. Four synthetic returns
switch the reader setting at 599 or 1,199 ms of active time under DoubleTime
and Untimed. A new press opens the gate one foreground millisecond later.
The test also transfers the resolved prompt and rejects duplicate speech.

Thirty-two returns cross the last story minute after speed edits at 30 and
70 seconds. A fuse opens under Extended and keeps its original 24-second
announcement across a further rate selection and a ten-minute pause.
The length is heard once, either before the pause or on the first live bind.
A delayed bind from the paused director cannot replace the new buttons.
To reproduce the race, have the last option supply the same words as pass
and rebind the current reader while copying that label. The outer call
returns empty. One foreground millisecond later the replacement submits
either option 1 or timeout once. Only the new sink gets the next equal
caption, even after a delayed callback to the retired host.

Only the combined tests access the other proposals' internals. The 24 plans cover 12
states per theme for PhoneSmall at 1.3. The tray reserves a synthetic 144 dp below the
usable chat. Actual font layout, Android SHOTs, polite delivery, durable restore,
product host wiring, real controls and device checks remain open.
