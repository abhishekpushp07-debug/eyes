"""Check a saved synthetic seek plan independently of both phones. No device or media access."""
from pathlib import Path
import re
import runpy

validate = runpy.run_path(str(Path(__file__).resolve().parents[2] / 'P48.06/tools/video/intake.py'))['validate']


def requests(frame_count, seed):
    """Mirror ClipBenchmark.requests, including java.util.Random.nextInt rejection."""
    if type(frame_count) is not int or not 50 <= frame_count <= 90_000:
        raise ValueError('Need 50 to 90000 frames')
    if type(seed) is not int or not -(1 << 63) <= seed < 1 << 63:
        raise ValueError('Need a signed 64-bit seed')
    multiplier = 0x5DEECE66D
    mask = (1 << 48) - 1
    state = (seed ^ multiplier) & mask
    frames = list(range(frame_count))
    for i in range(50):
        bound = frame_count - i
        while True:
            state = (state * multiplier + 11) & mask
            bits = state >> 17
            if bound & (bound - 1) == 0:
                offset = (bound * bits) >> 31
                break
            offset = bits % bound
            if bits - offset + bound <= 1 << 31:
                break
        j = i + offset
        frames[i], frames[j] = frames[j], frames[i]
    return frames[:50]


def check_clip_plan(measurements, plan):
    """Validate the raw P48.06 fixture and the six saved P47.23 inputs before comparing traces."""
    validate(measurements, 'clip')
    if not isinstance(plan, dict):
        raise ValueError('Need a saved plan')
    build, fixture = plan.get('build'), plan.get('fixture')
    if not isinstance(build, str) or not re.fullmatch('[0-9a-f]{40}', build):
        raise ValueError('Need a full build revision')
    if type(fixture) is not int or not 1 <= fixture < 1 << 31:
        raise ValueError('Need a positive fixture alias')
    count, key = plan.get('frame_count'), plan.get('key_frame')
    expected = requests(count, plan.get('seed'))
    files = measurements['files']
    if count != files['540']['frame_count']:
        raise ValueError('Wrong fixture frame count')
    if (type(key) is not int or not 0 <= key < count - 1
            or any(key not in files[side]['keyframes'] for side in ('360', '540'))):
        raise ValueError('Need a key frame with a successor in both sizes')
    order = plan.get('requests')
    if (not isinstance(order, (list, tuple)) or len(order) != 50 or any(type(n) is not int for n in order)
            or list(order) != expected):
        raise ValueError('Saved order disagrees with the seeded requests')
