#!/usr/bin/env bash
# The unattended run on the head of this tree, one Gradle at a time, begins nothing after 00:30 UTC. night.sh  → build/night/result.txt
cd "$(git rev-parse --show-toplevel)" || exit 1
out=build/night; mkdir -p $out; say() { echo "$(date -u +%H:%M:%S) $*" | tee -a $out/result.txt; }
late() { [ "$(date -u +%H%M)" -ge 0030 ] && [ "$(date -u +%H%M)" -lt 1200 ]; }
step() { # step <name> <script> <arguments>
  local name=$1 with=$2; shift 2
  late && { say "$name: not begun, it is too late"; return; }
  bash "$with" --continue "$@" > $out/$name.out 2>&1; local log; log=$(grep -oE 'log build/[^ ]*' $out/$name.out | tail -1 | cut -c5-)
  if grep -q 'daemon disappeared\|ProcessExecutionException\|OutOfMemoryError' "$log" 2>/dev/null; then
    say "$name: ended for want of memory, once more with one worker · $(tail -1 $out/$name.out)"; ./gradlew --stop > /dev/null 2>&1
    late && return
    WORKERS=1 bash "$with" --continue "$@" > $out/$name.out 2>&1; log=$(grep -oE 'log build/[^ ]*' $out/$name.out | tail -1 | cut -c5-)
  fi
  say "$name: $(tail -1 $out/$name.out)"
  grep -hE '^[A-Za-z0-9_]+ > .* FAILED$|^\* What went wrong|^> .*failed|^Execution failed|^e: ' "$log" | sort -u | head -40 | sed 's/^/    /' >> $out/result.txt
}
: > $out/result.txt; say "head $(git rev-parse --short HEAD)"
step app tools/book3/g.sh :app:testDebugUnitTest
step surfaces tools/book3/g.sh :surfaces:testDebugUnitTest
step phone tools/book3/g.sh :ui:phone:testDebugUnitTest
step media tools/book3/g.sh :media:testDebugUnitTest
step pure tools/book3/p.sh :kernel:test :script:model:test :script:compiler:test :script:cli:test :engine:test :sim:test :testkit:test
step guards tools/book3/p.sh checkModuleGraph checkPurity checkGenericity checkSecrets apiCheck compileTitles simTitles
step mount tools/book3/g.sh mountCheck ledgerCheck
step ktlint tools/book3/g.sh ktlintCheck
./gradlew --stop > /dev/null 2>&1
# detekt as one task dies of memory: module by module, with the rules of the studio. It only reads.
jar=$(find ~/.gradle/caches/modules-2 -name 'detekt-cli-*-all.jar' | head -1); rules=build-logic/convention/build/libs/convention.jar
classes=$(find . -path '*/build/classes/kotlin/main' -type d | paste -sd:); libs=$(find ~/.gradle/caches/modules-2 -name '*.jar' | grep -E 'kotlinx|junit|tomlj|kotlin-test' | paste -sd:)
for dir in $(git ls-files '*.kt' | grep -E '/src/' | sed -E 's#/src/.*##' | grep -vE '^(tools|build-logic)' | sort -u); do
  late && { say "detekt $dir: not begun, it is too late"; break; }
  JAVA_TOOL_OPTIONS='' _JAVA_OPTIONS='' java -Xmx2g -cp "$jar" io.gitlab.arturbosch.detekt.cli.Main --input "$dir/src" --config config/detekt/detekt.yml --jvm-target 17 \
    --plugins "$rules" --classpath "$jar:$classes:$libs" > $out/detekt.out 2>&1; code=$?
  say "detekt $dir: exit $code · $(grep -cE '^/.*\.kt:[0-9]+' $out/detekt.out) findings"
  grep -E '^/.*\.kt:[0-9]+|^Exception|OutOfMemory' $out/detekt.out | sed "s#$PWD/#    #" | head -20 >> $out/result.txt
done
say "end"
