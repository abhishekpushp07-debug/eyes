#!/bin/bash
set -eu
cd "$(dirname "$0")"
node --test tools/regions/tests/regions.test.js
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
printf 'package studio.kernel\nenum class ProblemCode { BIND_REGION_BOUNDS, BIND_REGION_OVERLAP }\n' >"$out/ProblemCode.kt"
cat >"$out/Region.kt" <<'KT'
package studio.script.compiler.bind
data class Region(val id: String, val shape: String, val coords: List<Double>, val altLabel: String?)
KT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$out/classes" \
  "$GEOMETRY" "$out/Region.kt" "$out/ProblemCode.kt" src/test/kotlin
java -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.bind.RegionVectorsTest
