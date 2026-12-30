#!/usr/bin/env bash
# Formats and checks only the Kotlin files changed since the last commit (LINT_BASE=<commit> for more), in the current worktree.
# The project's own rules are in the jar that any Gradle run builds. Never build-logic or tools: they belong to others.
cd "$(git rev-parse --show-toplevel)" || exit 1
K=$(find ~/.gradle -name 'ktlint-cli-*all.jar' | head -1); D=$(find ~/.gradle -name 'detekt-cli-*all.jar' | head -1)
R=$(ls build-logic/convention/build/libs/convention.jar tools/book3/pure/logic/build/libs/*.jar 2>/dev/null | head -1)
files=$( (git diff --name-only --diff-filter=d "${LINT_BASE:-HEAD}"; git ls-files -o --exclude-standard) | grep '\.kt$' | grep -vE '^(tools|build-logic)/' | sort -u)
[ -z "$files" ] && { echo "nothing changed"; exit 0; }
java -Xmx1g -jar "$K" -F --editorconfig=.editorconfig $files 2>&1 | grep -v '^Picked up\|INFO\|WARN' | sort -u | head -30 &
java -Xmx1g -jar "$D" --config config/detekt/detekt.yml --jvm-target 17 ${R:+--plugins $R} --input "$(echo $files | tr ' ' ',')" 2>&1 | grep '\.kt:' | sort -u | head -30 &
wait; echo "lint done: $(echo "$files" | wc -l) files"
