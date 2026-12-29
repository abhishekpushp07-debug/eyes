# Held key light

Pass the resolved rig's key yaw and elevation, held flag and localized control
label to LightHandle.create. Fixed mode has no control. If a held rig cannot
produce a valid control, keep the 2D still. The Book 1 parser permits elevations
outside 5–80°, which the P37.02 held pose cannot represent.

Draw at x and y in ring radii from the centre. On pointer down, pass the handle
hit to press. Leave an unclaimed gesture to orbit. Feed normalized offsets to
drag and call release on up or cancel. Clockwise from twelve wraps at 360°.
The centre keeps the last azimuth. Expose LightStep actions for 15° turns,
5° height changes and reset. On dirty, update the shadow-casting key angles
together and request one frame. Keep the rig's other fields. Use key.pose
to merge the light into the live view without changing the camera or state.

Five synthetic JVM tests only. Android input, accessibility, rendering, shadows,
actual rig wiring and still fallback remain open. Preserve CAST-01, level zero
and chapter holds. The art pipeline document was unavailable.

Run from the checkout root with Bash, JDK 21 and LIB pointing to existing
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest core 1.3.
Omit the standalone ViewPose when compiling with P37.02.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/P37.06/src" "$p/P37.13/src/main/kotlin/studio/render/scene3d/api/ViewPose.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.scene3d.HeldLightTest
```
