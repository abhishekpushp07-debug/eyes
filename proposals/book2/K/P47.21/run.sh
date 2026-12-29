#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the existing Kotlin and JUnit jars directory}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
probe=${3:?Pass the technical pin Probe.kt}
test "$(sha256sum < "$probe" | cut -d ' ' -f1)" = 555d607ae21836ef5b54c1024739be6e1ca7aea78d0bf3ed543dd898e1e49ed0
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -XX:TieredStopAtLevel=1
    -Xmx250m -Djava.io.tmpdir="$out")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$probe" "$root/render/scene3d/src"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.render.scene3d.Scene3dPolicyTest
