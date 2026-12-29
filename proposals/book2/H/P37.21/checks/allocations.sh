#!/usr/bin/env bash
# From the checkout root. Insert an observer only in a disposable copy of the viewer.
set -eu
p=proposals/book2/H
sourceFile=${PAIR_SOURCE:-$p/P37.14/src/main/kotlin/studio/apps/evidence/object/ObjectPair.kt}
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
awk '
    /private fun allocate\(bytes: Long\): ByteArray\? = try \{/ {
        print "        var beforeAllocate: (Long, Long) -> Unit = { _, _ -> }"
        hooks++
    }
    /^[[:space:]]*ByteArray\(bytes.toInt\(\)\)$/ {
        print "            beforeAllocate(bytes, reserved)"
        sites++
    }
    { print }
    END { if (hooks != 1 || sites != 1) { print "Unexpected viewer allocation path" > "/dev/stderr"; exit 1 } }
' "$sourceFile" > "$out/ObjectPair.kt"
lib=${LIB:-$PWD/lib}
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$lib/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" -d "$out/classes" "$p"/P37.{05,06,13,16,18}/src/main "$out/ObjectPair.kt" \
    "$p/P37.21/src/test" "$p/P37.21/checks/SwapAllocationTest.kt"
java -XX:-UsePerfData -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.app.SwapAllocationTest
