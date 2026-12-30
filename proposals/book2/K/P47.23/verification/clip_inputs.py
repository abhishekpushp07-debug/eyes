"""Offline consistency check for the inputs to step 26. No timing or device collection."""
from decimal import Decimal
from pathlib import Path
import runpy

bench = runpy.run_path(str(Path(__file__).resolve().parents[2] / 'P47.22/tools/device/bench_book2.py'))


def check_clip_inputs(plan, entry, everyday):
    """Compare both traces with the saved P48.24 order, including on tiers without timing limits."""
    if not isinstance(plan, dict) or any(not isinstance(t, (list, tuple)) or len(t) != 3 for t in (entry, everyday)):
        raise ValueError('Need a saved plan and two phone records')
    rows = [entry[0], everyday[0]]
    if any(getattr(row, 'key', None) != 'wrongSeeksOf50' for row in rows):
        raise ValueError('Need the seek accuracy row')
    bench['numbers']([row.phone for row in rows], rows)
    order = plan.get('requests')
    if (not isinstance(order, (list, tuple)) or len(order) != 50
            or any(type(n) is not int or not 0 <= n < rows[0].frame_count for n in order)
            or len(set(order)) != 50):
        raise ValueError('Need the 50 distinct planned requests')
    for row, key_frame, seeks in (entry, everyday):
        if type(key_frame) is not int or not 0 <= key_frame < row.frame_count - 1:
            raise ValueError('Need a key frame with a successor')
        actual = dict(build=row.phone.build, fixture=row.fixture, frame_count=row.frame_count,
                      seed=row.seed, key_frame=key_frame)
        for field, value in actual.items():
            if type(plan.get(field)) is not type(value) or plan[field] != value:
                raise ValueError(f'{field} does not match the saved plan')
        if not isinstance(seeks, (list, tuple)) or len(seeks) != 50:
            raise ValueError('Need all 50 raw seeks')
        wrong = 0
        for target, pair in zip(order, seeks, strict=True):
            if not isinstance(pair, (list, tuple)) or len(pair) != 2:
                raise ValueError('Need requested and printed frame numbers')
            requested, printed = pair
            if type(requested) is not int or requested != target:
                raise ValueError('Request out of order or different from plan')
            if printed is not None and (type(printed) is not int or not -(1 << 31) <= printed < 1 << 31):
                raise ValueError('Need a printed Int frame number or None')
            wrong += requested != printed
        if Decimal(row.value) != wrong:
            raise ValueError('Raw misses disagree with the reported count')
