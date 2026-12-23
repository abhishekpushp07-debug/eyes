#!/usr/bin/env python3
"""Build a compact voice waveform from decoded Ogg audio. Requires ffmpeg."""

import argparse
from array import array
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

RATE = 48_000
BINS = 64
SAMPLE_BYTES = 2
FULL_SCALE = 32_768


def analyze(source: Path) -> dict:
    """Measure decoded samples after codec trimming, including any silence."""
    if source.suffix.lower() != ".ogg":
        raise ValueError("expected an .ogg voice clip")
    with source.open("rb") as clip:
        if clip.read(4) != b"OggS":
            raise ValueError("missing Ogg header")
    with tempfile.TemporaryFile() as pcm:
        subprocess.run(
            [
                "ffmpeg", "-nostdin", "-v", "error", "-xerror", "-protocol_whitelist", "file,pipe",
                "-f", "ogg", "-i", str(source.resolve()), "-map", "0:a:0", "-vn",
                "-ac", "1", "-ar", str(RATE), "-f", "s16le", "pipe:1",
            ],
            check=True,
            stdout=pcm,
        )
        count, remainder = divmod(pcm.tell(), SAMPLE_BYTES)
        if count == 0 or remainder:
            raise ValueError("empty or incomplete decoded audio")
        pcm.seek(0)
        peaks = []
        start = 0
        for i in range(1, BINS + 1):
            end = i * count // BINS
            remaining = end - start
            peak = 0
            while remaining:
                samples = array("h")
                samples.fromfile(pcm, min(remaining, RATE))
                if sys.byteorder != "little":
                    samples.byteswap()
                peak = max(peak, abs(min(samples)), max(samples))
                remaining -= len(samples)
            peaks.append((peak * 255 + FULL_SCALE // 2) // FULL_SCALE)
            start = end
        return {"durationMs": (count * 1000 + RATE // 2) // RATE, "peaks": peaks}


def write_sidecar(source: Path) -> Path:
    result = analyze(source)
    destination = source.with_suffix(".peaks.json")
    temporary = tempfile.NamedTemporaryFile(
        mode="w", encoding="utf-8", dir=destination.parent, delete=False,
    )
    try:
        with temporary:
            json.dump(result, temporary, separators=(",", ":"))
            temporary.write("\n")
        os.replace(temporary.name, destination)
    finally:
        Path(temporary.name).unlink(missing_ok=True)
    return destination


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("clip", type=Path)
    args = parser.parse_args()
    try:
        write_sidecar(args.clip)
    except (OSError, ValueError, EOFError, subprocess.CalledProcessError) as exc:
        parser.exit(1, f"peak extraction failed: {exc}\n")


if __name__ == "__main__":
    main()
