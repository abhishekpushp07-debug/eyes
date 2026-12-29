#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
core=$(realpath "$2")
base=$(realpath "$3")
binding=$(realpath "${4:-$base}/script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt")
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
[[ $(git hash-object "$binding") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$binding" < ../P26.11/AnsweredBy.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < Aim.patch
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{Outcome,Problem,SourceRef}.kt \
    "$out/BindingFile.kt" ../P31.03/fixture/{TomlSource,Json}.kt ../P26.11/script/model/src/main/kotlin \
    ../P26.11/script/compiler/src/main/kotlin/studio/script/compiler/bind/ForeseenBinding.kt src -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.{AimBindingTest,ProofAimTest}
