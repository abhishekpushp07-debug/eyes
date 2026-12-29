# Kept views and still fallback

P37.13 is an isolated JVM draft. KeptViews stores up to six views per pin, checks numeric state codes against a catalog revision and restores a view only after validating the entire record. Six views occupy 168 bytes. A seventh returns the supplied localized line. Stills mode matches the same object state and ranks viewing angle, zoom, light and stable ID. A missing match opens nothing.

## Strip thumbnails

Supply a pixel payload budget per collection in bytes. The default of zero
keeps the strip on stills. On a serialized host call `drawThumbnail` for each
visible slot. Pass null for the snapshot callback in stills mode. Otherwise
the callback must render the requested pose offscreen without changing the
visible viewer, returning an owned array of exactly one Int per pixel. The
draw callback borrows that array read-only for the call. A busy renderer,
insufficient space, a failed snapshot or a wrong-sized result uses the nearest
same-state still. Cancellation propagates. A false result draws nothing.

The cache distinguishes pin, full pose and dimensions. Before starting a
capture it evicts least recently used entries until the new array will fit.
Only one capture may run at a time. Two 2×2 images fit exactly in 32 bytes.
An allowance of 15 bytes prevents even one such capture. `thumbnailBytes`
counts retained pixels. The host must separately budget allocation overhead,
render buffers, still decoding and GPU use. It must enforce the requested
array size at allocation time.

Removal and successful load invalidate that pin. Call `trimThumbnails()`
before closing the strip, replacing its assets or changing rendering mode.
A pending snapshot keeps its reservation until completion, and its stale
result cannot draw or enter the cache. No pixels are saved.

Eighteen synthetic JVM tests use a fake opener and in-memory snapshots.
The small ViewPose declaration stands in for the shared viewer API. Remove
that file when compiling with the real API. Stable catalog wiring, real
snapshots, gesture handling, animation and the three-view screenshot remain open.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/H/P37.13/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.KeptViewsTest
```
