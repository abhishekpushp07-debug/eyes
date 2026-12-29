# P35.23 · Deferred return to an ordinary page

Pass ResumeAccess.current itself to MemoryA11y.Return once per foreground visit.
Use one writer, a passive clock and a passive access check. Cancel speech and call
suspendPlay on departure or replacement, even if the next page has identical data.
The saved snapshot can be taken once after the visit closes. Never cache playing
as an authorization to open a route.

When Continue succeeds, queue the destination with F48 PhoneReturn.opened. Its
visibleRoute must read the committed route and return null when this return's
playing is null. Recheck after each navigation update. If a paused deadline is
waiting, take a fresh hold synchronously and require its own warning and press
as in DEADLINE.md before mounting chat rows or starting its timer.

## Reproduce

Run Bash here with JDK 21. Use absolute paths for a writable scratch directory RUN,
the existing Kotlin 2.5.0 compiler and runtime, coroutines, Kotlin test, JUnit 4.13.2
and Hamcrest jars in LIB, and a BASE with these trees at their repository paths.

- Technical 5318a2bce38e7d2a08aaed51390d89613e977155
- A 5886de4d48c71a9c85e97d02e3d1a1e9ab6533b0
- C 5bdfed2b8319d85b2011659953f904018fabaa4c
- F 546a62baf056bfe8253c5b2aa7a37e7650259529

```bash
set -euo pipefail
out=$(mktemp -d "${RUN:?}/deadline.XXXXXX")
a="${BASE:?}/proposals/book2/A"
f="$BASE/proposals/book2/F"
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
# F48 P29.24's selective extraction. Strip only the Compose marker from the visibility rule.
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
    src/main "$a"/P35.23/timed/src/main
sed '/^import androidx\./d' "$BASE/ui/phone/src/main/kotlin/studio/ui/phone/shell/ResumeAccess.kt" > "$out/ResumeAccess.kt"
cp="$out/phone:$out/fixtures:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/fixtures" -d "$out/tests" \
    src/test deadline/src/test "$a"/P35.23/{deadline/check,deadline/src/test,timed/src/test} \
    "$out/ResumeAccess.kt" "$a"/P35.{05,15}/src/test "$f"/P29.{11,24}/src/test \
    "$f"/P29.12/src/test/kotlin/studio/apps/chat/DeadlineStripTest.kt
run=(java -cp "$out/tests:$cp" org.junit.runner.JUnitCore)
echo DeferredReturnTest
"${run[@]}" studio.ui.phone.DeferredReturnTest
echo MemoryA11yTest AccessibleTimedReturnTest DeadlineReturnTest EpisodeOpeningTest MidEpisodeReturnTest
"${run[@]}" studio.ui.phone.{MemoryA11yTest,AccessibleTimedReturnTest,DeadlineReturnTest,EpisodeOpeningTest,MidEpisodeReturnTest}
echo DeadlineTest DeadlineStripTest MessengersA11yTest MessengersA11yBindingTest
"${run[@]}" studio.engine.DeadlineTest studio.apps.chat.{DeadlineStripTest,MessengersA11yTest,MessengersA11yBindingTest}
```

With A39, cycle the lifecycle after taking speech, after receiving Continue and
after a successful press in separate ordinary visits. The original completion,
press and playing access all survive. The new tests also exercise deferred unlock
before and after replacement on F48 and a forgotten owner.

The isolated JVM check uses reduced VM, option and receipt declarations, the
visibility rule without its Compose marker, the actual ResumeAccess body with
test delegates, and an in-memory chat host. Route visibility and speech completion
are synthetic. The test stops at the warning hold. Android, mini, real speech,
durable restoration and P35.05, P35.13 and P15.19 evidence remain open.
