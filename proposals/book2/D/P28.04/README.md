# P28.04 · One active call

Partial JVM proposal. The selector folds a single writer's validated, revealed facts in arrival order. Unique occurrence IDs distinguish repeat calls from the same contact. A blocked opening reports one fault and stays blocked after its first owner leaves. The writer supplies the episode boundary and any length-only reveal. The log snapshots staged and regular rows, with plural misses counted without expanding them.

Three synthetic tests check lingering dialing and four ordered rows, recording-first rejection, and call-first rejection with a stale answer. These inputs cannot prove either canonical episode check. ContactId is a local string alias. The script model, actual history and engine wiring remain open, as do P28.03, P27.05 and P09.24. Retain P25.25, Book 1 GO and P26.01 holds.

From this directory use Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" engine/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.CallSelectorTest
```
