#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
model="$root/script/model/src/main/kotlin/studio/script/model"
# NumberDirectory.fromCast uses these three fields from the pinned Contact model.
cast="$root/script/model/src/main/kotlin/studio/script/model/Cast.kt"
{
    sed -n -e '/^package /p' -e '/^import studio.kernel.ContactId$/p' \
        -e '/^public enum class ContactKind {/,/^}/p' "$cast"
    echo '@ConsistentCopyVisibility'
    sed -n '/^public data class Contact private constructor(/,/^    val aliases: /{
        /^    @Serializable/d
        p
    }' "$cast"
    echo ')'
} > "$out/ContactKind.kt"
sed -n -e '/^package /p' -e '/import studio.script.model.frozenMap/p' \
    -e '/^public data class SysEvent /,/^}/ { /@/!p; }' "$model/ir/Op.kt" | sed '/^public data class SysEvent/i@ConsistentCopyVisibility' > "$out/Event.kt"
sed -n -e '/^package /p' -e '/^internal fun .*frozenMap/p' -e '/^internal fun .*frozenList/p' "$model/FrozenCollections.kt" > "$out/Frozen.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel.\(AppId\|ContactId\|ThreadId\)$/p' \
    -e '/^@ConsistentCopyVisibility/,/^}/ { /@Serializable/!p; }' \
    -e '/^public enum class ThreadKind {/,/^}/p' "$model/Threads.kt" > "$out/Threads.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp$SERIAL" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$root/proposals/book2/F/P29.06/src/main/kotlin/studio/engine/query/ThreadBirth.kt" \
    "$root/proposals/book2/F/P29.04/script/model/src/main" "$out"/*.kt "$here/engine/src"
java -cp "$out/classes:$cp$SERIAL" org.junit.runner.JUnitCore studio.engine.NamingTest
