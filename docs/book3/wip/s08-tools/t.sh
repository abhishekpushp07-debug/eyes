#!/usr/bin/env bash
# bench tests on the desk: t.sh [filter] ; pictures to scratchpad/p2
cd ${D:-/home/user/eyes}; O=/tmp/claude-0/s/895748381414/scratchpad/p2; mkdir -p $O; rm -f tools/book3/compose/build/surfaces/test-results/test/*bench*.xml
timeout 1500 bash tools/book3/look.sh :surfaces:test --tests "studio.surfaces.bench.${1:-*}" -Pout=$O ${2:-} 2>&1 | tail -${LINES_MAX:-25}
python3 - <<'P'
import glob,re
for f in sorted(glob.glob('tools/book3/compose/build/surfaces/test-results/test/*bench*.xml')):
    s=open(f).read(); print(*re.search(r'<testsuite name="[^"]*?(\w+)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"',s).groups())
    for n,m in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,300})',s): print('  FAIL',n,m)
P
