#!/usr/bin/env bash
# lint.sh <kt files…>: the repo's ktlint and detekt on just these files. Studio's own detekt rules need build-logic (AGP), so those stay for S11.
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
main=$(git rev-parse --path-format=absolute --git-common-dir)/../build/pure; root=$(git rev-parse --show-toplevel); cd "$root" || exit 1
[ $# = 0 ] && set -- $( { git diff --name-only --diff-filter=d origin/book3/joined; git ls-files -o --exclude-standard; } | grep '\.kt$' | sort -u)
set -- $(realpath "$@" 2>/dev/null); [ $# = 0 ] && { echo "nothing to lint"; exit 0; }
java -jar "$main/ktlint.jar" --editorconfig=.editorconfig ${FIX:+-F} "$@" 2>&1 | grep -v INFO | head -${N:-40}; a=${PIPESTATUS[0]}
grep -vE '^studio' config/detekt/detekt.yml >/dev/null
python3 - "$main/detekt.yml" <<'P'
import re,sys
s=open('config/detekt/detekt.yml').read()
s=re.split(r'(?m)^(?=\S)',s); open(sys.argv[1],'w').write(''.join(b for b in s if not re.match(r'studio',b,re.I)))
P
java -jar "$main/detekt.jar" --config "$main/detekt.yml" --jvm-target 17 --input "$(IFS=,; echo "$*")" 2>&1 | grep -E '\.kt:|Error|Exception|not exist' | head -${N:-40}; b=${PIPESTATUS[0]}
echo "ktlint $a detekt $b · $# files"; exit $((a+b))
