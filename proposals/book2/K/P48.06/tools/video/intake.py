"""P48.06 offline rehearsal. Accept synthetic measurements only, never read media."""

import argparse
from decimal import Decimal, InvalidOperation
from hashlib import sha256
import json
import math
from pathlib import Path
import re
import sys
import tomllib
from types import MappingProxyType

TARGETS = tomllib.loads(Path(__file__).with_name("targets.toml").read_text("utf-8"))
VIDEO = TARGETS["video"]
VOICE = TARGETS["voice"]
VOICE_RECEIPT_POLICY = "p38.02-v2"
MEASURED = {"width", "height", "bytes", "sha256"}
FILE = MEASURED | {"metadata_blocks"}
MOVIE = FILE | {"codec", "cfr", "fps", "frame_count", "keyframes", "large_swings", "voice"}
# P38.02 excludes private sidecar keys from the audio asset namespace.
RESERVED_AUDIO = {
    "source", "performer", "input_sha256", "output_sha256", "seconds", "lufs", "peak",
    "consent", "tool", "model", "imitates", "licence",
}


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
    require(kind in ("clip", "film"), "kind")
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
    facts = {}
    for name, schema in expected.items():
        row = files[name]
        fields(row, schema, name)
        for k in ("width", "height", "bytes"):
            require(type(row[k]) is int and row[k] > 0, k)
        require(type(row["metadata_blocks"]) is int and row["metadata_blocks"] == 0, "metadata")
        digest(row["sha256"])
        shape = (row["width"], row["height"], row["bytes"], "codec" in row)
        require(facts.setdefault(row["sha256"], shape) == shape, "conflicting file facts")
    tracks = [movie(files[str(side)], side, target["seconds"]) for side in sides]
    require(len(set(tracks)) == 1, "sizes disagree")
    if kind == "clip":
        n, fps, _ = tracks[0]
        strip = files["strip"]
        stills = strip["stills"]
        require(stills == list(range(0, n, fps)) and all(type(i) is int for i in stills), "strip")
        require(strip["width"] * strip["height"] >= len(stills), "strip capacity")


def same_source(take, source):
    if source is None:
        return take is None
    return type(take) is dict and take == source and all(type(take[k]) is type(source[k]) for k in source)


def matches_bytes(payload, row):
    return type(payload) is bytes and len(payload) == row["bytes"] and sha256(payload).hexdigest() == row["sha256"]


def verify_outputs(data, kind, checked_sources, observations, *, staged=None):
    """Compare raw claims with independent observations for an untrimmed synthetic run."""
    validate(data, kind)
    files = data["files"]
    high = files["540"]
    require(type(checked_sources) is list and len(checked_sources) == int(high["voice"] is not None), "source count")
    source = None
    if checked_sources:
        source, = checked_sources
        fields(source, {"asset", "kind", "bytes", "sha256", "frames", "rate"}, "source")
        digest(source["sha256"])
        asset = source["asset"]
        require(source["kind"] == "voice" and type(asset) is str
                and re.fullmatch("[a-z][a-z0-9_-]{0,127}", asset) and asset not in RESERVED_AUDIO, "source identity")
        require(all(type(source[k]) is int and source[k] > 0 for k in ("bytes", "frames", "rate")), "source facts")
        require(source["rate"] == high["voice"]["hz"], "source rate")
        require(source["frames"] * high["fps"] == high["frame_count"] * source["rate"], "source duration")
        # P38.02 charges the complete voice container against its nine-decimal sidecar duration.
        num, den = Decimal(f"{source['frames'] / source['rate']:.9f}").as_integer_ratio()
        require(source["bytes"] * den <= num * VOICE["source_bytes_per_second"], "source budget")

    if staged is not None:
        checked_source, voice_bytes = staged
        require(same_source(checked_source, source), "checked source")
        require(voice_bytes is None if source is None else matches_bytes(voice_bytes, source), "voice bytes")

    remaining = set(files)
    require(type(observations) is list and len(observations) == len(remaining), "observation count")
    for row in observations:
        fields(row, MEASURED | {"name", "voice"}, "observation")
        name = row["name"]
        require(type(name) is str and name in remaining, "observation name")
        remaining.remove(name)
        claim = files[name]
        require(all(type(row[k]) is type(claim[k]) and row[k] == claim[k] for k in MEASURED), "observed file")
        take = row["voice"]
        if not checked_sources or claim.get("voice") is None:
            require(take is None, "unexpected voice")
        else:
            require(same_source(take, source), "mux source")


