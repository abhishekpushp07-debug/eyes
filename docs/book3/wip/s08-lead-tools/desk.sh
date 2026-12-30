#!/usr/bin/env bash
# The bench tests on the desk, from any worktree of ours: desk.sh [ClassName ...]. Pictures go to <worktree>/build/desk-pictures. Prints failures and "N tests, M failed".
root=$(git rev-parse --show-toplevel) && cd "$root" || exit 1
r=tools/book3/compose/build/surfaces/test-results/test; rm -f $r/*bench*.xml
[ $# = 0 ] && set -- '*'
a=(); for t in "$@"; do a+=(--tests "studio.surfaces.bench.$t"); done
out=$(bash tools/book3/look.sh :surfaces:test "${a[@]}" -Pout="$root/build/desk-pictures" 2>&1); code=$?
echo "$out" | grep -E '^[0-9]+:e: |^w: |^exit' | sed -E 's/^[0-9]+://' | head -20
python3 - <<'P'
import glob,re
n=f=0
for x in sorted(glob.glob('tools/book3/compose/build/surfaces/test-results/test/*bench*.xml')):
    s=open(x).read(); m=re.search(r'tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"',s); n+=int(m[1]); f+=int(m[2])+int(m[3])
    for name,why in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,260})',s): print('  FAIL',x.split('.')[-2],name,'·',why)
if n: print(f'{n} tests, {f} failed')
P
exit $code
