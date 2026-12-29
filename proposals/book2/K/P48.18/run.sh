#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jar directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?Pass the pinned technical reference root}" && pwd)
ids=$ref/kernel/src/main/kotlin/studio/kernel/Ids.kt
g=$(cd "${4:?Pass the directory of the three G sources}" && pwd)
sha256sum -c - <<CHECK
919e47b54ee2cb934d3adead1c24ec99682d3c186c9c78d50e2471145748fe4b  $ids
d45efa5fdad8db6b99a07aa277dbe4a88d2cd1bdd86931863cba2c4f1000923b  $g/DocDetails.kt
86dae7a569a9384b5919bc2cb132b61f2b2b5d8ed4840e285c44d573eea09f25  $g/ScanLines.kt
9851c8ab3de75c741afd9f6b82b97715884b8a5ee94de6389f68ec49fbc594ac  $g/Document.kt
CHECK
{
    echo 'package studio.kernel'
    echo '@JvmInline'
    sed -n '/^public value class AssetId(/,/^) {/p' "$ids"
    echo '}'
} > "$out/AssetId.kt"
sed -n '/^package /p; /^public typealias FileId /p' "$g/Document.kt" > "$out/FileId.kt"
sed -n '/^package /p; /^import .*FileId$/p; /^internal data class LineTarget(/p' \
    "$g/ScanLines.kt" > "$out/LineTarget.kt"
sed '/^import .*Document$/d; /^internal class DocDetails(/,$d' "$g/DocDetails.kt" > "$out/Details.kt"
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
          -Werror -no-stdlib -no-reflect -jvm-target 17)
"${compiler[@]}" -classpath "$cp" -d "$out/classes" "$out"/*.kt "$root/apps/files/src"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.apps.files.ClipFileTest
