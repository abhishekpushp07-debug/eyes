"""P48.06 offline rehearsal. Accept synthetic measurements only, never read media."""

import argparse
from decimal import Decimal, InvalidOperation
import json
import math
from pathlib import Path
import re
import sys
import tomllib

TARGETS = tomllib.loads(Path(__file__).with_name("targets.toml").read_text("utf-8"))
VIDEO = TARGETS["video"]
VOICE = TARGETS["voice"]
FILE = {"width", "height", "bytes", "sha256", "metadata_blocks"}
MOVIE = FILE | {"codec", "cfr", "fps", "frame_count", "keyframes", "large_swings", "voice"}


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def fields(row, keys, name):
    require(type(row) is dict and row.keys() == keys, f"{name} fields")


def digest(value):
    require(isinstance(value, str) and re.fullmatch("[0-9a-f]{64}", value), "sha256")


def text(value):
    return isinstance(value, str) and value.isprintable() and bool(value.strip())


def audio(voice):
    if voice is None:
        return
    fields(voice, {"channels", "hz", "lufs", "peak_dbtp"}, "voice")
    for k in ("channels", "hz"):
        require(type(voice[k]) is int and voice[k] == VOICE[k], k)
    for k in ("lufs", "peak_dbtp"):
        x = voice[k]
        require(type(x) is int or type(x) in (float, Decimal) and math.isfinite(x), k)
    # Compare directly. Subtracting the target can round a near miss onto the limit.
    target, tolerance = VOICE["lufs"], VOICE["tolerance_lu"]
    require(target - tolerance <= voice["lufs"] <= target + tolerance, "lufs")
    require(voice["peak_dbtp"] < VOICE["peak_below_dbtp"], "peak_dbtp")


def movie(row, side, seconds):
    # P48.07 reads both dimensions as unsigned 16-bit avc1 fields.
    require(max(row["width"], row["height"]) <= 65535, "movie dimensions")
    require(min(row["width"], row["height"]) == side, "short side")
    require(row["codec"] == VIDEO["codec"] and row["cfr"] is True, "codec or rate")
    n, fps = row["frame_count"], row["fps"]
    require(type(fps) is int and 1 <= fps <= 1000, "fps")
    require(type(n) is int and 1 <= n <= seconds * fps, "duration")
    keys, swings = row["keyframes"], row["large_swings"]
    for frames in (keys, swings):
        require(type(frames) is list and all(type(f) is int and 0 <= f < n for f in frames), "frame index")
        require(all(a < b for a, b in zip(frames, frames[1:])), "frame order")
    require(keys and keys[0] == 0, "first keyframe")
    # Match P48.05 ExactSeek through the final displayed frame, including odd frame rates.
    for a, b in zip(keys, keys[1:] + [n - 1]):
        require((b - a) * 1000 <= VIDEO["keyframe_ms"] * fps, "keyframe gap")
    limit = VIDEO["swings_per_second"]
    for i in range(limit, len(swings)):
        require(swings[i] - swings[i - limit] >= fps, "flash rate")
    audio(row["voice"])
    return n, fps, row["voice"] is not None


def validate(data, kind):
    fields(data, {"synthetic", "tool", "model", "nobody_real", "consent_ref", "input_sha256",
                  "lock_sha256", "files"}, "report")
    require(data["synthetic"] is True and data["nobody_real"] is True and data["consent_ref"] is None,
            "synthetic only")
    require(text(data["tool"]) and text(data["model"]), "tool and model")
    digest(data["input_sha256"])
    digest(data["lock_sha256"])
    target = TARGETS[kind]
    sides = target["short_sides"]
    files = data["files"]
    expected = {str(side): MOVIE for side in sides}
    expected["poster"] = FILE
    if kind == "clip":
        expected["strip"] = FILE | {"stills"}
    fields(files, expected.keys(), "outputs")
    for name, schema in expected.items():
        row = files[name]
        fields(row, schema, name)
        for k in ("width", "height", "bytes"):
            require(type(row[k]) is int and row[k] > 0, k)
        require(type(row["metadata_blocks"]) is int and row["metadata_blocks"] == 0, "metadata")
        digest(row["sha256"])
    tracks = [movie(files[str(side)], side, target["seconds"]) for side in sides]
    require(len(set(tracks)) == 1, "sizes disagree")
    if kind == "clip":
        n, fps, _ = tracks[0]
        strip = files["strip"]
        stills = strip["stills"]
        require(stills == list(range(0, n, fps)) and all(type(i) is int for i in stills), "strip")
        require(strip["width"] * strip["height"] >= len(stills), "strip capacity")


def unique(pairs):
    obj = dict(pairs)
    require(len(obj) == len(pairs), "duplicate key")
    return obj


def canonical(value):
    # Keep a valid peak strictly below the limit in the printed report as well.
    if isinstance(value, Decimal):
        whole, _, fraction = format(value, "f").partition(".")
        return whole + "." + (fraction.rstrip("0") or "0")
    if isinstance(value, dict):
        return "{" + ",".join(json.dumps(k) + ":" + canonical(value[k]) for k in sorted(value)) + "}"
    # All lists in a validated report are integer frame indices.
    return json.dumps(value, allow_nan=False, separators=(",", ":"))


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    parser.add_argument("title")
    parser.add_argument("file", help="synthetic label only")
    parser.add_argument("--as", dest="asset_id", required=True)
    parser.add_argument("--kind", choices=("clip", "film"), required=True)
    parser.add_argument("--source", choices=("generated",), required=True)
    parser.add_argument("--by", required=True)
    parser.add_argument("--licence", required=True)
    args = vars(parser.parse_args())
    try:
        require(all(map(text, args.values())), "blank argument")
        for key in ("title", "file", "asset_id"):
            require(re.fullmatch("[a-z0-9]+(-[a-z0-9]+)*", args[key]), "synthetic slug")
        data = json.load(sys.stdin, object_pairs_hook=unique, parse_float=Decimal)
        validate(data, args["kind"])
        report = {"status": "SYNTHETIC_METADATA_ONLY", **args, **data}
        print(canonical(report))
    except InvalidOperation:
        parser.error("invalid decimal")
    except (ValueError, RecursionError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
