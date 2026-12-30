#!/usr/bin/env python3
"""Make one film ready for a title: two sizes, a poster, a strip of stills and the record of where it came from."""
import argparse
from datetime import date
import hashlib
import json
import math
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import tomllib

from PIL import Image

TARGETS = tomllib.loads(Path(__file__).with_name("targets.toml").read_text("utf-8"))
SIZES = {"small": "", "large": ".large"}  # the word in the name; the large film never enters an installation
RECORD = ".asset.toml"
ROW = """[[film]]
id = "{id}"
size = {{ frames = {frames}, fps = {fps} }}
poster = "{id}-poster"
strip = {{ sheet = "{id}-strip", columns = {columns}, rows = {rows}, count = {count} }}"""
KINDS = ("filmed", "illustrated", "generated", "stock", "composed")


class Refused(Exception):
    """One plain sentence for the person who brought the film."""


def run(*command):
    done = subprocess.run([str(word) for word in command], capture_output=True)
    if done.returncode:
        last = (done.stderr.decode(errors="replace").split("\n") + [""])[-2][-160:]
        raise Refused(f"{command[0]} cannot work with it: {last}")
    return done.stdout


def probe(path):
    """The picture track, the moments of its frames in seconds, the numbers of its key frames, and whether it sounds."""
    found = json.loads(run("ffprobe", "-v", "error", "-show_streams", "-show_entries",
                           "packet=pts_time,flags", "-select_streams", "v:0", "-of", "json", path))
    sound = run("ffprobe", "-v", "error", "-show_entries", "stream=index", "-select_streams", "a:0", "-of", "csv", path)
    if not found.get("streams") or any("pts_time" not in p for p in found["packets"]):
        raise Refused("there is no moving picture with a clock in it")
    shown = sorted((float(p["pts_time"]), "K" in p["flags"]) for p in found["packets"] if "D" not in p["flags"])
    return found["streams"][0], [at for at, _ in shown], [i for i, (_, key) in enumerate(shown) if key], bool(sound)


def steady(times):
    """Frames a second. Every frame has to come within a quarter of a frame of its turn."""
    if len(times) < 2:
        raise Refused("it has fewer than two frames")
    beat = (times[-1] - times[0]) / (len(times) - 1)
    if beat <= 0 or any(abs(at - times[0] - i * beat) > beat / 4 for i, at in enumerate(times)):
        raise Refused("its frames do not come at one steady rate; ffmpeg -i in.mp4 -vf fps=30 out.mp4 gives it one")
    return 1 / beat


def check(track, times, kind):
    """Refuses what no title can use. Gives the rate the film will have."""
    rate, longest = steady(times), TARGETS["seconds"][kind]
    if round(rate) < 2:
        raise Refused("it has fewer than two frames a second")
    if len(times) / rate > longest + .001:
        raise Refused(f"it runs {len(times) / rate:.1f} seconds and may run {longest}")
    short, long = sorted((track["width"], track["height"]))
    need = TARGETS["large"]["short_side"]
    if long > short * TARGETS["longest_shape"] or track.get("sample_aspect_ratio", "1:1") not in ("1:1", "0:1", "N/A"):
        raise Refused(f"its shape is {track['width']} by {track['height']} and may be anything from square to 16 by 9")
    if short < need:
        raise Refused(f"its short side has {short} pixels and needs {need}, because enlarging shows nothing new")
    return min(round(rate), TARGETS["fastest"])


