"""Run from the source checkout with the existing synthetic mini asset root as the argument."""
import argparse
import json
from pathlib import Path
from subprocess import run
from sys import executable
from tempfile import TemporaryDirectory

from PIL import Image


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def verify_waveform(root):
    folder = root / 'audio/voice/e1'
    prior = json.loads((folder / 'tone.peaks.json').read_text(encoding='utf-8'))
    with TemporaryDirectory() as stage:
        clip = Path(stage) / 'clip.ogg'
        clip.write_bytes((folder / 'tone.ogg').read_bytes())
        sidecar = clip.with_suffix('.peaks.json')
        for _ in range(2):
            run([executable, 'tools/assets/peaks.py', str(clip)], check=True)
            result = json.loads(sidecar.read_text(encoding='utf-8'))
            require(prior == result, 'waveform changed')
        levels = result['peaks']
        require(len(levels) == 64 and all(type(p) is int and 0 <= p <= 255 for p in levels), 'invalid levels')
        require(result['durationMs'] == 1000, 'unexpected duration')
        # A failed run must leave a previously valid sidecar intact.
        valid = sidecar.read_bytes()
        for data in (b'', b'OggS' + bytes(15)):
            clip.write_bytes(data)
            failed = run([executable, 'tools/assets/peaks.py', str(clip)], capture_output=True)
            require(failed.returncode != 0 and sidecar.read_bytes() == valid, 'invalid input overwritten')
        print('P19.10\tduration_ms=1000 bins=64 matching_passes=2 rejected_inputs=2 preserved_sidecars=2')


def verify_images(root):
    images = []
    for x in (44, 52):
        with Image.open(root / f'img/e1/corners-{x}.webp') as decoded:
            require(decoded.format == 'WEBP' and decoded.size == (64, 48), 'invalid image')
            images.append(decoded.convert('RGBA'))
    a, b = images
    changed = [(x, y) for y in range(48) for x in range(64) if a.getpixel((x,y)) != b.getpixel((x,y))]
    require(len(changed) == 128, 'unexpected changed area')
    require(all(44 <= x < 60 and y >= 24 for x,y in changed), 'unexpected changed position')
    require(len({y for _,y in changed}) == 8, 'unexpected mark height')
    print('P19.25\twebp=2 width=64 height=48 changed_pixels=128 moved_mark=8x8')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('assets', type=Path)
    root = parser.parse_args().assets
    verify_waveform(root)
    verify_images(root)
