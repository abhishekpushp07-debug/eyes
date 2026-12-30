#!/usr/bin/env bash
# exam.sh <command ..>: lays the script side of P58.08 (book3/s06) and ExamWalkTest over a clean tree, runs the command, puts all back.
#   docs/book3/wip/s15-tools/exam.sh bash tools/book3/p.sh :script:compiler:test --tests '*ExamWalkTest'
cd "$(git rev-parse --show-toplevel)" && [ -z "$(git status --short)" ] || { echo "the tree is not clean"; exit 1; }
trap 'git checkout -q -- . && git clean -fdq script' EXIT
low=script/compiler/src/main/kotlin/studio/script/compiler/lower/Lowering.kt
git diff 0cb4cabd2 origin/book3/s06 -- script ":!$low" | git apply || exit 1
sed -i 's/^import studio.script.compiler.bind.forwardedCount/import studio.script.compiler.bind.fileDeclarations\n&/
  s/ScriptLines(Anchors(season, episode), /ScriptLines(Anchors(season, episode, source.fileDeclarations().getOrNull()), /' $low
tail -n +2 docs/book3/wip/s15-b-exam.patch | git apply || exit 1
"$@"
