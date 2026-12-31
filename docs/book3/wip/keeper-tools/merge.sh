#!/usr/bin/env bash
# One crew into the trial tree:  JOIN_AT=<tree> merge.sh s07 <hash>
# Clashes have standing answers for the files that only the keeper or one owner writes. What is left is named: settle it by hand,
# then `git add -A && git commit --no-edit`. Look for forgotten marks afterwards: git grep -nE '^(<<<<<<<|>>>>>>>) '
here=$(cd "$(dirname "$0")" && pwd); cd "${JOIN_AT:?the trial tree}" || exit 1
git merge -q --no-edit -m "chore: Join $1 at $2" -m "[skip ci]" -m "Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01Y1KhxXzYK7HMo5Gqcncbur" "$2" >/tmp/s11-merge.txt 2>&1 && { echo "ok $1 $2"; exit; }
U=$(git diff --name-only --diff-filter=U); [ -n "$U" ] || { cat /tmp/s11-merge.txt; exit 1; }
echo "CONFLICT $1 $2:" $U; left=""
python3 "$here/imports.py" $(echo "$U" | grep "\.kt$") >/dev/null 2>&1
for f in $U; do case $f in
 docs/decisions/ADR-305[12]*|docs/book3/ledger/*) git checkout --theirs -- $f; git add $f;;
 tools/book3/*|*.api|docs/engine-api.md|docs/seams.sha256) git checkout --ours -- $f 2>/dev/null && git add $f || git rm -qf $f;;
 *) grep -qE "^<<<<<<< " $f 2>/dev/null && left="$left $f" || git add $f;; esac; done
[ -n "$left" ] && { echo "  left:$left"; exit 1; }; git commit -q --no-edit && echo "  resolved"
