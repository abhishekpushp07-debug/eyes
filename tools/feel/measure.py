#!/usr/bin/env python3
"""The feel of a phone in numbers: when something begins to move in a screen recording, how long it takes and along which curve.

    python3 tools/feel/measure.py ours.mp4 --watch watch.toml                 # one recording
    python3 tools/feel/measure.py ours.mp4 theirs.mp4 --watch watch.toml      # two, side by side

What to look at is said once, in parts of the picture (left, top, width, height), so it fits recordings of any size:

    [[watch]]
    name = "bubble"
    box = [0.0, 0.55, 1.0, 0.3]
    kind = "change"      # something appears, grows or fades
    [[watch]]
    name = "list"
    box = [0.0, 0.1, 1.0, 0.8]
    kind = "move"        # something slides up or down; its way is followed in pixels

For every movement: when it begins, how long it lasts, after what part of that time 10, 50 and 90 percent of the way are done, how
far it swings past its goal, and how long after the nearest sound it begins (negative: before it). A recording needs a steady hand of
the recorder and no finger dots. No recording of another maker's app is ever put into this repository.
"""
import argparse
import json
from pathlib import Path
import subprocess
import sys
import tomllib

import numpy as np

WIDE = 180           # Pictures are compared at this width: noise goes, movement stays.
STILL = 0.6          # Mean difference of two pictures, out of 255, that is still no movement,
NOISE = 2.0          # on top of the recorder's own noise, which is believed up to here.
PAUSE_MS = 120       # A shorter rest belongs to the same movement.
SHORTEST_MS = 30
HERTZ = 8000
SOUND_MS = 5
NEAR_MS = 400


class Refused(Exception):
    """One plain sentence for the person who brought the recording."""


def run(*command):
    done = subprocess.run([str(word) for word in command], capture_output=True)
    if done.returncode:
        raise Refused(f"{command[0]} cannot read it: {done.stderr.decode(errors='replace').strip()[-160:]}")
    return done.stdout


def load(path):
    """Grey pictures, the moment of each in milliseconds, how many pixels a row stands for, and when the first is shown.
    Screen recorders skip pictures, so the file's own clock counts."""
    told = json.loads(run("ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries",
                          "stream=width,height:stream_side_data=rotation:format=start_time:packet=pts_time,flags",
                          "-of", "json", path))
    if not told.get("streams"):
        raise Refused(f"{path}: there is no picture in it")
    track = told["streams"][0]
    width, height = track["width"], track["height"]
    if any(side.get("rotation", 0) % 180 for side in track.get("side_data_list", [])):
        width, height = height, width
    high = max(2, round(WIDE * height / width))
    # A trimmed file still holds pictures from before the cut, marked D. Nobody sees them.
    times = np.sort([float(p["pts_time"]) for p in told["packets"] if "pts_time" in p and "D" not in p["flags"]]) * 1000
    raw = run("ffmpeg", "-v", "error", "-i", path, "-map", "0:v:0", "-fps_mode", "passthrough", "-vf",
              f"scale={WIDE}:{high}:flags=area,format=gray", "-f", "rawvideo", "-")
    pictures = np.frombuffer(raw, np.uint8).reshape(-1, high, WIDE)
    count = min(len(pictures), len(times))
    if count < 2:
        raise Refused(f"{path}: there are fewer than two pictures in it")
    first = times[0] - float(told["format"].get("start_time", 0)) * 1000
    return pictures[:count], times[:count] - times[0], height / high, first


