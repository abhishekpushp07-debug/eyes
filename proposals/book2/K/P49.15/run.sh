#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?fresh output directory}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?pinned technical reference root}" && pwd)
pace=$here/../P49.12/script/compiler/src/main/kotlin/studio/script/compiler/report/PaceReport.kt
parent=$here/../P49.14
sha256sum -c - <<CHECK
0f19eb042b03b2c3ee3fdad526372dabf6211a91af9de863b3bfa3ab44978638  $pace
3e47e5e1e74b66c84e6fc688873b069102095aa693ab6b26b4a5e72f69e40858  $parent/run.sh
6c000fde06bb8041c967d7f9615d82b2ad2649bc909235d5213f45668736f0fb  $parent/script/cli/src/main/kotlin/studio/script/cli/DiffSince.kt
CHECK
# Use P49.14's verified classifier, synthetic model and separately compiled CLI.
bash "$parent/run.sh" "$lib" "$out/diff" "$ref"
jars=$(printf '%s:' "$lib"/*.jar)
jars=${jars%:}
std=$lib/kotlin-stdlib-2.5.0.jar
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "$jars" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
"${compile[@]}" -Xexplicit-api=strict -classpath "$std" -d "$out/report" "$pace"
path=$out/report:$out/diff/model:$out/diff/check
"${compile[@]}" -Xexplicit-api=strict -classpath "$path:$std" -Xfriend-paths="$out/diff/check" -d "$out/cli" \
    "$here"/script/cli/src/main/kotlin/studio/script/cli/{Check,RevisionCheck}.kt
"${compile[@]}" -classpath "$path:$out/cli:$jars" -Xfriend-paths="$out/cli,$out/diff/check" -d "$out/test" \
    "$here/script/cli/src/test/kotlin/studio/script/cli/CheckTest.kt"
"${jvm[@]}" -cp "$out/test:$out/cli:$path:$jars" org.junit.runner.JUnitCore studio.script.cli.CheckTest
