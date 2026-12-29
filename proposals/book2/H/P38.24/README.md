# P38.24 · Sound on a device

Use `AudioBenchmark.reduce` separately for floor and reference. Supply an
ordinary fully voiced day and a replay of that route with the screen off
for ten seconds mid-day. Capture every line in zero-based route order on
one monotonic nanosecond clock per run. The ordinal identifies the occurrence
even when an asset repeats. Label warm starts at capture time. Use the first
audible sample of that voice and the displayed reveal. Exactly 80 ms fits.

For a cut, supply the exclusive end of the last audible sample after the
fade. It must be strictly later than that line's first audible sample.
An equal timestamp would claim an empty audible span. The signed gap ends
at the next voice onset. Zero gap is valid. Negative means overlap.
Take the screen break during a settled line, outside onset and cut measurements.
Report the actual off interval of at least ten seconds. Count all playing
paths just before allowing resume. Compare the first resumed voice and
caption positions against the same frozen day tick.

Use cumulative underrun readings across each run and resident cue bytes
after loading. A counter reset needs a new capture. At least one warm
onset and one cut are required per run. Silent or shown-only fallback
remains playable and cannot supply a fully voiced trace.

These JVM checks use synthetic inputs. Capture labels, clock alignment,
coverage and cue accounting are trusted. Android capture, the device
script, module BUILD, both DEV runs and the listener's line on voice
clarity over the bed on the floor speaker during day one remain open.

## Reproduce

Run in Bash from the checkout root with JDK 21 and LIB set to the existing
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -Werror -classpath "$cp" -d "$out" proposals/book2/H/P38.24/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.benchmark.AudioBenchmarkTest
```
