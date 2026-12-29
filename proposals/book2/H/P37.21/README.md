# Objects through the interface

P37.21 is a synthetic JVM draft for `:app`. ObjectsUiTest runs three questions
in live, stills and fault modes, plus each question with pair admission denied.
Compile the internal drafts together for this check only.

The test host restores a kept pose, turns the pair and moves the light. For the
state question it selects the old state and scrubs halfway back. Queue a miss,
a hit and a repeat before drawing the next frame. At the divider the old layer
must miss even though the incoming layer would hit. Resolve the upper taps
through StateSwitch and the lower taps through ObjectPair. Expect one exact
asset and hotspot per question.

Loss and trim switch the pair and both wipe layers to stills. Heat waits for
gesture release. A quoted peak of 110,000,000 bytes denies the second slot
and releases the first before play continues in 2D. Check both 32-byte slots
against baseline and require zero loads on a stills-only open.

Real controls, app input delivery and fault callbacks, frame timing, mini title,
engine hashes and full accounting remain open. Preserve CAST-01, level zero,
2D fallback and all holds. No integration or gate result is claimed.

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
  -classpath "$cp" -d "$out" "$p"/P37.{05,13,14,16,18}/src/main "$p/P37.21/src/test"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.ObjectsUiTest
```
