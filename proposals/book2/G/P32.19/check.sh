#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
core=${3:-}
if [[ -n $core ]]; then core=$(realpath -e "$core"); fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
cp="$cp:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar:$lib/kotlin-test-2.5.0.jar:$lib/kotlin-test-junit-2.5.0.jar"
model="$base/script/model/src/main/kotlin/studio/script/model"
input="$base/engine/src/main/kotlin/studio/engine/vm/Input.kt"
[[ $(git hash-object "$input") == d069aed6aafe3ccee1bdeddd3adefd5ee5a10ff1 ]]
{
    echo 'package studio.engine.vm'
    echo 'import studio.script.model.ir.Target'
    grep '^public sealed interface Input ' "$input"
    sed -n '/^    public data class Choose(/,/^    ) : Input$/p' "$input"
    sed -n '/^    public data class Submit(/,/^    ) : Input {/ { /@/!p; }' "$input"
    echo '    }'
    echo '}'
} > "$out/Input.kt"
vm="$(dirname "$input")/Vm.kt"
[[ $(git hash-object "$vm") == cd4ee5116953c9c38f440a2c8265f6718c4d6e9e ]]
{
    echo 'package studio.engine.vm'
    echo 'import studio.engine.world.World'
    echo 'import studio.kernel.Outcome'
    echo 'import studio.script.model.ir.EpisodePack'
    echo 'typealias PersistentList<T> = List<T>'
    echo 'fun <T> persistentListOf() = emptyList<T>()'
    echo 'class Emit'
    sed -n '/^public sealed interface Block/,/^public object Vm/p' "$vm"
    sed -n '/^    public fun apply(/,/^    ): Outcome<Step> {/p' "$vm"
    echo '        return pack.reduce(world, input)'
    echo '    }'
    echo '}'
} > "$out/Vm.kt"
item=$(realpath "$base/engine/src/main/kotlin/studio/engine/world/Item.kt")
[[ $(git hash-object "$item") == cf5feea898e148ce51b6e5a14211af8cf3415653 ]]
{
    echo 'package studio.engine.world'
    echo 'import studio.kernel.*'
    echo 'import studio.script.model.ir.*'
    sed -n '/^public sealed interface Item {/,/^    ) : Item$/p' "$item"
    sed -n '/^    public data class Deleted(/,$p' "$item" | sed '/@IntroducedAt/d'
} > "$out/Item.kt"
ir=("$model"/ir/{ArgumentTargets,Body,Interaction,LogRowTarget,Op,Target}.kt)
reading=../P26.05/script/model/src/main/kotlin
if [[ -n $core ]]; then
    sources=("$model"/{FrozenCollections,IdSerializers}.kt "$model/ir/IrSerializers.kt" "${ir[@]}" "$reading")
else
    # Offline simulator slice. Retain the actual constructors, collection snapshots and matchers.
    mkdir "$out/model"
    grep -E '^(package |internal fun )' "$model/FrozenCollections.kt" > "$out/model/FrozenCollections.kt"
    for file in "${ir[@]}" "$reading"/studio/script/model/ir/*.kt; do
        sed -E '
            0,/^package /{ /^package /!d; }
            /^import (kotlinx.serialization|.*Serializer$)/d
            s/, ExperimentalSerializationApi::class//
            /@OptIn\(ExperimentalSerializationApi::class\)/d
            /@(EncodeDefault|SerialName)\(/d
            s/@Serializable(\(with = [^)]+\))? *//
            s/@Transient *//
        ' "$file" > "$out/model/${file##*/}"
    done
    sources=("$out/model")
fi
java -Xmx448m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{Hash,Rng,FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "${sources[@]}" \
    "$base/engine/src/main/kotlin/studio/engine/vm/Targets.kt" \
    "$base"/sim/src/main/kotlin/studio/sim/{SessionTypes,Policy}.kt \
    "$base/kernel/src/main/kotlin/studio/kernel/WallClock.kt" "$base/engine/src/main/kotlin/studio/engine/director/Sleeper.kt" \
    ../P32.09/script/model/src/main/kotlin ../P32.09/engine/src/main/kotlin \
    "$out/Input.kt" "$out/Vm.kt" "$out/Item.kt" ../P26.22/fixture/{World,Pack}.kt ../P26.22/sim/src/main/kotlin fixture sim/src/main/kotlin sim/src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.sim.ForensicMovesTest studio.sim.ForensicForkTest studio.sim.ViewingMoveTest
