# j.sh crew commit: merge, with the standing answers for files that only the keeper or one owner writes
cd ${JOIN_AT:-/home/user/join}; T=/tmp/claude-0/s/762159047412/scratchpad
git merge -q --no-edit -m "chore: Join $1 at $2 [skip ci]" $2 >$T/m.txt 2>&1 && { echo "ok $1 $2"; exit; }
U=$(git diff --name-only --diff-filter=U); echo "CONFLICT $1 $2:" $U; left=""
python3 $T/imports.py $(echo "$U" | grep "\.kt$") >/dev/null 2>&1
for f in $U; do case $f in
 docs/decisions/ADR-305[12]*|docs/book3/ledger/*|docs/book3/phase-52.md) git checkout --theirs -- $f; git add $f;;
 tools/book3/*|*.api|docs/engine-api.md|docs/seams.sha256) git checkout --ours -- $f 2>/dev/null && git add $f || git rm -qf $f;;
 *) grep -qE "^<<<<<<< " $f 2>/dev/null && left="$left $f" || git add $f;; esac; done
[ -n "$left" ] && { echo "  left:$left"; exit 1; }; git commit -q --no-edit && echo "  resolved"
