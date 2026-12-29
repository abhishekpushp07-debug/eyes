# P50.05 · Replace a recorder visit during a take

Run the six existing fold and incoming-call trials at the spoken offer, mid-line and at a
nudged stop. Keep the writer, selected take, choice, stop and media grant outside both local
display copies. Neither copy can authorize a visit. Reopen once with the selected take and
fresh plugin and live frames. Reject retired gestures, repeat choices, repeat stops and
duplicate anonymous markers even when the original display is presented again.

The same active time drives P27.06 and P27.12. At 250 ms choose the second row. In 800 ms
the list and live clock move from zero to 2000 while P27.19 plays from 2000 to 2800.
The anonymous marker ties the first row. After a 500 ms pause, a 400 ms reply ends at
active time 1950, displayed offset 2800 and playback position 3200. Check the boundaries,
one banner, exact rows, one pulse and a single silent release against a fresh control.

## Reproduce

Run Bash in proposals/book2/A/P50.05 at 92eacb2ce5a07264bd36857546ad8eab456760d8 with this addition.
Set D to proposals/book2/D at 4d5b19095f1340ad2d76bffcf82dc9b3b8f9ab60. Use JDK 21 and set LIB
to the existing Kotlin 2.5.0 compiler and test jars, coroutines 1.11.0, JUnit 4.13.2 and
Hamcrest 1.3. Build separate engine, recorder and test outputs. Internal access is test only.

```bash
set -eu
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${kc[@]}" -cp "$cp" -d "$out/engine" "$D"/P27.02/{fixtures,script} "$D"/P27.04/{fixtures,script} \
  "$D"/P27.05/engine "$D"/P27.06/{fixtures,engine} "$D"/P27.1{0,4}/ui/phone/src/main
cp="$out/engine:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/engine" -d "$out/recorder" "$D"/P27.1{1,2,3,5,6,9}/apps
cp="$out/recorder:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/engine,$out/recorder" -d "$out/app" \
  src/test/kotlin/studio/app/InterruptionMatrix.kt recording/src director/src visit/src
java -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.VisitInterruptionTest
java -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.{RecordingInterruptionTest,DirectorInterruptionTest} \
  studio.script.model.{RecordingsTest,SpeechProfileTest} studio.engine.{RecorderSelectorTest,SpeechRevealTest} \
  studio.apps.recorder.{RecorderPluginTest,LiveRecordingTest,SpokenChoiceTest,ArrivalsWhileLiveTest} \
  studio.apps.recorder.{RecordingViewTest,RecordingPlaybackTest,QueuedHurryTest}
```

Synthetic JVM checks. IDs, pacing math, focus, voice and performed hand are fixtures. The
writer survives. No process recovery, durable authorization, device output, Android wiring,
full matrix, mini or engine route hash evidence. Preserve P50.02, P25.05, P13.16, P14.24,
P48.21, CAST-01, LOG_ROW, level-zero 2D fallback, independent reviews, chapter and owner holds.