def encode(source, target, size, fps, track, length, sound):
    goal, voice = TARGETS[size], TARGETS["sound"]
    side, most = goal["short_side"], goal["most"] * 8
    matrix = "bt709" if track.get("color_space", "unknown") == "unknown" else "auto"
    run("ffmpeg", "-v", "error", "-y", "-i", source, "-map", "0:v:0", *(["-map", "0:a:0"] if sound else []),
        "-map_metadata", -1, "-map_chapters", -1, "-fflags", "+bitexact", "-t", f"{length:.6f}", "-vf",
        f"setpts=PTS-STARTPTS,fps={fps},scale='if(gt(iw,ih),-2,{side})':'if(gt(iw,ih),{side},-2)':flags=lanczos"
        f":in_color_matrix={matrix}:out_color_matrix=bt709:out_range=tv,format=yuv420p,setsar=1",
        "-c:v", "libx264", "-profile:v", "main", "-preset", "veryslow", "-threads", 4,
        "-crf", goal["quality"], "-maxrate", f"{most}k", "-bufsize", f"{most}k",
        "-bf", 0, "-refs", 3, "-g", fps // TARGETS["keys_per_second"], "-keyint_min", fps // TARGETS["keys_per_second"],
        "-sc_threshold", 0, "-bsf:v", "filter_units=remove_types=6", "-flags:v", "+bitexact",
        "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv",
        "-c:a", "aac", "-ac", 1, "-ar", voice["hertz"], "-b:a", voice["bits"], "-flags:a", "+bitexact",
        "-video_track_timescale", fps * 1000, "-movflags", "+faststart", target)


def stills(film, wide, high, wanted):
    """The wanted frames of a finished film, as it shows them, in the given size."""
    with subprocess.Popen(["ffmpeg", "-v", "error", "-i", str(film), "-vf",
                           f"scale={wide}:{high}:flags=area:in_color_matrix=bt709:in_range=tv,format=rgb24",
                           "-f", "rawvideo", "-"], stdout=subprocess.PIPE) as reader:
        found, at = {}, 0
        while len(found) < len(wanted) and (raw := reader.stdout.read(wide * high * 3)):
            if at in wanted:
                found[at] = Image.frombytes("RGB", (wide, high), raw)
            at += 1
        reader.kill()
    return found


