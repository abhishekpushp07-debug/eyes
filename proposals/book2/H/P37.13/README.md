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

## Suspended viewer capture

Pass the result of this call as the snapshot callback. The draft accepts
method references matching P37.02 so the fixture needs no renderer dependency.

```kotlin
keptViewSnapshot(visible, offscreen, Viewer3dV2::pose, Viewer3dV2::restore, Viewer3dV2::snapshot)
```

Use an already budgeted, independent viewer for this pin and reserve it
exclusively until the call returns. Pass null if unavailable. The adapter
rejects the visible instance and checks the entire pose before and after the
suspended snapshot. A rejected restore or changed pose uses the matching
still. The host must ensure two distinct wrappers never share a rig and that
the pose cannot change and change back during capture. No viewer is allocated
here. Never move the visible viewer to capture a thumbnail.

If the offscreen snapshot throws `OutOfMemoryError`, an active slot uses the nearest
same-state still. A capture invalidated during suspension draws nothing, including
the fallback. Both paths leave the slot free to retry. Two tests inject allocation
failure before a 2×2 image is returned and verify a later 16-byte capture. Another
checks that an unrelated assertion still propagates. The tests leave the heap intact.
An actual fallback still needs enough memory to select and draw the still.

Twenty-five synthetic JVM tests use method-compatible fakes and in-memory snapshots.
The small ViewPose declaration stands in for the shared viewer API. Remove
that file when compiling with the real API. P37.02 shared fake, stable catalog wiring, real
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
