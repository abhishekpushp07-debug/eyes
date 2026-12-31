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
5f493a7c17ae450d95221cf478948acac10d620616c3424b6a935cd871fb62dc  $parent/run.sh
1724fa8678616b212d6c65ebb1b23c594165a755f63434027b4d09ff7cf71f80  $parent/script/cli/src/main/kotlin/studio/script/cli/DiffSince.kt
d0ce669ed45e5ce544e3b5202b909331322e5889e54ea39fb2d68c006ec3f015  $parent/script/cli/src/test/kotlin/studio/script/cli/DiffSinceTest.kt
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
