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
Shown means a definite rejection, Played a drained natural finish, and Cut a drained interruption.

On a connected call, retain the listener returned by `CallAudio.listen`. A delayed pause may cut
the line only if `pause(call, listener)` succeeds. `holdsVoice(call, grant)` stays true while paused.
Wait for the original line's drain before changing directors or listeners. Two tests
replay a lost stop reply, then deliver late events to a new call and to a new listener on the
same grant. Only the current listener can interrupt the repeated line.

To reproduce delayed ring focus loss on D45, select one incoming occurrence, keep the listener
from `listenRing`, pause it and ring again on that same occurrence. Replay the old listener's
pause. The replacement keeps ringing and vibrating. Pause the replacement before answering,
then replay both ring losses during a 275 ms read of line 3. The caption reaches 75% with no
cut and the line drains naturally. A listenerless `pause(call)` is for the supervisor only.
The outgoing case puts a recording on the path between ring loss and answer. The answer
fails immediately, the recording plays to completion and only a fresh connected focus can
start the line. Ringing cannot resume, even if the connected stop reply is lost.

Run from a checkout with P38.06 present. Set CALL_AUDIO to P28.12 CallAudio.kt from
D45 (`766e2c9bedf6c57bf5ee8ac4550e62d7c97c8bed`),
LIB to the existing Kotlin 2.5.0 compiler and runtime jars with JUnit and Hamcrest, and use JDK 21.

```bash
set -eu
echo "4947373524e8c0364d2a0b3a1295251050871ee27afc03534689f089195d273e  $CALL_AUDIO" | sha256sum -c
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar:$LIB/kotlinx-serialization-core-jvm-1.10.0.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
  script/model/src/main/kotlin/studio/script/model/IdSerializers.kt "$CALL_AUDIO" \
  "$p/P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt" "$p/P38.13/src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.SpokenLinePlayerTest
```

Synthetic JVM cases check requested fades and explicitly delivered drains. The pinned ClipPlayer
cannot yet select silent bounded spans or acknowledge drainage. Its constructor wiring, platform state
type, P19.08, P27.19, P28.12 integration, actual surfaces and measured audio remain open.
