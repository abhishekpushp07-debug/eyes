#!/usr/bin/env python3
"""Make the tiny films of FilmHeaderTest and write down what ffprobe says about them: film_fixtures.py <folder>."""
from argparse import Namespace
import json
from pathlib import Path
import subprocess
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import intake  # noqa: E402

SOUND = ("-f", "lavfi", "-i", "sine=d=2")
MOVING = ("-f", "lavfi", "-i", "testsrc2=s=160x90:r=20:d=2,format=yuv420p")
STILL = ("-f", "lavfi", "-i", "color=gray:s=160x90:r=20:d=2,format=yuv420p")
CODER = ("-c:v", "libx264", "-crf", 51, "-bsf:v", "filter_units=remove_types=6", "-sc_threshold", 0)
HOUSE = (*CODER, "-profile:v", "main", "-bf", 0, "-g", 10, "-movflags", "+faststart")
FILMS = {
    # High profile, frames out of order, sound and a time code track, the head behind the pictures.
    "wild": (*SOUND, *MOVING, "-map", "0:a", "-map", "1:v", *CODER, "-profile:v", "high", "-bf", 3, "-g", 40,
             "-c:a", "aac", "-b:a", "16k", "-timecode", "00:00:00:00"),
    "uneven": (*STILL, "-vf", "setpts='PTS+gt(N,25)*0.3/TB'", "-fps_mode", "vfr", *HOUSE),
    "broadcast": ("-f", "lavfi", "-i", "color=gray:s=160x90:r=30000/1001:d=1,format=yuv420p", *HOUSE),
    "other": (*STILL, "-c:v", "mpeg4", "-g", 10, "-movflags", "+faststart"),
    # Longer than a clip may be and shorter than an opening. And a picture that is not 16 to 9.
    "long": ("-f", "lavfi", "-i", "color=gray:s=640x360:r=2:d=100,format=yuv420p", *HOUSE, "-g", 1),
    "narrow": ("-f", "lavfi", "-i", "color=gray:s=480x360:r=15:d=1,format=yuv420p", *HOUSE, "-g", 7),
}


def ffmpeg(*words):
    subprocess.run(["ffmpeg", "-v", "error", "-y", *map(str, words)], check=True)


def facts(path):
    told = json.loads(intake.run("ffprobe", "-v", "error", "-show_streams", "-show_entries", "packet=codec_type,flags",
                                 "-of", "json", path))
    kinds = [stream["codec_type"] for stream in told["streams"]]
    picture = told["streams"][kinds.index("video")]
    keys = [i for i, p in enumerate(p for p in told["packets"] if p["codec_type"] == "video") if "K" in p["flags"]]
    frames, rate = int(picture["nb_frames"]), picture["avg_frame_rate"].removesuffix("/1")
    steady = rate if rate == picture["r_frame_rate"].removesuffix("/1") and rate.isdigit() else "-"
    data = path.read_bytes()
    distance = max(b - a for a, b in zip(keys, [*keys[1:], frames]))
    return [path.stem, picture["codec_tag_string"], picture["width"], picture["height"], frames, steady, distance,
            "audio" in kinds, data.index(b"moov") < data.index(b"mdat")]


def main():
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as work:
        plain = Path(work) / "source.mp4"
        ffmpeg("-f", "lavfi", "-i", "color=gray:s=960x540:r=15:d=1", "-f", "lavfi", "-i", "sine=d=1", plain)
        intake.intake(Namespace(
            source=plain, id="plain", out=Path(work), kind="clip", episode=1, source_kind="composed", by="tests",
            licence="own work", tool=None, person=None, consent=None, date="2026-01-01", mute=False))
        for film in Path(work).glob("assets/clip/e1/*.mp4"):
            (out / film.name).write_bytes(film.read_bytes())
        for name, words in FILMS.items():
            ffmpeg(*words, "-map_metadata", -1, "-fflags", "+bitexact", out / f"{name}.mp4")
        # Cut without coding again: the first frames are still in the file, and a list of edits hides them.
        ffmpeg("-f", "lavfi", "-i", "color=gray:s=160x90:r=20:d=2,format=yuv420p", *HOUSE, Path(work) / "long.mp4")
        ffmpeg("-ss", .2, "-i", Path(work) / "long.mp4", "-c", "copy", "-fflags", "+bitexact",
               "-movflags", "+faststart", out / "cut.mp4")
    rows = [facts(path) for path in sorted(out.glob("*.mp4"))]
    (out / "facts.tsv").write_text("".join("\t".join(map(str, row)).lower() + "\n" for row in rows), "utf-8")


if __name__ == "__main__":
    main()
