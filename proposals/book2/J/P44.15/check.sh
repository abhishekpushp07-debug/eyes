#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
lib=${JARS:?Set JARS to the existing JUnit and Kotlin directory}
skills=${C_SOURCES:?Point C_SOURCES at the three pinned C proposal files by basename}
(cd "$skills" && sha256sum --check --quiet - <<'PINS'
e7a0de26738eef961174c510f28b0d2c9e030ed147e9044a34f60f81136678cc  HelpStats.kt
1984a0491d3cdf3ce4ac51c8af6297ceed2574317ef6873cdd687a9c8b510a54  Interaction.kt
63c5c92ee48cc390a287d49706f3fb482020208d57f3dd133d09e6d5570d6265  Skill.kt
PINS
)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar"
cp="$cp:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx256m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$work")
"${jvm[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
    -jvm-target 17 -Werror -classpath "$cp" -d "$work/classes" engine/src/{main,test}/kotlin \
    "$skills"/{Skill,Interaction,HelpStats}.kt
"${jvm[@]}" -cp "$work/classes:$cp" org.junit.runner.JUnitCore studio.engine.AchievementsTest
