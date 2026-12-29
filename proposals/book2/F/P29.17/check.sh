#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
engine="$root/engine/src/main/kotlin/studio/engine"
model="$root/script/model/src/main/kotlin/studio/script/model"

# Extract only the model and VM declarations under test, omitting serialization.
sed -n -e '/^package /p' -e '/^import studio.kernel.\(AppId\|AssetId\)$/p' \
    -e '/^public data class AppDef(/,/^}/p' "$model/Apps.kt" > "$out/Apps.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel.\(AppId\|ContactId\|ThreadId\)$/p' \
    -e '/^@ConsistentCopyVisibility/,/^}/p' -e '/^public enum class ThreadKind {/,/^}/p' \
    "$model/Threads.kt" | sed '/@Serializable/d' > "$out/Threads.kt"
sed -n -e '/^package /p' -e '/^internal fun .*\.frozenList()/p' "$model/FrozenCollections.kt" > "$out/Frozen.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel.ThreadId$/p' -e '/^public sealed interface Target {/p' \
    -e '/^    public data class Message(/,/^    ) : Target$/p' "$model/ir/Target.kt" > "$out/Target.kt"
echo '}' >> "$out/Target.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel.ThreadId$/p' -e '/^public data class PlayerPin(/,/^)/p' \
    "$engine/world/World.kt" > "$out/World.kt"
sed -n -e '/^package /p' -e '/^import studio.engine.world.PlayerPin$/p' \
    -e '/^import studio.kernel.\(ThreadId\|PinId\)$/p' -e '/^internal val PlayerPin.evidenceId/,/^}/p' \
    "$engine/vm/PlayerPins.kt" > "$out/PlayerPins.kt"
sed -n -e '/^package /p' -e '/^import studio\./p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Present(/,/^    }/p' -e '/^    public data class Submit(/,/^    }/p' \
    -e '/^    public data class SavePin(/,/^    ) : Input$/p' "$engine/vm/Input.kt" \
    | sed '/@Serializable/d; /Target.Pick/d' > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef,Fold}.kt \
    "$engine"/search/{SearchIndex,Query,Rank}.kt "$root/testkit/src/main/kotlin/studio/testkit/Bench.kt" \
    "$out"/*.kt "$here/engine/src"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.AppFilterTest
