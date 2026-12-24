#!/usr/bin/env bash
# Run only against the dedicated benchmark installation. Use synthetic labels, never player data.
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
if [[ ${1:-} == --dry-run ]]; then
    echo "startup → hub. Baseline → open, receive, reply, send, day, chat scroll, picker, search, compare."
    echo "Rebuild, reinstall, then measure ten cold starts with and ten without the profile."
    exit 0
fi
: "${ANDROID_SERIAL:?Select the benchmark phone or managed emulator}"
: "${PROFILE_ROUTE:?Supply the local selector file described below}"
# PROFILE_ROUTE contains open=..., receive=..., reply=..., send=..., day=..., dayReady=...
# Each value is the synthetic title's text selector, desc:label or wait:label.
# Separate intermediate taps with |. dayReady is the final visible label.
target=${APP_ID:-$(sed -n 's/^studio.applicationId=//p' gradle.properties)}
state=$(adb get-state)
[[ "$target" =~ ^[A-Za-z][a-zA-Z0-9_.]+$ && "$state" == device ]]
args=("-Pstudio.applicationId=$target" "-Pandroid.testInstrumentationRunnerArguments.profileTarget=$target")
route=("-Pandroid.testInstrumentationRunnerArguments.profileTitle=${PROFILE_TITLE:-mini}")
for key in open receive reply send day dayReady; do
    value=$(sed -n "s/^$key=//p" "$PROFILE_ROUTE")
    [[ -n "$value" && "$value" != *$'\n'* ]] || { echo "Missing or duplicate $key" >&2; exit 2; }
    route+=("-Pandroid.testInstrumentationRunnerArguments.$key=$value")
done
mkdir -p build/reports
work=$(mktemp -d build/reports/profiles-XXXXXX)
outputs=benchmark/build/outputs
collect() {
    ./gradlew :app:installBenchmark "${args[@]}"
    touch "$work/marker"
    ./gradlew :benchmark:connectedDebugAndroidTest "${args[@]}" \
        "-Pandroid.testInstrumentationRunnerArguments.class=studio.benchmark.$1" "${@:2}"
}
collect ProfileGenerator "${route[@]}"
python3 - "$work" "$outputs" <<'PY'
from pathlib import Path
import sys
work, output = map(Path, sys.argv[1:])
marker = (work / 'marker').stat().st_mtime_ns
for mode in ('startup', 'baseline'):
    files = [f for f in output.rglob('*' + mode + '-prof*.txt') if f.stat().st_mtime_ns > marker]
    required = ['startup', 'player'] if mode=='baseline' else ['startup']
    for journey in required:
        if not any(('ProfileGenerator_'+journey) in f.name and f.stat().st_size>0 for f in files):
            sys.exit('Missing fresh ' + journey + ' ' + mode + ' report')
    rules = {line for f in files for line in f.read_text().splitlines()
             if line and not line.startswith('#') and 'BenchmarkActivity;' not in line}
    if not rules or not any('Lstudio/' in line for line in rules):
        sys.exit('Missing fresh ' + mode + ' rules')
    dest = work / (mode + '-prof.txt')
    dest.write_text('\n'.join(sorted(rules)) + '\n')
    print(mode, 'rules', len(rules))
PY
mkdir -p app/src/main/baselineProfiles
cp "$work/startup-prof.txt" app/src/main/baselineProfiles/startup-prof.txt
cp "$work/baseline-prof.txt" app/src/main/baseline-prof.txt
collect ProfileStartupBenchmark
python3 - "$work" "$outputs" <<'PY'
from pathlib import Path
import json, statistics, sys
work, output = map(Path,sys.argv[1:])
marker = (work / 'marker').stat().st_mtime_ns
reports = [f for f in output.rglob('*benchmarkData.json') if f.stat().st_mtime_ns > marker]
measurements = [item for f in reports for item in json.loads(f.read_text())['benchmarks']
                if item.get('className')=='studio.benchmark.ProfileStartupBenchmark']
summary = {k+'Rules': len((work / (k+'-prof.txt')).read_text().splitlines()) for k in ('baseline', 'startup')}
for label in ('withProfile','withoutProfile'):
    point, = [b for b in measurements if b['name']==label]
    runs = point['metrics']['timeToInitialDisplayMs']['runs']
    if len(runs)!=10 or not all(0 < ms < float('inf') for ms in runs):
        sys.exit('Invalid cold startup samples')
    summary[label+'Ms'] = statistics.median(runs)
report = json.dumps(summary, indent=2,allow_nan=False)
Path('build/reports/profiles.json').write_text(report+'\n')
print(report)
PY
