#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
base=${BASE:-"$here"}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
engine="$root/engine/src/main/kotlin/studio/engine"
ir="$root/script/model/src/main/kotlin/studio/script/model/ir"

# Only the model declarations used by these fixtures. No serializers or persistent collections.
sed -n -e '/^package /p' -e '/^import studio.kernel.\(AppId\|ThreadId\)$/p' \
    -e '/^public sealed interface OpContext {/,/^}/ { /@/!p; }' \
    -e '/^public data class SayMeta(/,/^)/ { /@/!p; }' "$ir/Op.kt" > "$out/Op.kt"
sed -n -e '/^package /p' -e '/^public sealed interface Body {/,/^    ) : Body$/ { /@/!p; }' \
    "$ir/Body.kt" > "$out/Body.kt"
echo '}' >> "$out/Body.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel\./p' -e '/^import .*\.\(Body\|SayMeta\)$/p' \
    -e '/^public sealed interface Item {/,/^    ) : Item$/p' "$engine/world/Item.kt" > "$out/Item.kt"
echo '}' >> "$out/Item.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel\./p' -e '/^import studio.script.model.ir.OpContext$/p' \
    -e '/^public typealias Ctx =/p' -e '/^public data class EpisodeKey(/,/^)/p' \
    -e '/^public data class ThreadState(/,/^)/p' \
    -e '/^public data class World /,/^) {/{ /^public data class World /p; /^    \(internal \)\?val \(episode\|threads\|timelines\|seq\):/p; }' \
    "$engine/world/World.kt" | sed '/import studio.kernel.Rng/d
        /internal constructor/i@ConsistentCopyVisibility
        s/Persistent//g; s/persistentListOf/listOf/g; s/persistentMapOf/mapOf/g; s/persistentSetOf/setOf/g' \
    > "$out/World.kt"
echo ')' >> "$out/World.kt"
sed -n -e '/^package /p' -e '/^import studio.engine.world.Ctx$/p' -e '/^import studio.kernel.ContactId$/p' \
    -e '/^public enum class NoticeKind /p' -e '/^public data class Notice(/,/^)/ { /@/!p; }' \
    "$engine/director/Signals.kt" > "$out/Notice.kt"
# Preserve the director's binary prefix bound, checked indexing, view guard and context lookup.
sed -n -e '/^package /p' -e '/^import studio.engine.world.\(Ctx\|Item\|World\)$/p' \
    -e '/^import studio.script.model.ir.OpContext$/p' -e '/^private const val /p' \
    -e '/^public class ItemsPrefix /,/^        }$/p' -e '/^    override fun get(/,/^}/p' \
    -e '/^public class RevealedWorld(/,/^    }$/ { /EpisodePack/!p; }' \
    -e '/^    public fun items(/,/^    }$/p' "$engine/director/Revealed.kt" \
    | sed 's/PersistentList/List/g; s/persistentListOf/listOf/g' > "$out/Revealed.kt"
echo '}' >> "$out/Revealed.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlin-test-2.5.0.jar:$LIB/kotlin-test-junit-2.5.0.jar"
java -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$out"/*.kt "$base/src" "$here/engine/src/main" "$here/check/ThreadRestoreTest.kt"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.engine.ThreadBirthTest studio.engine.ThreadDeliveryTest studio.engine.ThreadRestoreTest
