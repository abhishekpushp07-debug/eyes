# P28.12 · Call audio

Partial JVM proposal. Thirty-two fake-output tests cover incoming and outgoing cues, ducking under speech, answer and background silence, exclusive ownership, stale callbacks, missing selection and nested release. The two replay attempts hold the same occurrence reference. This checks replay against surviving authority. No serialized save or process restart is exercised.

Use one serialized host per voice path. The trusted director selects an independent occurrence, never creates one from either saved projection, and withdraws it with `select(null)`. A new call needs a new grant. Bind that same occurrence to the P28.21 writer. Retire each old listener before granting another, even on the same occurrence. A rejected busy connection stays silent until fresh focus. End or withdraw on final departure. Background silence retains the connected reservation. Output must synchronously replace the previous mix without throwing.

Android routing, durable authorization across process death, title sound resolution and hardware playback remain open. P28.04, P23.01, P23.07 and P23.09 remain dependencies. Retain P25.25, Book 1 GO and P26.01 holds.

From this directory use Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0, coroutines and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -Werror -jvm-target 17 -cp "${cp%:}" -d "$out" media/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.CallAudioTest
```

## Checking a paused call

The director selects an occurrence on one host only. Selection claims it before
stopping the previous mix, so a callback cannot bind it to a competing host.
Reselecting the same live occurrence on its host is idempotent. Withdrawal
consumes it. Use a fresh director occurrence after losing that reservation.

Call `holdsVoice(call)` after the last director and journal reads and before
publishing a speaker. If the supervisor retained a grant, pass it as the second
argument. The check reads only this host's selection and voice path. It never
acquires, releases or starts output. A transition in progress, a different host
or a replaced grant fails the check. The supervisor still has to confirm silence
and exclude the previous writer independently.

## From ringing to the first connected line

Check `canListenRing(call, incoming)` after the last director read and before claiming
a silent ring. It verifies the selected occurrence, direction and idle listener slot
without starting a cue or acquiring a voice grant. After the claim use `listenRing(call)`.
Retain the returned listener for this interval only. A null result holds. Recheck a
live interval with `ringing(call, listener)`. Stop with `pause(call, listener)`.
Reserve `pause(call)` for a supervisor that independently fences a writer.
Keep direct resume methods out of delayed callbacks.

For a performed answer, use `retireRing(call)` after listener silence
and before the terminal journal write. It accepts only the selected
incoming occurrence with no live ring. Check `ringRetired(call)` after
the terminal read. A retired ring cannot restart, even when a recording
reserves the path during that write. Neither method takes a voice grant.
The writer must hold if the terminal reply is lost.

Only after ring silence and the director's answer may the connected writer call
`listenSelected` on the same occurrence. One slot prevents overlapping listeners. A late
loss from the old ring cannot silence the answer or a new ringback cycle. A busy
answer cannot resume its ring. The fake host checks both cases and verifies that
the wrong direction, an equal replacement and an already answered call cannot
claim a silent ring. Ending a call releases only the grant it still holds.
During the gap after an incoming answer, rejected gains and withdrawal
of the already silent call send no further stop to the output. A fresh
outgoing attempt still requests silence when a recording owns the path.

## Replacing a listener on the same call

Use `listen(call, bed, line)` for a call without a retired performed ring. Retain its opaque listener
for one focus interval. A null result grants no playback. Check
`listening(call, listener)` after the last read. For callbacks use only
`pause(call, listener)`. It can stop this listener's remaining output even
after a lost reservation. A second stop or an old listener cannot stop its
successor. The director can still force silence with `pause(call)` before
certifying a stopped writer. Keep that unscoped operation out of delayed
callbacks. No listener belongs in a save.

Two fake-output checks replace an identical incoming mix on the
same voice grant, then separately take the grant away before stopping.
The new listener keeps playing in the first case. In the second, stopping
the old mix leaves the new voice owner's grant alone.

If the voice grant changes during the output callback itself, both connected
entry points immediately request silence and refuse the start. The third
check transfers the path to a recording during output, then ends the call.
Only the recording keeps the grant.

## Waiting for confirmation after a performed answer

Retiring a ring seals its occurrence against direct connect, resume and
listen, including after foreground return. A failed ordinary connection
cannot certify this retirement. Releasing a recording does not authorize
a call. Withdrawing an unconfirmed answer sends no blip or second stop.

Use `listenSelected(call, bed, line) { ... }` only from the serial writer.
The callback checks the director's retained selection and this writer's
exact Active receipt before audio changes. Keep that check on every new
focus interval. The host relies on the trusted writer for both reads.
No saved view supplies the callback. The writer verifies the same facts
again after output and can stop only its own listener.

Run the checks above. Retire the incoming ring, reserve and release a
recording, then deliver two delayed resumes. Expect one ring and one stop,
an empty path and no line. Foregrounding and ending an unconfirmed call
must leave a new recording alone. The joined P28.07 check covers the
fresh director decision and a second controller.

## Confirming a new voice reservation

The first successful acquisition publishes a grant to `VoicePath.current`.
An observer may run on that same thread. Before the first mix, the host
asks the writer to confirm the live selection and receipt again, then
compares the exact grant. A refusal or thrown confirmation releases only
this unconfirmed grant. Cancellation propagates. A replacement recording
keeps its own reservation. The consumed grant cannot be retried. A busy
path that never granted the call still permits a fresh focus request.

Run the checks above. Withdraw after acquisition, replace the grant inside
confirmation, then cancel a separate confirmation. None may emit a connect,
bed, line or end cue. P28.07 exercises synchronous notification on the real
in-memory flow with synthetic director, journal, clock and audio output.

An ordinary ring started by `resumeRing` can still be audible when a
confirmation is cancelled. Its failed start must stop the loop and
haptic before returning the error. A performed ring is already silent
before Spent and receives no second stop. The host assumes one trusted
writer, synchronous non-throwing output and a live check on each read.

## Checking a held grant before resume

`holdsVoice` remains true for a paused call and for a fresh listener
using that same reservation. A writer about to claim an interval calls
`canListen(call)` after its last lookup. This checks the selected host
and free listener slot. A previously connected call also needs a paused
host and its exact grant. A first gain still has to acquire the path
with a grant that was never spent. A busy path does not spend it.
For a live callback continue to use `listening(call, listener)`.

`listenSelected` checks eligibility before asking for confirmation
and again when that read returns. A delayed request cannot run its
callback over a live listener. If the lookup starts another listener or
hands the grant to a recording, reject the old request without changing
visibility or sending a stop. The fake-output checks cover all three cases.

A confirmation must read the complete live Active receipt on each call.
If another interval starts and pauses inside a lookup, the host can again
look idle on the same grant. Compare the identity of the pause before
and after confirmation. A scoped listener and a supervisor resume both
invalidate the old request on pause, even with an empty mix. The old
request must send no start or stop and leave the grant alone. A fresh
request still needs its own director approval and live journal revision.
