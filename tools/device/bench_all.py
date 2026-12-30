"""Benchmarks with real inputs only. Failed or incomplete runs cannot publish a passing report."""
from datetime import datetime, timezone
from pathlib import Path
import json
import math
import os
import re
import stat
import subprocess
import sys
import tempfile
import tomllib

from chat_frames import measure

ROOT = Path(__file__).resolve().parents[2]
REPORTS = ROOT / 'build/reports/device'
PLAN = ROOT / 'docs/book1/slice.toml'
REPORT = ROOT / 'docs/book1/device-report.md'
ACCEPTED = ROOT / 'docs/budgets-regression.toml'
TIERS = ('floor', 'reference')
DRIVERS = {
    'cold-start': 'coldMs hub and title readiness, ten each. lockMs supplied by visible lock observation',
    'bench-chat': '2,000-message scrollP95Ms and jankPercent',
    'bench-picker': 'picker touch-up, frame deadlines',
    'bench-search': 'typing latency and search frame deadlines',
    'bench-timeline': 'pan and pinch over 300 kept things, frame p95 and janky frames',
    'bench-compare': 'divider deadlines and peak decoded bytes',
    'bench-effects': 'full tension and off, thermal downgrade',
    'bench-3d': 'load, frame times, memory and heat on the 3D test rig',
    'meminfo': 'six PSS checkpoints, chatPssMb, viewerPssMb and 10 MB return',
}
ROWS = {
    'coldMs': 'Hub cold start · ms', 'lockMs': 'First title lock · ms',
    'scrollP95Ms': 'Chat frame P95 · ms', 'jankPercent': 'Janky frames · %',
    'touchFrames': 'Touch response · frames', 'chatPssMb': 'Chat PSS · MB',
    'viewerPssMb': '3D PSS · MB', 'returnMb': 'Absolute hub return delta · MB',
    'decodeMs': 'Pack decode on phone · ms', 'loadMs': 'Save load on phone · ms',
}
# JVM/CI and package checks are independent of the attached phone.
HOST = [
    ('Apply input JVM P95', '2 ms', 'P07 JVM timing'),
    ('Pack decode JVM', '15 ms', 'P06.22 JVM timing'),
    ('Save load JVM', '40 ms', 'P10.08 JVM timing'),
    ('Season search', '10 ms', 'P21 search timing'),
    ('Base download', '15 MB', 'baseBytes'), ('3D stack', '6.5 MB', 'stackBytes'),
    ('Episode pack', '60 KB', 'largestEpisodeBytes'),
    ('Mean episode media', '8 MB', 'P06.10 media inventory'),
    ('Robot campaign', '24,000 runs, zero faults or dead ends, <90 s', 'campaign'),
]


def output(*args):
    return subprocess.check_output(args, text=True).strip()


def limits(tier):
    return tomllib.loads(PLAN.read_text())['budgets'][tier]['maximum']


def numeric(value, nonzero=False):
    if type(value) not in (int, float) or not math.isfinite(value) or value < 0 or (nonzero and not value):
        raise ValueError('Expected a measured finite number')
    return value


def result(value, maximum, accepted=None):
    margin = maximum - value
    verdict = 'MISS' if value > maximum else 'pass'
    if accepted is not None:
        change = (value / numeric(accepted, True) - 1) * 100
        verdict += f' ({change:+.3g}% vs accepted)'
    return f'{margin:+.12g} · {verdict}'


def valid(data, tier):
    for key in limits(tier):
        numeric(data[key], key not in ('jankPercent', 'returnMb'))
    return all(data[key] <= limit for key, limit in limits(tier).items())


def write_table(path, data, tier):
    budget = limits(tier)
    accepted = tomllib.loads(ACCEPTED.read_text())[tier]
    lines = ['| Metric | Limit | Measured | Margin and status | Phone, Android and revision |',
             '| --- | ---: | ---: | --- | --- |']
    meta = 'pending-device'
    if data:
        meta = f"{data['model']}, Android {data['android']}, {data['revision']} on {data['date']}"
    for name, limit in budget.items():
        value = data.get(name)
        outcome = result(value, limit, accepted.get(name)) if value is not None else 'pending-device'
        shown = '—' if value is None else value
        lines.append(f'| {ROWS[name]} | {limit} | {shown} | {outcome} | {meta} |')
    lines.extend(f'| {name} | driver | {code} | {"pass" if not code else "FAIL"} | {meta} |'
                 for name, code in data.get('drivers', {}).items())
    marker = f'<!-- {tier} -->'
    before, _, after = path.read_text().split(marker)
    path.write_text(before + marker + '\n' + '\n'.join(lines) + '\n' + marker + after)


