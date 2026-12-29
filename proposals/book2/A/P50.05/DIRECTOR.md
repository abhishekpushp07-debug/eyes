# P50.05 · A player's turn in a recording

The six seeded recording trials from A28 now run twice, once before a tap and once during speech.
A fold hides the player. A call suspends audio focus. The serialized host retires the old press,
excludes the 90-second absence from active time and keeps its one media grant. A pending tap
leaves the cursor at zero. A speaking line resumes at its authored mark plus the elapsed speech.

The P27.06 queue drives both P27.05 and P27.19. Each director reveal must agree with the playback
caption before the selector can append it. The first line starts at active time 250 ms from mark
700 ms. Its row and one anonymous marker arrive at 1050 ms. The next speaker begins at 1550 ms
from mark 1500 ms after silence and the answer pause. Compare the rows, ordered effects, voice
starts, cursor and active time with explicit expectations and a fresh uninterrupted run.

## Reproduce

Run in proposals/book2/A/P50.05 at e9845b6e5d3f71db7a5c5640d5a9c25ff2dbcf51 with this addition.
Use Bash and JDK 21. Set D to proposals/book2/D at 38e86f528f60eac8288bcd2731f5b181f7b69d18.
Set LIB to the existing Kotlin 2.5.0 compiler and test jars, JUnit 4.13.2, Hamcrest 1.3 and
coroutines 1.11.0. Compile as one test module for internal visibility. Use D's P27.02 ID and
serialization signatures, P27.04 pacing profile fixture and P27.06 pace double.

```bash
set -eu
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 -cp "$cp" -d "$out" \
  "$D"/P27.02/{fixtures,script} "$D"/P27.04/{fixtures,script} "$D"/P27.05/engine "$D"/P27.06/{fixtures,engine} \
  "$D"/P27.1{6,9}/apps src/test/kotlin/studio/app/InterruptionMatrix.kt recording/src director/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.DirectorInterruptionTest
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.RecordingInterruptionTest \
  studio.script.model.{RecordingsTest,SpeechProfileTest} studio.engine.{RecorderSelectorTest,SpeechRevealTest} \
  studio.apps.recorder.{RecordingViewTest,RecordingPlaybackTest,QueuedHurryTest}
```

Synthetic JVM evidence only. The host controls the input window, active clock and fake voice.
The digest covers ordered effects. Real scheduling, persistence, audio, app module wiring,
engine route hashes, the full interruption matrix, clip and film remain open. P27.07 still
needs the performed marker and fallback. Preserve P50.02, P25.05, P13.16, P14.24, P48.21,
CAST-01, LOG_ROW, level-zero 2D fallback, independent review, owner and chapter holds.
