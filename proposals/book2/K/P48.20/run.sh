#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing Kotlin 2.5 and JUnit jars}" && pwd)
mkdir "${2:?fresh output path}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?directory with pinned Ids.kt and TitleManifest.kt}" && pwd)
prior=$(cd "${4:-$root/..}" && pwd)
assets=$prior/P48.07/script/compiler/src/main/kotlin/studio/script/compiler/assets
compiler=$prior/P48.08/script/compiler/src/main/kotlin/studio/script/compiler
model=$root/script/model/src/main/kotlin/studio/script/model
sha256sum -c - <<CHECK
919e47b54ee2cb934d3adead1c24ec99682d3c186c9c78d50e2471145748fe4b  $ref/Ids.kt
895d9856146832db7a67514d3fc5ffdc1b95ffdb3ff81919a89aac56fc946f42  $ref/TitleManifest.kt
2ce3836834c52bb289ee3cf7b5f94635214bca25e9d3f70a94bb51ce96f13489  $assets/ClipFacts.kt
418b3efacebd7c6c8c9d667b55e4d5c9eb275f1df2039f91e004c0ee6c710025  $assets/ClipProvenance.kt
5bee4e507b2ecd3e8e11b72fb61b5d2ba73204ea6ceb31fcadc132f88c1bb35d  $compiler/report/VideoBudget.kt
3818f58f0aa1d871e6775d6860190afd0a504ffbb57b5ea20442a5a785bfb8f0  $compiler/delivery/VideoUnits.kt
CHECK
patch --batch --fuzz=0 -o "$out/manifest.orig" "$ref/TitleManifest.kt" < "$model/TitleManifest.kt.patch"
# Project the pinned constructors only. Serialization and manifest validation require the full build.
{
    echo 'package studio.kernel'
    for id in AssetId TitleId; do
        echo '@JvmInline'
        sed -n "/^public value class $id(/,/^) {/p" "$ref/Ids.kt"
        echo '}'
    done
} > "$out/Ids.kt"
sed '/^@/d; /^import kotlinx.serialization/d' "$model/OpeningFilm.kt" > "$out/OpeningFilm.kt"
{
    echo 'package studio.script.model'
    echo 'import studio.kernel.AssetId'
    echo 'import studio.kernel.TitleId'
    sed -n '/^@ConsistentCopyVisibility/,/^    public fun validate/{
        /^    public fun validate/q
        /@Serializable\|kotlinx.serialization/d
        p
    }
    /^    public fun validate/q' "$out/manifest.orig"
    echo '}'
    echo 'private fun <T> Collection<T>.frozenList() = toList()'
    echo 'class AppDef { companion object { val defaults = emptyList<AppDef>() } }'
    echo 'enum class AttentionMode { FOLLOW }'
    for type in SeasonDef MeterDef CardSeriesDef EventPatternDef; do echo "class $type"; done
    for type in Vocab ProofRules PhoneProfile PacingProfile ToolMisses; do echo "data class $type(val n: Int = 0)"; done
} > "$out/TitleManifest.kt"
jars=$(printf '%s:' "$lib"/*.jar)
cp=${jars%:}
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
     -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out"/*.kt \
    "$assets"/{ClipFacts,ClipProvenance}.kt "$compiler"/{report/VideoBudget,delivery/VideoUnits}.kt \
    "$root/script/compiler/src"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.check.FilmCheckTest
