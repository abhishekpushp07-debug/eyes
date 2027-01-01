"""P47.22 draft. Print a plan or render staged, synthetic observations in memory."""
import ast
from collections.abc import Iterable
from dataclasses import dataclass, field, replace
from datetime import date
from decimal import Decimal, InvalidOperation
from hashlib import sha256
from itertools import chain
import json
import os
from pathlib import Path
import re
import sys
import tomllib

# Keep P25.07 in order. These are claims for future adapters, never shell commands.
STRESS_DRIVER = 'P47.16/bench-stress.sh'
BATTERY_DRIVER = 'P47.19/battery.sh'
CLIP_DRIVER = 'P48.24/bench-clips.sh'
_DRIVER_PLAN = (
    ('cold-start.sh', 'coldMs lockMs decodeMs loadMs'),
    ('bench-chat.sh', 'scrollP95Ms jankPercent'),
    ('bench-picker.sh', 'touchFrames'),
    ('bench-search.sh', 'typingMs'),
    ('bench-compare.sh', 'comparePeakBytes'),
    ('bench-effects.sh', 'effectsFrameMs'),
    ('bench-3d.sh', 'viewerLoadMs'),
    ('meminfo.sh', 'chatPssMb viewerPssMb returnMb'),
    ('P27.24/bench-recorder.sh', 'recorderLate recorderCaptionChanges recorderGrowthMb'),
    ('P28.24/bench-calls.sh', 'callFrames callLate ringChanges callAudioMs'),
    ('P31.24/bench-papers.sh', 'paperLate sharpMs firstPageMs'),
    ('P32.23/bench-forensics.sh', 'loupeLate loupeChanges'),
    ('P33.24/bench-stream.sh', 'streamLate streamChatChanges'),
    ('P34.23/bench-case.sh', 'caseLate caseGrowthMb'),
    ('P35.24/bench-season.sh', 'seasonThreadMs seasonHistoryMb'),
    ('P36.24/bench-art.sh', 'previewFrames pictureMs sceneFrameMs'),
    ('P37.24/bench-objects.sh', 'pairMb objectSwitchMs'),
    ('P38.24/bench-audio.sh', 'warmVoiceMs'),
    ('P40.24/GuidanceBenchmark', 'guidanceDeltaMs'),
    ('P42.24/bench-language.sh', 'languageMs'),
    ('P43.24/bench-delivery.sh', 'verify12MbMs deliveredOpenMs'),
    ('P45.24/bench-services.sh', 'servicesDeltaMs storeDrops'),
    ('P47.07/profiles.sh', 'profileColdMs profileFirstOpenMs'),
    (STRESS_DRIVER,
     'stressChatP95Ms stressBoardMs stressSearchMs stressPapersMs stressSceneMs stressAudioMs'),
    (BATTERY_DRIVER, 'standardDrain lighterDrain'),
    (CLIP_DRIVER, 'firstFrameMs seekMs stepBackMs droppedPerMin wrongSeeksOf50'),
)
DRIVERS = _DRIVER_PLAN
# An absent target means the edition or the measuring producer is still open.
TIERS = ('Lite', 'Floor', 'Mid', 'Reference')
COOLDOWN_SECONDS = 60


def pair(floor, reference=None, lite=None):
    return lite, floor, None, reference


def every(limit):
    return (limit,) * 4


BUDGETS = {
    'coldMs': pair('700', '400'), 'lockMs': pair('900', '500'),
    'scrollP95Ms': pair('16.6', '8.3'), 'jankPercent': pair('1', '0.5'),
    'touchFrames': pair('1', '1'), 'chatPssMb': pair('180', '220'),
    'viewerPssMb': pair('260', '320'), 'returnMb': pair('10', '10'),
    'decodeMs': pair('30'), 'loadMs': pair('80'),
    'typingMs': every(None), 'comparePeakBytes': every(None),
    'effectsFrameMs': every(None), 'viewerLoadMs': every(None),
    'recorderLate': pair('2'), 'recorderCaptionChanges': every('0'), 'recorderGrowthMb': every('2'),
    'callFrames': every('2'), 'callLate': pair('2'), 'ringChanges': every('0'), 'callAudioMs': pair('80'),
    'paperLate': pair('2', '0'), 'sharpMs': every('150'), 'firstPageMs': pair('<200'),
    'loupeLate': pair('2', '0'), 'loupeChanges': every('0'),
    'streamLate': pair('3'), 'streamChatChanges': every('0'),
    'caseLate': pair('2'), 'caseGrowthMb': every('2'),
    'seasonThreadMs': pair('250'), 'seasonHistoryMb': every(None),
    'previewFrames': pair('1'), 'pictureMs': pair('120'), 'sceneFrameMs': every(None),
    'pairMb': pair(None, '<110'), 'objectSwitchMs': (None, '120', '120', '120'), 'warmVoiceMs': every('80'),
    'guidanceDeltaMs': every(None), 'languageMs': pair('300'), 'verify12MbMs': pair('600'),
    'deliveredOpenMs': every(None), 'servicesDeltaMs': pair('<40'), 'storeDrops': every('0'),
    'profileColdMs': every(None), 'profileFirstOpenMs': every(None),
    'stressChatP95Ms': pair('16.6', '8.3', '16.6'), 'stressBoardMs': every(None),
    'stressSearchMs': every(None), 'stressPapersMs': every(None), 'stressSceneMs': every(None),
    'stressAudioMs': every(None), 'standardDrain': every(None), 'lighterDrain': every(None),
    'firstFrameMs': pair('600', '300'), 'seekMs': pair('300', '150'), 'stepBackMs': pair('200', '100'),
    'droppedPerMin': every('3'), 'wrongSeeksOf50': every('0'),
}

# A stable script name alone cannot distinguish title readiness from a visible lock.
_BOOK_ONE_DRIVERS = {
    'cold-start': 'coldMs hub and title readiness, ten each. lockMs supplied by visible lock observation',
    'bench-chat': '2,000-message scrollP95Ms and jankPercent',
    'bench-picker': 'picker touch-up, frame deadlines',
    'bench-search': 'typing latency and search frame deadlines',
    'bench-compare': 'divider deadlines and peak decoded bytes',
    'bench-effects': 'full tension and off, thermal downgrade',
    'bench-3d': 'load, frame times, memory and heat on the 3D test rig',
    'meminfo': 'six PSS checkpoints, chatPssMb, viewerPssMb and 10 MB return',
}
_BOOK_ONE_OBSERVATIONS = {
    'lockMs': 'visible lock, never readyMs',
    'touchFrames': 'touch trace',
    'decodeMs': 'pack decode probe',
    'loadMs': 'save load probe',
}

