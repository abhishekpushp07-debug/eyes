# P38.13 · One player for every spoken line

Share one player and its dedicated clip bus across directors. Pass the resolved branch of SpokenMarks
and a zero-based index. Run calls, callbacks and position reads on one player thread. A connected call
may lend its own grant and must keep it until the line drains. Issue a fresh grant for each other start.
Use cut(owner) to match the grant and cut() for the current director. Reject stale occurrence IDs
before cutting, especially across lines that share a call grant. Cancel before releasing a surface
and wait for the result. Sample fraction.floatValue during draw. If reading the position
synchronously triggers another draw, the newer sample wins. In the synthetic 200–300 ms
span, a 275 ms read during a pending 225 ms read leaves the caption at 75% even if
the next read fails. If the nested read itself fails, the pending 225 ms
sample still advances the caption to 25%.

A cut during the 275 ms read freezes the previous 25% through the fade. Draws skip the
transport until drain. An interrupted drain resets the fraction and frees the player's
grant. A borrowed call grant stays with the call.

The isolated LineClips port models the missing range and drain operations. Open silently, seek before
output, fade over the final 30 ms or shorter remaining span, and preserve the open asset after drain.
A false play result means no samples were queued. Arm the per-play callback before any uncertain
operation. Even after a throw, keep that callback until all output including the fade is silent.
Only throw `LineClips.CutRejected` for a definite refusal before output changes. Sampling
and retries can then continue. To reproduce a lost pause reply, have the fake accept a
30 ms cut during the 275 ms read and throw afterward. The caption stays at 25%, a retry
sends no second cut, and a new call cannot take the path until the original drain.
Keep the voice grant through the entire stop call. If a drain arrives inside the stop,
the first report takes effect when the stop returns. If the stop throws with an unknown
outcome, discard the inline report. The adapter must independently confirm silence on
the original handle after the stop unwinds and report it through the same callback.
Until then the caption stays frozen and no second stop is sent. A missing confirmation
leaves the grant held. A stale callback cannot release a following call or finish its line.
Shown means a definite rejection, Played a current line's natural finish, and Cut a
drained interruption or a completion that no longer belongs to the grant or listener.

On a connected call, retain the listener returned by `listen` or `listenSelected`. A delayed pause may cut
the line only if `pause(call, listener)` succeeds. `holdsVoice(call, grant)` stays true while paused.
Once output starts, wait for the original line's drain before changing directors or listeners. Two tests
replay a lost stop reply, then deliver late events to a new call and to a new listener on the
same grant. Only the current listener can interrupt the repeated line.

To reproduce delayed ring focus loss, select one incoming occurrence, keep the listener
from `listenRing`, pause it and ring again on that same occurrence. Replay the old listener's
pause. The replacement keeps ringing and vibrating. Pause the replacement before answering,
then replay both ring losses during a 275 ms read of line 3. The caption reaches 75% with no
cut and the line drains naturally. A listenerless `pause(call)` is for the supervisor only.
The outgoing case puts a recording on the path between ring loss and answer. The answer
fails immediately, the recording plays to completion and only a fresh connected focus can
start the line. Ringing cannot resume, even if the connected stop reply is lost.

## First focus after a performed answer

Pause the incoming ring and retire it before the terminal write. If the reply is lost,
keep the call silent. Even after a recording drains, neither a delayed ordinary gain
nor a failed selection check can start a line. D46 accepted the ordinary gain in that
gap. D47 requires the serial writer to use `listenSelected` with its current selection
and exact Active receipt on every gain. After a successful gain, use the captured
grant and listener for the line. For example, the director can supply this check.

```kotlin
player.speakCall(marks, index, grant) {
    stillSelectedAndActive() && audio.holdsVoice(call, grant) && audio.listening(call, listener)
}
```

