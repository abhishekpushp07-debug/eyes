#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
extra=()
if [[ $# == 4 ]]; then extra=("$(realpath "$3")"); fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
compiler="$base/script/compiler/src/main/kotlin/studio/script/compiler"
model="$base/script/model/src/main/kotlin/studio/script/model"
bind="$compiler/bind"
[[ $(git hash-object "$bind/BindingFile.kt") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$bind/BindingFile.kt" < ../P31.03/PaperInput.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < ScanInput.patch
cp=$(printf '%s:' "$lib"/{kotlin-stdlib-2.5.0,junit-4.13.2,hamcrest-core-1.3,tomlj-2.2.0,kotlinx-serialization-{core,json}-jvm-1.13.0}.jar)
java -Xmx512m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -Xplugin="$lib/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar" -classpath "${cp%:}" \
    "$base/kernel/src/main/kotlin/studio/kernel"/{Ids,Outcome,Problem,SourceRef,Fold,StoryTime,FlagExpr,Diagnostics}.kt \
    "$model"/{Vocab,FrozenCollections}.kt "$compiler"/lex/{RawLine,Lexer}.kt "$compiler"/ast/{Ast,AstBuilder}.kt \
    "$compiler"/parse/{EpisodeParser,HeaderParser,SimpleParsers,RawItem,SourceIndex,BranchParser,MessageParser,OptionParser}.kt \
    "$compiler/read/TomlSource.kt" "$bind"/{Anchors,FilesReader,PinBinding}.kt "$out/BindingFile.kt" \
    ../P31.02/src/main/kotlin ../P31.03/src/main/kotlin ../P31.03/binding/src ../P31.04/grant/fixture/GrantMode.kt "$compiler"/resolve/{BranchBlocks,SeasonAssembler,PinRegistry,FlagRegistry,NoteBinder,VoicePairing,MediaTags}.kt \
    ../P31.04/grant/src/main/kotlin ../P31.04/binding/fixture/DirectoryModel.kt ../P31.04/binding/src/main/kotlin ../P31.04/directory/src/main/kotlin ../P31.04/src ../P31.04/linked \
    src binding/src/main/kotlin grant/src/main/kotlin linked "${extra[@]}" \
    -d "$out/tests.jar"
java -cp "$out/tests.jar:${cp%:}" org.junit.runner.JUnitCore studio.script.compiler.TranscriptionTest \
    studio.script.compiler.LinkedPaperTest studio.script.compiler.ScanBindingTest \
    studio.script.compiler.LinkedScanTest "${@:4}"
