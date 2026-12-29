# P36.24 · Art trace evaluation

Call `ArtBenchmark.reduce` after each run, separately for floor and reference.
Supply twelve slots numbered 0–11 in scroll order. Use the source long edge
and encoded length for each. Require 2048 px and at most 450,000 bytes as in
P36.02. Report the actual size range so undersized inputs stay visible.

Use display frame indices for bubble and first preview, and one monotonic
nanosecond clock for bubble and first drawn decoded picture. A picture ready
at entry has zero delay. One frame and 120 ms are inclusive. Supply durations
for every frame during scroll, opening, pan at 3×, tilt and compare in that
order. Measure the peak decoded image bytes over each entire step, including
transient allocations. Equality exceeds the strict “under budget” condition.

Supply the tier limit, frame duration budget and chat percentile limits from
the device profile. Percentiles use nearest rank. Keep policy-disabled 2D
distinct from governor shedding. Only mark SHED_SMOOTH after confirming the
governor acted and reviewing the transition for a visible jump.

The evaluator trusts capture labels and counters. It cannot verify gestures,
mini art, peak coverage or visual continuity. Thresholds in tests are synthetic.
Android capture, the device script, module BUILD and both DEV runs remain open.

## Reproduce the six JVM tests

From checkout root in Bash with LIB set to the supplied Kotlin and JUnit jars

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -Werror -classpath "$cp" -d "$out" proposals/book2/H/P36.24/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.benchmark.ArtBenchmarkTest
```
