# P33.09 · Stream page projection

An isolated JVM draft. Run from this folder with Bash, Kotlin/JVM 2.5, JDK,
Python 3, patch and the existing coroutines jar (COROUTINES). Set TECH to
the technical source tree at 5318a2bce38e7d2a08aaed51390d89613e977155.
P33.07 checks all 17 inputs before preparing the serialization-free test slice.

```sh
set -e
host=$(mktemp -d)
python3 ../P33.07/prepare_stream_host.py "$TECH" "$host"
kotlinc -classpath "$COROUTINES" "$host"/*.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.07/StreamBinding.kt ../P33.04/RealtimeRun.kt \
  ../P33.08/{StreamSelector,TypedStream}.kt *.kt -include-runtime -d "$host/page.jar"
for name in StreamPluginTestKt StreamPageShotsTestKt; do
  java -cp "$host/page.jar:$COROUTINES" studio.apps.stream.$name
done
```

StreamVisit.kt and P33.08 TypedStream.kt are **test sources only**. This
joined JVM probe uses engine internals and compiler helpers in one test
module. StreamPlugin and StreamPage have no such dependencies. StreamDirector.kt
uses only the public P33.04 draft API and compiles against it as a separate
module. The test-only StreamVisit delegates its lifecycle to that class.

Give the session writer one StreamDirector per opening, with a fresh run.
Use attach(now) once, then pause(host, now) before attaching on a new monotonic
time base. A rejected attach leaves the saved checkpoint intact. For deferred
work retain sample(host) and check current(host, sample) immediately before
applying it. A tick at the same time still invalidates the earlier sample.
A selector lookup can also re-enter the writer. Discard its result if the
visible prefix changed, even when another item supplied the final beat.

Call replace(host, slot) on the selected host, or replace(null, slot) from
the lifecycle writer while paused. This transfers the last sampled instant.
During publish and claim, the director exposes neither a caption nor a
stage journal. The storage callback receives only the offered value copy.
A refused publish restores the same host or paused checkpoint. A read
already in progress can still complete if its sample and prefix are unchanged.
A committed publish retires the old run. Claim exactly once and compare the
whole returned snapshot with the one offered, including the speed history
and the number of pending decisions. On equality, rebuild from the writer's
retained values. Reading a storage-backed list again after comparison
could resume a different value if its backing buffer was reused. Give the
slot and the resumed stage separate copies of every reveal. The stage
matches event identity to reject stale effects, even at the same instant.
A lost or mismatched claim closes the visit even when the last speed and
elapsed time match. An exception from either storage call propagates and
leaves the director retired. Reconcile unknown outcomes outside this draft.
The storage owner still must bind the slot
to one occurrence and revision. Equal values alone cannot establish origin.

Only the session writer calls takeDecision(host, item). It returns the
selected run's next receipt on successful consumption. A stale host,
wrong item or repeat returns null and leaves any pending decision in place.
The engine decides ties by recording the reveal before the timeout. Its
receipt is independent of how many caption beats the page has revealed.
Storage gets a value copy of each decision, even on refusal. After a
committed handoff, attach first and take pending decisions from the new
run in order. A consumed decision stays in history and cannot be taken
again. The test transfers a timeout followed by a chosen option, consumes
the timeout, pauses, and returns on another clock. A second transfer must
keep both events and all seven speed entries while leaving only the option
pending. Rewinding the count retires the visit. An exact return can take
the option once and transfer with an empty queue.

A live question is separate from the pending decisions. The writer can
consume a timeout, leave a choice pending and open the next question.
The test changes speed before pausing and reverses that edit on return at
the same active instant. A refused publish leaves the active owner able to
pause or the paused owner able to reattach. A replacement then interrupts
validation of the next caption beat. A missing claim or lost pair of speed
edits leaves no owner able to pause, answer or show that beat. An exact
claim lets the new host reveal it once. When the next caption arrives,
a timeout wins a deadline tie.
With time left, the answer succeeds. Both paths keep the previous choice
first in the queue. The test compares the full final snapshot with an
uninterrupted run and shows only the committed caption beats on the page.

After transfer, attach on the new time base. A successful replacement retains
the same opening, frozen scene flags and beat counts in the visit. Close the
old path and create a new visit on a path change.

The opening notice reveals its single beat on the journal event. For other
text anchors, call reveal with the strictly increasing visible beat count,
including for Say and Scene. Repeating the last count returns false before
any source lookup, preserving a new beat already in flight. Only caption
cues can replace the page narration. Each
textual effect starts on the first visible beat, evidence waits for its
indexed beat, and an explicit end waits for the last. Beatless cues need
only a journal event.

Derive awayItem only from a P33.07 Away report for the selected path.
Call finishEpisode once on the current host to consume its final sample.
An ended visit can read only that final checkpoint. If another controller
selects the same run, the old visit loses both page and stage access.
Matching elapsed time, span and speed after inverse edits do not suffice.
The test interrupts a caption read from an active or paused visit, checks
one current page on return, then repeats the switch during a final read.
The held projection uses the director's active milliseconds. They exclude
paused time and stop at the span cap. Reaching that cap alone never closes
the stream. The test covers four synthetic paths with a trusted schedule.
Real session path selection, timing outside the span, process death and
durable storage still need the host.

Use one plugin per title app and account. Preserve a host-issued Opening identity across
controller changes. Supply it for the matching notice, or omit it only for a direct
launcher open. Reject an unresolved notice in the shell. A foreign route is declined,
a stale same-app notice gets idle. Resolve the account and idle line independently of
unrevealed items. Map each selected Live to OnAir with only committed caption beats.
For a retained visit, issue an opaque position for each committed prefix
and journal length. The same position survives a pause, rate edit or exact
transfer. A newer beat, away cue, episode end or lost storage reply
invalidates deferred delivery, even when the original notice and cached
projection arrive together. Check the position before copying the caption
and again before delivery, without calling the selector. Copies retain
their original position. Equal displayed values convey no delivery rights.
The default position is for static fixtures only. Read a fresh projection
after advancing the journal. Publish the new position before any StateFlow
or other equality-based conflation, even for identical words. The JVM
fixture counts journal reveals to exercise this contract. The real
writer needs a constant-time position read for rendering.
Map None and Ended to null. The selector owns all count, reaction and effect gating.
The synthetic combined test accesses P33.08 internals only in the test source set.

At 5318a2bc P13.04 AppRoute.openedFromNotice is a hint, insufficient to authorize
an opening. P15.12 AppNotice is internal. A public selector and a trusted host mapping
remain necessary. This JVM draft covers page plans and a retained visit only.
Actual AppPlugin, Compose, notice dispatch, title resources, durable restore, authored
route checks and both Android SHOTs remain open.
