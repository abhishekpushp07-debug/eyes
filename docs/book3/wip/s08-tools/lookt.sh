#!/usr/bin/env bash
# Desk run of the bench tests that says "N tests, M failed" for mutate.py. argv: test class names.
r=tools/book3/compose/build/surfaces/test-results/test; rm -f $r/*bench*.xml
a=(); for t in "$@"; do a+=(--tests "studio.surfaces.bench.$t"); done
out=$(bash tools/book3/look.sh :surfaces:test "${a[@]}" 2>&1); code=$?
echo "$out" | grep -E '^[0-9]+:e: ' | sed -E 's/^[0-9]+://'
python3 - "$code" <<'P'
import glob,re,sys
n=f=0
for x in glob.glob('tools/book3/compose/build/surfaces/test-results/test/*bench*.xml'):
    m=re.search(r'tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"',open(x).read()); n+=int(m[1]); f+=int(m[2])+int(m[3])
if n: print(f'{n} tests, {f} failed')
P
exit $code
