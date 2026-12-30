#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "$1")
base=$(realpath "$2")
core=${3:-}
if [[ -n $core ]]; then core=$(realpath -e "$core"); fi
binding="$base/script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt"
model="$base/script/model/src/main/kotlin/studio/script/model"
[[ $(git hash-object "$model/ir/Op.kt") == 2edb0a329c7778589d50d28d3babe2b36f7b0fc3 ]]
branches="$base/script/compiler/src/main/kotlin/studio/script/compiler/lower/Branches.kt"
anchors="$base/script/compiler/src/main/kotlin/studio/script/compiler/bind/Anchors.kt"
[[ $(git hash-object "$anchors") == 0a7acdb9b718ad91c3c139b2c36d5ae224c78896 ]]
[[ $(git hash-object "$branches") == 56eb2b3d591b0032fb7daea97921d61f6cef2b52 ]]
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
[[ $(git hash-object "$binding") == 6511bccf12d6628cc5e6a3de8822bf2a61dfbd94 ]]
patch -s --fuzz=0 -o "$out/BindingFile.kt" "$binding" < ../P26.11/AnsweredBy.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < ../P31.03/PaperInput.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < ../P31.08/ScanInput.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < ../P31.14/Aim.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < ../P32.05/Lanes.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < ../P32.07/Lists.patch
patch -s --fuzz=0 "$out/BindingFile.kt" < Viewing.patch
lower=$(dirname "$branches")
ast="$lower/../ast/Ast.kt"
media="$lower/../resolve/MediaTags.kt"
[[ $(git hash-object "$ast") == 57a36da8807954b69f02c7d4136eef7a6baf2dbe ]]
[[ $(git hash-object "$media") == 3d212ea152bcd2980b336fd392a7c1f97cec5465 ]]
[[ $(git hash-object "$lower/LoweringMedia.kt") == 329edf1c3380d58cd3015da4b05d5aba01cafa18 ]]
[[ $(git hash-object "$lower/Direction.kt") == 425eeeab76c944b5572fdcd72a65b322d6d4f308 ]]
[[ $(git hash-object "$lower/LoweringPack.kt") == d37e6bf09a98c827e2d38d28ffd48300eef8b28d ]]
[[ $(git hash-object "$lower/LoweredEpisode.kt") == 8cc315136f2fadd0bd0c7320f2fd8c17636b143d ]]
cp -r fixture "$out/timeline"
cp "$ast" "$media" "$out/timeline/"
{
    echo 'package studio.script.compiler.lower'
    echo 'import studio.kernel.*'
    echo 'import studio.script.model.ir.*'
    sed -n '/internal data class PackTimeline(/,/^)/p' "$lower/LoweringPack.kt"
    sed -n '/public data class OpSourceMap(/,/^)/p; /public data class LoweredEpisode(/,/^)/p' "$lower/LoweredEpisode.kt"
} > "$out/timeline/Timeline.kt"
cp="$core:$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
if [[ -n $core ]]; then
    sources=("$model"/{FrozenCollections,IdSerializers}.kt "$model"/ir/{Body,IrSerializers,Op}.kt ../P31.02/src/main/kotlin)
else
    mkdir "$out/model"
    grep -E '^(package |internal fun )' "$model/FrozenCollections.kt" > "$out/model/FrozenCollections.kt"
    for file in "$model"/ir/{Body,Op}.kt ../P31.02/src/main/kotlin/studio/script/model/ir/Document.kt; do
        sed -E '
            0,/^package /{ /^package /!d; }
            /^import (kotlinx.serialization|.*Serializer$)/d
            s/, ExperimentalSerializationApi::class//
            /@OptIn\(ExperimentalSerializationApi::class\)/d
            /@(EncodeDefault|SerialName)\(/d
            s/@Serializable(\(with = [^)]+\))? *//
            s/@Transient *//
        ' "$file" > "$out/model/${file##*/}"
    done
    sources=("$out/model")
fi
java -Xmx320m -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "$base/kernel/src/main/kotlin/studio/kernel"/{FlagExpr,Ids,StoryTime,SourceRef,Problem,Outcome,Fold}.kt \
    "${sources[@]}" \
    "$branches" "$anchors" "$lower"/{LoweringMedia,Direction}.kt "$out/timeline" "$out/BindingFile.kt" ../P31.03/fixture ../P31.03/src/main/kotlin \
    ../P31.03/binding/src ../P31.04/src/main/kotlin ../P31.04/binding/src/main/kotlin ../P31.08/{src,binding/src} \
    ../P26.11/script/model/src/main/kotlin ../P31.14/src \
    ../P26.11/script/compiler/src/main/kotlin/studio/script/compiler/bind/ForeseenBinding.kt \
    ../P32.05/{src,binding} ../P32.07/{src,binding} ../P32.09/script/model/src/main/kotlin src binding -d "$out/tests.jar"
java -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.{ClockLanesBindingTest,ClockChoiceTest,AimBindingTest,ProofAimTest,ScanBindingTest} \
    studio.script.compiler.{ListsBindingTest,ListChoiceTest,WhileViewingBindingTest,ViewingStageTest} \
    studio.script.compiler.bind.{ScanInputTest,PaperInputTest,AnchorTest}