# Pin each unit and label to its metric. Declaration order has no scoring meaning.
_BOOK_ONE_ROWS = {
    'coldMs': 'Hub cold start · ms', 'lockMs': 'First title lock · ms',
    'scrollP95Ms': 'Chat frame P95 · ms', 'jankPercent': 'Janky frames · %',
    'touchFrames': 'Touch response · frames', 'chatPssMb': 'Chat PSS · MB',
    'viewerPssMb': '3D PSS · MB', 'returnMb': 'Absolute hub return delta · MB',
    'decodeMs': 'Pack decode on phone · ms', 'loadMs': 'Save load on phone · ms',
}

# These checks retain their own evidence. They cannot pass from a phone timing.
OTHER = (
    ('P07', 'Apply input JVM P95', '2 ms'),
    ('P06.22', 'Pack decode JVM', '15 ms'),
    ('P10.08', 'Save load JVM', '40 ms'),
    ('P21', 'Season search', '10 ms'),
    ('P25.09', 'Base without titles', '15 MB'),
    ('P25.09', '3D stack', '6.5 MB'),
    ('P06.22', 'Episode pack', '60 KB compressed'),
    ('P06.10', 'Mean episode media', '8 MB'),
    ('P11.25', 'Robot campaign', '24,000 runs, zero faults and dead ends, <90 s on CI'),
    ('P35.04', 'Stored result', '<6 KB'),
    ('P35.04', 'Whole save', '<48 KB'),
    ('P35.16', 'Bound campaign', '24,000 seasons, zero faults and dead ends, <120 s on CI'),
    ('P36.04', 'Micro preview', '32 bytes'),
    ('P39.06', 'Arrival notifications', '1 per title per day, 3 across titles'),
    ('P46.06', 'Usage queue', '256 KB, 200 batches, 7 days'),
    ('P46.09', 'Raw telemetry retention', '30 days'),
    ('P46.10', 'Choice shares', 'at least 50 players, round to 5%'),
    ('P47.09', 'Season search index', '<3 MB'),
    ('P47.11', 'Loaded cues', '6 MB ceiling, stress peak <6 MB'),
    ('P47.17', 'Heap delta after seasons 2 and 3', '5 MB from season 1'),
    ('P47.18', 'Frames drawn at rest in 5 s', '0'),
    ('P47.20', 'Arm64 base with first script', '15 MB retained, ADR bound 18 MB'),
    ('P48.08', 'Episode video, small', '8 MB'),
    ('P48.08', 'Episode video, large', '24 MB'),
    ('P48.20', 'Opening film', '120 s, 12 MB'),
    ('P48.04', 'Live decoders', '1'),
    ('P49.24', 'Incremental compile (P49.02)', '<300 ms'),
    ('P49.24', 'Clean compile', '<3 s'),
    ('P49.24', 'Route to a reachable line', '<2 s'),
    ('P49.24', 'Reach check on save', '<1 s'),
    ('P49.24', 'Check', '<60 s'),
    ('P49.24', 'Storyboard of one episode', '<120 s'),
)


def claims(drivers=None):
    owners = {}
    seen = set()
    for driver, keys in DRIVERS if drivers is None else drivers:
        if driver in seen or not keys.split():
            raise ValueError('Repeated or empty driver')
        seen.add(driver)
        for key in keys.split():
            if key in owners or key not in BUDGETS:
                raise ValueError(f'Duplicate or unknown claim {key}')
            owners[key] = driver
    if owners.keys() != BUDGETS.keys():
        raise ValueError(f'Unclaimed rows {sorted(BUDGETS.keys() - owners.keys())}')
    for driver, keys in _DRIVER_PLAN:
        for key in keys.split():
            if owners[key] != driver:
                raise ValueError(f'Wrong owner for {key}, expected {driver}')
    labels = [label for _, label, _ in OTHER]
    if len(set(labels)) != len(labels) or owners.keys() & set(labels):
        raise ValueError('Duplicate independent check')
    return owners


