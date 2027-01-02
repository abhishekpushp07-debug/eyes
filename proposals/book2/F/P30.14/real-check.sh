#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
: "${LIB:?Directory with Kotlin compiler, serialization plugin and module/test jars}"
cp=$(printf '%s:' "$LIB"/*.jar)
cp=${cp%:}
compile() {
    java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 "$@"
}
if [[ -z ${BASE:-} ]]; then
    BASE="$out/base.jar"
    compile -classpath "$cp" -Xplugin="$LIB"/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar \
        "$root"/{kernel,script/model,script/compiler}/src/main/kotlin -d "$BASE"
fi
draft="$root/proposals/book2/F"
compile -Werror -classpath "$BASE:$cp" -Xfriend-paths="$BASE" -d "$out/tests" \
    "$draft/P30.02/script/model/src/main" "$draft/P30.03/script/compiler/src/main" \
    "$here/script/compiler/src/main" "$here/real"
java -cp "$out/tests:$BASE:$cp" org.junit.runner.JUnitCore studio.script.compiler.ScenePackTest
