#!/usr/bin/env bash
# Behind join.sh: ktlint whole, then detekt module by module. Begins nothing after 00:30 UTC. Changes no file.
cd /home/user/eyes || exit 1
out=build/book3-whole; sum=$out/summary.txt
while pgrep -f scratchpad/join.sh >/dev/null; do sleep 20; done
late() { local n=$((10#$(date -u +%H%M))); [ $n -ge 30 ] && [ $n -lt 1200 ]; }
late && { echo "nothing begun after 00:30 UTC: ktlint, detekt" | tee -a $sum; exit 0; }
WORKERS=1 tools/book3/g.sh ktlintCheck --continue > $out/ktlint.txt 2>&1; echo "== ktlintCheck: exit $?, ended $(date -u +%H:%M) UTC" | tee -a $sum
jar() { find ~/.gradle/caches/modules-2 -name "$1" | head -1; }
detekt=$(jar 'detekt-cli-*-all.jar'); rules=$(ls build-logic/convention/build/libs/convention.jar)
classes=$(find . -path '*/build/classes/kotlin/main' -type d | paste -sd:); libs=$(find ~/.gradle/caches/modules-2 -name '*.jar' | grep -E 'kotlinx|junit|tomlj|kotlin-test' | paste -sd:)
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
for m in $(git ls-files '*.kt' | grep -vE '^(tools|build-logic)/' | grep -oE '^.*/src/' | sed 's#/src/##' | sort -u); do
  late && { echo "nothing begun after 00:30 UTC: detekt from $m on" | tee -a $sum; exit 0; }
  files=$(git ls-files "$m/src/*.kt" | paste -sd,); log=$out/detekt-${m//\//-}.txt
  java -Xmx2g -cp "$detekt" io.gitlab.arturbosch.detekt.cli.Main --input "$files" --config config/detekt/detekt.yml --jvm-target 17 \
    --plugins "$rules" --classpath "$detekt:$classes:$libs" > "$log" 2>&1; c=$?
  echo "== detekt $m: exit $c, $(grep -cE '^/.*\.kt:[0-9]+' "$log") findings" | tee -a $sum
done
echo "files changed by the run: $(git status --short | wc -l)" | tee -a $sum
echo "NIGHT ENDED $(date -u +%H:%M) UTC" | tee -a $sum
