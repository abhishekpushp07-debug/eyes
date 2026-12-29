#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Same selected VM declarations as P29.11. Keep engine-internal access in the host fixture.
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    "$root/engine/src/main/kotlin/studio/engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
# Keep the phone's exact visibility rule. The JVM fixture has no Compose annotations.
sed '/^import androidx.compose.runtime.Immutable$/d; /^@Immutable$/d' \
    "$root/ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionBar.kt" > "$out/QuestionBar.kt"
sed -n -e '/^package /p' -e '/^public data class OptionView(/,/^)/p' \
    "$root/engine/src/main/kotlin/studio/engine/query/InteractionView.kt" > "$out/OptionView.kt"
# Exercise the tray's own pick, acknowledgement and flight code with plain JVM storage.
composer="$root/apps/chat/src/main/kotlin/studio/apps/chat/composer"
sed -e '/^import androidx.compose\./d; /^import kotlinx.collections.immutable\./d; /^@Immutable$/d' \
    -e 's/ by mutableStateOf(null)/ = null/; s/ by mutableStateOf<Any?>(null)/: Any? = null/' \
    -e 's/PersistentList/List/g' "$composer/OptionTray.kt" > "$out/OptionTray.kt"
sed -n -e '/^package /p' -e '/^internal sealed interface ComposerState {/,/^}/p' \
    "$composer/ComposerState.kt" > "$out/ComposerState.kt"
sed '/^internal class ReturningFlight(/,$d' "$composer/SendFlow.kt" > "$out/SendFlight.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$out"/*.kt "$root/proposals/book2/F/P29.11/src/main" "$here/src" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.chat.DeadlineStripTest studio.apps.chat.DeadlineStripShotsTest studio.apps.chat.DeadlineStripBindingTest
