# Objects through the interface

P37.21 is a synthetic JVM rehearsal for `:app`. Nine cases exercise a state, a light and a lower-pair pick in live, stills and fault modes. Compile the internal P37.13, P37.14, P37.16 and P37.18 drafts together for this check only.

A fake detail host restores a saved pose, turns the pair and moves its light. A miss and a hit wait in the test until the next frame. Loss and trim call the same `useStills()` entry point. Heat uses a transient throttled signal during a gesture and a safe update on release. The first subsequent frame must preserve both poses and select the matching stills. Each route must submit its exact asset and hotspot once. Both 32-byte slots must return to baseline. Stills must start no loads.

This checks synthetic submissions and array payloads only. Real controls and scrubbing, input queues, loss and trim callbacks, frame timing, the mini title, engine world hashes and full accounting remain open. No app or gate result is claimed.

## Reproduce

Run in Bash from the proposal checkout root with JDK 21 and LIB pointing to the existing Kotlin 2.5.0 compiler, runtime and JUnit jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
p=proposals/book2/H
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
  -classpath "$cp" -d "$out" "$p"/P37.{13,14,16,18}/src/main "$p/P37.21/src/test"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.ObjectsUiTest
```