def check_inventory(reference):
    # Inspect syntax only. Importing the Book 1 collector would load device code.
    tree = ast.parse((Path(reference) / 'tools/device/bench_all.py').read_bytes())
    declarations = {}
    required_names = {'DRIVERS', 'ROWS', 'HOST'}
    for node in tree.body:
        if isinstance(node, (ast.Assign, ast.AnnAssign, ast.AugAssign, ast.Expr)):
            pending = [node]
            while pending:
                part = pending.pop()
                if isinstance(part, ast.NamedExpr) and part.target.id in required_names:
                    raise ValueError(f'Ambiguous Book 1 assignment to {part.target.id}')
                if not isinstance(part, ast.Lambda):
                    pending.extend(ast.iter_child_nodes(part))
        if isinstance(node, (ast.Assign, ast.Delete)):
            targets = node.targets
        elif isinstance(node, (ast.AnnAssign, ast.AugAssign)) and node.value is not None:
            targets = [node.target]
        else:
            continue
        # Inspect writes only. An annotation without a value or a read in an index changes nothing.
        writes = set()
        for target in targets:
            for part in ast.walk(target):
                if isinstance(getattr(part, 'ctx', None), (ast.Store, ast.Del)):
                    base = part.value if isinstance(part, ast.Subscript) else part
                    if isinstance(base, ast.Name):
                        writes.add(base.id)
        if not writes & required_names:
            continue
        if len(targets) != 1 or not isinstance(targets[0], ast.Name) or isinstance(node, (ast.AugAssign, ast.Delete)):
            raise ValueError('Ambiguous Book 1 inventory assignment')
        name = targets[0].id
        if name in declarations or not isinstance(node.value, ast.List if name == 'HOST' else ast.Dict):
            raise ValueError(f'Invalid Book 1 declaration {name}')
        if name == 'HOST':
            declarations[name] = ast.literal_eval(node.value)
            continue
        # Keep the literal order and every key. A Python dict would collapse duplicate entries.
        keys = [ast.literal_eval(key) if key is not None else None for key in node.value.keys]
        if not all(type(k) is str and k.strip() for k in keys) or len(set(keys)) != len(keys):
            raise ValueError(f'Duplicate or invalid Book 1 key in {name}')
        entries = dict(zip(keys, map(ast.literal_eval, node.value.values), strict=True))
        if not all(type(v) is str and v.strip() for v in entries.values()):
            raise ValueError(f'Invalid Book 1 entry in {name}')
        declarations[name] = entries
    if missing := required_names - declarations.keys():
        raise ValueError(f'Missing Book 1 declarations {sorted(missing)}')
    inherited = [driver for driver, _ in _DRIVER_PLAN if '/' not in driver]
    if [f'{driver}.sh' for driver in declarations['DRIVERS']] != inherited:
        raise ValueError('Book 1 driver order disagrees with plan')
    if declarations['DRIVERS'] != _BOOK_ONE_DRIVERS:
        raise ValueError('Book 1 driver descriptions disagree with plan')
    check_observation_route(tree)
    rows = {key for key, driver in claims().items() if driver in inherited and any(BUDGETS[key])}
    if rows != _BOOK_ONE_ROWS.keys() or declarations['ROWS'] != _BOOK_ONE_ROWS:
        raise ValueError('Book 1 budget rows disagree with plan')
    host = declarations['HOST']
    if any(type(row) is not tuple or len(row) != 3 or not all(type(s) is str and s.strip() for s in row)
           for row in host):
        raise ValueError('Malformed Book 1 host check')
    # Translate only the plan's wording. The inherited literals must match the pinned revision exactly.
    host_sources = ('P07 JVM timing', 'P06.22 JVM timing', 'P10.08 JVM timing', 'P21 search timing',
                    'baseBytes', 'stackBytes', 'largestEpisodeBytes', 'P06.10 media inventory', 'campaign')
    host_limits = {
        '60 KB compressed': '60 KB',
        '24,000 runs, zero faults and dead ends, <90 s on CI': '24,000 runs, zero faults or dead ends, <90 s',
    }
    expected = [('Base download' if label == 'Base without titles' else label, host_limits.get(limit, limit), source)
                for (_, label, limit), source in zip(OTHER[:9], host_sources, strict=True)]
    if host != expected:
        raise ValueError('Book 1 host labels, limits or sources disagree with plan')

    root = Path(__file__).resolve().parents[3]
    planned = {driver.split('/')[0]: driver for driver, _ in _DRIVER_PLAN if '/' in driver}
    classes = {
        'P27.24': 'RecorderBenchmark', 'P28.24': 'CallsBenchmark', 'P31.24': 'PapersBenchmark',
        'P32.23': 'ForensicsBenchmark', 'P33.24': 'StreamBenchmark', 'P34.23': 'CaseBenchmark',
        'P35.24': 'SeasonBootBenchmark', 'P36.24': 'ArtBenchmark', 'P37.24': 'ObjectsBenchmark',
        'P38.24': 'AudioBenchmark', 'P40.24': 'GuidanceBenchmark', 'P42.24': 'LanguageBenchmark',
        'P43.24': 'DeliveryBenchmark', 'P45.24': 'ServicesStartupBenchmark', 'P47.07': 'BaselineProfileBook2',
        'P47.16': 'StressBenchmark', 'P47.19': None, 'P48.24': 'ClipBenchmark',
    }
    if planned.keys() != classes.keys() or len(planned) != len(_DRIVER_PLAN) - len(inherited):
        raise ValueError('Need one source declaration per Book 2 route')
    scripts = {f'{p.parents[2].name}/{p.name}' for p in root.glob('P??.??/tools/device/*.sh')
               if p.is_file() and (p.name.startswith('bench-') or p.name in ('profiles.sh', 'battery.sh'))
               and p.name != 'bench-all.sh'}
    entries = [f'{p.relative_to(root).parts[0]}/{p.stem}'
               for prefix in ('benchmark/', '')
               for p in root.glob(f'P??.??/{prefix}src/androidTest/kotlin/**/*.kt')
               if p.is_file() and (p.stem.endswith('Benchmark') or p.stem == 'BaselineProfileBook2')]
    sources = set(entries)
    if len(sources) != len(entries):
        raise ValueError('Duplicate Book 2 benchmark name within a pocket')
    unknown = (scripts - set(planned.values())) | (sources - {f'{p}/{c}' for p, c in classes.items() if c})
    missing = set()
    coverage = {}
    for pocket, driver in planned.items():
        required = pocket.startswith(('P47.', 'P48.', 'P49.'))
        if required and driver not in scripts:
            missing.add(driver)
        script = 'script present' if driver in scripts else 'script unstaged'
        if not driver.endswith('.sh'):
            script = 'no script specified'
        name = classes[pocket]
        source = 'no Kotlin source specified'
        if name:
            path = f'{pocket}/{name}'
            if path not in sources and (required or driver in scripts):
                missing.add(path)
            source = f"{name}.kt {'present' if path in sources else 'unstaged'}"
        coverage[driver] = f'{source} · {script}'
    if missing or unknown:
        raise ValueError(f'Book 2 missing {sorted(missing)}, unclaimed {sorted(unknown)}')
    return f'Book 1 declarations checked · {len(scripts)} Book 2 scripts and {len(sources)} Kotlin names only', coverage


def check_observation_route(tree):
    # Read the pinned P25.07 input and mapping without evaluating the collector.
    collectors = [s for s in tree.body if isinstance(s, ast.FunctionDef) and s.name == 'collect']
    if len(collectors) != 1:
        raise ValueError('Book 1 needs one observation collector')
    body = collectors[0].body
    sources = [i for i, s in enumerate(body) if isinstance(s, ast.Assign)
               and any(isinstance(t, ast.Name) and t.id == 'extra' for t in s.targets)]
    branches = [i for i, s in enumerate(body) if isinstance(s, ast.If) and isinstance(s.test, ast.Name)
                and s.test.id == 'extra']
    if len(sources) != 1 or branches != [sources[0] + 1]:
        raise ValueError('Book 1 observation source disagrees with plan')
    branch = body[branches[0]]
    if not isinstance(branch.body[-1], ast.For):
        raise ValueError('Book 1 observation input must end with one loop')
    keys = ast.literal_eval(branch.body[-1].iter)
    if (type(keys) is not tuple or not all(type(k) is str for k in keys)
            or sorted(keys) != sorted(_BOOK_ONE_OBSERVATIONS)):
        raise ValueError('Book 1 observation keys disagree with plan')
    # Compare syntax, allowing whitespace, comments and any order of the four validated keys.
    source, guard = ast.parse(f"""
extra = os.environ.get('DEVICE_OBSERVATIONS')
if extra:
    facts = json.loads(Path(extra).read_text(), object_pairs_hook=unique_observations)
    if not isinstance(facts, dict) or any(facts.get(k) != data[k] for k in ('model', 'android', 'revision', 'tier')):
        sys.exit('Observations belong to another build or phone')
    for name in {keys!r}:
        if name in limits(tier):
            data[name] = numeric(facts[name], True)
""").body
    if ast.dump(body[sources[0]]) != ast.dump(source) or ast.dump(branch) != ast.dump(guard):
        raise ValueError('Book 1 observation mapping disagrees with plan')


