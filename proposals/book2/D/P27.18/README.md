# P27.18 · A recording with sound

Isolated compiler proposal for 5318a2b. Call bind only for a voiced block. Supply its thread and one resolved voice asset, the independent recording from the resolver, and current voice limits. Each path contains spoken lines in reveal order, without notification markers or off-record narration. Preserve duplicate paths and groups until validation. Shared marks must fit every path. Branch groups must cover the exact path set once. Each mark replaces only its corresponding offset.

The host still has to enumerate all reachable paths, resolve the block and asset, verify the voice bus and provide measured metadata. The tests use artificial budgets. Diagnostics beyond BIND_RECORDING_MARKS_COUNT and BIND_RECORDING_AUDIO_UNMARKED are provisional. P27.03, P06.10, P23.03, P25.25, P26.01 and Book 1 GO remain required.

Run here with JDK 21 and LIB pointing to the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx384m \
  -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -Werror -cp "${cp%:}" -d "$out" script
java -XX:-UsePerfData -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.RecordingAudioBindingTest
```
