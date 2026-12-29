#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$(realpath "$2")
base=$(realpath "${3:-$(dirname "$0")/..}")
tree=$(realpath "${4:?pinned technical tree}")
binding="$tree/script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt"
model="$tree/script/model/src/main/kotlin/studio/script/model"
kernel="$tree/kernel/src/main/kotlin/studio/kernel"
cd "$(dirname "$0")"
out=$(mktemp -d "${OUT:-${TMPDIR:-/tmp}}/picture-rows.XXXXXXXX")
trap 'rm -rf "$out"' EXIT
java=(java -Xmx300m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1
    -XX:-UsePerfData -Djava.io.tmpdir="$out")
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect
    -jvm-target 17 -Werror -Xexplicit-api=strict)
std="$lib/kotlin-stdlib-2.5.0.jar"
tests="$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
"${compiler[@]}" -module-name surfaces -classpath "$std" surfaces/src/main/kotlin \
    "$base/P26.08/src/main/kotlin/studio/surfaces/cross/GatherBoard.kt" \
    "$base/P32.04/src/main/kotlin/studio/surfaces/clock/ClockModel.kt" \
    "$base/P32.06/src/main/kotlin" -d "$out/surfaces.jar"
"${compiler[@]}" -module-name fixtures -classpath "$out/surfaces.jar:$std:$core:$tests" \
    -Xfriend-paths="$out/surfaces.jar" "$base"/P31.{02,05,07,10}/src/main/kotlin surfaces/src/test/kotlin \
    -d "$out/fixtures.jar"
"${java[@]}" -cp "$out/fixtures.jar:$out/surfaces.jar:$std:$core:$tests" \
    org.junit.runner.JUnitCore studio.surfaces.PictureRowsTest
[[ $(git hash-object "$binding") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
[[ $(git hash-object "$model/ir/Op.kt") == 2edb0a329c7778589d50d28d3babe2b36f7b0fc3 ]]
[[ $(git hash-object "$kernel/Ids.kt") == 1ab4ecc95547e7274584e48f10312ff29acf01d1 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$binding" < "$base/P26.11/AnsweredBy.patch"
patch -s --fuzz=0 "$out/BindingFile.kt" < "$base/P31.14/Aim.patch"
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -module-name reader -classpath "$std:$core" \
    "$kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt "$model"/ir/{Body,IrSerializers,Op}.kt \
    "$out/BindingFile.kt" "$base/P31.03/fixture"/{TomlSource,Json}.kt -d "$out/reader.jar"
"${compiler[@]}" -module-name compiler -classpath "$std:$core:$tests:$out/reader.jar" \
    -Xfriend-paths="$out/reader.jar" \
    "$base/P26.11/script/model/src/main/kotlin" \
    "$base/P26.11/script/compiler/src/main/kotlin/studio/script/compiler/bind/ForeseenBinding.kt" \
    "$base/P31.14/src/main/kotlin" \
    script/compiler/src -d "$out/compiler.jar"
"${java[@]}" -cp "$out/compiler.jar:$out/reader.jar:$std:$core:$tests" \
    org.junit.runner.JUnitCore studio.script.compiler.PinAimTest