`speakCall` only borrows a held call grant. It checks focus on admission and again
before playback, including when the file is already open. A failed start check returns Shown. A replacement listener
may keep the exact same grant, so comparing grants alone would queue the stale line.
Replay the replacement during open. The first request and its retry show only, then
the fresh listener plays 200–300 ms with one open and a 30 ms fade. The generic
`speak` entry point has no listener information. Use it for unscoped playback only.

## A second line on the same call

Capture the exact writer, visit and Active receipt for each request. Keep the final
focus read synchronous and free of side effects. In D51, compare the captured writer's
`speechReceipt(visit, grant)` with the exact receipt. A null result denies the request.
Never resolve a delayed request through the latest visit just because its call ID matches.

Two tests drain line 3, then invalidate the first authorization read for line 4
before it returns. One changes only the director receipt. The other pauses the
listener and replaces it on the same call and grant. The stale start and retry
both return Shown. Only the fresh request queues 300–400 ms with a 30 ms fade.
The two lines share one open. A stale drain cannot interrupt line 4, and a late
start after call end leaves the path empty. The tests use synthetic receipt identities
and D51 call audio.

The separate `CachedVisitTest` runs the D51 selector, connected writer, visit and
call audio together. A synthetic journal compares the full previous receipt before
each write. Drain 200–300 ms, reveal the next line in the same clip and gain its
listener at Active revision 4. During the first authorization read, either advance
the clock by 1 ms or replace the listener and pause it on the same tick.

- The tick leaves the writer listening at revision 5. Its screen is still valid.
  Compare the captured receipt as well, or the delayed revision 4 request can play.
- The listener change leaves the same grant paused at revision 7. Only a new writer
  can resume the line at revision 8.

In both cases, the stale request and its retry return Shown. The current request
alone plays 300–400 ms. Replay the old loss and drain, then end the call. Expect
one open, one connect cue, two plays, no cut and no grant after the call ends.

## Losing focus inside a cached start

The clip bus can synchronously deliver a focus change after queueing the line.
After an accepted start, recheck the grant and any scoped listener while the line
is still active. If either has changed, request one cut and wait for the original
drain. The first samples may already have been queued. A definite refusal still
returns Shown without a cut. Keep the final focus check synchronous and free of
side effects.

In `focusRenewedInsideCachedPlayCutsOnlyTheOldLineAndWaitsForItsDrain`,
renew focus on the same call inside the second play, report an inline drain and
lose the stop reply. The replacement shows only until the old handle confirms
silence again. Its fresh request then plays 300–400 ms with a single open across
all three starts. In `aRevokedRecordingGrantCannotCompleteTheCachedLineForItsReplacement`,
replace a recording grant with a note inside the cached play. A late natural
finish for the recording returns Cut and leaves the note's grant intact.

## A late finish on the same tick

On natural drain, `speakCall` checks the grant before consulting the captured
listener and again after the lookup returns. Keep the callback valid while the
call holds the grant. Only
the serial writer may update its expected receipt for ticks of the same visit.
If the check fails or the grant changes, the retired line returns Cut and resets
its fraction. The player sends no extra stop and leaves the current grant alone.
An accepted cut can still race a natural finish on a valid listener.

Two more `CachedVisitTest` cases hold the clock at 400 ms. In the first, the
last focus lookup pauses revision 1 at revision 2 and hands the path to a recording.
In the second, the clip confirms silence inside the stop. Before the stop returns,
the writer advances the same call to line 4 and gains focus at revision 4 on the
original grant. Line 3 stays at 25% until the stop returns. Its retry shows only.
Old gain, loss and duplicate drains leave line 4 playing from 300 to 400 ms.
Expect one connect, one open, two plays and one 30 ms cut.

## A lost stop reply across two ticks

Keep each delayed start and stop bound to its original receipt. Once a line has queued,
only its completion check can follow the same writer's accepted ticks. After each tick,
read `speechReceipt` with the original visit and grant. Never substitute the latest
journal value. Losing the listener leaves no receipt to refresh.