def grid(count, wide, high):
    """Columns and rows: the fewest empty places, then the squarest sheet."""
    most = TARGETS["strip"]["sheet"]
    fits = [(c, math.ceil(count / c)) for c in range(1, most // wide + 1) if math.ceil(count / c) * high <= most]
    return min(fits, key=lambda cr: (cr[0] * cr[1] - count, abs(cr[0] * wide - cr[1] * high)))


def strip(film, track, frames, fps):
    """One sheet of stills, evenly spaced: still i shows frame i * frames / count, rounded down."""
    goal = TARGETS["strip"]
    wished = min(goal["most"], max(goal["fewest"], math.ceil(goal["per_second"] * frames / fps)))
    count = min(frames, max(math.ceil(frames / fps), wished))
    shrink = goal["long_side"] / max(track["width"], track["height"])
    wide, high = round(track["width"] * shrink), round(track["height"] * shrink)
    columns, rows = grid(count, wide, high)
    order = [i * frames // count for i in range(count)]
    sheet, found = Image.new("RGB", (columns * wide, rows * high)), stills(film, wide, high, set(order))
    for i, at in enumerate(order):
        sheet.paste(found[at], (i % columns * wide, i // columns * high))
    return sheet, {"columns": columns, "rows": rows, "count": count}


def make(source, folder, name, options):
    """Everything into the folder. Gives the numbers a binding needs."""
    track, times, _, sounds = probe(source)
    fps = check(track, times, options.kind)
    films = {size: folder / f"{name}{word}.mp4" for size, word in SIZES.items()}
    seen = {}
    for size, film in films.items():
        encode(source, film, size, fps, track, len(times) / steady(times), sounds and not options.mute)
        made, moments, keys, _ = probe(film)
        seen[size] = made, len(moments), max(b - a for a, b in zip(keys, [*keys[1:], len(moments)]))
    (small, frames, gap), (large, same, _) = seen["small"], seen["large"]
    if frames != same or gap * 2 > fps:
        raise Refused(f"the encoder broke its word: {frames} and {same} frames, {gap} between key frames")
    first = stills(films["large"], large["width"], large["height"], {0})[0]
    first.save(folder / f"{name}-poster.webp", quality=TARGETS["poster"]["quality"], method=6)
    sheet, numbers = strip(films["small"], small, frames, fps)
    sheet.save(folder / f"{name}-strip.webp", quality=TARGETS["strip"]["quality"], method=6)
    return {"frames": frames, "fps": fps, **numbers}


def record(source, files, options, numbers):
    """The source record. It stays beside the files and never enters a pack. The pictures are paid for with their film."""
    told = {"source": options.source_kind, "maker": options.by, "licence": options.licence, "date": options.date,
            "tool": options.tool, "person": options.person, "consent": options.consent, **numbers}
    lines = [f"{key} = {json.dumps(value, ensure_ascii=False)}" for key, value in told.items() if value is not None]
    names = {"input": source} | {path.name: path for path in files}
    sums = [f'"{name}" = "{hashlib.sha256(path.read_bytes()).hexdigest()}"' for name, path in names.items()]
    return "\n".join([*lines, "", "[sha256]", *sums]) + "\n"


def intake(options):
    told = (options.by, options.licence, options.date, options.tool or "-", options.consent or "-")
    if not re.fullmatch("[a-z0-9]+(-[a-z0-9]+)*", options.id):
        raise Refused(f"the name {options.id} may have small letters, digits and single dashes")
    if not all(text.strip() and text.isprintable() for text in told):
        raise Refused("maker, licence, date, tool and consent each need plain words")
    if options.source_kind == "generated" and not options.tool:
        raise Refused("a generated film needs --tool, the tool and model that made it")
    if options.source_kind == "filmed" and options.person is None:
        raise Refused("say --person or --no-person: whether a real person can be seen in it")
    if options.person and not options.consent:
        raise Refused("CLIP_CONSENT_MISSING: a real person can be seen in it, so --consent has to say where their yes is kept")
    if options.episode < 1:
        raise Refused("the first episode is 1")
    options.out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=options.out, prefix=".intake-") as work:
        folder = Path(work)
        numbers = make(options.source, folder, options.id, options)
        ready, clip = {}, f"assets/clip/e{options.episode}"
        films, pictures = sorted(folder.glob("*.mp4")), sorted(folder.glob("*.webp"))
        part = {"part_of": f"{clip}/{options.id}.mp4"}
        images = [(f"assets/img/e{options.episode}", [path], part) for path in pictures]
        for place, files, more in [(clip, films, numbers), *images]:
            told = folder / (files[0].name.partition(".")[0] + RECORD)
            told.write_text(record(options.source, files, options, more), "utf-8")
            ready.update({f"{place}/{path.name}": path for path in [*files, told]})
        made = {name: path.stat().st_size for name, path in ready.items()}
        for name, path in ready.items():
            (options.out / name).parent.mkdir(parents=True, exist_ok=True)
            os.replace(path, options.out / name)
    return numbers, made


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("id")
    parser.add_argument("--out", type=Path, required=True, help="folder of the title")
    parser.add_argument("--episode", type=int, required=True)
    parser.add_argument("--kind", choices=TARGETS["seconds"], default="clip", help="an opening may run longer")
    parser.add_argument("--source", dest="source_kind", choices=KINDS, required=True, help="how it was made")
    parser.add_argument("--by", required=True, help="who made it")
    parser.add_argument("--licence", required=True)
    parser.add_argument("--tool", help="tool and model, when it is generated or composed by one")
    parser.add_argument("--person", action=argparse.BooleanOptionalAction, help="whether a real person can be seen in it")
    parser.add_argument("--consent", help="where the consent of that person is kept")
    parser.add_argument("--date", default=date.today().isoformat())
    parser.add_argument("--mute", action="store_true", help="leave the sound out")
    options = parser.parse_args()
    try:
        numbers, made = intake(options)
    except (Refused, OSError) as fault:
        sys.exit(f"{options.source}: {fault}")
    print(ROW.format(id=options.id, **numbers))
    print(*(f"# {name}: {size / 1000:.1f} kB" for name, size in made.items()), sep="\n")


if __name__ == "__main__":
    main()
