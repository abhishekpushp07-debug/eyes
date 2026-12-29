#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
engine="$root/engine/src/main/kotlin/studio/engine"
model="$root/script/model/src/main/kotlin/studio/script/model"

# Keep the cast constructors and thread kinds. Drop validation unrelated to the clock.
sed -e '/^import studio.kernel.\(Outcome\|ProblemCode\|ValidationScope\|validate\)$/d' \
    -e '/^    public fun validate()/,/^        }$/d' -e '/^private fun ValidationScope/,/^}/d' \
    "$model/Cast.kt" > "$out/Cast.kt"
sed -e '/^import studio.kernel.\(Checked\|Problem\|ProblemCode\|Severity\)$/d' \
    -e '/^public object ThreadNames/,$d' "$model/Threads.kt" > "$out/Threads.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel.\(AppId\|ThreadId\)$/p' \
    -e '/^public sealed interface OpContext {/,/^}/ { /@/!p; }' \
    -e '/^public data class SayMeta(/,/^)/ { /@/!p; }' "$model/ir/Op.kt" > "$out/Op.kt"
sed -n -e '/^package /p' -e '/^public sealed interface Body {/,/^    ) : Body$/ { /@/!p; }' \
    "$model/ir/Body.kt" > "$out/Body.kt"
echo '}' >> "$out/Body.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel\./p' -e '/^import .*\.\(Body\|SayMeta\)$/p' \
    -e '/^internal val Item.storyTime:/,+1p' -e '/^public sealed interface Item {/,/^    ) : Item$/p' \
    "$engine/world/Item.kt" > "$out/Item.kt"
echo '}' >> "$out/Item.kt"
sed -n -e '/^package /p' -e '/^public sealed interface Input {/p' \
    -e '/^    public data class Choose(/,/^    ) : Input$/p' \
    -e '/^    public data class Timeout(/,/^    ) : Input$/p' \
    -e '/^    public data object Send : Input$/p' "$engine/vm/Input.kt" > "$out/Input.kt"
echo '}' >> "$out/Input.kt"

# Limit the world to fields used here. Use read-only collections in the JVM fixture.
sed -n -e '/^package /p' -e '/^public data class Pending /,+1p' \
    "$engine/world/Pending.kt" | sed '/internal constructor/i@ConsistentCopyVisibility' > "$out/Pending.kt"
echo ')' >> "$out/Pending.kt"
sed -n -e '/^package /p' -e '/^import studio.kernel\./p' -e '/^import studio.script.model.\(Cast\|ir.OpContext\)$/p' \
    -e '/^public typealias Ctx =/p' -e '/^public enum class Status /p' -e '/^public data class ThreadState(/,/^)/p' \
    -e '/^public data class World /,/^) {/{ /^public data class World /p; /^    \(internal \)\?val \(cast\|threads\|timelines\|clock\|pending\|seq\|status\):/p; }' \
    "$engine/world/World.kt" | sed '/import studio.kernel.Rng/d
        /internal constructor/i@ConsistentCopyVisibility
        s/Persistent//g; s/persistentListOf/listOf/g; s/persistentMapOf/mapOf/g; s/persistentSetOf/setOf/g' \
    > "$out/World.kt"
echo ')' >> "$out/World.kt"
# Use the real visibility guard, prefix lookup, lazy story clock and timed boundary logic.
sed -n -e '/^package /p' -e '/^import studio.engine.world.\(Item\|World\)$/p' -e '/^import studio.kernel.StoryInstant$/p' \
    -e '/^private const val /p' -e '/^public class ItemsPrefix /,/^        }$/p' -e '/^    override fun get(/,/^}/p' \
    -e '/^public class RevealedWorld(/,/^    }$/ { /EpisodePack/!p; }' \
    -e '/^    private val time by lazy/p' -e '/^    public val storyClock:/p' "$engine/director/Revealed.kt" \
    | sed 's/PersistentList/List/g' > "$out/Revealed.kt"
echo '}' >> "$out/Revealed.kt"
sed -e '/^import kotlinx.collections.immutable.PersistentList/d' -e 's/PersistentList/List/g' \
    "$engine/director/StoryClockView.kt" > "$out/StoryClockView.kt"
source "$here/vm-fixture.sh"
source "$here/restore-fixture.sh"
cp=$(printf '%s:' "$LIB"/*.jar)
cp="$cp$SERIAL"
java -XX:ActiveProcessorCount=2 -Xmx450m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out/classes" \
    "$root"/kernel/src/main/kotlin/studio/kernel/{StoryTime,Ids,Outcome,Problem,SourceRef}.kt \
    "$model"/{IdSerializers,FrozenCollections}.kt "$out"/*.kt "$here/src" "$here/engine/src" "$here/check"
java -XX:ActiveProcessorCount=2 -Xmx450m -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.engine.DeadlineTest studio.engine.DeadlineClockTest studio.engine.DeadlineReplayTest studio.engine.DeadlineRestoreTest