def check_maxima(reference):
    # Parse the exact decimal before comparing. A float can hide a changed ceiling.
    try:
        with (Path(reference) / 'docs/book1/slice.toml').open('rb') as source:
            tables = tomllib.load(source, parse_float=Decimal)['budgets']
        for tier in ('Floor', 'Reference'):
            maximum = tables[tier.lower()]['maximum']
            expected = {}
            for key in _BOOK_ONE_ROWS:
                limit = BUDGETS[key][TIERS.index(tier)]
                if limit is not None:
                    expected[key] = Decimal(limit) if '.' in limit else int(limit)
            if (type(maximum) is not dict or maximum.keys() != expected.keys()
                    or any(type(maximum[k]) is not type(v) or maximum[k] != v for k, v in expected.items())):
                raise ValueError(f'Book 1 {tier} maxima disagree with plan')
    except (KeyError, TypeError, InvalidOperation, RecursionError) as error:
        raise ValueError('Invalid Book 1 budget tables') from error


def plan():
    claims()
    drivers = _DRIVER_PLAN  # The caller may edit the live list after either header.
    reference = os.environ.get('BOOK1_REF')
    inventory, coverage = 'Preview only · inventories unchecked', {}
    if reference is not None:
        inventory, coverage = check_inventory(reference)
        check_maxima(reference)
    yield 'DRY RUN ONLY · no collection · target order ' + ' / '.join(TIERS)
    yield inventory
    for index, (driver, keys) in enumerate(drivers):
        if index:
            yield f'cool down {COOLDOWN_SECONDS} s or longer until baseline'
        yield f'{index + 1:02} {driver}'
        if '/' in driver:
            yield '  Device route unverified · ' + coverage.get(driver, 'names unchecked')
        for key in keys.split():
            line = '  ' + key + '  ' + ' / '.join(limit or '—' for limit in BUDGETS[key])
            if key in _BOOK_ONE_OBSERVATIONS:
                line += '  · DEVICE_OBSERVATIONS required · ' + _BOOK_ONE_OBSERVATIONS[key]
            yield line
    yield 'Separate evidence required'
    for source, label, limit in OTHER:
        yield f'{source}  {label}  {limit}'


@dataclass(frozen=True)
class Phone:
    label: str
    model: str
    android: str
    build: str
    day: str
    tier: str


@dataclass(frozen=True)
class ClipTrace:
    phone: Phone
    run: str
    fixture: int
    frame_count: int
    seed: int
    key_frame: int


@dataclass(frozen=True)
class SeekTrace(ClipTrace):
    seeks: tuple[tuple[int, int | None, int], ...]


@dataclass(frozen=True)
class StepTrace(ClipTrace):
    step_from: int
    step_printed: int | None
    step_ns: int


@dataclass(frozen=True)
class ClipDiagnostics:
    # Preserve the field names and integer widths of P48.24 Run.
    beforePssKiB: int
    openPssKiB: int
    closedPssKiB: int
    playAndStepSeconds: int
    startChargePermille: int
    endChargePermille: int
    startDeciC: int
    peakDeciC: int
    coldToFilmNs: int
    skipToLockNs: int

    def readings(self):
        if any(type(v) is not int for v in vars(self).values()):
            raise ValueError('Need integer clip diagnostics')
        if any(not 0 < n < 1 << 63 for n in (self.beforePssKiB, self.openPssKiB, self.closedPssKiB)):
            raise ValueError('Need three positive signed Long PSS readings')
        if self.playAndStepSeconds != 600 or not 0 <= self.endChargePermille <= self.startChargePermille <= 1000:
            raise ValueError('Need ten minutes with valid charge readings')
        if not -(1 << 31) <= self.startDeciC <= self.peakDeciC < 1 << 31:
            raise ValueError('Need signed Int temperatures and a peak at least as high as the baseline')
        millis(self.skipToLockNs)  # Validate even when no opening record can establish the route.
        return dict(openDeltaKiB=self.openPssKiB - self.beforePssKiB,
                    closedDeltaKiB=self.closedPssKiB - self.beforePssKiB,
                    chargeDropPermille=self.startChargePermille - self.endChargePermille,
                    peakRiseDeciC=self.peakDeciC - self.startDeciC,
                    coldToFilmMs=millis(self.coldToFilmNs))


@dataclass(frozen=True)
class PlaybackTrace(ClipTrace):
    first_moving_ns: int
    playback_seconds: int
    dropped: int
    diagnostics: 'PlaybackDiagnostics | None' = None
    missed_step: StepTrace | None = None


@dataclass(frozen=True)
class Opening:
    phone: int
    run: int
    build: int
    replay: bool
    skipAtNs: int | None
    exit: str | None
    exitAtNs: int | None
    lockAtNs: int | None


@dataclass(frozen=True)
class PlaybackDiagnostics:
    source: PlaybackTrace
    values: ClipDiagnostics
    opening: Opening | None = None
    phone_id: int | None = None
    build_id: int | None = None

    def readings(self):
        observed = self.values.readings()
        route = self.opening
        if route is None:
            return observed
        if type(route) is not Opening or route.replay is not False or route.exit != 'BEGIN_EPISODE':
            raise ValueError('Need an accepted opening skip to the episode')
        ids = route.phone, route.run, route.build, self.phone_id, self.build_id
        if (any(type(n) is not int or not 0 < n < 1 << 31 for n in ids)
                or (route.phone, str(route.run), route.build) != (self.phone_id, self.source.run, self.build_id)):
            raise ValueError('Opening disagrees with the playback phone, run or build')
        times = route.skipAtNs, route.exitAtNs, route.lockAtNs
        if (any(type(n) is not int for n in times)
                or not self.values.coldToFilmNs <= route.skipAtNs <= route.exitAtNs <= route.lockAtNs < 1 << 63
                or route.lockAtNs - route.skipAtNs != self.values.skipToLockNs):
            raise ValueError('Opening events disagree with raw launch and skip times')
        observed['skipToLockMs'] = millis(self.values.skipToLockNs)
        return observed


@dataclass(frozen=True)
class BatterySample:
    mode: str
    phone: Phone
    run: str
    brightness: int
    unplugged: bool
    saver_off: bool
    fixed_brightness: bool
    completed_passes: int
    drain_uah: int
    screen_ms: int


@dataclass(frozen=True)
class Reading:
    phone: Phone
    driver: str
    run: str
    key: str
    value: str
    attempts: int | None = None
    object_route: str | None = None
    key_frame: int | None = None
    step_from: int | None = None
    step_printed: int | None = None
    playback_seconds: int | None = None
    frame_count: int | None = None
    fixture: int | None = None
    seed: int | None = None
    seek_trace: SeekTrace | None = None
    step_trace: StepTrace | None = None
    battery_pair: tuple[BatterySample, BatterySample] | None = None
    screen_ms: int | None = None


