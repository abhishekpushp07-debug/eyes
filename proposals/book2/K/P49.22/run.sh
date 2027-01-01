#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?existing jars}" && pwd)
mkdir "${2:?fresh output}"
out=$(cd "$2" && pwd)
ref=$(cd "${3:?pinned source root}" && pwd)
for path in app/build.gradle.kts ui/hub/build.gradle.kts app/src/test/kotlin/studio/app/ReleaseAuditTest.kt; do
    mkdir -p "$out/$(dirname "$path")"
    cp "$ref/$path" "$out/$path"
    patch --batch --forward --fuzz=0 -d "$out" -p1 < "$here/$path.patch"
done
bash "$here/verification/variants.sh" "$out/app/build.gradle.kts" > "$out/RehearsalVariantTest.kt"
jars=$(printf '%s:' "$lib"/*.jar)
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
compile=("${jvm[@]}" -cp "${jars%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
    -Werror -no-reflect -no-stdlib -jvm-target 17)
if [[ ${4:-} == variants ]]; then
    "${compile[@]}" -classpath "${jars%:}" -d "$out/test" "$out/RehearsalVariantTest.kt"
    "${jvm[@]}" -cp "$out/test:${jars%:}" org.junit.runner.JUnitCore verification.RehearsalVariantTest
    exit 0
fi
# Compile each plain File action verbatim. The surrounding Gradle wiring is checked separately.
{
    echo 'package verification'
    echo 'import java.io.File'
    imports='^import java\.nio\.file\.'
    cmp <(grep "$imports" "$out/app/build.gradle.kts") <(grep "$imports" "$out/ui/hub/build.gradle.kts")
    grep "$imports" "$out/app/build.gradle.kts"
    for pair in 'app JumpLink' 'ui/hub RehearsalStrip'; do
        read -r module name <<< "$pair"
        echo "fun stage$name(input: File, output: File) {"
        # Fixtures use the patched build/generated/rehearsal/<name> layout.
        echo "    val buildRoot = output.parentFile.parentFile.parentFile"
        echo "    val projectRoot = buildRoot.parentFile"
        sed -n "/^val stage$name = tasks.register(/,/^}/p" "$out/$module/build.gradle.kts" |
            sed -n '/^    doLast {$/,/^    }$/ { /^        /p; }'
        echo '}'
    done
} > "$out/Stage.kt"
# Only the disposable child uses this copy. Halt after the stream closes, before the atomic move.
sed -e 's/^fun stage/fun interrupt/' \
    -e '/^            Files.move(partial, staged.toPath(), ATOMIC_MOVE)$/i\            Runtime.getRuntime().halt(73)' \
    "$out/Stage.kt" > "$out/Interrupt.kt"
test "$(grep -Fc 'Runtime.getRuntime().halt(73)' "$out/Interrupt.kt")" = 2
mkdir -p "$out/app/src/rehearsal"
cp "$here/app/src/rehearsal/AndroidManifest.xml" "$out/app/src/rehearsal/"
link="$here/../P49.06/app/src/dev/kotlin/studio/app/dev/JumpLink.kt"
strip="$here/../P49.10/ui/hub/src/debug/kotlin/studio/ui/hub/dev/RehearsalStrip.kt"
mkdir -p "$out/recovery/src"
cp "$link" "$strip" "$here/ui/hub/src/rehearsal/kotlin/studio/ui/hub/dev/RehearsalBuild.kt" "$out/recovery/src/"
"${compile[@]}" -Xexplicit-api=strict -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/hub" \
    "$here/ui/hub/src/rehearsal" "$link" "$strip"
# Attribute every emitted class to Jump.kt without guessing from file or class name prefixes.
"${compile[@]}" -classpath "$lib/kotlin-stdlib-2.5.0.jar" -d "$out/deps" \
    "$here/../P49.04/script/cli/src/main/kotlin/studio/script/cli/Play.kt" \
    "$here/../P49.05/sim/src/main/kotlin/studio/sim/route/RouteFinder.kt"
"${compile[@]}" -Xfriend-paths="$out/deps" -classpath "$out/deps:$lib/kotlin-stdlib-2.5.0.jar" -d "$out/jump" \
    "$here/../P49.06/script/cli/src/main/kotlin/studio/script/cli/Jump.kt"
"${compile[@]}" -classpath "$out/hub:${jars%:}" -d "$out/test" \
    "$here/app/src/test" "$here/ui/hub/src/testRehearsal" "$here/verification" "$out/Stage.kt" "$out/Interrupt.kt" \
    "$out/RehearsalVariantTest.kt"
"${jvm[@]}" -Drehearsal.work="$out" -Drehearsal.stdlib="$lib/kotlin-stdlib-2.5.0.jar" \
    -cp "$out/test:$out/hub:$out/jump:$out/deps:${jars%:}" org.junit.runner.JUnitCore \
    studio.ui.hub.RehearsalBuildTest verification.RehearsalArtifactTest verification.RehearsalStageTest \
    verification.RehearsalVariantTest verification.RehearsalRecoveryTest
