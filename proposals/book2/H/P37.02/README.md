# JVM contract check

Use the Book 1 checkout at 5318a2bce38e7d2a08aaed51390d89613e977155.
From the repository root set LIB to existing compiler, Kotlin stdlib 2.5.0,
coroutines core JVM 1.11.0, JUnit 4.13.2 and Hamcrest core 1.3 jars.
The two checks-only stand-ins provide Surface and AssetId without Android or kernel.
Exclude checks from module builds. Omit the P37.13 temporary ViewPose when combining drafts.

Run with Bash, Java 21 and binutils. This compiles the original API, camera and
fake alongside the extension, scans class constants for renderer references
and runs the extension tests. The complete original module test, Android
build, ABI gate and production rendering remain separate.

```bash
set -eu
p=proposals/book2/H/P37.02
v1=render/scene3d/src/main/kotlin/studio/render/scene3d
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/{kotlin-stdlib-2.5.0,junit-4.13.2,hamcrest-core-1.3,kotlinx-coroutines-core-jvm-1.11.0}.jar)
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$out" "$v1"/{api/{ModelRef,Viewer3d,Scene3d},camera/OrbitCamera,fake/FakeScene3d}.kt "$p/src" "$p/checks" "$@"
strings "$out"/studio/render/scene3d/api/*.class > "$out/api"
if grep -Ei 'filament|opengl|vulkan' "$out/api"; then exit 1; fi
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.scene3d.Scene3dV2Test
```
