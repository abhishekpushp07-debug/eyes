#!/usr/bin/env bash
# Drive each real screen on the same installation. A private driver may replace interactive pauses.
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
points=(hub title chat-2000 photo viewer-3d returned)
if [[ ${1:-} == --dry-run ]]; then
    echo "PSS MB at ${points[*]}. Chat 180/220, 3D 260/320, return within 10 MB of start."
    exit 0
fi
tier=${1:-}
[[ "$tier" == floor || "$tier" == reference ]] || { echo "Use floor or reference" >&2; exit 2; }
: "${ANDROID_SERIAL:?Select one physical phone}"
: "${APP_ID:?Supply the installed benchmark package name}"
[[ "$APP_ID" =~ ^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$ ]]
state=$(adb get-state)
emulator=$(adb shell getprop ro.kernel.qemu | tr -d '\r')
[[ "$state" == device && "$emulator" != 1 ]]
out=build/reports/device
mkdir -p "$out"
raw=$(mktemp "$out/pss-XXXXXX")
trap 'unlink "$raw"' EXIT
pid=
for point in "${points[@]}"; do
    if [[ -n ${CHECKPOINT_DRIVER:-} ]]; then
        "$CHECKPOINT_DRIVER" "$point" "$APP_ID"
    else
        read -r -p "Open $point on the phone. Let it settle, then press Enter. " answer
    fi
    current=$(adb shell pidof -s "$APP_ID" | tr -d '\r')
    [[ "$current" =~ ^[1-9][0-9]*$ && ( -z "$pid" || "$pid" == "$current" ) ]] || {
        echo "Process changed or exited" >&2; exit 1;
    }
    pid=$current
    total=$(adb shell dumpsys meminfo "$pid" | tr -d '\r' |
        awk '/TOTAL PSS:/ { if ($3 ~ /^[0-9]+$/) { count++; n=$3 } }
             END { if (count != 1 || n <= 0) exit 1; print n }')
    printf '%s\t%s\n' "$point" "$total" >> "$raw"
done
python3 - "$tier" "$raw" "$out" <<'PY'
from pathlib import Path
import json,sys,tomllib
tier, raw, out=sys.argv[1:]
limits=tomllib.loads(Path('docs/book1/slice.toml').read_text())['budgets'][tier]['maximum']
measurements={key:int(kib)*1024 for key,kib in (line.split() for line in Path(raw).read_text().splitlines())}
if set(measurements) != {'hub','title','chat-2000','photo','viewer-3d','returned'}:
    sys.exit('Six distinct memory observations required')
fail=False
for name, size in measurements.items():
    print(name, size/1_000_000, 'MB')
for name,key in [('chat-2000','chatPssMb'),('viewer-3d','viewerPssMb')]:
    fail |= measurements[name] > limits[key] * 1_000_000
delta=abs(measurements['returned']-measurements['hub'])
print('Absolute return delta',delta/1_000_000,'MB')
(Path(out)/(tier+'-pss.json')).write_text(json.dumps(measurements)+'\n')
sys.exit(int(fail or delta > limits['returnMb'] * 1_000_000))
PY
