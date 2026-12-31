#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
binding="$base/script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt"
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
[[ $(git hash-object "$binding") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$binding" < ../P31.03/PaperInput.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < PinSources.patch
compiler=$(dirname "$(dirname "$binding")")
pin="$compiler/bind/PinBinding.kt"
[[ $(git hash-object "$pin") == de4130acf578e09b0c25aa64d10c7eead4c3930b ]]
[[ $(git hash-object "$compiler/bind/Anchors.kt") == 0a7acdb9b718ad91c3c139b2c36d5ae224c78896 ]]
if [[ ${3:-patched} == baseline ]]; then
    cp "$pin" "$out/PinBinding.kt"
else
    patch -s --fuzz=0 -o "$out/PinBinding.kt" "$pin" < Grant.patch
fi
sed -e '/^import kotlinx.serialization.Serializable$/d' -e '/^@Serializable$/d' \
    ../P31.02/src/main/kotlin/studio/script/model/ir/Document.kt > "$out/Document.kt"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{Ids,Outcome,Problem,SourceRef,Fold,StoryTime,FlagExpr}.kt \
    "$compiler"/{bind/Anchors,ast/Ast,resolve/BranchBlocks,resolve/MediaTags,resolve/VoicePairing}.kt "$out/PinBinding.kt" grant \
    "$out/BindingFile.kt" "$out/Document.kt" ../P31.03/src/main/kotlin ../P31.03/binding/src/main/kotlin \
    ../P31.03/fixture/{TomlSource,Json}.kt ../P31.04/src/main/kotlin \
    ../P31.04/grant/src/main/kotlin/studio/script/compiler/check/MessageWords.kt src binding/src -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.PinSourcesBindingTest studio.script.compiler.bind.PaperSourcesTest studio.script.compiler.bind.GrantTest studio.script.compiler.bind.BoundSeasonTest
