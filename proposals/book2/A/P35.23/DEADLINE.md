# P35.23 · Resume one paused chat deadline

On the serialized phone writer, capture ResumeAccess.current once per visit. Supply that
function as resumed. A new read of current inside the callback would accept a different
foreground visit. Keep one captured timer, one restored chat binding and the exact receipt
including revision. Return remainingMs only while that receipt and wait still match.
Read run directly from that timer. These reads must be passive.

Use ACCESSIBLE.md for speech completion and Continue. Cancel and clear speech on departure.
Even a missed cancellation cannot revive the old completion or press after a pause and resume.
Use this path only for a visible destination. Queued navigation still needs F47’s PhoneReturn.
A later hold always wins. Use the separate span, scene and ringing paths for those cases.

The final press exchanges the hold synchronously. Restart only the original timer with all
blockers at the current monotonic sample. Return the exact run before calling any observers.
A refused or throwing start must leave that timer paused. In confirm, anchor the projection,
notify the host and return whether it accepted. Keep rows hidden during that call. A rejected
or throwing confirmation, changed receipt, retired foreground visit or lost hold closes this
return. Pause only the captured timer at the same sample and only if it still owns that run.
A different run stays untouched even if the timestamp, receipt and remaining time match.
On success mount fresh rows. On failure start a new visit from the authoritative paused state.

## Reproduce

Use JDK 21. BASE combines these inputs at their repository paths.

- Technical tree 5318a2bce38e7d2a08aaed51390d89613e977155
- A aff5294580ebe41201d51452aa545840fe47c094
- C fef4b640684c8f1c3e18ba6d5cb7b2a4f9c0494a
- F eb80fa0060bdd5b5712b494e54f0b2d302e3a1de

Run from this P35.23 directory using absolute paths. Set RUN to an existing scratch
directory and LIB to the cached Kotlin 2.5.0 compiler and runtime, coroutines, Kotlin
test, JUnit 4.13.2 and Hamcrest jars. The first group contains the eight existing and
seven additional checks. The next two groups cover phone and chat regressions.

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
sed '/^import androidx\./d' "$BASE/ui/phone/src/main/kotlin/studio/ui/phone/shell/ResumeAccess.kt" > "$out/ResumeAccess.kt"
cp="$out/phone:$out/fixtures:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/fixtures" -d "$out/tests" \
    "$a"/P35.05/src/test "$a"/P35.15/src/test "$a"/P35.23/{src,timed/src}/test \
    deadline/src/test deadline/check "$out/ResumeAccess.kt" \
    "$f"/P29.{11,24}/src/test "$f"/P29.12/src/test/kotlin/studio/apps/chat/DeadlineStripTest.kt
run=(java -cp "$out/tests:$cp" org.junit.runner.JUnitCore)
echo DeadlineReturnTest
"${run[@]}" studio.ui.phone.DeadlineReturnTest
echo AccessibleTimedReturnTest MemoryA11yTest EpisodeOpeningTest MidEpisodeReturnTest
"${run[@]}" studio.ui.phone.{AccessibleTimedReturnTest,MemoryA11yTest,EpisodeOpeningTest,MidEpisodeReturnTest}
echo DeadlineTest DeadlineStripTest MessengersA11yTest MessengersA11yBindingTest
"${run[@]}" studio.engine.DeadlineTest studio.apps.chat.{DeadlineStripTest,MessengersA11yTest,MessengersA11yBindingTest}
```

The control for the old draft starts a timer, pauses and restarts at the identical
sample inside the restart callback. Returning the original run permits stale play.
Taking a new hold and returning the then-current run instead pauses the replacement.
The new tests use the captured transition before the callback and check both paths.

The JVM check uses the actual ResumeAccess body with synthetic state delegates and
lifecycle callbacks. The timer, binding and slot run with F’s in-memory host, reduced
VM, receipt and option declarations, and the visibility rule without its Compose marker.
RecapSurface still supplies a plain resume callback. This does not connect real screen
reader completion or prove mini, Android, durability, device or campaign behavior.
P35.05, P35.13 and P15.19 remain open.
