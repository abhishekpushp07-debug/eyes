# P35.23 · Resume a paused chat deadline

On the serial UI writer, retain one AccessibleTimedReturn.deadline per paused visit.
Use restored=true in the F binding. Return pausedMs only for the exact selected receipt,
revision, paused owner and saved wait. Recheck on the final press. Supply the binding's
synchronous holdForReturn. Keep ordinary timed spans, scenes and ringing on their own paths.

Follow ACCESSIBLE.md for speech and exact buttons. A completed warning enables Continue.
The final press exchanges the original hold for a temporary one without yielding. Restart
only the original timer, with all blockers and its current monotonic sample. Return its
active run. A null result or throw must leave it paused. If a newer hold wins, pause only
that captured run at the same sample. On refusal, discard the closed visit. Begin again
from the verified receipt. Rebuild fresh publications only after success. Cancel before
departure and discard queued speech and gestures. The binding keeps its hold until replaced.

Synthetic JVM checks use F46's real timer and publication with its in-memory test host.
Phone compiles alone. The join uses reduced VM, projection and receipt declarations and
the phone visibility rule without its Compose marker. Keep P35.05, P35.13 and P15.19 open.
No proof of mini, actual speech, Android, durability, device or campaign behavior.

## Reproduce

Run Bash in this pocket. Use absolute BASE for the following source roots, writable RUN,
and LIB containing the cached Kotlin 2.5.0 compiler and test jars, JUnit 4.13.2 and
Hamcrest 1.3. Use JDK 21. The staged timed source replaces the earlier version.

- Technical sources at 5318a2bce38e7d2a08aaed51390d89613e977155
- proposals/book2/A at c43bcc6a5e449b808751de171f94c22f29d2cd44
- proposals/book2/C at f630458da659549779ddad348b53ee4c04ae1017
- proposals/book2/F at a3b4d1ce9ec84cd8efe810afe88dff8bdcd0d152

```bash
set -euo pipefail
out=$(mktemp -d "${RUN:?}/deadline.XXXXXX")
a="${BASE:?}/proposals/book2/A"
f="$BASE/proposals/book2/F"
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
# F46 P29.24's selective extraction. Strip only the Compose marker from the visibility rule.
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    "$BASE/engine/src/main/kotlin/studio/engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
sed -n -e '/^package /p' -e '/^internal enum class Receipt {/,/^    ;$/p' \
    "$BASE/apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadRow.kt" > "$out/Receipt.kt"
echo '}' >> "$out/Receipt.kt"
sed -n -e '/^package /p' -e '/^public data class OptionView(/,/^)/p' \
    "$BASE/engine/src/main/kotlin/studio/engine/query/InteractionView.kt" > "$out/OptionView.kt"
sed '/^import androidx.compose.runtime.Immutable$/d; /^@Immutable$/d' \
    "$BASE/ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionBar.kt" > "$out/QuestionBar.kt"
"${kc[@]}" -cp "$cp" -d "$out/fixtures" "$out"/*.kt \
    "$BASE"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$BASE"/proposals/book2/C/P33.04/RealtimeRun.kt "$a"/P35.06/src/main \
    "$f"/P29.{07,11,12,24}/src/main "$f"/P29.24/check
"${kc[@]}" -cp "$cp" -d "$out/phone" "$a"/P35.05/src/main "$a"/P35.15/{src,resume/src}/main \
    "$a"/P35.23/src/main timed/src/main
cp="$out/phone:$out/fixtures:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/fixtures" -d "$out/tests" \
    "$a"/P35.05/src/test "$a"/P35.15/src/test "$a"/P35.23/{src,timed/src}/test deadline/src/test \
    "$f"/P29.{11,24}/src/test "$f"/P29.12/src/test/kotlin/studio/apps/chat/DeadlineStripTest.kt
run=(java -cp "$out/tests:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.ui.phone.DeadlineReturnTest
"${run[@]}" studio.ui.phone.{AccessibleTimedReturnTest,MemoryA11yTest,EpisodeOpeningTest,MidEpisodeReturnTest}
"${run[@]}" studio.engine.DeadlineTest studio.apps.chat.{DeadlineStripTest,MessengersA11yTest,MessengersA11yBindingTest}
```
