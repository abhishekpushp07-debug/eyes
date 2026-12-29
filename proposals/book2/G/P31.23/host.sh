#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
core=$(realpath "${2:?serialization core jar}")
if [[ -n ${3:-} ]]; then base=$(realpath "$3"); fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$core"
java=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
compiler=("${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
model=(../P31.02/src/main/kotlin)
chat=(../P31.13/src/main/kotlin mail/chat)
phone=()
files=(../P31.{05,07,09,10}/src/main/kotlin src/main host/src/main)
fixtures=(src/test bridge host/src/test mail/files)
tests=(studio.apps.files.{PapersA11yTest,DetailsReaderTest,PaperReadingHostTest,PaperMailTest})
if [[ -n ${3:-} ]]; then
    ir="$base/script/model/src/main/kotlin/studio/script/model"
    model+=("$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Fold,Ids,Outcome,Problem,SourceRef,StoryTime}.kt
        "$ir"/{FrozenCollections,IdSerializers}.kt
        "$ir"/ir/{ArgumentTargets,Body,Interaction,IrSerializers,LogRowTarget,Op,Target}.kt
        ../P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt)
    phone=(../{P26.07,P26.07/host}/src/main/kotlin)
    files+=(../P31.15/src/main/kotlin)
    fixtures+=(../P26.23/src/main/kotlin/studio/surfaces/ReadingSemantics.kt picker/src)
    tests+=(studio.apps.files.PaperPickerTest)
fi
find "${model[@]}" "${chat[@]}" "${phone[@]}" "${files[@]}" "${fixtures[@]}" -name '*.kt' -print0 |
    sort -z | xargs -0 sha256sum > "$out/source.sha256"
main=("${compiler[@]}" -Xexplicit-api=strict)
"${main[@]}" -classpath "$cp" "${model[@]}" -d "$out/model.jar"
cp="$out/model.jar:$cp"
"${main[@]}" -classpath "$cp" "${chat[@]}" -d "$out/chat.jar"
if ((${#phone[@]})); then
    "${main[@]}" -classpath "$cp" "${phone[@]}" -d "$out/phone.jar"
    cp="$out/phone.jar:$cp"
fi
"${main[@]}" -classpath "$cp" "${files[@]}" -d "$out/files.jar"
# Only the JVM harness sees chat and surfaces. Tests have internal access to their own files module.
cp="$out/files.jar:$out/chat.jar:$cp"
"${compiler[@]}" -classpath "$cp" -Xfriend-paths="$out/files.jar" "${fixtures[@]}" -d "$out/tests.jar"
"${java[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --check --quiet "$out/source.sha256"
