# Two objects and ten minutes

P37.24 is an isolated JVM reducer for synthetic benchmark traces. Call
`ObjectsBenchmark.reduce` once per run, outside the measured path. Use a single
monotonic clock in nanoseconds. For each of ten serial changes, match readiness
and the first drawn frame of the requested other state to that request before
passing the triple. Timing starts at request. Exactly 120 ms fits.

Supply measured durations for light motion, linked pair orbit and continuous
single orbit. During the first 600 seconds of single orbit, pass frames in
completion order and heat readings in time order, relative to orbit start.
Minute one includes time zero and 60 s. The next starts strictly after 60 s.
Frame percentiles use nearest rank. A minute without frames has null timings
and needs investigation. Record heat at least once per minute and on each
guard action. Null status means unavailable. Record LIMIT or STILLS only when
applied, including delayed actions and governor fallback.

Use one byte counter for pre-open baseline, single, pair and closed snapshots.
Each delta is signed relative to baseline. These samples cannot establish peak
memory. Padded specimens, trace capture, the Android macrobenchmark and device
script, BUILD and both device classes remain open. No gate result is claimed.

## Reproduce

Run in Bash with JDK 21. Set LIB to the existing Kotlin 2.5.0 compiler,
runtime and test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -Werror -classpath "$cp" -d "$out" proposals/book2/H/P37.24/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.benchmark.ObjectsBenchmarkTest
```
