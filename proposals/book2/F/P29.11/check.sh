#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
# Keep only the VM's actual choice and timeout declarations for the standalone check.
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    "$root/engine/src/main/kotlin/studio/engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$out/Input.kt" "$here/src"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.DeadlineTest
