# Interruption checks for a synthetic route

P50.05 is a test-only draft. A fixed seed selects forty checkpoints across five episode numbers, plus a paused clip and the tenth second of an opening film. Each point has four interruptions. The kill case stops a disposable child JVM after a complete save. The other cases model window folding, an incoming call and network loss.

The suite runs 168 parameterized cases and six harness checks. It compares the visible state at the cut, externally recorded effects, resumption and final state against the uninterrupted run and independent reference data. It detects repeated arrivals and lost or doubled inputs.

The fixture models a route. The real app still needs a RouteDriver, verified route references and tests against actual episode state, partial saves and lifecycle events. No Android, device or production release result is implied.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/A/P50.05/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.InterruptionMatrixTest studio.app.InterruptedEverywhereTest
```
