#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
model="$root/script/model/src/main/kotlin/studio/script/model"
sed -e '/^import androidx.compose.runtime.Immutable$/d' -e '/^[[:space:]]*@Immutable$/d' \
    "$root/apps/chat/src/main/kotlin/studio/apps/chat/ChatRoutes.kt" > "$out/ChatRoutes.kt"
sed -n -e '/^package /p' -e '/^public enum class ContactKind {/,/^}/p' "$model/Cast.kt" > "$out/Kind.kt"
sed -n -e '/^package /p' -e '/import studio.script.model.frozenMap/p' \
    -e '/^public data class SysEvent /,/^}/ { /@/!p; }' "$model/ir/Op.kt" | sed '/^public data class SysEvent/i@ConsistentCopyVisibility' > "$out/Event.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$here/../P29.03/src/main" "$here/../P29.04/script/model/src/main" "$here/../P29.15/engine/src/main" \
    "$model/FrozenCollections.kt" "$out"/*.kt "$here/apps" "$here/check"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore \
    studio.apps.chat.PersonPageTest studio.apps.chat.PersonPageShotsTest check.PersonNamingTest
