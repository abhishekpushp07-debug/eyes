# P28.12 · Call audio

Partial JVM proposal. Seven fake-output tests cover incoming and outgoing cues, ducking under speech, answer and background silence, exclusive ownership, stale callbacks, missing selection and nested release. The two replay attempts hold the same occurrence reference. This checks replay against surviving authority. No serialized save or process restart is exercised.

Use one serialized host per voice path. The trusted director selects an independent occurrence, never creates one from either saved projection, and withdraws it with select(null). A new call needs a new grant. After show(true) replay the current ring or line. Background silence retains the connected reservation. Output must synchronously replace the previous mix without throwing.

Android routing, durable authorization across process death, title sound resolution and hardware playback remain open. P28.04, P23.01, P23.07 and P23.09 remain dependencies. Retain P25.25, Book 1 GO and P26.01 holds.

From this directory use Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0, coroutines and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" media/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.CallAudioTest
```