def unique(pairs):
    obj = dict(pairs)
    require(len(obj) == len(pairs), "duplicate key")
    return obj


def check_lock(lock, data):
    require(type(lock) is str and lock.strip() and sha256(lock.encode("utf-8")).hexdigest() == data["lock_sha256"],
            "tool lock")


def consume_outputs(metadata, pin, lock, outputs, *, title, asset_id, kind):
    """Use the pin retained independently by the producer at acceptance."""
    require(type(metadata) is bytes and type(pin) is str and sha256(metadata).hexdigest() == pin, "metadata pin")
    accepted = json.loads(metadata, object_pairs_hook=unique, parse_float=Decimal)
    require(type(accepted) is dict and accepted.get("status") == "SYNTHETIC_METADATA_ONLY"
            and (accepted.get("title"), accepted.get("asset_id"), accepted.get("kind")) == (title, asset_id, kind),
            "output identity")
    for key in ("status", "title", "file", "asset_id", "kind", "source", "by", "licence"):
        require(key in accepted, "metadata fields")
        del accepted[key]
    require("voice_receipt_sha256" in accepted, "metadata fields")
    voice_pin = accepted.pop("voice_receipt_sha256")
    if voice_pin is not None:
        require(accepted.pop("voice_receipt_policy", None) == VOICE_RECEIPT_POLICY, "voice receipt policy")
    validate(accepted, kind)
    if accepted["files"]["540"]["voice"] is None:
        require(voice_pin is None, "unexpected voice")
    else:
        digest(voice_pin)
    check_lock(lock, accepted)
    return checked_bytes(accepted["files"], outputs)


def checked_bytes(files, outputs):
    require(type(outputs) is dict, "output set")
    snapshot = outputs.copy()
    require(snapshot.keys() == files.keys(), "output set")
    for name, row in files.items():
        require(matches_bytes(snapshot[name], row), "output bytes")
    return MappingProxyType(snapshot)


def canonical(value):
    # Keep a valid peak strictly below the limit in the printed report as well.
    if isinstance(value, Decimal):
        whole, _, fraction = format(value, "f").partition(".")
        return whole + "." + (fraction.rstrip("0") or "0")
    if isinstance(value, dict):
        return "{" + ",".join(json.dumps(k) + ":" + canonical(value[k]) for k in sorted(value)) + "}"
    # All lists in a validated report are integer frame indices.
    return json.dumps(value, allow_nan=False, separators=(",", ":"))


def prepare(payload, producer, *, staged=None):
    fields(producer, {"title", "file", "asset_id", "kind", "source", "by", "licence"}, "producer")
    require(all(map(text, producer.values())), "blank argument")
    require(producer["source"] == "generated", "source")
    for key in ("title", "file", "asset_id"):
        require(re.fullmatch("[a-z0-9]+(-[a-z0-9]+)*", producer[key]), "synthetic slug")
    require(type(payload) is bytes, "submission bytes")
    submission = json.loads(payload, object_pairs_hook=unique, parse_float=Decimal)
    fields(submission, {"report", "checked_sources", "observations", "lock"}, "submission")
    data, sources = submission["report"], submission["checked_sources"]
    verify_outputs(data, producer["kind"], sources, submission["observations"], staged=staged)
    check_lock(submission["lock"], data)
    source = sources[0] if sources else None
    voice_pin = sha256(canonical(source).encode()).hexdigest() if source else None
    report = {"status": "SYNTHETIC_METADATA_ONLY", **producer, **data, "voice_receipt_sha256": voice_pin}
    return report, source


def accept_outputs(payload, outputs, *, input_bytes, checked_source, lock, voice_bytes=None, **producer):
    """The producer retains the returned pin separately. Only the checked snapshot is safe to reuse."""
    report, source = prepare(payload, producer, staged=(checked_source, voice_bytes))
    require(type(input_bytes) is bytes and sha256(input_bytes).hexdigest() == report["input_sha256"], "input bytes")
    check_lock(lock, report)
    snapshot = checked_bytes(report["files"], outputs)
    if source:
        report["voice_receipt_policy"] = VOICE_RECEIPT_POLICY
    metadata = (canonical(report) + "\n").encode()
    return metadata, sha256(metadata).hexdigest(), snapshot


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
        report, _ = prepare(sys.stdin.buffer.read(), args)
        sys.stdout.buffer.write((canonical(report) + "\n").encode())
    except InvalidOperation:
        parser.error("invalid decimal")
    except (ValueError, RecursionError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
