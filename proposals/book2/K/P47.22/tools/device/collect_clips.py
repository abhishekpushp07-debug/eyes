"""Project two immutable synthetic P48.24 captures through the P47.23 checked renderer."""
from dataclasses import dataclass, fields, replace
from hashlib import sha256
import json
from pathlib import Path
import re
import runpy

root = Path(__file__).resolve().parents[3]
checked = runpy.run_path(str(root / 'P47.23/verification/clip_inputs.py'))
bench = checked['bench']
Phone = bench['Phone']
Opening = bench['Opening']
millis = bench['millis']
ClipDiagnostics = bench['ClipDiagnostics']
DIAGNOSTICS = {field.name for field in fields(ClipDiagnostics)}


@dataclass(frozen=True)
class Binding:
    phone: Phone
    phone_id: int
    run: int
    capture_sha256: str
    opening: Opening | None = None


def unique_fields(pairs):
    record = dict(pairs)
    if len(record) != len(pairs):
        raise ValueError('Duplicate capture field')
    return record


def collect_clips(plan, build_id, fixture_sha256, entry, everyday, *, strict_phone=None,
                  battery_readings=(), stress_summaries=()):
    """Derive all clips from pinned bytes and check the optional Floor and stress evidence in the same batch."""
    if (type(plan) is not dict or type(fixture_sha256) is not str
            or not re.fullmatch('[0-9a-f]{64}', fixture_sha256)):
        raise ValueError('Need an independent plan and fixture digest')
    plan = plan.copy()
    if 'expected_stress' in plan:
        plan['expected_stress'] = bench['stress_pins'](plan)
    if isinstance(plan.get('requests'), (tuple, list)):
        plan['requests'] = tuple(plan['requests'])
    rows, playback, accuracy = [], [], []
    devices = set()
    for pair in (entry, everyday):
        if type(pair) is not tuple or len(pair) != 2 or type(pair[0]) is not Binding:
            raise ValueError('Need a binding and the original capture bytes')
        saved, raw = pair
        phone = saved.phone
        if (type(phone) is not Phone or any(type(v) is not str for v in vars(phone).values())
                or any(type(n) is not int or not 0 < n < 1 << 31 for n in (saved.phone_id, saved.run, build_id))
                or saved.phone_id in devices):
            raise ValueError('Need distinct phone aliases and positive Int identities')
        devices.add(saved.phone_id)
        if type(raw) is not bytes or sha256(raw).hexdigest() != saved.capture_sha256:
            raise ValueError('Capture does not match the independently saved digest')
        try:
            record = json.loads(raw.decode('utf-8'), object_pairs_hook=unique_fields)
        except RecursionError as error:
            raise ValueError('Too deeply nested capture') from error
        identity = dict(phone=saved.phone_id, run=saved.run, build=build_id, tier=phone.tier, label=phone.label,
                        model=phone.model, android=phone.android, day=phone.day, revision=phone.build,
                        fixture_sha256=fixture_sha256)
        for name in ('fixture', 'frame_count', 'seed', 'key_frame'):
            identity[name] = plan.get(name)
        measures = {'firstMovingNs', 'playbackSeconds', 'dropped', 'stepFrom', 'stepPrinted', 'stepNs', 'seeks'}
        if type(record) is not dict or record.keys() != identity.keys() | measures | DIAGNOSTICS:
            raise ValueError('Expected one complete clip capture')
        for name, value in identity.items():
            if type(record[name]) is not type(value) or record[name] != value:
                raise ValueError(f'Capture disagrees on {name}')
        if phone.build != plan.get('build') or phone.tier not in bench['TIERS']:
            raise ValueError('Wrong build or unknown tier')
        seeks = record['seeks']
        if type(seeks) is not list or len(seeks) != 50 or any(type(s) is not list or len(s) != 3 for s in seeks):
            raise ValueError('Need exactly 50 raw seek triples')
        slowest = max(millis(ns) for _, _, ns in seeks)
        pairs = [(requested, printed) for requested, printed, _ in seeks]
        wrong = sum(a != b for a, b in pairs)
        key, start, end = identity['key_frame'], record['stepFrom'], record['stepPrinted']
        first = millis(record['firstMovingNs'])
        seconds, drops = record['playbackSeconds'], record['dropped']
        run = str(saved.run)
        fixture = identity['fixture'], identity['frame_count'], identity['seed']
        context = (phone, run, *fixture, key)
        diagnostics = ClipDiagnostics(**{name: record[name] for name in DIAGNOSTICS})
        trace = bench['StepTrace'](*context, start, end, record['stepNs'])
        source = bench['PlaybackTrace'](*context, record['firstMovingNs'], seconds, drops,
                                        missed_step=trace if end != key else None)
        bound = bench['PlaybackDiagnostics'](source, diagnostics, saved.opening, saved.phone_id, build_id)
        playback.append(replace(source, diagnostics=bound))

        def row(name, value, **evidence):
            return bench['Reading'](phone, bench['CLIP_DRIVER'], run, name, str(value), fixture=fixture[0],
                                    frame_count=fixture[1], seed=fixture[2], **evidence)

        seek_trace = bench['SeekTrace'](*context, seeks)
        misses = row('wrongSeeksOf50', wrong, attempts=50, seek_trace=seek_trace if wrong else None)
        accuracy.append((misses, key, pairs))
        rows.extend((misses, row('droppedPerMin', drops, playback_seconds=seconds)))
        rows.append(row('firstFrameMs', first))
        if not wrong:
            rows.append(row('seekMs', slowest, seek_trace=seek_trace))
        if end == key:
            rows.append(row('stepBackMs', millis(trace.step_ns), step_trace=trace, key_frame=key,
                            step_from=start, step_printed=end))
    try:
        battery = list(battery_readings)
    except TypeError as error:
        raise ValueError('Need iterable battery readings') from error
    if any(type(row) is not bench['Reading'] or row.driver != bench['BATTERY_DRIVER'] for row in battery):
        raise ValueError('Only P47.19 readings can supplement the pinned captures')
    return checked['check_clip_inputs'](plan, *accuracy, readings=rows + battery, playback_traces=playback,
                                        strict_phone=strict_phone, stress_summaries=stress_summaries)