def sounds(path):
    """The moments at which a sound begins, on the clock of the file: louder than a moment ago and louder than the room."""
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-map", "0:a:0", "-ac", "1", "-ar", str(HERTZ),
                          "-af", "aresample=async=1:first_pts=0", "-f", "s16le", "-"], capture_output=True).stdout
    grain = HERTZ * SOUND_MS // 1000
    wave = np.frombuffer(raw, np.int16).astype(np.float32)
    if len(wave) < grain:
        return np.array([])
    level = np.sqrt((wave[: len(wave) // grain * grain].reshape(-1, grain) ** 2).mean(1)) + 1
    loud = level > max(200, np.median(level) * 4)
    quiet = np.concatenate([np.full(20, False), loud])
    return np.array([i * SOUND_MS for i in np.flatnonzero(loud) if not quiet[i: i + 20].any()])


def unlike(one, other):
    return float(np.abs(one.astype(np.float32) - other).mean())


def spans(pictures, times):
    """First and last picture of every movement and the moment it begins."""
    differ = np.array([unlike(b, a) for a, b in zip(pictures, pictures[1:])])
    limit = STILL + min(NOISE, np.percentile(differ, 10))
    # A recorder sleeps while nothing moves: the last still picture may be old, the movement is not.
    begins = np.maximum(times[:-1], times[1:] - np.median(np.diff(times)))
    found = []
    for i in np.flatnonzero(differ > limit):
        if found and begins[i] - times[found[-1][1]] <= PAUSE_MS:
            found[-1][1] = i + 1
        else:
            found.append([i, i + 1])
    # The soft ends of a curve move too little from picture to picture, but they are not yet, or no longer, at rest.
    for k, span in enumerate(found):
        rest = found[k - 1][1] if k else 0
        goal = found[k + 1][0] if k + 1 < len(found) else len(pictures) - 1
        while span[0] > rest and unlike(pictures[span[0]], pictures[rest]) > limit:
            span[0] -= 1
        while span[1] < goal and unlike(pictures[span[1]], pictures[goal]) > limit:
            span[1] += 1
    return [(a, b, begins[a]) for a, b in found if times[b] - begins[a] >= SHORTEST_MS]


def changed(part):
    """How much of the way from the first picture to the last is done, picture by picture."""
    whole = part[-1] - part[0]
    return ((part - part[0]) * whole).sum((1, 2)) / max(float((whole ** 2).sum()), 1e-6)


def moved(part):
    """The same for something that slides, by where its rows are now. Also how far it went, in rows."""
    rows = part.reshape(len(part), part.shape[1], -1, 10).mean(3)
    high = rows.shape[1]
    place = [0.0]
    for before, after in zip(rows, rows[1:]):
        place.append(place[-1] + shift(before, after, high))
    way = np.array(place)
    return (way / way[-1] if abs(way[-1]) > .5 else changed(part)), float(way[-1])


def shift(before, after, high):
    """By how many rows, with parts of a row, one picture has to move to become the next."""
    reach = high // 3
    cost = [np.abs(before[max(0, -s): high - max(0, s)] - after[max(0, s): high - max(0, -s)]).mean() for s in range(-reach, reach + 1)]
    best = int(np.argmin(cost))
    if 0 < best < len(cost) - 1:
        left, here, right = cost[best - 1: best + 2]
        bend = left - 2 * here + right
        return best - reach + (0.5 * (left - right) / bend if bend > 0 else 0.0)
    return best - reach


def after(way, clock, goal):
    """The moment at which the way first reaches the goal, between two pictures if need be."""
    i = int(np.argmax(way >= goal))
    if i == 0:
        return 0.0
    part = (goal - way[i - 1]) / (way[i] - way[i - 1])
    return float(clock[i - 1] + part * (clock[i] - clock[i - 1]))


def measure(path, watches):
    pictures, times, scale, first = load(path)
    heard = sounds(path) - first
    high, wide = pictures.shape[1:]
    rows = []
    for watch in watches:
        left, top, width, height = watch["box"]
        x, y = round(left * wide), round(top * high)
        box = pictures[:, y: max(y + 4, round((top + height) * high)), x: x + max(10, round(width * wide) // 10 * 10)]
        box = box[:, :, : box.shape[2] // 10 * 10]
        for a, b, begin in spans(box, times):
            part, clock = box[a: b + 1].astype(np.float32), np.maximum(times[a: b + 1] - begin, 0)
            way, far = moved(part) if watch["kind"] == "move" else (changed(part), 0.0)
            near = heard - begin
            near = near[np.abs(near) <= NEAR_MS]
            rows.append({"name": watch["name"], "at": round(float(begin)), "ms": round(float(clock[-1])),
                         **{f"t{goal}": round(after(way, clock, goal / 100)) for goal in (10, 50, 90)},
                         "past": round(max(0.0, float(way.max()) - 1) * 100), "pixels": round(far * scale),
                         "sound": round(float(-near[np.argmin(np.abs(near))])) if len(near) else None})
    return sorted(rows, key=lambda row: row["at"])


def typical(rows, name):
    """The middle value of every column over all movements of one name."""
    own = [row for row in rows if row["name"] == name]
    fields = ("ms", "t10", "t50", "t90", "past", "sound")
    return {f: (round(float(np.median(v))) if (v := [r[f] for r in own if r[f] is not None]) else None) for f in fields}, len(own)


def show(rows):
    fields = ("name", "at", "ms", "t10", "t50", "t90", "past", "pixels", "sound")
    lines = [fields, *([("" if row[f] is None else str(row[f])) for f in fields] for row in rows)]
    wide = [max(len(line[i]) for line in lines) for i in range(len(fields))]
    return "\n".join("  ".join(cell.rjust(w) for cell, w in zip(line, wide)) for line in lines)


def compare(ours, theirs, watches):
    lines = ["movement, middle of all: ours / theirs (difference), in milliseconds"]
    for name in dict.fromkeys(watch["name"] for watch in watches):
        (a, n), (b, m) = typical(ours, name), typical(theirs, name)
        cells = [f"{f} {a[f]}/{b[f]} ({a[f] - b[f]:+d})" for f in a if a[f] is not None and b[f] is not None]
        lines.append(f"{name}, {n} and {m} times: " + (", ".join(cells) or "nothing to compare"))
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("recording", type=Path, nargs="+")
    parser.add_argument("--watch", type=Path, required=True)
    options = parser.parse_args()
    try:
        watches = tomllib.loads(options.watch.read_text("utf-8"))["watch"]
        found = [measure(path, watches) for path in options.recording[:2]]
    except (Refused, OSError, KeyError, tomllib.TOMLDecodeError) as fault:
        sys.exit(f"cannot measure: {fault}")
    for path, rows in zip(options.recording, found):
        print(f"{path.name}\n{show(rows)}\n")
    if len(found) > 1:
        print(compare(*found, watches))


if __name__ == "__main__":
    main()
