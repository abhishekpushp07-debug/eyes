# P33.23 · Stream access

Run the combined synthetic probes from this directory with Bash, Kotlin/JVM 2.5 and a JDK.
Set TECH to the unmodified technical tree used by P33.06 at 5318a2bce38e7d2a08aaed51390d89613e977155.

```sh
kernel=("$TECH"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt)
kotlinc "${kernel[@]}" ../P33.04/RealtimeRun.kt ../P33.05/SpanClock.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.09/{StreamPlugin,StreamPage,StreamDirector}.kt ../P33.10/{FloatDock,FloatingStream}.kt \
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

Pause the actions and the selected director at the last foreground instant
before withdrawing the surface. A completion or focus callback may run
inside that withdrawal. If it replaces the controller while an effect,
span end or fuse length is being formatted, the old surface sends nothing.
The next bind announces the pending words. Once the polite sink receives
the words, even an inline replacement must preserve that occurrence.
The sink owns completion and drain. Use one serial writer. A lost sink
acknowledgement needs a separate delivery contract.

If the output replaces pending lines, retain one StreamA11y.PoliteQueue as
the polite sink across every controller replacement. Attach the surface
with queue.attach. Its callback accepts one line and its own ticket. Report
ticket.terminal() on that exact request's terminal outcome and ticket.drained()
on confirmed silence, in either order. A posted event, focus loss, elapsed
time or a return from cancel cannot establish either condition. Forward events
on the same serial writer. Use attach only for an accepting output that can
report both signals. A missing signal stalls later lines until the actual
outcome is reconciled. There is no speculative timeout or retry.

For a fallible start use queue.attachChecked. Return false only when the
adapter knows the request never started and nothing is pending. Reissue a
refused warning with a new Continue. For a refused ordinary line the queue
pauses that surface and retains the line ahead of later speech in the same
visit. Attach a ready output to deliver it. Translate proven failures before
enqueue into false inside the adapter.

Save the ticket before the first operation that could enqueue output. If
start throws, the queue withdraws only the failing surface. The ticket
remains active through the actual end and confirmed drain. An ambiguous
or cut end uses terminal(). Even inline success and drain cannot enable
the failed warning. Cancellation and interruption propagate after withdrawal
and dispatch of any ready replacement queued inside the callback.
Attach a fresh surface, reissue a warning with a new action and keep the
director paused until that action succeeds. An uncertain line is never
automatically replayed. If the adapter cannot confirm both signals, speech
stays blocked. A new focus grant requires a fresh surface and a live owner
check before playback, even when the platform reuses its grant object.

Pause the old queue surface before requesting a cut or clearing the display.
The owner remains responsible for cutting or finishing the active request.
Attach the new surface to the same queue. Pending lines follow the selected
surface after the previous request ends and drains. Distinct equal captions
stay distinct. The queue preserves submission order in memory only. The two
delayed tests exercise both event orders, a second withdrawal, stale callbacks
and 4,097 synchronous deliveries without recursion on each return.

Use queue.nextVisit() only on permanent departure. Bind its non-null result
to the next visit and start a fresh StreamA11y. This retires old surfaces
and discards their unissued lines. The outstanding request still blocks the
next visit until it ends and drains. Never bypass it with a separate queue.
Inside a synchronous send use ticket.surface.pause() to withdraw before
attach returns. A late pause on a superseded surface is harmless.

When the presenter has handed out a notice, capture the exact view and
speech from takeSpeech. Bind both callbacks on the same serial writer.

```kt
val grant = surface.warning(words, revoke = {
    view.cancel()?.let { saved = it }
}) { completed -> view.finish(speech, completed) }
```

Keep both callbacks nonthrowing. The reading completion callback runs
once on the same writer, possibly inline. A refused or withdrawn unissued
notice releases immediately. An issued notice waits for its actual outcome,
confirmed silence and start result. A throw, cut or withdrawal releases it
as incomplete even if the old output later reports success. Bind a fresh
reading on the selected replacement only after release. Do not also finish
the reading from platform callbacks. On a real press match the displayed
button by identity before consuming the queue grant and performing that
exact action in the same turn. Never expose a direct presenter action.

For a return warning, keep the director paused. Bind surface.warning(words)
to a fresh Continue action. Report ticket.finished() in place of terminal()
only for successful reading of that exact request. The first outcome wins.
Neither cancellation nor uncertain completion grants Continue, even after
drain. Reissue the warning after interruption or surface replacement. Only
a successful reading and confirmed drain on the current surface enable one
press. The start callback must also have returned. An inline end and drain
cannot race a reader replacement in the callback. Withdrawal after drain
revokes a still unused Continue. On pause, replacement, another warning
or visit departure the queue clears the completed grant before calling
revoke once, even on withdrawal inside the completion callback. A refused,
unfinished or spent offer never invokes revoke. The older overloads only
invalidate the queue grant and still require separate presenter cancellation.
Recreate the presenter from the returned save with the director still paused.
Read the fresh recap and notice before accepting a new press. Resume the
selected director on that press, after any other required return steps. The ordinary caption queue never
authorizes Continue.

Sixteen synthetic returns queue a warning behind a prefix and try its
Continue inside synchronous delivery before replacing the reader. They
then refuse a start, report an ambiguous end followed by duplicate success,
withdraw a warning after drain and throw after enqueue. A cut and silence
arrive in both orders across the throw. Stale actions leave the final
grant untouched. A paused controller transfer preserves the edits at 200
and 700 ms. The selected reader changes in both directions. A fresh Continue
restores the exact sample after ten minutes, followed by a single decision
at 600 or 1,200 foreground milliseconds of prompt age across all four rates.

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

The 48 withdrawal cases use P33.09 StreamDirector to transfer the paused
question at 1,199 foreground milliseconds. They change speed at 200 and
700 ms, resume ten minutes later under each rate, and compare every speed
edit and the exact fuse sample. A fresh action at 1,200 ms resolves as the
last option or timeout. Both have the same synthetic label. The tests
consume the single receipt and reject old actions and repeated captions.

Only the combined tests access the other proposals' internals. The 24 plans cover 12
states per theme for PhoneSmall at 1.3. The tray reserves a synthetic 144 dp below the
usable chat. Actual font layout, Android SHOTs, polite delivery, durable restore,
product host wiring, real controls and device checks remain open.