def check_battery(row, pairs):
    # Retain the complete P47.19 result, even when the display values of two retries agree.
    pair = row.battery_pair
    if type(pair) is not tuple or len(pair) != 2 or any(type(s) is not BatterySample for s in pair):
        raise ValueError('Need the original standard and lighter samples')
    standard, lighter = pair
    if (row.phone.tier != 'Floor' or pairs.setdefault(row.phone, pair) is not pair
            or standard.run == lighter.run or standard.brightness != lighter.brightness):
        raise ValueError('Need one Floor pair with distinct runs and common brightness')
    s = standard if row.key == 'standardDrain' else lighter
    if (type(s.phone) is not Phone or s.phone != row.phone or type(s.run) is not str or s.run != row.run
            or s.mode != row.key.removesuffix('Drain')
            or type(row.screen_ms) is not int or s.screen_ms != row.screen_ms):
        raise ValueError('Battery phone, mode, run or screen time disagrees with the source')
    if (type(s.brightness) is not int or not 0 <= s.brightness < 1 << 31
            or s.unplugged is not True or s.saver_off is not True or s.fixed_brightness is not True
            or type(s.completed_passes) is not int or s.completed_passes != 2):
        raise ValueError('Need two unplugged passes at fixed brightness with saver off')
    if (type(s.drain_uah) is not int or not 0 <= s.drain_uah < 1 << 63
            or type(s.screen_ms) is not int or not 0 < s.screen_ms < 1 << 63):
        raise ValueError('Need nonnegative app drain and positive screen time in signed Long units')
    # Match BigDecimal HALF_UP at six places without rounding the ratio first.
    units, remainder = divmod(s.drain_uah * 1800 * 1_000_000, s.screen_ms)
    units += int(remainder * 2 >= s.screen_ms)
    if row.value != '%d.%06d' % divmod(units, 1_000_000):
        raise ValueError('Battery display disagrees with raw charge and screen time')


def millis(ns):
    if type(ns) is not int or not 0 < ns < 1 << 63:
        raise ValueError('Need positive signed Long nanoseconds')
    return 1 + (ns - 1) // 1_000_000


def check_clip_trace(sample, trace, plan):
    if trace.phone != sample.phone or trace.run != sample.run or (plan is not None and not isinstance(plan, dict)):
        raise ValueError('Need a trace from this phone and run and a valid plan if supplied')
    if type(trace.key_frame) is not int or not 0 <= trace.key_frame < sample.frame_count - 1:
        raise ValueError('Need a clip key frame with a successor')
    fields = dict(build=sample.phone.build, fixture=sample.fixture, frame_count=sample.frame_count,
                  seed=sample.seed, key_frame=trace.key_frame)
    for name, expected in fields.items():
        observed = trace.phone.build if name == 'build' else getattr(trace, name)
        if (type(observed) is not type(expected) or observed != expected
                or (plan is not None and (type(plan.get(name)) is not type(expected) or plan[name] != expected))):
            raise ValueError(f'Clip trace or saved plan disagrees on {name}')


def check_seeks(sample, plan, value):
    trace = sample.seek_trace
    if not isinstance(plan, dict) or not isinstance(trace, SeekTrace):
        raise ValueError('Need the saved clip plan and a seek trace')
    check_clip_trace(sample, trace, plan)
    order = plan.get('requests')
    if (not isinstance(order, (list, tuple)) or len(order) != 50
            or any(type(n) is not int or not 0 <= n < sample.frame_count for n in order)
            or len(set(order)) != 50 or not isinstance(trace.seeks, (list, tuple)) or len(trace.seeks) != 50):
        raise ValueError('Need 50 distinct planned requests and 50 raw seeks')
    slowest = 0
    misses = []
    for index, (target, event) in enumerate(zip(order, trace.seeks, strict=True), 1):
        if not isinstance(event, (list, tuple)) or len(event) != 3:
            raise ValueError('Need requested frame, printed frame and elapsed nanoseconds')
        requested, printed, ns = event
        if (type(requested) is not int or requested != target
                or printed is not None and (type(printed) is not int or not -(1 << 31) <= printed < 1 << 31)):
            raise ValueError('Need an ordered request and a printed Int or unreadable result')
        if printed != target:
            misses.append((index, target, printed))
        slowest = max(slowest, millis(ns))
    if sample.key == 'seekMs':
        if misses or value != slowest:
            raise ValueError('Need the slowest time rounded up to whole milliseconds from 50 correct seeks')
    elif not misses or value != len(misses):
        raise ValueError('Need the exact nonzero count of missed seeks')
    return trace.key_frame, misses


@dataclass(frozen=True, eq=False)
class StressRun:
    phone: Phone
    run: str
    lighter: bool


@dataclass(frozen=True)
class _StressRecord:
    run: StressRun
    key: str
    _origin: tuple[StressRun, str, int, tuple[int, ...] | None, str | None] | None = field(
        default=None, kw_only=True, repr=False)
    _timing: tuple[int, int, int, int] | None = field(default=None, kw_only=True, repr=False, compare=False)

    def __post_init__(self):
        # Keep the original measurement on both records through dataclasses.replace.
        end = self.end if type(self) is StressSummary else self
        if self._origin is None and type(end) is StressEnd:
            object.__setattr__(self, '_origin', (self.run, self.key, end.pss_bytes, end.charges, end._block))
        if type(self) is StressSummary and type(end) is StressEnd:
            # Either record can be copied into a new pair. Keep the first timings on both.
            if self._timing is None:
                observed = self.frame_count, self.p50_ns, self.p95_ns, self.p99_ns
                object.__setattr__(self, '_timing', observed if end._timing is None else end._timing)
            if end._timing is None:
                object.__setattr__(self, 'end', replace(end, _timing=self._timing))


@dataclass(frozen=True)
class StressEnd(_StressRecord):
    pss_bytes: int
    charges: tuple[int, int, int, int] | None = None
    _block: str | None = field(default=None, kw_only=True, repr=False)


@dataclass(frozen=True)
class StressSummary(_StressRecord):
    frame_count: int
    p50_ns: int
    p95_ns: int
    p99_ns: int
    end_pss_bytes: int
    within_budget: bool | None
    report_ms: str | None
    end: StressEnd


def stress_pins(plan):
    """Snapshot the host's exact StressRun objects and digests before reading any observations."""
    if not isinstance(plan, dict) or 'expected_stress' not in plan:
        return None
    pins = plan['expected_stress']
    if type(pins) is not dict:
        raise ValueError('Need a saved stress run to digest mapping')
    pins = pins.copy()
    if any(type(run) is not StressRun or type(digest) is not str or not re.fullmatch('[0-9a-f]{64}', digest)
           for run, digest in pins.items()):
        raise ValueError('Need the original stress run and lowercase block digest')
    return pins


