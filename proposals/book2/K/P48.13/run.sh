#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?Pass the pinned technical reference root}" && pwd)
ids=$ref/kernel/src/main/kotlin/studio/kernel/Ids.kt
target=$ref/script/model/src/main/kotlin/studio/script/model/ir/Target.kt
matcher=$ref/engine/src/main/kotlin/studio/engine/vm/Targets.kt
sha256sum -c - <<CHECK
919e47b54ee2cb934d3adead1c24ec99682d3c186c9c78d50e2471145748fe4b  $ids
87a9116b0930f70344866dfe88a5e26fcc6578cb89dc3e8b8516196738f0cb65  $target
66686e7812b8594c6fc19f319e1bce954e3c4f8f65ef35b5d3633edae6965d55  $matcher
CHECK
# Project only the value constructor and the existing sealed interface with its still hotspot.
{
    echo 'package studio.kernel'
    echo '@JvmInline'
    sed -n '/^public value class AssetId(/,/^) {/p' "$ids"
    echo '}'
} > "$out/AssetId.kt"
{
    sed -n -e '/^package /p' -e '/^import studio.kernel.AssetId$/p' -e '/^public sealed interface Target {/p' \
        -e '/public data class Hotspot(/,/^    ) : Target$/p' "$target"
    echo '}'
} > "$out/Target.kt"
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
"${compiler[@]}" -classpath "$cp" -d "$out/model" "$out/AssetId.kt" "$out/Target.kt" \
    "$root/script/model/src/main/kotlin/studio/script/model/ir/TimeTargets.kt"
"${compiler[@]}" -classpath "$out/model:$cp" -d "$out/engine" \
    "$root/engine/src/main/kotlin/studio/engine/vm/Targets.kt" \
    "$root/engine/src/test/kotlin/studio/engine/vm/TimeTargetsTest.kt"
"${jvm[@]}" -cp "$out/engine:$out/model:$cp" org.junit.runner.JUnitCore studio.engine.vm.TimeTargetsTest
