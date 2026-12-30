#!/usr/bin/env bash
# House rules on the changed Kotlin files only, without Gradle and without the lock: quick.sh [files]. Formats, then prints every finding.
# Not a replacement for the whole detekt: purity, genericity, the API and the rules that need every module still run before a commit.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
c=/root/.gradle/caches; m=$c/modules-2/files-2.1
ktlint=$(ls $m/com.pinterest.ktlint/ktlint-cli/1.8.0/*/*-all.jar); detekt=$(ls $m/io.gitlab.arturbosch.detekt/detekt-cli/1.23.8/*/*-all.jar)
rules=$(ls -t $c/9.9.4/transforms/*/transformed/original/pure-logic.jar | head -1)
files=("$@"); [ $# = 0 ] && mapfile -t files < <( (git diff --name-only --diff-filter=d "$(git merge-base HEAD origin/book3/joined)"; git ls-files -o --exclude-standard) | grep '\.kt$' | sort -u)
[ ${#files[@]} = 0 ] && { echo "nothing changed"; exit 0; }
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
java -Xmx512m -jar "$ktlint" -F --relative "${files[@]}" 2>&1 | grep -v '^[0-9:. ]*\[main\]' ; a=${PIPESTATUS[0]}
java -Xmx1g -cp "$detekt" io.gitlab.arturbosch.detekt.cli.Main --input "$(IFS=,; echo "${files[*]}")" --config config/detekt/detekt.yml --jvm-target 17 --plugins "$rules" 2>&1 \
  | grep -E '\.kts?:[0-9]+' | sed -E "s#$root/##; s/\x1b\[[0-9;]*m//g; s/ - \[.*\] at / /" | grep -v "^	" | sort -u | head -25; b=${PIPESTATUS[0]}
echo "quick: ${#files[@]} files · ktlint $a · detekt $b"; [ "$a$b" = 00 ]
