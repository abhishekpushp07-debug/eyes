# P39.04 · Local calendar and rollback

Partial JVM proposal based on the earlier CadenceMath prototype. Five inherited tests include twelve fixed UTC expectations across New York and Berlin. Three new tests cover a missing day boundary, a half-hour gap on Lord Howe Island and rollback near numeric boundaries.

Hours are validated minute values from P39.03. Day boundaries and openings use the first occurrence in an overlap and the transition instant in a gap. An opening earlier than the day boundary belongs to the morning ending the next logical day. The caller must restrict calendar inputs to dates whose opening fits in Long epoch milliseconds. For example, a finish at Long.MAX_VALUE has no representable next morning.

On a clock change, pass the original valid interval and keep the earlier of the existing deadline and the returned cap. Once opened, a gate stays cleared. Storing that decision and enforcing one-time effects belong to a separate writer.

P39.03 and P02.13 remain dependencies. Book 1 GO, P25.25, P26.01 and P35.25 GO remain required. No device, scheduler or saved state is exercised.

Run from this directory with Bash, JDK 21 and `LIB` set to the existing pinned Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx512m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" services/core/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.services.core.CadenceMathTest
```
