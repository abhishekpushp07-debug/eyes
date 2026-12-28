# Image requests bounded by slot and budget

P36.17 is an isolated JVM draft. Supply physical pixel bounds and viewport distances. Zero pins a visible picture. Retry a missed visibleSlot on the next bind. A changed viewport invalidates delivery, even when the picture reappears. The viewer requests one source region above 2× zoom.

One owner admits image reservations against both the tier and aggregate limits. Use tryOtherBytes to replace the total for all other pools before growing them and after shrinking them. Exclude images from that total. The decoder must reserve every extra chunk before allocation and release partial work on failure. Supply a byte reader and a discard callback for rejected results. Measuring a late overrun prevents retention but cannot undo its transient peak.

Twelve checks use synthetic 2048-pixel sources, actual JVM array lengths, duplicate binds, competing reservations and a twelve-picture scroll. The 122,880-byte case keeps exact fit and excesses of 1, 2,304 and 6,400 bytes. A stale estimate admits the largest overrun. Android bitmap measurement, host-held references, UI scheduling and integration with other pools remain unverified.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/H/P36.17/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.SizedDecodeTest
```
