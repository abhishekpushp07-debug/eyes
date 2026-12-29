# P50.05 · Interrupt a live recording

Seed 5005 selects episodes 3, 4 and 5. Fold hides the player. Incoming call removes focus.
Each case compares a fresh uninterrupted run and the interrupted run against explicit state and
ordered effects. An external voice clock stops for 90 seconds at 300, 400 or 500 ms. Keep the
authored offset at zero and deliver the anonymous notice once. Reclaiming the grant must fail.
The host invalidates the old press before pause because the same line remains active. A fresh
press chooses to hurry once. Verify retirement and silence before release, then reject reuse.

## Reproduce

From A P50.05 at 05f16c573b69388039a0bdaee5cf996981b47d4d plus this test, use Bash and JDK 21.
D points to proposals/book2/D at 3782025e683d726332f8b1706c13dba84cb71737. LIB points to the
existing Kotlin 2.5.0 compiler and test jars, JUnit 4.13.2, Hamcrest 1.3 and coroutines 1.11.0.
Compile together for internal access with only the P27.02 fixture signatures.

```bash
set -eu
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 -cp "$cp" -d "$out" \
  "$D"/P27.02/{fixtures,script} "$D"/P27.05/engine "$D"/P27.1{6,9}/apps \
  src/test/kotlin/studio/app/InterruptionMatrix.kt recording/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.app.RecordingInterruptionTest
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.model.RecordingsTest studio.engine.RecorderSelectorTest \
  studio.apps.recorder.{RecordingViewTest,RecordingPlaybackTest,QueuedHurryTest}
```

One serial host, a fake voice and a test-owned press lifetime. The digest covers synthetic effects.
Speech timing, spoken story choices, Android callbacks, real audio, persistence, engine route hashes,
the full matrix, clip and film remain open. Keep P50.02, P25.05, P13.16, P14.24, P48.21, independent
review, owner and chapter holds, CAST-01, LOG_ROW and level-zero 2D fallback.
