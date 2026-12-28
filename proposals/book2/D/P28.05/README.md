# P28.05 · Ring and lapse timing

Partial JVM proposal. Three synthetic tests advance the virtual timer to the exact 6,000 and 18,000 ms boundaries, reveal a 400-second call after 4,000 ms or immediate hurry, and exercise clock and profile limits. The caller consumes one terminal result. Only active time advances the timer. Rings support two to six three-second cycles and lapses support 2,000 to 8,000 ms. Speech reveal, profile binding and production scheduling remain open.

P28.04, P27.06 and P09.03 remain prerequisites. Retain P25.25, Book 1 GO and P26.01 holds.

From this directory use Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx384m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" engine/src ../P28.04/engine/src/main
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.CallTimingTest
```
