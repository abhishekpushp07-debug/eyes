#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Existing Kotlin and JUnit jars}" && pwd)
mkdir "${2:?Fresh output directory}"
out=$(cd "$2" && pwd)
exits=${3:?Pass P46.13 ExitReasons.kt}
expected=4e0a01c790e89e396034cecc4da6b901338b7ce9a88a8fca45075f83dd21cde3
if [[ $(sha256sum < "$exits" | cut -d ' ' -f1) != "$expected" ]]; then
    echo "P46.13 ExitReasons.kt must match SHA-256 $expected" >&2
    exit 1
fi
src="$root/app/src"
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=1
    -Xmx250m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
printf '%s\n' 'package fixture' 'class Host' > "$out/Host.kt"
shopt -s globstar nullglob
"${compile[@]}" -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/platform" "$exits"
for variant in release debug; do
    "${compile[@]}" -classpath "$out/platform:$lib/kotlin-stdlib-2.5.0.jar" -d "$out/$variant" \
        "$out/Host.kt" "$src/main"/**/*.kt "$src/$variant"/**/*.kt
done
"${compile[@]}" -classpath "$out/platform:$out/debug:$cp" -Xfriend-paths="$out/debug" \
    -d "$out/test" "$src/testDebug"
"${jvm[@]}" -Dvariants="$out" -cp "$out/test:$out/debug:$out/platform:$cp" \
    org.junit.runner.JUnitCore studio.app.VitalsRehearsalTest
