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
# Keep the old report for diagnosis, away from the result of this attempt.
report=build/reports/profiles.json
if [[ -L "$report" || ( -e "$report" && ! -f "$report" ) ]]; then
    echo "Expected a regular profile report" >&2
    exit 1
fi
if [[ -f "$report" ]]; then mv "$report" "$work/previous.json"; fi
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
import re
import sys

# A type in another method's arguments is not evidence that a Studio method ran.
path = r'[\w$-]+(?:/[\w$-]+)*'
owner = rf'Lstudio/{path};'
value = rf'\[*(?:[ZBSCIJFD]|L{path};)'
method_name = r'(?:[\w$-]+|<init>|<clinit>)'
method = rf'([HSP]{{1,3}}){owner}->{method_name}\((?:{value})*\)(?:V|{value})'
studio_rule = re.compile(rf'{owner}|{method}')

def studio_owner(line):
    match = studio_rule.fullmatch(line)
    if match is None:
        return False
    flags = match.group(1) or ''
    return len(set(flags)) == len(flags)

work, output = map(Path, sys.argv[1:])
marker = (work / 'marker').stat().st_mtime_ns
for mode in ('startup', 'baseline'):
    files = [f for f in output.rglob('*' + mode + '-prof*.txt') if f.stat().st_mtime_ns > marker]
    required = ['startup', 'player'] if mode=='baseline' else ['startup']
    rules = set()
    for journey in required:
        name = f'ProfileGenerator_{journey}-{mode}-prof'
        pattern = re.compile(rf'(^|[._-]){name}(?:-[0-9-]+)?\.txt$')
        reports = [f for f in files if pattern.search(f.name) and f.is_file()]
        lines = (line.strip() for f in reports for line in f.read_text().splitlines())
        usable = {line for line in lines if line and not line.startswith('#') and 'BenchmarkActivity;' not in line}
        if not any(studio_owner(line) for line in usable):
            sys.exit('Missing fresh ' + journey + ' ' + mode + ' rules')
        rules.update(usable)
    dest = work / (mode + '-prof.txt')
    dest.write_text('\n'.join(sorted(rules)) + '\n')
    print(mode, 'rules', len(rules))
PY
mkdir -p app/src/main/baselineProfiles
# The second install needs both new profiles. Restore the exact prior inputs if it or timing fails.
profiles=(app/src/main/baselineProfiles/startup-prof.txt app/src/main/baseline-prof.txt)
for path in "${profiles[@]}"; do
    if [[ -f "$path" ]]; then cp -p "$path" "$work/old-${path##*/}"; fi
done
restore() {
    for path in "${profiles[@]}"; do
        backup="$work/old-${path##*/}"
        if [[ -f "$backup" ]]; then
            cp -p "$backup" "$path"
        elif [[ -f "$path" ]]; then
            unlink "$path"
        fi
    done
}
trap restore EXIT
for path in "${profiles[@]}"; do cp "$work/${path##*/}" "$path"; done
collect ProfileStartupBenchmark
python3 - "$work" "$outputs" <<'PY'
from pathlib import Path
import json, statistics, sys
work, output = map(Path,sys.argv[1:])
marker = (work / 'marker').stat().st_mtime_ns
reports = [f for f in output.rglob('*benchmarkData.json') if f.stat().st_mtime_ns > marker]
if len(reports) != 1:
    sys.exit('Expected one cold startup report')
measurements = [item for item in json.loads(reports[0].read_text())['benchmarks']
                if item.get('className')=='studio.benchmark.ProfileStartupBenchmark']
summary = {k+'Rules': len((work / (k+'-prof.txt')).read_text().splitlines()) for k in ('baseline', 'startup')}
for label in ('withProfile','withoutProfile'):
    point, = [b for b in measurements if b['name']==label]
    runs = point['metrics']['timeToInitialDisplayMs']['runs']
    if len(runs)!=10 or not all(type(ms) in (int, float) and 0 < ms < float('inf') for ms in runs):
        sys.exit('Invalid cold startup samples')
    summary[label+'Ms'] = statistics.median(runs)
report = json.dumps(summary, indent=2,allow_nan=False)
(work / 'profiles.json').write_text(report+'\n')
print(report)
PY
[[ ! -e "$report" && ! -L "$report" ]] || { echo "Profile report destination occupied" >&2; exit 1; }
mv "$work/profiles.json" "$report"
trap - EXIT
