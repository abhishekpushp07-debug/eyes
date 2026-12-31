#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass existing Kotlin and JUnit jars directory}" && pwd)
policy=${3:?Pass J30 P43.08 PrefetchPolicy.kt}
digest=27617042ed0c674054c94db457feee43c1571b5a0331c09eb78c337212e00fe6
printf '%s  %s\n' "$digest" "$policy" | sha256sum -c -
prior=$(cd "${4:-$root/..}" && pwd)
assets=$prior/P48.07/script/compiler/src/main/kotlin/studio/script/compiler/assets
sha256sum -c - <<CHECK
cdc7642f2662514ce6bdda6d36351e3c4aec57bb1fb7fd404c96560b1d2f47a9  $assets/ClipFacts.kt
418b3efacebd7c6c8c9d667b55e4d5c9eb275f1df2039f91e004c0ee6c710025  $assets/ClipProvenance.kt
CHECK
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
src=$root/script/compiler/src
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compiler=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
printf '%s\n' 'package studio.kernel' '@JvmInline value class AssetId(val value: String)' > "$out/AssetId.kt"
"${compiler[@]}" -classpath "$cp" -d "$out/services.jar" "$policy" \
    "$root/services/core/src/main/kotlin/studio/services/core/delivery/PrefetchPolicy.kt" \
    "$root/services/core/src/test/kotlin/studio/services/core/delivery/VideoPrefetchTest.kt"
"${compiler[@]}" -classpath "$cp" -d "$out/classes" "$out/AssetId.kt" "$assets"/{ClipFacts,ClipProvenance}.kt \
    "$src"/main/kotlin/studio/script/compiler/{delivery,report}/*.kt \
    "$src"/test/kotlin/studio/script/compiler/Video*Test.kt
"${jvm[@]}" -cp "$out/classes:$out/services.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.VideoBudgetTest studio.script.compiler.VideoUnitsTest \
    studio.services.core.delivery.VideoPrefetchTest
