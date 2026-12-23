#!/usr/bin/env python3
"""Generate the three original mini fixtures in an empty destination. Requires ffmpeg."""

import argparse
from pathlib import Path
import shutil
import subprocess
import tempfile

from peaks import write_sidecar


def generate(output: Path) -> None:
    outputs = (
        Path("img/e1/corners-52.webp"),
        Path("img/e1/corners-44.webp"),
        Path("audio/voice/e1/tone.ogg"),
        Path("audio/voice/e1/tone.peaks.json"),
    )
    if any((output / path).exists() for path in outputs):
        raise FileExistsError("existing mini media files must be preserved")
    with tempfile.TemporaryDirectory() as temporary:
        work = Path(temporary)
        for path in outputs:
            (work / path).parent.mkdir(parents=True, exist_ok=True)
        base = ["ffmpeg", "-nostdin", "-v", "error", "-f", "lavfi", "-i"]
        for path, x in zip(outputs[:2], (52, 44)):
            blocks = [(4, 4, "0c4875"), (52, 4, "c16410"), (4, 36, "157950"), (x, 36, "792968")]
            pattern = "color=c=0xe6ecef:s=64x48:d=1,format=rgba"
            for left, top, color in blocks:
                pattern += f",drawbox=x={left}:y={top}:w=8:h=8:color=0x{color}:t=fill"
            subprocess.run(
                base + [pattern, "-frames:v", "1", "-c:v", "libwebp", "-lossless", "1",
                        "-pix_fmt", "bgra", "-threads", "1", str(work / path)],
                check=True,
            )
        tone = work / outputs[2]
        subprocess.run(
            base + ["sine=frequency=440:duration=1:sample_rate=48000", "-ac", "1", "-c:a", "libopus",
                    "-b:a", "32k", "-bitexact", str(tone)],
            check=True,
        )
        write_sidecar(tone)
        for path in outputs:
            (output / path).parent.mkdir(parents=True, exist_ok=True)
            with (work / path).open("rb") as source, (output / path).open("xb") as target:
                shutil.copyfileobj(source, target)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--output", type=Path,
        default=Path(__file__).resolve().parents[2] / "titles/_fixtures/mini/assets",
    )
    args = parser.parse_args()
    try:
        generate(args.output)
    except (OSError, ValueError, subprocess.CalledProcessError) as exc:
        parser.exit(1, f"fixture generation failed: {exc}\n")


if __name__ == "__main__":
    main()
