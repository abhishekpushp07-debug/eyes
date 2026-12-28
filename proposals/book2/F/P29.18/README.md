# Background arrival cues

P29.18 is an isolated JVM draft for the simulated phone. Give one retained instance a unique increasing order per live arrival, stable on retry, and elapsed milliseconds. Use the existing background notice cell after ringer policy. Keep focused ticks, calls and the single combined return cue on their existing paths.

A fresh thread can use the stranger cue once. Other arrivals prefer contact, then app, then the studio cue. Messages reuse the registered `ui.receive.other` and `pair` tokens. External notices keep the app notice cell. Claims consume the order before delivery. Lost acknowledgements can lose a cue. A rolling second limits sound requests across apps and leaves vibration available.

The draft checks supplied references against a merged cue catalog. Extending the sounds file reader and compiler for app and birth mappings, wiring actual notice and profile delivery, process recovery and device playback remain open.

## Reproduce

Run in Bash from the repository root with JDK 21 and LIB set to the existing Kotlin 2.5.0 compiler and test jar directory.

```bash
set -eu
src=proposals/book2/F/P29.18/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$LIB/kotlin-test-2.5.0.jar:$LIB/kotlin-test-junit-2.5.0.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.AppTonesTest
```
