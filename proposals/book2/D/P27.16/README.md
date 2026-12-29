# P27.16 · A finished recording

JVM proposal for 5318a2b. P27.11, P27.10, P21.06, P25.25, P26.01 and Book 1 GO remain prerequisites. SHOT and integration are open.

A single cursor supports both the silent player and the optional P27.19 player. A marker has no target. The host supplies resolved rows with exact message identities, a fresh Question instance per opening and a synchronous submission callback. The view attaches once to a compatible transport. A transport that reports closure also invalidates queued menus. Close the view on disposal. The serial host owns any search and evidence writes. These checks exercise requests only.

Run from the archive root with a JDK and the existing nine Kotlin and JUnit jars in LIB. The fixtures directory contains standalone test doubles for recording rows and kernel IDs. Omit both in a real module.

```bash
set -eu
src=proposals/book2/D/P27.16
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx512m -XX:TieredStopAtLevel=1 -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" "$src/apps" "$src/fixtures"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.recorder.RecordingViewTest
```
