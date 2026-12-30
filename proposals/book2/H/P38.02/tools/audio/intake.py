"""Offline PCM WAV intake into a fresh, private staging bundle."""
import argparse
import io
import json
import math
import re
import shutil
import subprocess
import sys
import tempfile
import tomllib
import wave
from array import array
from decimal import Decimal
from hashlib import sha256
from pathlib import Path

RATE = 48000
PCM = ["-f", "f32le", "-ar", str(RATE), "-ac", "1"]


def render(binary, data, inputs, outputs):
    result = subprocess.run(
        [binary, "-nostdin", "-hide_banner", "-xerror", "-filter_threads", "1",
         "-protocol_whitelist", "pipe", *inputs, "-i", "pipe:0", "-map_metadata", "-1",
         *outputs, "pipe:1"], input=data, capture_output=True, timeout=120,
    )
    if result.returncode:
        raise ValueError("audio conversion failed")
    return result


def measure(binary, pcm):
    # Fill the 400 ms integration window for short cues without lengthening the file.
    result = render(binary, pcm, PCM, [
        "-af", "apad=whole_len=19200,loudnorm=print_format=json", "-f", "null",
    ])
    log = result.stderr
    start = log.rfind(b"{")
    stats = json.loads(log[start:log.index(b"}", start) + 1])
    loudness, peak = float(stats["input_i"]), float(stats["input_tp"])
    if not math.isfinite(loudness) or not math.isfinite(peak):
        raise ValueError("unmeasurable take")
    return loudness, peak


def note_seconds(tag):
    match = re.fullmatch(r"([0-9]{1,8})[.]([0-5][0-9])", tag)
    if match:
        seconds = 60 * int(match[1]) + int(match[2])
        if seconds:
            return seconds
    raise argparse.ArgumentTypeError("expected a positive voice note length in m.ss")


def fit_tempo(frames, seconds, margin):
    target = seconds * RATE - 2 * margin
    if abs(frames - target) <= RATE:
        return 1.0
    if frames * 100 > 103 * (target + RATE) or frames * 100 < 97 * (target - RATE):
        raise ValueError("voice requires a retake or revised tag")
    return min(1.03, max(0.97, frames / target))


