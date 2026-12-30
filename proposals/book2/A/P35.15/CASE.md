# P35.15 · Restore a retained case

Use one UI writer. At the first pause keep the original CaseBoard revision and a one-to-one
map from the saved question ids to the same occurrence's stable file and pin keys. Keep the
two namespaces distinct with the P34.10 `file:` and `pin:` prefixes. P34.05 closes the gap
when removing a middle card. Case slots are dense, in display order. Other forms retain
their existing treatment of empty positions. Gathered ids are
the separately confirmed selection, in its original order. Never renumber from a new tray.

Use CaseReturn.capture for an untimed case. A player may open a tray card before placing it.
Preserve a present question with two confirmed empty lists. Its tray remains usable and
the answer stays disabled. A missing question, an unknown reading or a saved empty row
with gathered ids cannot establish that state. Never substitute empty lists for missing data.

The passive selected callback must return
the current board.revision only for the exact selected player, episode and attempt, with
board.editable true and no pending external child or submission. Return null otherwise.
Retire before replacing the owner, leaving the foreground or dismissing the view. Cancel
any prior hold, retire the old Finder and discard old gestures.

Display recap. On its dismissal call resume with a passive snapshot of the selected writer's
confirmed gathered keys and the actual board.slots. Only mount play on success. Every
attempt consumes that dismissal. On refusal, keep the case hidden and rebuild from the
writer. A pending edit needs its exact terminal result and acknowledgement first. A new
press is required. The result authorizes the current display only. Check the live board,
revision and host again on every new action and keep the usual final-answer hold.

## Reproduce

Use Bash, JDK 21 and existing Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and
Hamcrest Core 1.3 in LIB. Set BASE to a scratch tree with A 81267d1da708b9aa440c80760fdf2b15dbc2f0d6
plus this draft and G 311a478b368d5eb5e4b1fdcf03f326f88e3f6855. Set RUN to a writable
scratch directory. Use absolute paths.

```bash
set -euo pipefail
o=$(mktemp -d "$RUN/case.XXXXXXXX")
a="$BASE/proposals/book2/A/P35.15"
g="$BASE/proposals/book2/G"
jvm=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1
     -XX:-UsePerfData -Djava.io.tmpdir="$o")
kc=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
board=("$g"/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt
       "$g"/P34.05/src/main "$g"/P32.11/src/main)
phone=("$a"/{src,case/src}/main)
tests=("$a"/{src,case/src}/test "$g"/P34.05/src/test/kotlin/studio/surfaces/CaseBoardTest.kt
       "$g"/P32.11/src/test/kotlin/studio/surfaces/FinalAnswerTest.kt)
sha256sum "$a/CASE.md"
find "${board[@]}" "${phone[@]}" "${tests[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum
"${kc[@]}" -classpath "$cp" -d "$o/board.jar" "${board[@]}"
"${kc[@]}" -classpath "$cp" -d "$o/phone.jar" "${phone[@]}"
cp="$o/board.jar:$o/phone.jar:$cp"
"${kc[@]}" -classpath "$cp" -Xfriend-paths="$o/board.jar,$o/phone.jar" -d "$o/tests.jar" "${tests[@]}"
run=("${jvm[@]}" -cp "$o/tests.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.ui.phone.{EmptyCaseReturnTest,CaseReturnTest}
"${run[@]}" studio.ui.phone.MidEpisodeReturnTest studio.surfaces.{CaseBoardTest,FinalAnswerTest}
```

For the prior control, keep the new tests and use only the original CaseReturn.kt from the
pinned A revision. Run EmptyCaseReturnTest alone. Capture refuses the opened, editable board
before any card is placed. With the change, six case tests and 26 neighbors should pass.
The original recap still expires when the last card returns and the empty row looks identical.

Only the synthetic JVM tests are friends of both modules. Production modules compile separately.
The host still owns trusted identity, confirmed receipts, actual selection and storage. No cold
restore, clock integration, Android, device, full P35.05 or P15.24 wiring, or gate evidence.
Keep P33.04, CAST-01, LOG_ROW, level-zero 2D and all independent and owner holds.
