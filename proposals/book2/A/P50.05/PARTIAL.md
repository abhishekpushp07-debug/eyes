# P50.05 · A paper for a half-built case

Use the eight existing PARTIAL_CASE fold and incoming call trials (seed 5005). Each runs
a fresh uninterrupted control and a cut. Place two exhibits, reverse them, and Find a
paper with the same id as the first pin. Episodes 2 and 5 accept it. Episodes 3 and 6
refuse it. In 5 and 6 the result reaches the journal before interruption.

A fold replaces both readers. A call retires them, closes the private picker journal
and opens it again. The ordered case lives through both. Test that a parent callback,
old reader or stale child cannot finish the edit. A recorded outcome leaves Find
blocked without provider reads until the exact child is reconciled. Pass the resulting
key to CaseBoard once, or cancel on refusal. Check unchanged tray, exact order and one
closed sequence at the 400 ms hold threshold.

## Reproduce

Use Bash at proposals/book2/A/P50.05 on b24252d9a90a93f8392a4b1e59ec37f0d2cc04ed with this addition.
Set G to proposals/book2/G at 84b0f49e9ace26691d310f9d17b2c44a153a9883. Use JDK 21 and set
LIB to the existing Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Keep the hosted G sources together as in P34.10. Friend access lets the app test reuse
the synthetic stackBoard fixture. No application dependency changes.

```bash
set -eu
out=$(mktemp -d)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
j=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -Djava.io.tmpdir="$out")
kc=("${j[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${kc[@]}" -cp "$cp" -d "$out/g" "$G"/P{26.08,31.17,32.11,34.05,34.10}/src/main "$G"/P34.10/host/src/main
cp="$out/g:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/g" -d "$out/gt" \
  "$G"/P26.08/src/test "$G"/P34.05/src/test/kotlin/studio/surfaces/CaseBoardTest.kt \
  "$G"/P32.11/src/test/kotlin/studio/surfaces/FinalAnswerTest.kt \
  "$G"/P34.10/src/test/kotlin/studio/apps/evidence/StackPinTest.kt "$G"/P34.10/host/src/test
cp="$out/gt:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/g,$out/gt" -d "$out/app" \
  src/test/kotlin/studio/app/InterruptionMatrix.kt partial/src/test
"${j[@]}" -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.PartialCaseInterruptionTest
"${j[@]}" -cp "$cp" org.junit.runner.JUnitCore studio.surfaces.{GatherBoard,PickerJournal,CaseBoard,FinalAnswer,StackBoard}Test \
  studio.apps.evidence.StackPinTest
```

This is a JVM test of proposal code. The bridge from acknowledged selection to case,
external receipt, keys and lifecycle are synthetic. No production tray wiring, durable
case or answer, process kill, Android interruption, arrival stream, route hash, complete
matrix or mini proof. Preserve P50.02, P25.05, P13.16, P14.24, P48.21, CAST-01, LOG_ROW,
level-zero 2D fallback, independent reviews, chapter and owner holds.
