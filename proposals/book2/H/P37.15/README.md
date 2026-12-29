# Size you can feel

P37.15 is an isolated JVM draft. Recompute `projectedSpanPx` when the camera or layout changes. Use the unclipped longest side and eye distance in the same units, vertical field of view in degrees and displayed height in pixels. For stills use their calibrated projection after display scaling. Pass that span and the declared longest side in metres to `scaleBar`. Supply a lexicon formatter that takes metres and returns the complete localized label. Draw one line of the returned width and its label below the view. A null result hides both.

For equal-width paired frames, pass the declared metres and matching projected span of either valid item once. The test checks the other against the same bar with P37.14 on Floor. The P37.13 pose is temporary. Real binding, lexicon, camera and UI wiring and SHOT evidence remain open.

## Reproduce

From the repository root in Bash with JDK 21 and LIB pointing to the Kotlin 2.5.0 compiler, runtime and test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out" \
  proposals/book2/H/P37.{13,14}/src/main proposals/book2/H/P37.15/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ScaleBarTest
```
