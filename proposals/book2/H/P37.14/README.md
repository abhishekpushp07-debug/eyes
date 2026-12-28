# Two objects under one light

P37.14 is an isolated JVM draft. Feed the same longest-side span in pixels to frames and pick. The first frame is upper. Use the declared spans to draw at one scale and hit-test the supplied frame before a Mid swap. Stills are ranked by angular distance in the requested state, then stable ID.

Nine synthetic tests cover linked pitch limits, separate cameras, shared light and scale, all tiers, lower-object selection, missing stills, yaw wrap and memory admission. The provisional ceiling is strictly below 110 MiB including a caller-provided shared baseline. At 100 MiB combined live estimates, a baseline one byte below 10 MiB fits both. Equality and one extra byte give priority to the touched side. Unknown estimates disable that live view.

Book 1 compare binding, actual viewer lifecycle and memory measurements, and the linked and Mid screenshots remain open. P37.13 supplies the temporary P37.02 ViewPose declaration. Omit that fixture with the shared API.

## Reproduce

Run from the repository root with JDK 21 and LIB pointing to the Kotlin 2.5.0 embeddable compiler, its runtime and the test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
src=proposals/book2/H/P37.14/src
pose=proposals/book2/H/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" "$src" "$pose"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ObjectPairTest
```
