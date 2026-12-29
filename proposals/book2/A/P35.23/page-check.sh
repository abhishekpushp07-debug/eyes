#!/usr/bin/env bash
# Ordinary app pages only. Pass access.pageReturn { mountedController } as the resumed argument of
# MemoryA11y.Return. Read the current mount each time, including null on removal. Keep the live playing
# check inside PhoneReturn.visibleRoute. Cancel speech and call suspendPlay on withdrawal.
# Home, scene, lock and modal cannot start a page visit. Stack changes retire it even across immediate Back.
# Use selection-check.sh for replacement on an unchanged page. See RETURN.md for timing limits.
#
# Bash with RUN and LIB per RETURN.md. Set BASE to these trees at their repository paths.
# Technical 5318a2bce38e7d2a08aaed51390d89613e977155, A 16a60e516cd6223ebc9ddc7f1ce44e381f74a901
# C cbadc6c49227fef3b57670e4fbe3a22a0205f6b3, F 9ef96854d4e745217f2550d00efce107c4b5b1f1
# Run bash page-check.sh. The JVM uses real stack commits and test state delegates, no Android rendering.
cd "$(dirname "$0")" || exit 1
set -euo pipefail
out=$(mktemp -d "${RUN:?}/deadline.XXXXXX")
a="${BASE:?}/proposals/book2/A"
f="$BASE/proposals/book2/F"
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
# F49 P29.24's selective extraction. Strip only the Compose marker from the visibility rule.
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
cp="$out/fixtures:$cp"
phone="$BASE/ui/phone/src/main/kotlin/studio/ui/phone"
shell="$phone/shell"
mkdir "$out/shell"
for file in PhoneUiState PhoneReducer ShellRestore ResumeAccess; do
    sed '/^import androidx\./d; /^import kotlinx\./d; /^@Immutable$/d' "$shell/$file.kt" > "$out/shell/$file.kt"
done
{
    echo 'package studio.ui.phone.shell'
    echo 'import studio.kernel.AppId'
    echo 'import studio.kernel.ThreadId'
    sed -n '/^internal class ShellController</,/^}/p' "$shell/ShellLayers.kt" | sed '/Trace\./d'
    sed -n '/^internal fun <R> PhoneUiState<R>.withDirector(/,/^}/p' "$phone/scene/SceneProjection.kt"
} > "$out/shell/Host.kt"
sed 's/derivedStateOf(read: () -> T) = read/derivedStateOf(read: () -> T) = DerivedState(read)/' \
    "$f"/P29.24/return-check/ShellFixture.kt > "$out/shell/ShellFixture.kt"
echo 'internal class DerivedState<T>(private val read: () -> T) { val value get() = read() }' >> "$out/shell/ShellFixture.kt"
sed '/^import kotlin.properties.Delegates$/d; /^internal fun <T> mutableStateOf(/d' \
    "$a"/P35.23/deadline/check/Lifecycle.kt > "$out/shell/Lifecycle.kt"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/fixtures" -d "$out/phone" "$out/shell" \
    "$a"/P35.05/src "$a"/P35.15/{src,resume/src/main} "$a"/P35.23/{src,timed/src} \
    "$a"/P35.23/deadline/src/test/kotlin/studio/ui/phone/{DeadlineReturnTest,DeferredReturnTest}.kt \
    "$f"/P29.{11,24}/src/test "$f"/P29.12/src/test/kotlin/studio/apps/chat/DeadlineStripTest.kt
run=(java -cp "$out/phone:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.ui.phone.{DeferredReturnTest,MemoryA11yTest,AccessibleTimedReturnTest,DeadlineReturnTest,EpisodeOpeningTest,MidEpisodeReturnTest}
"${run[@]}" studio.engine.DeadlineTest studio.apps.chat.{DeadlineStripTest,MessengersA11yTest,MessengersA11yBindingTest}
cp="$out/phone:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/fixtures" -d "$out/page" \
    deadline/src/main/kotlin/studio/ui/phone/shell/ReturnAccess.kt \
    deadline/src/test/kotlin/studio/ui/phone/PageReturnTest.kt
java -cp "$out/page:$cp" org.junit.runner.JUnitCore studio.ui.phone.PageReturnTest
