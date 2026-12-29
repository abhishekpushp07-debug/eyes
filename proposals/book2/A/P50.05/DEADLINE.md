# P50.05 · Bound ring deadlines across focus loss

Seed 5005 selects four incoming interruptions during ringing. For each, rotate the original
option order across 6, 9 and 18 second bindings. The last is the default. Supply the P28.09
duration and indices to the P28.21 writer. Interrupt an open reply after the episode number
in seconds, capped at 5999 ms on the shortest offer. Keep one writer, grant, authorized audio
occurrence and spent state outside both display copies. Ignore 90 seconds of stale callbacks.

A fresh reply and a decline each win one active millisecond before expiry. At the deadline a
confirmation must yield Timeout and select the original ringout index. Keep the selector
ringing through duplicate attempts. Check one input, no second audio release, one staged row
and no repeat banner when both projections present the same arrival.

## Reproduce

Run Bash in proposals/book2/A/P50.05 at ac1af84679b1751d9525a78dbb7bd26fb1e4b3b3 with this addition.
Set D to proposals/book2/D at 3286cd8c141ed6bcbe2446968268a3bbc9f4db1c. Use JDK 21 and set LIB to the
existing Kotlin 2.5.0 compiler and test jars, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3.
The isolated test module reads internal compiler, calls and phone types via friend paths.

```bash
set -eu
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${kc[@]}" -cp "$cp" -d "$out/compiler" "$D"/P27.04/script/model/src/main "$D"/P28.0{3,9}/script/compiler/src
"${kc[@]}" -cp "$cp" -d "$out/engine" "$D"/P28.0{4,5}/engine/src
"${kc[@]}" -cp "$cp" -d "$out/media" "$D"/P28.12/media/src
cp="$out/engine:$cp"
"${kc[@]}" -cp "$cp" -d "$out/calls" "$D"/P28.{06,07,21}/apps/calls/src
"${kc[@]}" -cp "$cp" -d "$out/phone" "$D"/P28.{11,17}/ui/phone/src
cp="$out/compiler:$out/calls:$out/phone:$out/media:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/compiler,$out/calls,$out/phone" -d "$out/app" \
  src/test/kotlin/studio/app/InterruptionMatrix.kt interruption/src deadline/src "$D"/P28.09/IncomingOfferTest.kt
java -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.DeadlineInterruptionTest
java -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.RingingInterruptionTest \
  studio.script.compiler.{CallResolverTest,CallChoiceBindingTest} studio.apps.calls.screen.IncomingOfferTest \
  studio.engine.{CallSelectorTest,CallTimingTest} studio.media.CallAudioTest \
  studio.apps.calls.{IncomingCallTest,ConnectedCallTest,RealInterruptionsTest} \
  studio.ui.phone.{CallLayerTest,MissedCallsTest}
```

Synthetic JVM only. The serial writer survives, active deltas and selector resolutions are injected.
These are variations on four existing points. Real pack lowering, durable authority, process death,
Android focus and media, the full interruption matrix, mini cases and engine route hashes remain open.
Keep P50.02, P25.05, P13.16, P14.24, P48.21, CAST-01, LOG_ROW, level-zero 2D fallback, chapter,
independent review and owner holds.
