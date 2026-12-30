#!/usr/bin/env bash
# House rules on the changed Kotlin files only, without Gradle and without the lock: quick.sh [files]. Formats, then prints every finding.
# Not a replacement for the whole detekt: purity, genericity, the API and the rules that need every module still run before a commit.
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
ktlint=/home/user/s10-t/lib/ktlint.jar; detekt=/home/user/s10-t/lib/detekt.jar
rules=/home/user/eyes/build-logic/convention/build/libs/convention.jar
files=("$@"); [ $# = 0 ] && mapfile -t files < <( (git diff --name-only --diff-filter=d "$(git merge-base HEAD origin/book3/joined)"; git ls-files -o --exclude-standard) | grep '\.kt$' | sort -u)
[ ${#files[@]} = 0 ] && { echo "nothing changed"; exit 0; }
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
java -Xmx512m -jar "$ktlint" -F --relative "${files[@]}" 2>&1 | grep -v '^[0-9:. ]*\[main\]' ; a=${PIPESTATUS[0]}
java -Xmx1g -cp "$detekt" io.gitlab.arturbosch.detekt.cli.Main --input "$(IFS=,; echo "${files[*]}")" --config config/detekt/detekt.yml --jvm-target 17 --plugins "$rules" 2>&1 \
  | grep -E '\.kts?:[0-9]+' | sed -E "s#$root/##; s/\x1b\[[0-9;]*m//g; s/ - \[.*\] at / /" | grep -v "^	" | sort -u | head -25; b=${PIPESTATUS[0]}
echo "quick: ${#files[@]} files · ktlint $a · detekt $b"; [ "$a$b" = 00 ]
