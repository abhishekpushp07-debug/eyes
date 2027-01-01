"""Read one original P47.16 synthetic block for the P47.22 paired collector."""
from hashlib import sha256

from collect_clips import bench


def read_stress(source, digest, raw):
    """Keep the caller's saved StressRun and digest independent of the incoming bytes."""
    if (type(source) is not bench['StressRun'] or type(source.phone) is not bench['Phone']
            or type(source.lighter) is not bool or type(digest) is not str
            or type(raw) is not bytes or sha256(raw).hexdigest() != digest):
        raise ValueError('Need the saved stress context and original bytes')
    header, *lines = raw.decode('ascii').splitlines()
    phone = source.phone
    expected = [phone.label, phone.model, phone.android, phone.build, phone.day, phone.tier,
                source.run, str(source.lighter).lower()]
    if header.split('\t') != expected or len(lines) != 6:
        raise ValueError('Need six routes for the saved phone, run, tier and mode')
    rows = []
    for line in lines:
        key, count, p50, p95, p99, pss, score, ms, route, original, charges = line.split()
        if score not in ('true', 'false', 'null'):
            raise ValueError('Unknown stress score')
        within = None if score == 'null' else score == 'true'
        values = None if charges == 'null' else tuple(map(int, charges.split(',')))
        end = bench['StressEnd'](source, route, int(original), values, _block=digest)
        rows.append(bench['StressSummary'](source, key, int(count), int(p50), int(p95), int(p99), int(pss),
                                           within, None if ms == 'null' else ms, end))
    return tuple(rows)
