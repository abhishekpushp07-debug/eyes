#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
core=${3:?supply serialization core jar or --offline}
if [[ $core == --offline ]]; then core=""; else core=$(realpath -e "$core"); fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="${core:+$core:}$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
cp="$cp:$lib/kotlin-test-2.5.0.jar:$lib/kotlin-test-junit-2.5.0.jar"
model="$base/script/model/src/main/kotlin/studio/script/model"
vm="$base/engine/src/main/kotlin/studio/engine/vm"
echo "cd4ee5116953c9c38f440a2c8265f6718c4d6e9e Vm.kt
d069aed6aafe3ccee1bdeddd3adefd5ee5a10ff1 Input.kt
02ca14ef7b35c0d9d767f801591b0bbea4d5bbe6 Journal.kt" |
while read -r hash name; do
    [[ $(git hash-object "$vm/$name") == "$hash" ]] || exit 1
done
# Exercise the pinned input shapes and raw append with host collections and a synthetic reducer.
{
    echo 'package studio.engine.vm'
    echo 'import studio.engine.world.World'
    echo 'import studio.kernel.Outcome'
    echo 'import studio.script.model.ir.EpisodePack'
    echo 'import studio.script.model.ir.Target'
    echo 'typealias PersistentList<T> = List<T>'
    echo 'fun <T> persistentListOf() = emptyList<T>()'
    echo 'fun <T> List<T>.adding(item: T) = this + item'
    echo 'data class Step(val world: World, val emits: List<Int>, val block: Int = 0, val visited: List<Int> = emptyList())'
    sed -n '/^public sealed interface Input/,/^    ) : Input$/{ /@/!p; }
        /^    public data class Submit(/,/^    ) : Input {/{ /@/!p; }' "$vm/Input.kt" | sed 's/) : Input {$/) : Input/'
    sed -n '/^    public data class Act(/,/^    ) : Input {/{ /@/!p; }' "$vm/Input.kt" | sed 's/) : Input {$/) : Input/'
    echo '}'
    sed -n '/^public data class Journal/,/^    public fun append(input: Input)/{ /@/!p; }' "$vm/Journal.kt"
    echo '}'
    echo 'object Vm {'
    sed -n '/^    public fun apply(/,/^    ): Outcome<Step> {/p' "$vm/Vm.kt" |
        sed 's/Outcome<Step> {/Outcome<Step> = pack.reduce(world, input)/'
    echo '}'
} > "$out/Declarations.kt"
kernel="$base/kernel/src/main/kotlin/studio/kernel"
echo "d7bf373bceccf19669d5ae47546c417528b17001 $kernel/Versions.kt
ab297b6a126be6e27b6cb28b9e1e02d5dfc67d1a $model/pack/PackHeader.kt
b06b909630312784761a0418cfce3c10dd793820 $model/ir/EpisodePack.kt
ba04a43e4e34675f004039a2d24ad4d6d1b80bbe $model/pack/PackCodec.kt" |
while read -r hash path; do
    [[ $(git hash-object "$path") == "$hash" ]] || exit 1
done
patch --silent -o "$out/PackCodec.kt" "$model/pack/PackCodec.kt" < ReadingCodec.patch
patch --silent -o "$out/EpisodePack.kt" "$model/ir/EpisodePack.kt" < EpisodeReading.patch
# Exercise the actual reader body and writer selector with synthetic tree and serializer boundaries.
grep -Fq '        interactions.readingPackMinor(),' "$out/EpisodePack.kt"
{
    sed '/^        \/\/ Insert reader/,$d' fixture/Pack.kt
    sed -n '/^        public fun decode(bytes: ByteArray)/,$p' "$out/EpisodePack.kt"
} > "$out/Pack.kt"
reading=script/model/src/main/kotlin
sources=("$model"/{FrozenCollections,IdSerializers}.kt
    "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt "$reading")
if [[ -z $core ]]; then
    echo "Offline model checks only. No serialization or pack compatibility evidence."
    mkdir "$out/model"
    grep -E '^(package |internal fun )' "$model/FrozenCollections.kt" > "$out/model/FrozenCollections.kt"
    for file in "$model"/ir/{ArgumentTargets,Body,Interaction,LogRowTarget,Op,Target}.kt \
        "$reading"/studio/script/model/ir/*.kt; do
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
    -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "${sources[@]}" \
    "$base/engine/src/main/kotlin/studio/engine/vm/Targets.kt" \
    "$kernel/Versions.kt" "$model/pack/PackHeader.kt" "$out/PackCodec.kt" \
    engine/src/main/kotlin fixture/{Canonical,ReadingCodecTest,ReadingJournalTest,World}.kt "$out/Declarations.kt" "$out/Pack.kt" engine/src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.engine.vm.ReadingTargetsTest studio.engine.vm.ReadingJournalTest studio.script.model.pack.ReadingCodecTest
