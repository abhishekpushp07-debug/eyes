#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
core=$(realpath "$3")
model="$base/script/model/src/main/kotlin/studio/script/model"
[[ $(git hash-object "$model/ir/Op.kt") == 2edb0a329c7778589d50d28d3babe2b36f7b0fc3 ]]
[[ $(git hash-object "$model/ir/Interaction.kt") == a89defb1ef846421693bff78d119d7af08566277 ]]
vm=$(realpath "$2/engine/src/main/kotlin/studio/engine/vm")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
binding=$(realpath "${4:-$base}/script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt")
[[ $(git hash-object "$binding") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$binding" < AnsweredBy.patch
grep -Fq '"choice.option" to setOf("at", "say", "targets", "onTimeout", "glyph", "answeredBy")' "$out/BindingFile.kt"
{
    echo 'package studio.script.compiler.bind'
    echo 'import studio.kernel.SourceRef'
    sed -n '/^public class BindingBlock /,/^}/p' "$out/BindingFile.kt"
} > "$out/Block.kt"
echo "cd4ee5116953c9c38f440a2c8265f6718c4d6e9e Vm.kt
d069aed6aafe3ccee1bdeddd3adefd5ee5a10ff1 Input.kt
02ca14ef7b35c0d9d767f801591b0bbea4d5bbe6 Journal.kt" |
while read -r hash name; do
    [[ $(git hash-object "$vm/$name") == "$hash" ]] || { echo "Wrong reference $name" >&2; exit 1; }
done
# Compile only the choice declarations and append paths, with host collections.
{
    echo 'package studio.engine.vm'
    echo 'import studio.engine.world.World'
    echo 'import studio.script.model.ir.EpisodePack'
    sed -n '/^public sealed interface Block/,/^public object Vm/{ /^public object Vm/!p; }' "$vm/Vm.kt"
    sed -n '/^public sealed interface Input/,/^    ) : Input$/{ /@/!p; }' "$vm/Input.kt"
    echo '    data object Other : Input'
    echo '}'
    sed -n '/^public data class Journal/,/^    public fun append(input: Input)/{ /@/!p; }' "$vm/Journal.kt"
    echo "}"
    echo "object Vm {"
    sed -n "/^    public fun apply(/,/^    ): Outcome<Step> {/p" "$vm/Vm.kt" |
        sed "s/Outcome<Step> {/Result = Result(pack.reduce(world, input))/"
    echo "}"
} > "$out/Declarations.kt"
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx448m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    "$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt \
    "$model"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt \
    -classpath "$cp" script/model/src/main/kotlin script/compiler/src/main/kotlin engine/src/main/kotlin \
    "$out/Declarations.kt" "$out/Block.kt" fixture engine/src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.engine.ForeseenTest studio.engine.vm.ForeseenChoicesTest \
    studio.script.compiler.bind.ForeseenPackTest
