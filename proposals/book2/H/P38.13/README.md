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
drained interruption or a scoped completion that no longer belongs to the listener.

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

## Reproduce

Set D to the D53 public checkout (`8ca9843fd7ba2775eaae8e532cb7835e14bfa58c`), LIB to the
existing Kotlin 2.5.0 jars with coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3,
and use JDK 21. Run in Bash at the H checkout root. This isolated check uses the P37.02
asset ID fixture and the P38.06 data class without serialization annotations.
Keep the joint check outside the player source set. It needs the director's internal types.
The eleven D53 public inputs still match `checks/d51.sha256`. This check excludes
unpublished director changes.

```bash
set -eu
p=proposals/book2/H
peer="$D/proposals/book2/D"
pins="$PWD/$p/P38.13/checks/d51.sha256"
(cd "$peer" && sha256sum --quiet -c "$pins")
sources=()
while read -r digest file; do sources+=("$peer/$file"); done < "$pins"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
sed '/^@/d; /^import kotlinx.serialization/d; /^import studio.script.model.AssetIdSerializer/d' \
  "$p/P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt" > "$out/SpokenMarks.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$out/classes" \
  "$p/P37.02/checks/AssetId.kt" "$out/SpokenMarks.kt" "${sources[@]}" \
  "$p/P38.13/src" "$p/P38.13/checks/CachedVisitTest.kt"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
  studio.media.SpokenLinePlayerTest studio.apps.calls.CachedVisitTest
```

For a separate full-source check, add kotlinx-serialization-core-jvm-1.10.0.jar to
the classpath. Replace the ID fixture and temporary marks file with
`kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt`,
`script/model/src/main/kotlin/studio/script/model/IdSerializers.kt` and the
original P38.06 SpokenMarks.kt. This full-source check remains open.

Synthetic JVM cases check requested fades and explicitly delivered drains. The pinned ClipPlayer
cannot yet select silent bounded spans or acknowledge drainage. Its constructor wiring, platform state
type, P19.08, P27.19, P28.12 integration, actual surfaces and measured audio remain open.
