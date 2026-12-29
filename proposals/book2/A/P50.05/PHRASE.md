# P50.05 · A mark before confirmation

Eight existing MARKED_PHRASE trials compare a fresh uninterrupted selection with a fold or
incoming call. Both keep the UI writer, selection, attempt and exact source. A fold binds
the new semantic page before disposing the old one. A call dismisses the page and checks the
mark in the gap. Delayed edit and answer callbacks must fail. Check the original range and
punctuated source slice before accepting a fresh press. The repeated text deliberately makes
the words alone insufficient to restore the correct occurrence.

Episode 2 confirms the mark unchanged on a register row. Episode 3 extends a reverse drag on
a line. Episode 4 finishes a pending first tap in a message. Episode 6 moves the end of a
forward semantic selection past its anchor. Compare the exact dispatched words, item and
attempt, require one child, settle it once and verify that the retired attempt cannot reopen.

## Reproduce

Run Bash at proposals/book2/A/P50.05 on dd1869b9a968d574756bc76b0d084b150cb5fc9e plus this addition.
Set G to proposals/book2/G at 311a478b368d5eb5e4b1fdcf03f326f88e3f6855. Set BASE to the technical
reference 5318a2bce38e7d2a08aaed51390d89613e977155 and CORE to kotlinx-serialization-core-jvm
1.10.0. Use JDK 21 and set LIB to the existing Kotlin 2.5.0 compiler and runtime jars, JUnit
4.13.2 and Hamcrest Core 1.3. Use absolute paths. Test-only friend access exposes the internal
phone selection to the surfaces fixture and both fixtures to the app test.

```bash
set -euo pipefail
out=$(mktemp -d)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$CORE"
j=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx320m -Djava.io.tmpdir="$out")
kc=("${j[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
model="$BASE/script/model/src/main/kotlin/studio/script/model"
"${kc[@]}" -cp "$cp" -d "$out/model" \
    "$BASE"/kernel/src/main/kotlin/studio/kernel/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
    "$G"/P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt
cp="$out/model:$cp"
"${kc[@]}" -cp "$cp" -d "$out/phone" "$G"/P26.07/{src,host/src}/{main,test}
cp="$out/phone:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone" -d "$out/surfaces" \
    "$G"/P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt "$G"/P26.23/host/src/{main,test}
cp="$out/surfaces:$cp"
"${j[@]}" -cp "$cp" org.junit.runner.JUnitCore studio.ui.phone.Word{PickerState,Confirmation}Test studio.surfaces.WordReadingTest
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/surfaces" -d "$out/app" \
    src/test/kotlin/studio/app/InterruptionMatrix.kt phrase/src/test
"${j[@]}" -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.MarkedPhraseInterruptionTest
```

The host interruption, authority and terminal result are synthetic. No cold restore,
replacement of the authority, engine persistence, process kill, network drop, Android,
device, TalkBack, arrivals, route hash, mini or full matrix proof. No new seed points.
Keep P50.02, P25.05, P13.16, P14.24, P48.21, CAST-01, LOG_ROW, level-zero 2D fallback,
independent reviews and chapter and owner holds.
