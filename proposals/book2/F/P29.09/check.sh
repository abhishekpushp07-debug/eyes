#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# The Android icon getter is outside this check. Copy the actual enum constants from ThreadRow.
sed -n -e '/^package /p' -e '/^internal enum class Receipt {/,/^    ;$/p' \
    "$root/apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadRow.kt" > "$out/Receipt.kt"
echo '}' >> "$out/Receipt.kt"
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$root/proposals/book2/F/P29.08/script/compiler/src/main" "$out/Receipt.kt" "$here/src" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.chat.BoundReceiptsTest studio.apps.chat.BoundReceiptsShotsTest studio.apps.chat.BoundReceiptBindingTest
