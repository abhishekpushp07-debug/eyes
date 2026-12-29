# P36.18 · Depth motion reference

Isolated JVM draft for H1 with H2 review. Call `DepthTuning.prepare` once on the
retained P36.07 map and strength. It keeps one masked byte per texel. Call
`frame` on the original tuning each draw with current tier, governor depth
allowance, hotspot and reduced-motion flags. When disabled, keep the still 2D
image. Preserve P23.16 surface, zoom, gesture, API path and untilted hit testing.

For the shader path multiply both components of the P23.16 pixel shift by
`factor` in place of the raw depth sample. Supply frame UV and cropped map UV
separately. Keep the 1.2% width limit and bound each axis to 4% of its span
before applying the factor. With a 5% margin the smoothstep fade keeps samples
inside the frame even on wide crops. Keep any overscan independent of tilt at
the border. On the whole-image fallback retain the 6 dp cap and scale by
`amplitude` only. This draft does not change the renderer.

Three provisional constants apply to synthetic maps. A full-range adjacent
step cuts amplitude by 75%, frame fade spans 5% on each side, and a local
difference of 64 levels fully masks both sides of a seam before interpolation.
Five JVM cases cover these rules, the four vetoes, malformed input and reuse.
Mini-picture calibration, rest and maximum-tilt SHOT comparison, and real
renderer and governor integration remain open. No assets or title data used.

## Reproduce

From the proposal checkout in Bash with JDK 21 and LIB set to the existing Kotlin and test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
  -jvm-target 17 -classpath "$cp" -d "$out" proposals/book2/H/P36.18/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.fx.DepthTuningTest
```