def check_stress(summaries, by_phone, owners, runs, pins):
    # P47.16 emits all six routes together. Unknown targets have no reportMs.
    keys = [key for key, owner in owners.items() if owner == STRESS_DRIVER]
    stress = {}
    for row in summaries:
        if type(row) is not StressSummary or type(row.run) is not StressRun or row.key not in keys:
            raise ValueError('Need a P47.16 summary with a known route')
        run = row.run
        phone = run.phone
        if (type(phone) is not Phone or phone not in by_phone or type(run.lighter) is not bool
                or (phone.tier == 'Lite' and not run.lighter)):
            raise ValueError('Unexpected stress phone or mode')
        if type(run.run) is not str or not re.fullmatch('[A-Za-z0-9][A-Za-z0-9.-]{0,63}', run.run):
            raise ValueError('Missing stress run ID')
        context = phone, STRESS_DRIVER
        source, rows = stress.setdefault(phone, (run, {}))
        if runs.setdefault(run.run, context) != context or source is not run or row.key in rows:
            raise ValueError('Repeated or mixed stress run or route')
        end = row.end
        if (type(end) is not StressEnd or end.run is not run or end.key != row.key or end._origin != row._origin
                or row._origin != (run, row.key, end.pss_bytes, end.charges, end._block)
                or type(end.pss_bytes) is not int or end.pss_bytes != row.end_pss_bytes):
            raise ValueError('Stress end sample disagrees with original run, route, PSS, charges or block')
        if pins is None:
            if end._block is not None:
                raise ValueError('Need an independent expected stress capture')
        elif type(end._block) is not str or pins.get(run) != end._block:
            raise ValueError('Stress capture disagrees with the saved run or digest')
        if end.charges is not None:
            if (type(end.charges) is not tuple or len(end.charges) != 4
                    or any(type(n) is not int or not 0 <= n < 1 << 63 for n in end.charges)):
                raise ValueError('Need four signed Long byte counts')
            picture, picture_peak, pool, pool_peak = end.charges
            if picture > pool or picture > picture_peak or pool > pool_peak:
                raise ValueError('Inconsistent stress charges')
        times = row.p50_ns, row.p95_ns, row.p99_ns
        if row._timing != end._timing or row._timing != (row.frame_count, *times):
            raise ValueError('Stress frame count or percentiles differ from the original sample')
        if (type(row.frame_count) is not int or not 0 < row.frame_count < 1 << 31
                or any(type(n) is not int or not 0 < n < 1 << 63 for n in (*times, row.end_pss_bytes))):
            raise ValueError('Need positive frame count, durations and process PSS')
        ranks = [(row.frame_count * p - 1) // 100 for p in (50, 95, 99)]
        if times != tuple(sorted(times)) or len(set(zip(ranks, times))) != len(set(ranks)):
            raise ValueError('Inconsistent stress percentiles')
        rows[row.key] = row
    if pins is not None and pins.keys() != {run for run, _ in stress.values()}:
        raise ValueError('Need every saved stress run')
    if any(len(rows) != len(keys) for _, rows in stress.values()):
        raise ValueError('Need all six stress routes')
    details = {}
    for phone, (run, rows) in stress.items():
        mode = 'lighter' if run.lighter else 'standard'
        lines = ['', f'Stress observations for run {run.run} ({mode}). Only chat with a target is scored above.',
                 '', '| Route | Run ID | Frames | P50 ns | P95 ns | P99 ns | End PSS bytes | '
                 'Picture bytes | Picture peak bytes | Pool bytes | Pool peak bytes |',
                 '| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |']
        for key in keys:
            row = rows[key]
            limit = BUDGETS[key][TIERS.index(phone.tier)]
            value = None if limit is None else f'{row.p95_ns // 1_000_000}.{row.p95_ns % 1_000_000:06d}'
            passed = None if limit is None else Decimal(value) <= Decimal(limit)
            if row.within_budget is not passed or row.report_ms != value:
                raise ValueError('Stress score disagrees with P47.16')
            if limit is not None:
                by_phone[phone][key] = value, run.run, 'pass' if passed else 'fail'
            charges = row.end.charges or ('—',) * 4
            fields = (key, run.run, row.frame_count, row.p50_ns, row.p95_ns, row.p99_ns, row.end_pss_bytes, *charges)
            lines.append('| ' + ' | '.join(map(str, fields)) + ' |')
        details[phone] = lines
    return details


def observation_rows(observations, owners):
    """Read a pinned P25.07 observation object with synthetic alias, date and run IDs."""
    def unique(pairs):
        result = dict(pairs)
        if len(result) != len(pairs):
            raise ValueError('Duplicate observation field')
        return result

    if observations is None:
        return []
    if type(observations) is not dict:
        raise ValueError('Need saved observations by phone')
    rows = []
    for phone, capture in observations.items():
        if (type(phone) is not Phone or phone.tier not in ('Floor', 'Reference')
                or type(capture) is not tuple or len(capture) != 2):
            raise ValueError('Need one observation capture per eligible phone')
        digest, raw = capture
        if type(raw) is not bytes or type(digest) is not str or sha256(raw).hexdigest() != digest:
            raise ValueError('Observation capture disagrees with saved digest')
        try:
            facts = json.loads(raw.decode('utf-8'), object_pairs_hook=unique, parse_int=Decimal, parse_float=Decimal)
        except (RecursionError, InvalidOperation) as error:
            raise ValueError('Malformed observation capture') from error
        identity = dict(label=phone.label, model=phone.model, android=phone.android,
                        revision=phone.build, date=phone.day, tier=phone.tier.lower())
        keys = [key for key in _BOOK_ONE_OBSERVATIONS if BUDGETS[key][TIERS.index(phone.tier)] is not None]
        if (type(facts) is not dict or facts.keys() != identity.keys() | set(keys) | {'runs'}
                or any(facts[k] != v for k, v in identity.items())
                or type(facts['runs']) is not dict or facts['runs'].keys() != set(keys)):
            raise ValueError('Need matching phone, run IDs and all observations for this tier')
        for key in keys:
            value = facts[key]
            if type(value) is not Decimal or value <= 0 or value.adjusted() >= 18 or value.as_tuple().exponent < -18:
                raise ValueError('Need a positive observation within report precision')
            rows.append(Reading(phone, owners[key], facts['runs'][key], key, format(value, 'f')))
    return rows


def numbers(phones, readings, *, clip_plan=None, playback_traces=(), stress_summaries=(), observations=None):
    """Return Markdown after validating the whole batch. Callers own physical provenance."""
    pins = stress_pins(clip_plan)
    # Direct callers can supply generators that reuse the plan or its mutable request list.
    if isinstance(clip_plan, dict):
        clip_plan = dict(clip_plan)
        if isinstance(clip_plan.get('requests'), (list, tuple)):
            clip_plan['requests'] = tuple(clip_plan['requests'])
    owners = claims()
    probes = observation_rows(observations, owners)
    by_phone = {}
    labels = set()
    for phone in phones:
        if phone.label in labels or phone.tier not in TIERS:
            raise ValueError('Repeated phone label or unknown tier')
        labels.add(phone.label)
        for field in (phone.label, phone.model, phone.android):
            if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9. -]{0,63}', field) or field != field.strip():
                raise ValueError('Invalid phone metadata')
        if not re.fullmatch('[0-9a-f]{40}', phone.build) or date.fromisoformat(phone.day).isoformat() != phone.day:
            raise ValueError('Invalid build or date')
        by_phone[phone] = {}
    if not isinstance(playback_traces, Iterable):
        raise ValueError('Need a collection of saved playback traces')
    playback = {}
    diagnostics = {}
    missed_steps = {}
    missed_seeks = {}
    for trace in playback_traces:
        if (not isinstance(trace, PlaybackTrace) or not isinstance(trace.phone, Phone)
                or trace.phone not in by_phone or trace.phone in playback):
            raise ValueError('Need one playback trace per reporting phone')
        if type(trace.playback_seconds) is not int or trace.playback_seconds != 60:
            raise ValueError('Need exactly 60 seconds of raw playback')
        if type(trace.dropped) is not int or not 0 <= trace.dropped < 1 << 31:
            raise ValueError('Need a nonnegative Int drop count')
        if trace.diagnostics is not None:
            bound = trace.diagnostics
            if type(bound) is not PlaybackDiagnostics or type(bound.values) is not ClipDiagnostics:
                raise ValueError('Need complete clip diagnostics bound to the original playback')
            source = replace(trace, diagnostics=None)
            if (type(bound.source) is not PlaybackTrace or bound.source != source
                    or any(type(getattr(bound.source, k)) is not type(v) for k, v in vars(source).items())):
                raise ValueError('Diagnostics disagree with the original playback')
            diagnostics[trace.phone] = bound.readings()
        playback[trace.phone] = trace, millis(trace.first_moving_ns)
    runs = {}
    book_one_runs = {}
    stress = check_stress(stress_summaries, by_phone, owners, runs, pins)
    batteries = {}
    clip_runs = {}
    clip_fixture = None
    clip_key = None
    for index, sample in enumerate(chain(probes, readings)):
        phone, key = sample.phone, sample.key
        if index >= len(probes) and key in _BOOK_ONE_OBSERVATIONS:
            raise ValueError('Supply the original observations instead of an individual probe reading')
        if phone not in by_phone or key not in owners or sample.driver != owners[key] or key in by_phone[phone]:
            raise ValueError('Unexpected context, claim or duplicate reading')
        if sample.driver == STRESS_DRIVER:
            raise ValueError('Use the six P47.16 summaries instead of individual stress readings')
        # P25.07 gets each probe independently, even when scheduled under cold-start.sh.
        context = phone, key if key in _BOOK_ONE_OBSERVATIONS else sample.driver
        if (type(sample.run) is not str or not re.fullmatch('[A-Za-z0-9][A-Za-z0-9.-]{0,63}', sample.run)
                or runs.setdefault(sample.run, context) != context):
            raise ValueError('Missing or reused run ID')
        if key in _BOOK_ONE_ROWS and book_one_runs.setdefault(context, sample.run) != sample.run:
            raise ValueError(f'Mixed Book 1 runs for {sample.driver} on {phone.label}')
        limit = BUDGETS[key][TIERS.index(phone.tier)]
        allow_unscored = phone in diagnostics and key in ('firstFrameMs', 'seekMs', 'stepBackMs')
        if sample.driver == BATTERY_DRIVER:
            check_battery(sample, batteries)
        elif sample.battery_pair is not None or sample.screen_ms is not None:
            raise ValueError('Unexpected battery evidence')
        elif ((limit is None and not allow_unscored)
              or not re.fullmatch(r'-?(?:0|[1-9][0-9]{0,17})(?:\.[0-9]{1,18})?', sample.value)):
            raise ValueError('No approved comparator or invalid decimal')
        value = Decimal(sample.value)
        if value < 0 and key != 'servicesDeltaMs':
            raise ValueError('Negative observation')
        if key == 'jankPercent' and value > 100:
            raise ValueError('Janky frames cannot exceed 100 percent')
        route = {'pairMb': 'two-live', 'objectSwitchMs': 'preloaded-live'}.get(key)
        if sample.object_route != route:
            raise ValueError('Wrong or missing object route')
        if not value and key in ('coldMs', 'lockMs', 'scrollP95Ms', 'touchFrames', 'chatPssMb', 'viewerPssMb',
                                  'decodeMs', 'loadMs', 'pairMb', 'objectSwitchMs',
                                  'firstFrameMs', 'seekMs', 'stepBackMs'):
            raise ValueError('Missing positive timing, memory or count')
        if key == 'wrongSeeksOf50':
            if type(sample.attempts) is not int or sample.attempts != 50 or value > 50:
                raise ValueError('Need exactly 50 seeks')
        elif sample.attempts is not None:
            raise ValueError('Unexpected denominator')
        # P48.24 draws 50 distinct seeks from one fixture shared by both phones.
        if sample.driver == CLIP_DRIVER:
            if clip_runs.setdefault(phone, sample.run) != sample.run:
                raise ValueError('All clip readings for one phone must come from one run')
            if type(sample.frame_count) is not int or not 50 <= sample.frame_count <= 90_000:
                raise ValueError('Need the measured clip frame count')
            if type(sample.fixture) is not int or not 1 <= sample.fixture <= 2_147_483_647:
                raise ValueError('Need a positive clip fixture alias')
            if type(sample.seed) is not int or not -(1 << 63) <= sample.seed < (1 << 63):
                raise ValueError('Need a signed 64-bit clip seek seed')
            fixture = phone.build, sample.fixture, sample.frame_count, sample.seed
            if clip_fixture is not None and clip_fixture != fixture:
                raise ValueError('Conflicting clip builds, fixtures, frame counts or seek seeds')
            clip_fixture = fixture
        elif sample.frame_count is not None or sample.fixture is not None or sample.seed is not None:
            raise ValueError('Unexpected clip metadata')
        key_frame = None
        if key == 'seekMs' or (key == 'wrongSeeksOf50' and sample.seek_trace is not None):
            key_frame, misses = check_seeks(sample, clip_plan, value)
            if misses:
                missed_seeks[phone] = misses
        elif sample.seek_trace is not None:
            raise ValueError('Unexpected seek trace')
        frames = sample.key_frame, sample.step_from, sample.step_printed
        if key == 'stepBackMs':
            if (any(type(frame) is not int for frame in frames) or not 0 <= sample.key_frame < sample.frame_count - 1
                    or sample.step_from != sample.key_frame + 1 or sample.step_printed != sample.key_frame):
                raise ValueError('Need one step back to the exact printed key frame')
            trace = sample.step_trace
            if not isinstance(trace, StepTrace):
                raise ValueError('Need a raw step trace')
            check_clip_trace(sample, trace, clip_plan)
            if (type(trace.step_from) is not int or type(trace.step_printed) is not int
                    or (trace.key_frame, trace.step_from, trace.step_printed) != frames):
                raise ValueError('Step trace disagrees with the reported frames')
            if value != millis(trace.step_ns):
                raise ValueError('Step time must match raw nanoseconds rounded up to whole milliseconds')
            key_frame = sample.key_frame
        elif sample.step_trace is not None or any(frame is not None for frame in frames):
            raise ValueError('Unexpected step evidence')
        if key in ('firstFrameMs', 'droppedPerMin'):
            if phone not in playback:
                raise ValueError('Need the saved playback trace for this phone')
            trace, first_ms = playback[phone]
            check_clip_trace(sample, trace, clip_plan)
            key_frame = trace.key_frame
            if value != (first_ms if key == 'firstFrameMs' else trace.dropped):
                raise ValueError('Reported value disagrees with raw playback')
            if key == 'droppedPerMin' and (type(sample.playback_seconds) is not int
                                          or sample.playback_seconds != trace.playback_seconds):
                raise ValueError('Playback duration disagrees with raw playback')
        if key != 'droppedPerMin' and sample.playback_seconds is not None:
            raise ValueError('Unexpected playback duration')
        if key_frame is not None:
            if clip_key is not None and key_frame != clip_key:
                raise ValueError('Conflicting clip key frames')
            clip_key = key_frame
        count = key.endswith(('Late', 'Changes', 'Frames', 'PerMin', 'Drops', 'SeeksOf50'))
        if count and value != value.to_integral_value():
            raise ValueError('Fractional count')
        status = 'unscored'
        if limit is not None:
            target = Decimal(limit.lstrip('<'))
            passed = value < target if limit.startswith('<') else value <= target
            status = 'pass' if passed else 'fail'
        by_phone[phone][key] = (sample.value, sample.run, status)
    for phone, values in by_phone.items():
        if phone in batteries and ('standardDrain' not in values or 'lighterDrain' not in values):
            raise ValueError('Need both battery readings on the same Floor phone')
        if phone in diagnostics and ('firstFrameMs' not in values or 'droppedPerMin' not in values):
            raise ValueError('Clip diagnostics require both playback readings on the same phone and run')
        if phone in playback and 'firstFrameMs' not in values and 'droppedPerMin' not in values:
            raise ValueError('Unused playback trace')
        if phone in playback and playback[phone][0].missed_step is not None:
            trace = playback[phone][0]
            miss = trace.missed_step
            if 'stepBackMs' in values:
                raise ValueError('Cannot time a missed step')
            if type(miss) is not StepTrace:
                raise ValueError('Need the raw missed step')
            check_clip_trace(trace, miss, clip_plan)
            end = miss.step_printed
            if (miss.key_frame != trace.key_frame or type(miss.step_from) is not int
                    or miss.step_from != miss.key_frame + 1 or end == miss.key_frame
                    or (end is not None and (type(end) is not int or not -(1 << 31) <= end < 1 << 31))):
                raise ValueError('Need a wrong or unreadable print from the planned step')
            millis(miss.step_ns)
            missed_steps[trace.phone] = miss
        if 'seekMs' in values:
            proof = values.get('wrongSeeksOf50')
            if not proof or proof[2] != 'pass':
                raise ValueError('Seek time needs 50 correct seeks on this phone and run')
    lines = ['# P47.22 · Benchmarks by phone', '', 'Isolated draft. Each phone is reported separately.',
             'The dry plan lists the phone rows and their proposed sources. No device adapter is connected.',
             'Limits are inclusive maxima unless marked with <. Ms means milliseconds and Mb means decimal MB.',
             'Keep both P47.19 battery readings in their original log until a numeric budget is settled.']
    if not by_phone:
        lines.extend(['', 'No phone runs. All measurements remain open.'])
    for phone, values in by_phone.items():
        lines.extend(['', f'## {phone.label} · {phone.model} · {phone.tier}', '',
                      f'Android {phone.android} · {phone.build} · {phone.day}', '',
                      '| Metric | Budget | Value | Run ID | Status |', '| --- | ---: | ---: | --- | --- |'])
        for key in owners:
            limit = BUDGETS[key][TIERS.index(phone.tier)] or 'unsettled'
            value, run, status = values.get(key, ('—', '—', 'not yet measured'))
            lines.append(f'| {key} | {limit} | {value} | {run} | {status} |')
        for key, value in diagnostics.get(phone, {}).items():
            lines.append(f'| {key} | — | {value} | {clip_runs[phone]} | unscored |')
        if phone in diagnostics and 'skipToLockMs' not in diagnostics[phone]:
            lines.extend(['', f'Skip time withheld for run {clip_runs[phone]}. No opening observation.'])
        lines.extend(stress.get(phone, ()))
        if phone in batteries:
            lines.extend(['', 'Battery observations in mAh per 30 min. Both targets remain unsettled.', '',
                          '| Mode | Run ID | Brightness | App drain (µAh) | Screen time (ms) |',
                          '| --- | --- | ---: | ---: | ---: |'])
            for s in batteries[phone]:
                lines.append(f'| {s.mode} | {s.run} | {s.brightness} | {s.drain_uah} | {s.screen_ms} |')
        if phone in missed_steps:
            miss = missed_steps[phone]
            result = 'unreadable print' if miss.step_printed is None else f'printed {miss.step_printed}'
            lines.extend(['', f'Step back in run {miss.run} from frame {miss.step_from} expected {miss.key_frame}, '
                              f'{result}. Timing withheld.'])
        if phone in missed_seeks:
            lines.append('')
            for index, target, printed in missed_seeks[phone]:
                result = 'unreadable print' if printed is None else f'printed {printed}'
                lines.append(f'- Seek {index} of 50 in run {clip_runs[phone]} requested {target}, '
                             f'{result}. Timing withheld.')
    lines.extend(['', '## Separate evidence', '', '| Source | Metric | Budget | Status |', '| --- | --- | --- | --- |'])
    for source, label, limit in OTHER:
        lines.append(f'| {source} | {label} | {limit} | not yet measured |')
    return '\n'.join(lines) + '\n'


if __name__ == '__main__':
    if sys.argv[1:] == ['--dry-run']:
        try:
            print(*plan(), sep='\n')
        except (KeyError, OSError, SyntaxError, TypeError, ValueError) as error:
            sys.exit(f'Inventory: {error}')
    elif sys.argv[1:] == ['--template']:
        print(numbers([], []), end='')
    else:
        sys.exit('usage: bench-all.sh --dry-run | --template')
