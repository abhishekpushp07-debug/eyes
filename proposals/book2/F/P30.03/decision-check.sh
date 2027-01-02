#!/usr/bin/env bash
# Run from the checkout root. LIB contains the same jars as real-check.sh.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
: "${LIB:?Set LIB to the local Kotlin compiler, serialization plugin and module/test jars}"
cp=$(printf '%s:' "$LIB"/*.jar)
cp=${cp%:}
compile() {
    java -XX:TieredStopAtLevel=1 -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
        -no-stdlib -no-reflect -jvm-target 17 "$@"
}
plugin="$LIB/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar"
base="$out/base.jar"
compile -cp "$cp" -Xplugin="$plugin" "$root"/{kernel,script/model,script/compiler}/src/main/kotlin -d "$base"
engine="$root/engine/src/main/kotlin/studio/engine"
# Include the VM's query dependencies without the session and phone projection code.
(
    cd "$engine/query"
    sha256sum --check --quiet <<'PINS'
241824ff01768d59c6348c9f90f982766b7a61bbc51c2e76d45022f924e2913d  RevealedInfo.kt
f732bd23c8131e974f95666fd54b22eae65cd3e258e173066c708b41f03f2d1e  ThreadRows.kt
PINS
    sed '4d;151,$d' RevealedInfo.kt > "$out/RevealedInfo.kt"
    head -36 ThreadRows.kt > "$out/ThreadRows.kt"
)
compile -cp "$cp:$base" -Xplugin="$plugin" "$engine"/{Engine.kt,vm,world,save/SaveSerializers.kt} \
    "$out"/{RevealedInfo,ThreadRows}.kt -d "$out/engine.jar"
draft="$root/proposals/book2/F"
compile -Werror -cp "$cp:$base:$out/engine.jar" -Xfriend-paths="$base" \
    "$draft/P30.02/script/model/src/main" "$draft/P30.03/script/compiler/src/main" \
    "$draft/P30.03/real/SceneTools.kt" "$here/decision" -d "$out/test.jar"
java -cp "$cp:$base:$out/engine.jar:$out/test.jar" org.junit.runner.JUnitCore studio.script.compiler.SceneDecisionTest