Three synthetic cases start at revision 1 with 59,800 ms on the call clock. Cut at 25%,
discard the inline report when the stop reply is lost and advance the same visit by
1 ms and 199 ms. The call reaches 1:00 at revision 3 with 500 active ms. The caption
stays at 25% until the original handle reports silence again.

- A natural finish for the continuing visit returns Played and reaches 100%.
- An interruption returns Cut and resets the fraction.
- A pause at revision 4 also returns Cut on late natural completion, even on the same grant.

After confirmation, regain the paused line at revision 5 or advance to the next line
at revision 6. Replay the earlier stops and both old drain results. Expect one open,
one connect, two plays and just the original 30 ms cut. The call holds the grant until end.

## Cancel after a refused tick

The cancelled-call case loses the stop reply, refuses a 1 ms tick and ends the
call at its last confirmed revision. A recording acquires the path before the
original clip confirms silence. The late natural finish must return Cut without
consulting the retired writer or releasing the recording. Play the same span
on the recording and replay the old stop and both drain outcomes. Expect one
open, two plays, one cut and a natural finish for the recording.

## Replacement during an uncertain stop

With the listener at revision 1, confirm silence inside a 30 ms stop, advance
the same call to line 4 and gain revision 4. Lose the stop reply. The 25%
caption stays frozen and retrying the stop sends no second cut. Even the
new writer's request returns Shown until the original handle confirms
silence again. That late natural drain returns Cut for the retired line.
Retry with the new listener and replay the old loss and both drain outcomes.
The replacement plays 300–400 ms on the same grant with one open and one
connect cue across the two lines.

## A retained reveal after a lost move reply

Use a live, serialized journal snapshot and a side-effect-free final focus
check. The host must serialize changes to the selected director with the
journal snapshot. These checks do not establish that a real host does so.

After line 3 drains, commit the move to line 4 and lose its write reply.
The synthetic supervisor fences the old writer at paused revision 2. The
store now holds revision 3. Try to spend the retained reveal with an equal
copy of the old selection. D55 requires the original object. Only the real
selection can resume once and gain revision 4. Delayed loss and drain
callbacks from line 3 leave the replacement playing. The call retains
the grant to the end.

## Reproduce

Set D53 and D55 to these public checkouts and LIB to the existing Kotlin
2.5.0 jars with coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3. Use JDK 21.

- D53 `8ca9843fd7ba2775eaae8e532cb7835e14bfa58c` uses the original `checks/d51.sha256`.
- D55 `941afc9afe6343acf1e7852cc7d26e79c4652f5a` uses `checks/d55.sha256`.
  Only `P28.07/ConnectedReturn.kt` differs among the eleven inputs.

For the full-source run, set BASE to `5318a2bce38e7d2a08aaed51390d89613e977155`.
Include the Kotlin 2.5.0 embeddable serialization compiler plugin and
kotlinx-serialization core and JSON JVM 1.13.0 jars in LIB.

```bash
export BASE D53 D55 LIB
bash proposals/book2/H/P38.13/checks/verify.sh --full
```

The script checks the hashes of the kernel IDs and their three supporting files,
IdSerializers.kt and the original annotated P38.06 SpokenMarks.kt. On each pin
the generated serializer must round-trip the five starts and reject an invalid
asset ID. Both pins run 26 player and 10 cached visit tests. Joint checks live
outside the player source set because they need the director's internal types.

D53 runs the retained reveal test separately. The control requires exactly one
failure at the copied selection assertion, with two plays instead of one.
D55 includes that test in its 37 passing cases. Only the original selection
may resume once and queue the second span. The copy must leave the count at one.

Omit `--full` for the earlier compatibility run with the P37.02 asset ID fixture
and temporary unannotated marks. It skips the serializer and D53 negative control.

Synthetic JVM cases check requested fades and explicitly delivered drains. The pinned ClipPlayer
cannot yet select silent bounded spans or acknowledge drainage. Its constructor wiring, platform state
type, P19.08, P27.19, P28.12 integration, actual surfaces and measured audio remain open.
