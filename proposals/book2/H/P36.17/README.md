# Image requests bounded by slot and budget

P36.17 is a JVM draft. Feed physical slot sizes and item distances to SizedDecode. Distance zero pins visible images. The synchronous decoder must reserve extra bytes before allocation, release partial work on failure and retry a pending duplicate after its first request completes. The viewer requests a single visible region at source resolution above 2× zoom.

Nine checks use synthetic 2048-pixel sources, a twelve-picture scroll and competing reservations. With a 122,880-byte allowance, checks include exact fit and overruns of 1, 2,304 and 6,400 declared bytes. The old estimate in the negative control misses the largest overrun.

The accounting covers retained entries and reservations. Host-held references, actual bitmap sizes and decoder allocations still require Android integration and measurement.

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
