#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$2
if [[ "$core" != - ]]; then core=$(realpath "$core"); fi
base=$(realpath "$3")
binding=$(realpath "${4:-$base}/script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt")
reader="$(dirname "$binding")/FilesReader.kt"
[[ $(git hash-object "$reader") == ba1190404b90438902f272c538aec1413e5ed164 ]]
bind=$(dirname "$binding")
[[ $(git hash-object "$bind/Anchors.kt") == 0a7acdb9b718ad91c3c139b2c36d5ae224c78896 ]]
[[ $(git hash-object "$bind/PinBinding.kt") == de4130acf578e09b0c25aa64d10c7eead4c3930b ]]
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
[[ $(git hash-object "$binding") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$binding" < ../P31.03/PaperInput.patch
sed '/^internal class TomlSource/a\    val keys get() = data.keys' ../P31.03/fixture/TomlSource.kt > "$out/TomlSource.kt"
model=../P31.02/src/main/kotlin
if [[ "$core" == - ]]; then
    sed -e '/^import kotlinx.serialization.Serializable$/d' -e '/^@Serializable$/d' \
        "$model/studio/script/model/ir/Document.kt" > "$out/Document.kt"
    model="$out/Document.kt"
    core="$out"
fi
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{Ids,Outcome,Problem,SourceRef,Fold,StoryTime}.kt \
    "$out/BindingFile.kt" "$model" ../P31.03/src/main/kotlin ../P31.03/binding/src \
    ../P31.03/fixture/Json.kt "$out/TomlSource.kt" "$reader" "$bind/Anchors.kt" "$bind/PinBinding.kt" grant/fixture grant/src \
    binding/fixture directory/src/main/kotlin src binding/src -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.GrantedTranscriptionTest studio.script.compiler.TranscriptionTest studio.script.compiler.BoundTranscriptionTest
