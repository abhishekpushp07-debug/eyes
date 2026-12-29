#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
sed -n -e '/^package /p' -e '/^public enum class ContactKind {/,/^}/p' \
    "$root/script/model/src/main/kotlin/studio/script/model/Cast.kt" > "$out/ContactKind.kt"
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
    "$out/ContactKind.kt" "$here/../P29.04/script/model/src/main" "$here/script" "$here/apps" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.apps.chat.StrangerStripTest check.StrangerProfileTest
