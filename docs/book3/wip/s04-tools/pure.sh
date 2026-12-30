#!/usr/bin/env bash
# Crew S04: compile and test the pure modules without Gradle while Google's Maven is closed.
#   pure.sh build <module>...             kernel script/model engine script/compiler sim testkit media/video
#   pure.sh test <module> <TestClass>...  compiles what is stale, then runs the classes (no class: all of the module)
#   pure.sh lint <files or folders>
set -u
root=$(git rev-parse --show-toplevel) || exit 1; L=/opt/s04/lib; O=$root/build/pure; mkdir -p "$O"
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
J="java -XX:-UsePerfData -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xshare:auto -Xmx1500m -XX:ReservedCodeCacheSize=256m"
KC=$(ls $L/kotlin-{compiler-embeddable,stdlib,script-runtime,reflect,daemon-embeddable,build-tools-api}-*.jar $L/trove4j*.jar $L/annotations*.jar $L/kotlinx-coroutines-core-jvm*.jar | paste -sd:)
RT=$(ls $L/*.jar | grep -vE 'embeddable|build-tools|trove4j' | paste -sd:)
SER=$(ls $L/kotlin-serialization-compiler-plugin*.jar)
deps() { case $1 in
  kernel) ;; script/model) echo kernel ;; engine) echo kernel script/model ;; script/compiler) echo kernel script/model ;;
  sim) echo kernel script/model engine script/compiler ;; testkit) echo kernel ;;
  script/cli) echo kernel script/model engine script/compiler sim panel ;; panel) echo kernel script/model engine ;; media/video) echo kernel script/model stubs ;; stubs) ;;
  *) echo "unknown module $1" >&2; exit 2 ;; esac; }
srcs() { # module main|test
  case $1 in
    stubs) echo /opt/s04/stubs ;;
    media/video) if [ $2 = main ]; then for d in api fake time opening host/rules; do echo $root/$1/src/main/kotlin/studio/media/video/$d; done; else echo "$root/$1/src/test/kotlin"; fi ;;
    *) echo "$root/$1/src/$2/kotlin" ;; esac; }
compile() { # module kind cp friend
  local m=$1 k=$2 cp=$3 friend=${4:-} out=$O/$1/$2 files; files=$(for d in $(srcs $m $k); do [ -d $d ] && find $d -name '*.kt' -not -path '*/test/*/exo/*'; done | sort)
  [ -n "$files" ] || { mkdir -p $out; return 0; }
  local sum; sum=$( (cat $files; echo "$files"; for c in ${cp//:/ }; do [ -d $c ] && [ $c != $out ] && cat $c.sum 2>/dev/null; done) | sha1sum | cut -c1-40)
  [ "$(cat $out.sum 2>/dev/null)" = "$sum" ] && return 0
  rm -rf $out $out.sum; mkdir -p $out
  local extra=(); [ $k = main ] && [ $m != stubs ] && extra=(-Xexplicit-api=strict -Werror); [ -n "$friend" ] && extra+=("-Xfriend-paths=$friend")
  $J -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -progressive -Xjsr305=strict \
    -module-name "$(echo $m|tr / _)_$k" "-Xplugin=$SER" -opt-in=kotlin.RequiresOptIn "${extra[@]}" -cp "$cp:$RT" -d $out $files 2>&1 | grep -vE '^(warning|info): (unable|the)' | head -${LINES_MAX:-40}
  [ ${PIPESTATUS[0]} = 0 ] && ls $out/META-INF/*.kotlin_module >/dev/null 2>&1 && echo $sum > $out.sum || { echo "FAILED compile $m $k"; return 1; }
}
main_cp() { local c=$O/$1/main; for d in $(deps $1); do c=$c:$O/$d/main; done; [ -d $root/$1/src/main/resources ] && c=$c:$root/$1/src/main/resources; echo $c; }
# Modules that do not see each other compile at the same time.
build() { exec 8>$O/lock; flock 8; local want=" $(deps $1) $1 $2 " step d; for step in "kernel stubs" script/model "engine script/compiler testkit media/video" "sim panel" script/cli; do
    local pids=(); for d in $step; do case $want in *" $d "*) compile $d main "$(main_cp $d)" & pids+=($!) ;; esac; done
    for d in "${pids[@]}"; do wait $d || exit 1; done; done; }
# One at a time on this computer, beside the one Gradle build: more than that ran it out of memory once.
# Reading for style needs little memory and has a line of its own.
if [ "${1:-}" = lint ]; then exec 7>/tmp/s04-lint.lock; J="${J/-Xmx1500m/-Xmx700m}"; else exec 7>/tmp/s04-pure.lock; fi; flock 7
case ${1:-} in
  build) shift; for m in "$@"; do build $m '' && echo "ok $m"; done ;;
  test) m=$2; shift 2; build $m testkit; cp=$(main_cp $m):$O/testkit/main
    compile $m test "$cp" "$O/$m/main" || exit 1
    if [ $# = 0 ]; then set -- $(cd $root/$m/src/test/kotlin && grep -rl --exclude-dir=exo '@Test' . | sed 's|^\./||;s|\.kt$||;s|/|.|g'); fi
    cd $root/$m && res=$root/$m/src/test/resources && $J ${JVM_ARGS:-} -cp "$O/$m/test:$cp:$res:$RT" org.junit.runner.JUnitCore "$@" 2>&1 | grep -vE '^\s+at (org.junit|java.base|jdk|kotlin\.test)' | head -${LINES_MAX:-60}; exit ${PIPESTATUS[0]} ;;
  lint) shift; f=$(for x in "$@"; do find $x -name '*.kt' -o -name '*.kts' -path "$x"; done | sort -u); $J -jar /opt/s04/lint/ktlint.jar --log-level=error --relative ${FMT:+--format} $f 2>&1 | head -40 & [ -z "${FMT:-}" ] || wait
    $J -jar /opt/s04/lint/detekt.jar --config /opt/s04/lint/detekt.yml --jvm-target 17 --input "$(echo $f | tr ' ' ',')" 2>&1 | grep -vE "^(Overall|Successfully|$)|debt|Picked" | grep -v MagicNumber\ - | sed "/^Complexity Report/,\$d" | head -40; wait; echo lint-end ;;
  *) sed -n 2,5p $0 ;;
esac
