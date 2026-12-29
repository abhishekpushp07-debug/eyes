#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=${ROOT:-.}
cards="${SURFACES_ROOT:-$root}/surfaces/src/main/kotlin/studio/surfaces/card"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar)
java -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/classes" "$cards"/{DecisionSheet,HeavyChoice}.kt "$here/surfaces"
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.surfaces.SceneChoiceTest
