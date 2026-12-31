# Changing the moment

Use one StateSwitch per open question. Supply validated bound states in order,
resolved labels and pickable stills. Use the same object ID for every layer.
Key segments and selections by state ID. Distinct IDs may share a nonblank
label. Preserve the exact supplied text and order. P37.23 requires distinct
accessible labels. Keep the existing accessible detail fallback until
the host can distinguish these choices with approved wording.
A missing initial state defaults to the first. A null frame leaves the existing
2D detail in charge. A stills-only open never needs a viewer.

Bind the segments below the object to choices. Start select once both layers
are ready. Cancel old ticks before the next selection or scrub. Feed frame
elapsed milliseconds from that selection. Clip incoming pixels left of the
normalized divider. Scrub with finger position and release with commit or
cancel. Reduced motion cuts on selection or committed release. Announce
shown only once confirmed. Call updatePose after a settled view changes.

On loss call useStills, retire the viewer and redraw. Each side independently
matches its state by viewing direction, zoom, light and ID. Dispatch queued
taps against the latest displayed frame. Supply its normalized x and resolve
the visible layer through the existing pick or region lookup. Only the object
and hotspot reach submit. Close on exit.

Eight synthetic JVM tests cover frame data including the four shot states.
Actual controls, renderer integration, question replay and StateSwitchShots
goldens remain open. Preserve CAST-01, level zero, 2D fallback and all holds.

Run at checkout root with JDK 21 and LIB pointing to the existing Kotlin
2.5.0 compiler, runtime and JUnit jars. Omit the P37.13 stand-in when using
the shared ViewPose API.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/P37.05/src" "$p/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.StateSwitchTest
```
