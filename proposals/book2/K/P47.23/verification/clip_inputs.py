"""Check both step 26 records and optional non-clip evidence for a third phone offline."""
from collections.abc import Iterable, Sequence, Sized
from dataclasses import replace
from pathlib import Path
import re
import runpy

root = Path(__file__).resolve().parents[2]
bench = runpy.run_path(str(root / 'P47.22/tools/device/bench_book2.py'))
requests = runpy.run_path(str(root / 'P48.24/verification/clip_plan.py'))['requests']
_OMITTED = object()


def evidence_rows(values, name, capture=lambda row: row):
    """Save each row before advancing its producer and preserve in-bounds lookup errors."""
    if not isinstance(values, Iterable) or getattr(type(values), '__iter__', None) is Sequence.__iter__:
        try:
            iterator = iter(values)
        except TypeError as error:
            raise ValueError(f'Need iterable {name}') from error
        if isinstance(values, Sized):
            # Python's fallback iterator treats even a nested IndexError as exhaustion.
            size = len(values)
            rows = [capture(values[i]) for i in range(size)]
            try:
                values[size]
            except (IndexError, StopIteration):
                return rows
            raise ValueError(f'Extra row beyond declared length of {name}')
        values = iterator
    # Opening a one-shot source can change its remaining count. Keep the original promise.
    size = len(values) if isinstance(values, Sized) else None
    rows = []
    for row in values:
        if len(rows) == size:
            raise ValueError(f'Extra row beyond declared length of {name}')
        rows.append(capture(row))
    if size is not None and len(rows) != size:
        raise ValueError(f'Incomplete {name}: expected {size} rows, received {len(rows)}')
    return rows


def _snapshot_seeks(row):
    trace = row.seek_trace
    if trace is None:
        return row
    if (not isinstance(trace, bench['SeekTrace']) or not isinstance(trace.seeks, (list, tuple))
            or len(trace.seeks) != 50):
        raise ValueError('Need the 50 original seek triples')
    events = []
    for event in trace.seeks:
        if not isinstance(event, (list, tuple)) or len(event) != 3:
            raise ValueError('Need requested frame, printed frame and elapsed nanoseconds')
        events.append(tuple(event))
    return replace(row, seek_trace=replace(trace, seeks=tuple(events)))


def check_clip_inputs(plan, entry, everyday, *, readings=_OMITTED, playback_traces=(), stress_summaries=(),
                      strict_phone=None, observations=None):
    """Check both traces and render all phones together so P47.22 can detect run ID reuse."""
    if not isinstance(plan, dict):
        raise ValueError('Need a saved plan')
    # A staged iterator can change the caller's plan before the renderer sees it.
    plan = dict(plan)
    # The saved (digest, bytes) pairs are immutable. Keep their phone assignments before opening any source.
    if type(observations) is dict:
        observations = observations.copy()
    if 'expected_stress' in plan:
        plan['expected_stress'] = bench['stress_pins'](plan)
    if isinstance(plan.get('requests'), (list, tuple)):
        plan['requests'] = tuple(plan['requests'])
    if any(not isinstance(t, (list, tuple)) or len(t) != 3 for t in (entry, everyday)):
        raise ValueError('Need a saved plan and two phone records')
    # Check identities on the caller's rows. Both validation and rendering use the same private triples.
    rows = [entry[0], everyday[0]]
    if any(getattr(row, 'key', None) != 'wrongSeeksOf50' for row in rows):
        raise ValueError('Need the seek accuracy row')
    snapshots = {id(row): _snapshot_seeks(row) for row in rows}
    records = []
    for row, key_frame, seeks in (entry, everyday):
        if not isinstance(seeks, (list, tuple)) or len(seeks) != 50:
            raise ValueError('Need all 50 raw seeks')
        pairs = []
        for pair in seeks:
            if not isinstance(pair, (list, tuple)) or len(pair) != 2:
                raise ValueError('Need requested and printed frame numbers')
            pairs.append(tuple(pair))
        records.append((snapshots[id(row)], key_frame, pairs))
    accuracy = []

    def capture(row):
        key = getattr(row, 'key', None)
        if key == 'wrongSeeksOf50':
            accuracy.append(row)
            return snapshots.get(id(row), row)
        if key == 'seekMs':
            # The producer may reuse its event buffer as soon as iteration resumes.
            return _snapshot_seeks(row)
        return row

    batch = evidence_rows(rows if readings is _OMITTED else readings, 'readings', capture)
    if len(accuracy) != 2 or any(sum(r is checked for r in accuracy) != 1 for checked in rows):
        raise ValueError('Need each checked accuracy row exactly once')
    playback = evidence_rows(playback_traces, 'playback_traces')
    stress = evidence_rows(stress_summaries, 'stress_summaries')
    expected = requests(plan.get('frame_count'), plan.get('seed'))
    order = plan.get('requests')
    if (not isinstance(order, (list, tuple)) or len(order) != len(expected)
            or any(type(n) is not int for n in order) or list(order) != expected):
        raise ValueError('Saved order disagrees with the seeded requests')
    for row, key_frame, seeks in records:
        if type(key_frame) is not int or not 0 <= key_frame < plan['frame_count'] - 1:
            raise ValueError('Need a key frame with a successor')
        actual = dict(build=row.phone.build, fixture=row.fixture, frame_count=row.frame_count,
                      seed=row.seed, key_frame=key_frame)
        for field, value in actual.items():
            if type(plan.get(field)) is not type(value) or plan[field] != value:
                raise ValueError(f'{field} does not match the saved plan')
        # P47.22 permits integral decimals with up to 18 fractional digits, including signed zero.
        count = row.value if isinstance(row.value, str) else ''
        reported = re.fullmatch(r'(-?0|[1-9][0-9]?)(?:\.0{1,18})?', count)
        if not reported or int(reported[1]) > 50:
            raise ValueError('Need a whole miss count from 0 to 50')
        trace = row.seek_trace
        wrong = 0
        for index, (target, pair) in enumerate(zip(order, seeks, strict=True)):
            requested, printed = pair
            if type(requested) is not int or requested != target:
                raise ValueError('Request out of order or different from plan')
            if printed is not None and (type(printed) is not int or not -(1 << 31) <= printed < 1 << 31):
                raise ValueError('Need a printed Int frame number or None')
            if trace is not None:
                event = trace.seeks[index]
                if (type(event[0]) is not int or type(event[1]) is not type(printed)
                        or (event[0], event[1]) != (requested, printed)):
                    raise ValueError('Seek detail disagrees with the checked pair')
            wrong += requested != printed
        if int(reported[1]) != wrong:
            raise ValueError('Raw misses disagree with the reported count')
    phones = [row.phone for row in rows]
    if strict_phone is not None:
        if type(strict_phone) is not bench['Phone'] or strict_phone.build != plan['build']:
            raise ValueError('Need the Strict phone on the saved build')
        if any(r.driver == bench['CLIP_DRIVER'] and r.phone == strict_phone for r in batch):
            raise ValueError('Only Entry and Everyday can supply clip readings')
        phones.append(strict_phone)
    return bench['numbers'](phones, batch, clip_plan=plan,
                            playback_traces=playback, stress_summaries=stress, observations=observations)
