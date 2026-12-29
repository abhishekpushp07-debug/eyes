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
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$out/Input.kt" "$root/proposals/book2/F/P29.11/src/main" "$here/src" "$here/check"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.apps.chat.DeadlineStripTest studio.apps.chat.DeadlineStripShotsTest studio.apps.chat.DeadlineStripBindingTest
