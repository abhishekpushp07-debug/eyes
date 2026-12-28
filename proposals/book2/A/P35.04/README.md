# Measuring season saves

P35.04 is an isolated JVM draft. Record offsets from the same uncompressed buffer when the codec writes each component. Measurements include framing and retain separate counts for carry changes, season facts, replay and statistics. The diagnostic compares component sizes to an earlier result for the same route.

Following the repository's 65,536-byte convention for 64 KB, require fewer than 6,144 bytes per finished result and fewer than 49,152 bytes for the entire save. Loading prepares only metadata and season state. Thread history is built on first access.

Synthetic inputs exercise the policy. The real codec, longest campaign route and load-time checks against the JVM and floor device budgets are outstanding. No production or ledger result is claimed.

## Reproduce the isolated JVM check

Run in Bash from the repository root with an OpenJDK 21 runtime. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/A/P35.04/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.SeasonBudgetTest
```