def prepare(binary, raw, fit=None):
    with wave.open(io.BytesIO(raw)) as wav:
        frames = wav.getnframes()
        channels = wav.getnchannels()
        width = wav.getsampwidth()
        rate = wav.getframerate()
        if channels not in (1, 2) or width not in (2, 3, 4) or not 8000 <= rate <= 192000:
            raise ValueError("expected mono or stereo integer PCM")
        if not 0 < frames <= 300 * rate:
            raise ValueError("expected up to five minutes")
        samples = wav.readframes(frames)
        if len(samples) != frames * channels * width:
            raise ValueError("truncated WAV")
    inputs = ["-f", f"s{width * 8}le", "-ar", str(rate), "-ac", str(channels)]
    values = array("f", render(binary, samples, inputs, PCM).stdout)
    if sys.byteorder != "little":
        values.byteswap()
    first = next((i for i, value in enumerate(values) if abs(value) >= 0.001), None)
    if first is None:
        raise ValueError("silent take")
    last = next(i for i in reversed(range(len(values))) if abs(values[i]) >= 0.001)
    margin = RATE // 50
    region = values[first:last + 1]
    if fit is not None:
        tempo = fit_tempo(len(region), fit, margin)
        if tempo != 1.0:
            if sys.byteorder != "little":
                region.byteswap()
            audio = render(binary, region.tobytes(), PCM, ["-af", f"atempo={tempo:.12f}", *PCM])
            region = array("f", audio.stdout)
            if sys.byteorder != "little":
                region.byteswap()
    fade = min(RATE // 200, len(region) // 2)
    for i in range(fade):
        region[i] *= i / fade
        region[-1 - i] *= i / fade
    if sys.byteorder != "little":
        region.byteswap()
    return bytes(4 * margin) + region.tobytes() + bytes(4 * margin)


def encode(binary, pcm, target):
    cue = "lufs" not in target
    codec = ["libvorbis", "-q:a", "3"] if cue else ["libopus", "-b:a", "40k", "-vbr", "off"]
    loudness, peak = measure(binary, pcm)
    gain = 0.0
    for _ in range(3):
        adjustment = target["peak"] - peak if cue else target["lufs"] - loudness
        gain += adjustment
        if not cue and peak + adjustment >= target["peak"]:
            raise ValueError("insufficient peak headroom")
        ogg = render(binary, pcm, PCM, [
            "-af", f"volume={gain:.6f}dB", "-c:a", *codec, "-flags:a", "+bitexact",
            "-fflags", "+bitexact", "-f", "ogg",
        ]).stdout
        decoded = render(binary, ogg, ["-f", "ogg"], PCM).stdout
        frames, remainder = divmod(len(decoded), 4)
        if not frames or remainder:
            raise ValueError("expected complete mono float frames")
        if len(ogg) > target.get("bytes", len(ogg)) or (cue and frames > RATE * 0.4):
            raise ValueError("bus budget exceeded")
        loudness, peak = measure(binary, decoded)
        if cue and abs(peak - target["peak"]) <= 0.25:
            break
        if not cue and abs(loudness - target["lufs"]) <= 0.5 and peak < target["peak"]:
            break
    else:
        raise ValueError("encoded take missed target")
    return ogg, frames, loudness, peak


# These keys cannot also be asset IDs in the compiler's pack projection.
RESERVED = {
    "source", "performer", "input_sha256", "output_sha256", "seconds", "lufs", "peak",
    "consent", "tool", "model", "imitates", "licence",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("title", type=Path, help="existing private staging directory")
    parser.add_argument("file", type=Path)
    parser.add_argument("--as", dest="asset", required=True)
    parser.add_argument("--kind", required=True, choices=("voice", "bed", "tension", "cue"))
    parser.add_argument("--source", required=True, choices=("recorded", "synthetic", "library", "generated"))
    parser.add_argument("--by", required=True)
    parser.add_argument("--licence", required=True)
    parser.add_argument("--fit", type=note_seconds, metavar="M.SS", help="fit a voice note to its tag within one second")
    parser.add_argument("--receipt", action="store_true", help="print final frame count and asset identity as JSON")
    args = parser.parse_args()
    if args.fit is not None and args.kind != "voice":
        parser.error("--fit requires a voice note")
    if args.asset in RESERVED:
        parser.error("asset slug reserved for audio metadata")
    if not re.fullmatch("[a-z][a-z0-9_-]{0,127}", args.asset) or not args.by.strip() or not args.licence.strip():
        parser.error("expected a lowercase asset slug, author and licence")
    try:
        targets = tomllib.loads(Path(__file__).with_name("targets.toml").read_text("utf-8"))
        binary = shutil.which("ffmpeg")
        if not binary or sha256(Path(binary).read_bytes()).hexdigest() != targets["ffmpeg_sha256"]:
            raise ValueError("FFmpeg differs from the draft pin")
        destination = args.title / args.asset
        if destination.exists() or destination.is_symlink():
            raise ValueError("bundle exists")
        if not args.file.is_file() or args.file.stat().st_size > 256_000_000:
            raise ValueError("expected a local WAV up to 256 MB")
        raw = args.file.read_bytes()
        ogg, frames, loudness, peak = encode(binary, prepare(binary, raw, args.fit), targets[args.kind])
        seconds = frames / RATE
        if args.fit is not None and abs(seconds - args.fit) > 1:
            raise ValueError("decoded voice misses tag by more than one second")
        data = dict(source=args.source, performer=args.by.strip(), licence=args.licence.strip(),
                    input_sha256=sha256(raw).hexdigest(), output_sha256=sha256(ogg).hexdigest(),
                    seconds=f"{seconds:.9f}", lufs=str(loudness), peak=str(peak))
        # Match the compiler's decimal time and count the entire container.
        if args.kind == "voice" and len(ogg) > Decimal(data["seconds"]) * 6000:
            raise ValueError("voice exceeds 48 kbps including container")
        sidecar = (json.dumps(data, sort_keys=True) + "\n").encode("ascii")
        if len(sidecar) > 65536:
            raise ValueError("audio metadata exceeds 64 KiB")
        with tempfile.TemporaryDirectory(dir=args.title) as folder:
            bundle = Path(folder) / args.asset
            bundle.mkdir(mode=0o700)
            (bundle / f"{args.asset}.ogg").write_bytes(ogg)
            (bundle / "sidecar.json").write_bytes(sidecar)
            bundle.rename(destination)
        if args.receipt:
            print(json.dumps(dict(asset=args.asset, kind=args.kind, bytes=len(ogg), sha256=data["output_sha256"],
                                  frames=frames, rate=RATE), sort_keys=True))
    except (OSError, EOFError, RuntimeError, wave.Error, ValueError, KeyError, subprocess.TimeoutExpired) as error:
        parser.error(str(error) or "invalid input")


if __name__ == "__main__":
    main()
