#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the directory of existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$root/script/compiler/src
bind=${3:?Pass Book 1 checkout root}/script/compiler/src/main/kotlin/studio/script/compiler/bind
sha256sum -c - <<CHECK
44e10f02a75dc43eff8a8d7b6e7c0d6ff6187b4e1a0b480fb71411aeae4c4f19  $bind/Geometry.kt
7a724dae4868cf8041ef773e526b613e36f1c77dd136750ec4bb48837d813de6  $bind/ArtBinding.kt
CHECK
{
    echo 'package studio.script.compiler.bind'
    sed -n '/^public data class Region(/,/^)/p' "$bind/ArtBinding.kt"
} > "$out/Region.kt"
printf '%s\n' 'package studio.kernel' 'enum class ProblemCode { BIND_REGION_BOUNDS, BIND_REGION_OVERLAP }' \
    > "$out/ProblemCode.kt"
prior=$(cd "${4:-$root/..}" && pwd)
facts=$prior/P48.07/script/compiler/src/main/kotlin/studio/script/compiler/assets
clock=$prior/P48.05/media/video/src/main/kotlin/studio/media/video/host/FrameClock.kt
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2 -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" \
    "$bind/Geometry.kt" "$out/Region.kt" "$out/ProblemCode.kt" "$clock" "$facts"/Clip*.kt \
    "$src"/main/kotlin/studio/script/compiler/bind/*.kt "$src"/test/kotlin/studio/script/compiler/Clip*Test.kt
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.ClipBindingTest studio.script.compiler.ClipWordsTest
