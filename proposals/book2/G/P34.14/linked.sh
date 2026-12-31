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
source="$compiler/bind/BindingFile.kt"
[[ $(git hash-object "$source") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$source" < StageLocks.patch
cp=$(printf '%s:' "$lib"/{kotlin-stdlib-2.5.0,junit-4.13.2,hamcrest-core-1.3,tomlj-2.2.0,kotlinx-serialization-{core,json}-jvm-1.13.0}.jar)
java -Xmx384m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "${cp%:}" "$base/kernel/src/main/kotlin/studio/kernel"/{Outcome,Problem,SourceRef,FlagExpr,Ids,StoryTime}.kt \
    "$model"/{FrozenCollections,IdSerializers}.kt "$model"/ir/{ArgumentTargets,Target,Body,Op,Interaction,IrSerializers}.kt \
    "$compiler"/{ast/Ast,lex/RawLine,parse/HeaderParser,parse/OptionParser}.kt \
    "$compiler/read/TomlSource.kt" "$out/BindingFile.kt" src engine/src linked "${extra[@]}" -d "$out/tests.jar"
java -cp "$out/tests.jar:${cp%:}" org.junit.runner.JUnitCore studio.script.compiler.LockStageBindingTest \
    studio.script.compiler.StageReaderTest studio.script.compiler.ResolvedLocksTest "${@:4}"
