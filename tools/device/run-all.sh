#!/usr/bin/env bash
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
python3 - <<'PY'
from pathlib import Path
from collections import Counter
import csv, re, sys
docs=Path('docs/book1')
ledger={r['id']:r for r in csv.DictReader(open('docs/ledger.csv'))}
expected={k for k,r in ledger.items() if r['status']=='pending-device' or '[DEV]' in str(r)}
for phase in docs.glob('phase-??.md'):
    for section in re.split('^## ',phase.read_text(),flags=re.M):
        if re.match(r'P\d{2}\.\d{2}\b',section) and '[DEV]' in section:
            expected.add(section[:6])
rows=Counter()
for row in (docs/'pending-device.md').read_text().splitlines():
    if not re.match(r'^\| P\d{2}\.\d{2} ', row):
        continue
    columns=[field.strip() for field in row.strip('|').split('|')]
    if len(columns)!=6 or not all(columns):
        sys.exit('Missing device review field')
    rows[columns[0]]+=1
missing=expected-rows.keys()
unknown=(expected | rows.keys())-ledger.keys()
duplicate=[k for k,v in rows.items() if v!=1]
stale=(rows.keys() & ledger.keys())-expected
if stale:
    sys.exit(f'Stale device inventory rows: {sorted(stale)}')
if missing or unknown or duplicate:
    sys.exit(f'Device inventory mismatch: missing={sorted(missing)}, unknown={sorted(unknown)}, duplicate={duplicate}')
print('Device inventory verified:',len(rows),'rows')
PY
case ${1:-} in
    --check) exit 0 ;;
    --dry-run)
        echo "First run, feel sheet, storage, recovery, renderer, gallery, debug, opening, voice, TalkBack, playtest."
        tools/device/bench-all.sh --dry-run
        tools/device/make-profile.sh --dry-run
        exit 0 ;;
esac
if [[ ! ${1:-} =~ ^(floor|reference)$ ]] ||
   ! [[ $# == 2 || ( $# == 3 && $1 == floor && ${3:-} == --defer-profile ) ]]; then
    echo "Use run-all.sh floor signed.apk [--defer-profile] or run-all.sh reference signed.apk" >&2
    exit 2
fi
: "${ANDROID_SERIAL:?Select one test phone}"
: "${APP_ID:?Specify the release application ID}"
benchmark=${BENCHMARK_APP_ID:-studio.app.measurements}
if [[ "$APP_ID" == "$benchmark" || "$APP_ID" == studio.app.devicetest || "$benchmark" == studio.app.devicetest ||
      "$APP_ID" == studio.app.phonecheck || "$benchmark" == studio.app.phonecheck ]]; then
    echo "Use distinct release, benchmark, recovery and debug packages" >&2
    exit 2
fi
if [[ ${3:-} != --defer-profile ]]; then
    : "${PROFILE_ROUTE:?Supply the private benchmark selectors}"
fi
prompt() {
    echo "Review $1. Keep raw recordings and logs private."
    read -r -p 'Record the result in the private session notes. Type done to continue. ' answer
    [[ "$answer" == done ]] || exit 1
}
tools/device/first-run.sh "$2"
prompt "the listening and haptic checks in tools/device/{feel-sheet,haptics-demo}.md"
./gradlew :platform:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=studio.platform.AndroidFileSpaceTest
prompt "P10.18 backup and restore on a disposable test installation only"
tools/device/kill-test.sh
tools/device/test-3d.sh
prompt "the separate debug install and visible library (P01.06, P13.01), gallery, debug launches and robot, chat gestures, opening, first proof and three voice speeds"
prompt "tools/device/talkback-script.md"
export APP_ID="$benchmark"
tools/device/bench-all.sh "$1"
# Both tiers must be timed before profile generation changes tracked source files.
if [[ ${3:-} == --defer-profile ]]; then
    echo "P25.06 pending. Run the reference tier on the same revision to generate and measure profiles."
    prompt "the floor results. Save build/reports/device/first-run.json privately before the reference run"
else
    tools/device/make-profile.sh
    prompt "the device report, private notes, one internal playtest (docs/book1/playtest-sheet.md) and owner decision"
fi
