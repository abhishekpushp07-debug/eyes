# Kept views and still fallback

P37.13 is an isolated JVM draft. KeptViews stores up to six views per pin, checks numeric state codes against a catalog revision and restores a view only after validating the entire record. Six views occupy 168 bytes. A seventh returns the supplied localized line. Stills mode matches the same object state and ranks viewing angle, zoom, light and stable ID. A missing match opens nothing.

Twelve tests exercise persistence, invalid input, view removal and restoration through a fake opener. The small ViewPose declaration stands in for the shared viewer API. Remove that file when compiling with the real API. Stable catalog wiring, gesture handling, animation, image caching and the three-view screenshot remain open.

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
