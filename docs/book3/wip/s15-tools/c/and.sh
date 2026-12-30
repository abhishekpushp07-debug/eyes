#!/usr/bin/env bash
# One Android build and only its failures. Run it anywhere inside the repository, for example:
#   and.sh :ui:phone:testDebugUnitTest --tests 'studio.ui.phone.lock.*'      (record pictures: and.sh :ui:phone:recordShots --tests …)
cd "$(git rev-parse --show-toplevel)" || exit 1
export WORKERS=${WORKERS:-2} BOOK3_LOCK=${BOOK3_LOCK:-/tmp/book3-gradle.lock}
mkdir -p build; log=build/and.log; touch build/and.start
${G:-tools/book3/g.sh} "$@" > "$log" 2>&1; grep -E "^[0-9]+[:-]e: |^exit" "$log" | cut -c1-300
python3 - <<'P'
import glob, os, re
start = os.path.getmtime('build/and.start')
for f in glob.glob('**/build/test-results/*/TEST-*.xml', recursive=True):
    if os.path.getmtime(f) < start: continue
    s = open(f).read()
    print(re.search(r'<testsuite name="([^"]+)" tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"', s).groups())
    for m in re.finditer(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,900})[\s\S]*?</failure>', s):
        print('  RED', m[1], '|', m[2][:700])
        print('     ', [l.strip() for l in m[0].splitlines() if 'at studio.' in l][:3])
P
