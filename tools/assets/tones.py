#!/usr/bin/env python3
"""Regenerate the short interface sounds from deterministic impulses."""
import argparse
import math
from pathlib import Path
import struct
import subprocess
import tempfile
import wave

# Frequency (Hz), length (ms), attack (ms), decay (ms), filtered noise fraction.
# A tone that is held adds its second frequency and its level, or it would drown the short ones.
SHAPES = {
    "send": (970, 103, 4, 21, .26),
    "receive": (1350, 58, 2, 10, .49),
    "receive.other": (735, 118, 4, 23, .35),
    "notify": (1060, 187, 5, 36, .20),
    "pin": (1770, 97, 2, 17, .57),
    "right": (1240, 164, 8, 29, .13),
    "wrong": (178, 143, 3, 28, .55),
    "lock": (330, 92, 2, 18, .81),
    "unlock": (480, 88, 2, 15, .70),
    "card": (625, 146, 7, 27, .88),
    "paper": (128, 121, 2, 19, .62),
    "removed": (99, 286, 3, 56, .54),
    "reminder": (1608, 246, 9, 47, .11),
    "call": (582, 295, 14, 52, .23),
    "ring": (587, 390, 12, 230, .04, 880, .8),
    "ringback": (400, 370, 18, 900, .02, 450, .35),
}
RATE = 24000
DEFAULT = Path(__file__).resolve().parents[2] / "media/src/main/assets/cues"


def render(shape):
    hz, length, attack, decay, noise, second, level = shape if len(shape) > 5 else (*shape, shape[0], 1)
    seed, filtered = hz, 0
    for i in range(length * RATE // 1000):
        seed = (1664525 * seed + 1013904223) & 0xffffffff
        filtered = .72 * filtered + .28 * (2 * seed / 2**32 - 1)
        ms = i * 1000 / RATE
        envelope = min(1, ms / attack, (length - ms) / 6) * math.exp(-ms / decay)
        impulse = level * sum(math.sin(2 * math.pi * tone * i / RATE) for tone in (hz, second)) / 2
        yield round(19000 * envelope * ((1 - noise) * impulse + noise * filtered))


def encode(shape, target):
    with tempfile.TemporaryDirectory() as tmp:
        source = Path(tmp) / "impulse.wav"
        pcm = list(render(shape))
        with wave.open(str(source), "wb") as out:
            out.setparams((1, 2, RATE, len(pcm), "NONE", "NONE"))
            out.writeframes(struct.pack("<%dh" % len(pcm), *pcm))
        subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-i", str(source),
                        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                        "-codec:a", "libvorbis", "-q:a", "3", str(target)], check=True)
        subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-xerror", "-i", str(target),
                        "-f", "null", "-"], check=True)
        if shape[1] > 400 or target.stat().st_size > 12000:
            raise ValueError(target.name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--out", type=Path, default=DEFAULT)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        folder = Path(tmp) if args.check else args.out
        folder.mkdir(exist_ok=True, parents=True)
        for name, shape in SHAPES.items():
            output = folder / ("ui.%s.ogg" % name)
            encode(shape, output)
            if args.check and output.read_bytes() != (args.out / output.name).read_bytes():
                raise SystemExit("Different bytes in " + output.name)
        print("Decoded", len(SHAPES), "mono Vorbis cues. Longest ms", max(v[1] for v in SHAPES.values()))
        print("Total bytes", sum(p.stat().st_size for p in folder.glob("ui.*.ogg")))


if __name__ == "__main__":
    main()
