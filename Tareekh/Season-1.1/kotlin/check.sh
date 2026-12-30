#!/bin/sh
# Compiles the core and the check with the Kotlin compiler and compares them with the web game. Needs Java 17+ and Kotlin 2.0+.
# With kotlinc on the path:  sh check.sh      With compiler jars:  KOTLIN_LIB=/opt/gradle/lib sh check.sh
set -e
cd "$(dirname "$0")"
OUT="${OUT:-/tmp/tareekh-core}"; rm -rf "$OUT"; mkdir -p "$OUT"
SRC=$(find core/src/main check/src/main -name '*.kt')
if [ -n "$KOTLIN_LIB" ]; then
  java -cp "$KOTLIN_LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -cp "$(ls "$KOTLIN_LIB"/kotlin-stdlib-2*.jar)" -d "$OUT/classes" $SRC
  java -cp "$OUT/classes:$(ls "$KOTLIN_LIB"/kotlin-stdlib-2*.jar)" tareekh.check.CheckKt "${SHARED:-../shared}" "$@"
else
  kotlinc -Werror -include-runtime -d "$OUT/check.jar" $SRC
  java -cp "$OUT/check.jar" tareekh.check.CheckKt "${SHARED:-../shared}" "$@"
fi
