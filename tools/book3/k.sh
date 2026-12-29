#!/usr/bin/env bash
# Compiles files of an Android module that import neither Android nor Compose, against the pure modules, and runs their tests.
#   tools/book3/k.sh surfaces/src/main/kotlin/studio/surfaces/unlock/PadState.kt surfaces/src/test/kotlin/studio/surfaces/unlock/PadStateTest.kt
#   tools/book3/k.sh lint <files>      ktlint and detekt on any files, Compose too (rules that need Android's types stay silent); fix = lint, and ktlint repairs what it can
# Run tools/book3/p.sh :engine:jar :testkit:jar ktlintCheck once before. It proves the logic, not the module: that stays pending-build.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
c=~/.gradle/caches/modules-2/files-2.1
jar() { ls "$c/$1/$2/$3"/*/*"$3.jar" | head -1; }
v() { sed -n "s/^$1 = \"\(.*\)\"/\1/p" gradle/libs.versions.toml; }
k=$(v kotlin); co=$(v coroutines); se=$(v serialization)
own=$(jar org.jetbrains.kotlin kotlin-compiler-embeddable "$k")
for n in kotlin-stdlib kotlin-script-runtime kotlin-daemon-embeddable; do own+=:$(jar org.jetbrains.kotlin $n "$k"); done
own+=:$(ls $c/org.jetbrains.kotlin/kotlin-reflect/*/*/kotlin-reflect-[0-9]*[0-9].jar | tail -1):$(jar org.jetbrains.kotlinx kotlinx-coroutines-core-jvm "$co")
own+=:$(ls $c/org.jetbrains/annotations/*/*/annotations-*[0-9].jar | tail -1)
lib=$(jar org.jetbrains.kotlin kotlin-stdlib "$k"):$(jar org.jetbrains.kotlin kotlin-test "$k"):$(jar org.jetbrains.kotlin kotlin-test-junit "$k")
lib+=:$(jar junit junit "$(v junit)"):$(ls $c/org.hamcrest/hamcrest-core/1.3/*/hamcrest-core-1.3.jar)
lib+=:$(jar org.jetbrains.kotlinx kotlinx-coroutines-core-jvm "$co"):$(jar org.jetbrains.kotlinx kotlinx-coroutines-test-jvm "$co")
lib+=:$(jar org.jetbrains.kotlinx kotlinx-collections-immutable-jvm "$(v immutable)")
for n in core json; do lib+=:$(jar org.jetbrains.kotlinx kotlinx-serialization-$n-jvm "$se"); done
for m in kernel script/model engine testkit; do lib+=:$(ls $m/build/libs/*.jar | head -1); done
if [ "$1" = lint ] || [ "$1" = fix ]; then
  fix=(); [ "$1" = fix ] && fix=(--format)
  shift; files=$(IFS=,; echo "$*")
  # Without a name ktlint takes the whole repository, and fix would rewrite every crew's files.
  [ $# -gt 0 ] || { echo "name the files"; exit 2; }
  java -cp "$(ls $c/com.pinterest.ktlint/ktlint-cli/*/*/*-all.jar | tail -1)" com.pinterest.ktlint.Main --editorconfig=.editorconfig "${fix[@]}" "$@" 2>&1 | grep -v _OPTIONS | sed "s#$root/##" | head -30; a=${PIPESTATUS[0]}
  d=$(ls $c/io.gitlab.arturbosch.detekt/detekt-cli/*/*/*-all.jar | tail -1)
  java -cp "$d" io.gitlab.arturbosch.detekt.cli.Main --config config/detekt/detekt.yml --plugins tools/book3/pure/logic/build/libs/pure-logic.jar \
    --jvm-target 17 --classpath "$d:$lib" --input "$files" 2>&1 | grep -E '^/.*\[[A-Za-z]+\]$' | sed "s#$root/##" | head -30; b=${PIPESTATUS[0]}
  echo "ktlint $a · detekt $b"; exit $((a | b))
fi
out=$(mktemp -d); trap 'rm -rf "$out"' EXIT; mkdir "$out/main" "$out/test"
compile() {   # <folder> <class path> <options and files>
  java -cp "$own" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -cp "$2" -d "$out/$1" -jvm-target 17 -progressive -Werror "${@:3}" 2>&1 |
    grep -v 'JAVA_TOOL_OPTIONS\|_JAVA_OPTIONS'
  [ "${PIPESTATUS[0]}" = 0 ] || { echo "exit 1 · $1 did not compile"; exit 1; }
}
main=(); test=(); for f in "$@"; do case $f in */src/test/*) test+=("$f");; *) main+=("$f");; esac; done
compile main "$lib" -Xexplicit-api=strict "${main[@]}"
[ ${#test[@]} = 0 ] || compile test "$out/main:$lib" -Xfriend-paths="$out/main" "${test[@]}"
tests=$(cd "$out/test" && find . -name '*Test.class' | sed 's#^\./##;s#/#.#g;s#\.class$##')
[ -n "$tests" ] || { echo "exit 0 · compiled, no test"; exit 0; }
java -cp "$out/test:$out/main:$lib" org.junit.runner.JUnitCore $tests 2>&1 | grep -E '^(OK|Tests run|[0-9]+\) )|Error|Exception|^median|^measured' | head -40
