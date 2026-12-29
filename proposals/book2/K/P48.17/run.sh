#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?Pass the pinned technical reference root}" && pwd)
ids=$ref/kernel/src/main/kotlin/studio/kernel/Ids.kt
photo=${4:?Pass the pinned WaitingPhoto.kt source}
sha256sum -c - <<CHECK
919e47b54ee2cb934d3adead1c24ec99682d3c186c9c78d50e2471145748fe4b  $ids
8fbd7b467d801c2fcc218f57563e22856729a2230e06134abc5fb42de48e1220  $photo
CHECK
{
    echo 'package studio.kernel'
    echo '@JvmInline'
    sed -n '/^public value class AssetId(/,/^) {/p' "$ids"
    echo '}'
} > "$out/AssetId.kt"
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
"${compiler[@]}" -classpath "$cp" -d "$out/classes" "$out/AssetId.kt" "$photo" "$root/apps/chat/src"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.apps.chat.ClipBubbleTest
