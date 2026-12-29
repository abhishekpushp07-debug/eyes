#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to the existing jar directory}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
src=${SOURCES:?Set SOURCES to the four Kotlin files and module policy}
export MODULES="$src/modules.toml"
{
    echo 'import java.io.File'
    sed -n '/^internal fun modulePolicy(/,$p' "$src/CheckModuleGraphTask.kt"
} >"$work/Policy.kt"
core=services/core/src/main/kotlin/studio/services/core
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
    -jvm-target 17 -classpath "$cp" -d "$work/classes" \
    "$work/Policy.kt" build-logic/convention/src/{main,test}/kotlin \
    "$src"/{EpisodeAccess,AccessPolicy}.kt "../P43.02/$core/delivery" "../P43.07/$core/access" \
    ../P43.09/platform/src/main/kotlin "../P44.02/$core/identity/Identity.kt" services/core/src/test/kotlin
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore CheckStoryPathTaskTest studio.services.core.StoryPathTest