def memory_readings(path, previous, marker, log):
    # The driver archives the old inode and links a complete six-point report,
    # including on a budget miss. Never reuse the archive or follow a link.
    try:
        if not stat.S_ISREG(path.lstat().st_mode):
            return {}
        with os.fdopen(os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)) as report:
            current = os.fstat(report.fileno())
            if (not stat.S_ISREG(current.st_mode) or current.st_mtime_ns < marker.stat().st_mtime_ns
                    or previous and os.path.samestat(previous, current)):
                return {}
            pairs = json.load(report, object_pairs_hook=tuple)
        if not isinstance(pairs, tuple) or len(pairs) != 6:
            return {}
        samples = dict(pairs)
        output = log.read_text().splitlines()
    except (OSError, ValueError):
        return {}
    points = ('hub', 'title', 'chat-2000', 'photo', 'viewer-3d', 'returned')
    if (samples.keys() != set(points)
            or any(type(n) is not int or not 0 < n <= sys.maxsize for n in samples.values())):
        return {}
    # A concurrent driver can replace the tier file after publication. Match
    # every reading to the lines captured privately from this invocation.
    delta = abs(samples['returned'] - samples['hub']) / 1e6
    expected = [f'{name} {samples[name]/1e6} MB' for name in points]
    expected.append(f'Absolute return delta {delta} MB')
    labels = tuple(name+' ' for name in (*points, 'Absolute return delta'))
    if [line for line in output if line.startswith(labels) and line.endswith(' MB')] != expected:
        return {}
    return dict(chatPssMb=samples['chat-2000']/1e6, viewerPssMb=samples['viewer-3d']/1e6,
                returnMb=delta)


def full_revision(value):
    return isinstance(value, str) and re.fullmatch(r'[0-9a-f]{40}', value) is not None


def clean_revision():
    if output('git', 'status', '--porcelain', '--untracked-files=normal', '--', '.', ':!docs/book1/device-report.md'):
        sys.exit('Benchmark a clean revision')
    revision = output('git', 'rev-parse', 'HEAD')
    if not full_revision(revision):
        sys.exit('Missing build identity')
    return revision


def unique_observations(pairs):
    values = dict(pairs)
    if len(pairs) != len(values):
        sys.exit('Duplicate device observation')
    return values


def local_path(path):
    if path.is_symlink() or any(parent.is_symlink() for parent in path.parents):
        sys.exit('Redirected device report path')
    return path


def write_readings(target, values):
    local_path(target).write_text(json.dumps(values, allow_nan=False)+'\n')


