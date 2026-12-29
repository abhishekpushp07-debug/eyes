"""Prepare a mono bed with an exclusive loop end."""

import argparse
import math
import struct
import sys
import wave
from array import array
from pathlib import Path

RATE = 48000
MS = RATE // 1000
MIN_SPAN = 8 * RATE
FADE = 50 * MS
MAX_JUMP = 0.01
MAX_DISTANCE = 0.35
WINDOW = 512
BINS = (1, 2, 3, 4, 6, 8, 11, 15, 20, 28, 40, 57, 80, 113, 160, 224)


def spectrum(samples):
    """Goertzel magnitudes at selected frequencies on a Hann window."""
    frame = [x * (0.5 - 0.5 * math.cos(math.tau * i / (WINDOW - 1))) for i, x in enumerate(samples)]
    magnitudes = []
    for k in BINS:
        factor = 2 * math.cos(math.tau * k / WINDOW)
        a = b = 0.0
        for value in frame:
            a, b = value + factor * a - b, a
        magnitudes.append(math.hypot(a - b * factor / 2, b * math.sin(math.tau * k / WINDOW)))
    return magnitudes


def points(pcm):
    if len(pcm) < MIN_SPAN + FADE + 1:
        raise ValueError("need at least eight seconds plus crossfade and a final crossing")
    # Prefer exact binding positions. Otherwise trim a common sub-ms prefix.
    best = None
    for offset in range(MS):
        crossings = [i for i in range(FADE + offset, len(pcm), MS) if pcm[i-1] < 0 <= pcm[i]]
        if not crossings or crossings[-1] - crossings[0] < MIN_SPAN:
            continue
        candidate = match(pcm, crossings, 8 if offset else 128)
        if candidate is not None and (best is None or candidate < best):
            best = candidate
        if offset == 0 and best is not None and best[0] <= MAX_DISTANCE:
            break
    if best is None:
        raise ValueError("no clean rising crossings eight seconds apart, record a longer take")
    distance, jump, start, end = best
    if distance > MAX_DISTANCE:
        raise ValueError(f"spectral distance {distance:.4f} exceeds {MAX_DISTANCE}, record a longer take")
    return start, end, jump, distance


def match(pcm, crossings, limit):
    if len(crossings) > limit:
        crossings = [crossings[i * (len(crossings) - 1) // (limit - 1)] for i in range(limit)]
    frames = {}
    best = None
    for end in crossings:
        right = spectrum(pcm[end-WINDOW:end])
        for start, left in frames.items():
            if end - start < MIN_SPAN:
                break
            jump = (pcm[start] - pcm[start-1]) / 32768
            scale = math.hypot(*left) + math.hypot(*right)
            if jump > MAX_JUMP or not scale:
                continue
            distance = math.dist(left, right) / scale
            candidate = distance, jump, start, end
            if best is None or candidate < best:
                best = candidate
        frames[end] = right
    return best


def render(source: Path, output: Path):
    with wave.open(str(source), "rb") as wav:
        if (wav.getnchannels(), wav.getsampwidth(), wav.getframerate()) != (1, 2, RATE):
            raise ValueError("expected 48 kHz mono 16-bit PCM WAV")
        raw = wav.readframes(wav.getnframes())
        if len(raw) != wav.getnframes() * 2:
            raise ValueError("truncated WAV")
    pcm = array("h", raw)
    if sys.byteorder != "little":
        pcm.byteswap()
    start, end, jump, distance = points(pcm)
    for i in range(FADE):
        wet = 0.5 - 0.5 * math.cos(math.pi * i / (FADE - 1))
        tail = end - FADE + i
        pcm[tail] = round((1 - wet) * pcm[tail] + wet * pcm[start - FADE + i])
    if sys.byteorder != "little":
        pcm.byteswap()
    trim = start % MS
    with output.open("xb") as stream, wave.open(stream, "wb") as wav:
        wav.setparams((1, 2, RATE, end - trim, "NONE", ""))
        wav.writeframes(pcm[trim:end].tobytes())
    return start - trim, end - trim, jump, distance, trim


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path)
    args = parser.parse_args()
    output = args.file.with_suffix(".loop.wav")
    try:
        start, end, jump, distance, trim = render(args.file, output)
    except (ValueError, OSError, wave.Error, EOFError, struct.error) as exc:
        parser.error(str(exc) or "invalid WAV")
    print(f"loopStartMs = {start // MS}\nloopEndMs = {end // MS}")
    print(f"# trimmed {trim} samples, output [{start}, {end}) jump {jump:.6f} <= {MAX_JUMP} distance {distance:.6f} <= {MAX_DISTANCE}")


if __name__ == "__main__":
    main()
