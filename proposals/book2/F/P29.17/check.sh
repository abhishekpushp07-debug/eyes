#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-$(cd "$here/../../../.." && pwd)}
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
# Read the pinned world fields and player inventory operations with Kotlin read-only collections.
sed -n -e '/^package /p' -e '/^import studio.kernel\./p' \
    -e '/^public data class EpisodeKey(/,/^)/p' -e '/^public data class PlayerPin(/,/^)/p' \
    -e '/^public data class PinState /,/^)/p' -e '/^public data class Inventory(/,/^}/p' \
    -e '/^public data class ThreadState(/,/^)/p' \
    -e '/^public data class World /,/^) {/{ /^public data class World /p; /^    val \(episode\|inventory\|threads\):/p; }' \
    "$engine/world/World.kt" | sed '/@Serializable/d; /usedIn:/d; /import studio.kernel.Rng/d
        /internal constructor/i@ConsistentCopyVisibility
        s/Persistent//g; s/persistentListOf/listOf/g; s/persistentMapOf/mapOf/g; s/persistentSetOf/setOf/g' \
    > "$out/World.kt"
echo ')' >> "$out/World.kt"
sed -n -e '/^package /p' -e '/^internal fun Inventory.save(/,$p' "$engine/world/Inventory.kt" \
    | sed 's/\.adding(pin)/.plus(pin)/; s/\.removing(pin)/.minus(pin)/' > "$out/Inventory.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel\./p' -e '/^import .*\.\(Body\|SayMeta\)$/p' \
    -e '/^public sealed interface Item {/,/^    ) : Item$/p' -e '/^    public data class Deleted(/,$p' \
    "$engine/world/Item.kt" | sed '/@IntroducedAt/d' > "$out/Item.kt"
sed -n -e '/^package /p' -e '/^public data class SayMeta(/,/^)/{ /@/!p; }' "$model/ir/Op.kt" > "$out/SayMeta.kt"
sed -n -e '/^package /p' -e '/^public sealed interface Body {/,/^    ) : Body$/{ /@/!p; }' \
    "$model/ir/Body.kt" > "$out/Body.kt"
echo '}' >> "$out/Body.kt"
sed '/^import kotlinx.collections.immutable.persistentListOf/d; s/persistentListOf(/listOf(/g' \
    "$here/engine/src/test/kotlin/studio/engine/AppFilterTest.kt" > "$out/AppFilterTest.kt"
sed -n -e '/^package /p' -e '/^import studio.engine.world.PlayerPin$/p' \
    -e '/^import studio.kernel.\(ThreadId\|PinId\)$/p' -e '/^internal val PlayerPin.evidenceId/,/^}/p' \
    "$engine/vm/PlayerPins.kt" > "$out/PlayerPins.kt"
sed -n -e '/^package /p' -e '/^import studio\./p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Present(/,/^    }/p' -e '/^    public data class Submit(/,/^    }/p' \
    -e '/^    public data class SavePin(/,/^    ) : Input$/p' "$engine/vm/Input.kt" \
    | sed '/@Serializable/d; /Target.Pick/d' > "$out/Input.kt"
echo '}' >> "$out/Input.kt"
# Apply to the scratch copy only. Compile the untouched ranker in a separate namespace for parity.
cp "$engine/search/Rank.kt" "$out/Rank.kt"
patch --batch --fuzz=0 "$out/Rank.kt" < "$here/Rank.kt.patch"
sed -e '/^internal enum class Rank /d' -e 's/^package studio.engine.search$/package studio.engine.reference\nimport studio.engine.search.*/' \
    "$engine/search/Rank.kt" > "$out/ReferenceRank.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef,Fold}.kt \
    "$engine"/search/{SearchIndex,Query}.kt "$root/testkit/src/main/kotlin/studio/testkit/Bench.kt" \
    "$out"/*.kt "$here/engine/src/main" "$here/RankParityTest.kt"
# Compile hot paths synchronously to reduce background JIT contention during timed queries.
java -Xbatch -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.AppFilterTest
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.RankParityTest