def collect(tier):
    if tier not in TIERS:
        sys.exit('Unknown phone tier')
    if not os.environ.get('ANDROID_SERIAL') or output('adb', 'get-state') != 'device':
        sys.exit('Select one physical phone with ANDROID_SERIAL')
    def prop(name):
        return output('adb', 'shell', 'getprop', 'ro.'+name).replace('|', ' ')
    if prop('kernel.qemu') == '1':
        sys.exit('Physical phone required')
    revision = clean_revision()
    model, android = prop('product.model'), prop('build.version.release')
    if not model or not android:
        sys.exit('Missing device or build identity')
    data = dict(model=model, android=android, revision=revision, tier=tier,
                date=datetime.now(timezone.utc).date().isoformat(), drivers={})
    app = os.environ.get('APP_ID', 'studio.app.measurements')
    if not re.fullmatch(r'[a-zA-Z][\w]*(?:\.[a-zA-Z][\w]*)+', app, flags=re.ASCII):
        sys.exit('Invalid benchmark package')
    local_path(REPORT)
    local_path(REPORTS).mkdir(parents=True, exist_ok=True)
    target = REPORTS / (tier+'.json')
    # Only an actual collection retires a previous result.
    write_readings(target, {})
    env = dict(os.environ, APP_ID=app, CHAT_ACTION=app+'.action.CHAT_SCROLL', CHAT_LIST_ID='chat_timeline')
    env["ORG_GRADLE_PROJECT_studio.applicationId"] = app
    env.update({k+'_PACKAGE':app for k in ('CHAT','PICKER','SEARCH','TIMELINE','COMPARE','EFFECTS','VIEWER')})
    subprocess.run(['./gradlew', ':app:assembleBenchmark', '-Pstudio.applicationId='+app], check=True)
    work = Path(tempfile.mkdtemp(prefix=tier+'-', dir=local_path(REPORTS)))
    for name in DRIVERS:
        option = 'mid' if name == 'bench-3d' and tier == 'floor' else tier
        if name == 'cold-start':
            option = 'app/build/outputs/apk/benchmark/app-benchmark.apk'
        if name == 'meminfo':
            memory = REPORTS/(tier+'-pss.json')
            try:
                previous = memory.lstat()
            except FileNotFoundError:
                previous = None
        marker = local_path(work / (name+'.start'))
        marker.touch()
        log = local_path(work / (name+'.log'))
        print(f'Running {name} on {model}', flush=True)
        with log.open('w') as capture:
            status = subprocess.run(['bash', 'tools/device/'+name+'.sh', option], env=env, stdout=capture)
        data['drivers'][name] = status.returncode
        if name == 'cold-start':
            for key, label in [('coldMs','Library cold TotalTime'),('readyMs','Mini cold title ready')]:
                found = re.findall(r'^'+label+r' median\s+([0-9.]+) ms$', log.read_text(), re.M)
                if len(found) == 1:
                    data[key] = float(found[0])
        if name == 'bench-chat':
            files = [f for f in Path('benchmark/build/outputs').rglob('*benchmarkData.json')
                     if f.stat().st_mtime_ns > marker.stat().st_mtime_ns]
            if len(files) == 1:
                raw = files[0].read_bytes()
                local_path(work/'chat.json').write_bytes(raw)
                data['scrollP95Ms'], data['jankPercent'] = measure(json.loads(raw))
        if name == 'meminfo':
            data.update(memory_readings(memory, previous, marker, log))
    # Explicitly attach touch traces and the two timing probes not emitted by AndroidX.
    extra = os.environ.get('DEVICE_OBSERVATIONS')
    if extra:
        facts = json.loads(Path(extra).read_text(), object_pairs_hook=unique_observations)
        if not isinstance(facts, dict) or any(facts.get(k) != data[k] for k in ('model','android','revision','tier')):
            sys.exit('Observations belong to another build or phone')
        for name in ('lockMs','touchFrames','decodeMs','loadMs'):
            if name in limits(tier):
                data[name] = numeric(facts[name], True)
    if clean_revision() != revision:
        sys.exit('Build revision changed during collection')
    write_table(local_path(REPORT), data, tier)
    local_path(work/'run.json').write_text(json.dumps(data, indent=2)+'\n')
    return finish(target, data, tier)


def finish(target, data, tier):
    revision = data.get('revision')
    if tier not in TIERS or data.get('tier') != tier or not full_revision(revision):
        write_readings(target, {})
        sys.exit('Invalid device report identity')
    readings = {key: data.get(key) for key in limits(tier)}
    missing = readings.keys() - data.keys()
    passed = not missing and valid(data, tier)
    failures = sum(data['drivers'].get(name) != 0 for name in DRIVERS)
    write_readings(target, dict(readings, driverFailures=failures, revision=revision, tier=tier))
    if missing:
        sys.exit('Incomplete device record. Missing '+', '.join(sorted(missing)))
    if failures:
        sys.exit('A benchmark failed. Inspect the private run directory.')
    return int(not passed)


if __name__ == '__main__':
    if '--dry-run' in sys.argv:
        for name, budget in DRIVERS.items():
            print(name+'.sh', budget)
        for tier in TIERS:
            print(tier, limits(tier))
        for label, budget, source in HOST:
            print(label, budget, source)
    elif len(sys.argv) == 2 and sys.argv[1] in TIERS:
        sys.exit(collect(sys.argv[1]))
    else:
        sys.exit('Use bench-all.sh floor|reference or --dry-run')
