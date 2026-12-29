# P28.12 · Call audio

Partial JVM proposal. Fifteen fake-output tests cover incoming and outgoing cues, ducking under speech, answer and background silence, exclusive ownership, stale callbacks, missing selection and nested release. The two replay attempts hold the same occurrence reference. This checks replay against surviving authority. No serialized save or process restart is exercised.

Use one serialized host per voice path. The trusted director selects an independent occurrence, never creates one from either saved projection, and withdraws it with select(null). A new call needs a new grant. This supersedes the earlier P28.21 README mapping through show, ring and connect. Bind that same occurrence to the P28.21 writer. On loss use pause(call). On fresh focus use resumeRing(call) or resumeConnected(call, bed, line) for the selected opening and revealed line. Retire each old listener before granting another, even on the same occurrence. A rejected busy connection stays silent until fresh focus. End or withdraw on final departure. Background silence retains the connected reservation. Output must synchronously replace the previous mix without throwing.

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

## Replacing a listener on the same call

Use `listen(call, bed, line)` for a connected writer. Retain its opaque listener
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
