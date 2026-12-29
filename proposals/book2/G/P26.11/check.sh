#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
vm=$(realpath "$2/engine/src/main/kotlin/studio/engine/vm")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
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
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" script/model/src/main/kotlin script/compiler/src/main/kotlin engine/src/main/kotlin \
    "$out/Declarations.kt" fixture engine/src/test/kotlin -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.engine.ForeseenTest studio.engine.vm.ForeseenChoicesTest
