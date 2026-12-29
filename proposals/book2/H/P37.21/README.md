# Objects through the interface

P37.21 is a synthetic JVM draft for `:app`. ObjectsUiTest runs three questions
in five modes for 15 cases. Compile the internal drafts together for this check only.

The test host drags the P37.06 handle to 90° azimuth and 8° elevation, saves
the pose and reloads it into a fresh strip. The lower object starts with a
different light. Both must take the restored key. Live pairs get a centre
drag that lowers the key to 5° without losing its azimuth. Two stills share
the same camera and state. Only the low-light still has the answer region.

For the state question, select the old state and scrub halfway back. Queue a miss,
a hit and a repeat before drawing the next frame. At the divider the old layer
must miss even though the incoming layer would hit. Resolve the upper taps
through StateSwitch and the lower taps through ObjectPair. Expect one exact
asset and hotspot per question.

Live, stills and fault runs use zero shared bytes. Loss and trim switch the
pair and both wipe layers to stills. Heat waits for gesture release. Two more
runs vary the shared byte count. A peak of 109,999,999 bytes admits both
32-byte slots and 8 bytes of staging. At 110,000,000 bytes the second load
is denied and the first slot is released before the next frame. Require
zero loads on a stills-only open and both slots back at baseline on close.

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
  -classpath "$cp" -d "$out" "$p"/P37.{05,06,13,14,16,18}/src/main "$p/P37.21/src/test"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.ObjectsUiTest
```
