#!/usr/bin/env python3
"""Write pages of handwriting from numbers, and the traits of each hand from the same numbers.

    python3 tools/assets/paper/hand.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
"""

import argparse
from dataclasses import dataclass, replace
import io
import json
import os
from pathlib import Path
import random
import tomllib

import numpy as np
from PIL import Image
import skia

from letters import ALPHABETS

WIDTH = 1200  # px of the finished picture
MM = 210 / WIDTH  # of a sheet as wide as A4, which is what a title gets that names no size
MOST_BYTES = 90_000
FINE = 2  # the ink is drawn this much larger
TALL, TAILED = "bdhl", "gyj"
SHEET = (243, 237, 223)


@dataclass(frozen=True, slots=True)
class Hand:
    letters: str  # which alphabet
    size: float  # height of an x, px
    slant: float  # degrees, to the right is positive
    tail: dict  # deep, wide: in heights of an x; loop: comes back up through the line
    cross: dict  # at: share of the t's stem; long, rise, shift: in heights of an x
    dot: dict  # right, up, long: in heights of an x
    weight: float  # px of a light stroke
    press: float  # how much heavier a stroke down is
    ink: list
    joins: bool = True
    point: float = 0.55  # width of a stroke at its very ends: a nib is fine there, a ball is blunt
    gap: float = 0.62  # between words
    tight: float = 1.0  # between letters
    tall: float = 1.0  # part of an l above the x, 1 is as long as the x is high
    wobble: float = 0.02
    drift: float = 0.06  # how far a line wanders


def smooth(points: np.ndarray, step: float) -> np.ndarray:
    """A centripetal Catmull-Rom curve: it goes through every point and never makes a knot of its own."""
    if len(points) == 1:
        return points
    ring = np.vstack([2 * points[0] - points[1], points, 2 * points[-1] - points[-2]])
    parts = []
    for p0, p1, p2, p3 in zip(ring, ring[1:], ring[2:], ring[3:]):
        t1, t2, t3 = np.cumsum([max(np.linalg.norm(b - a) ** 0.5, 1e-3) for a, b in ((p0, p1), (p1, p2), (p2, p3))])
        t = np.linspace(t1, t2, max(2, int(np.linalg.norm(p2 - p1) / step)), endpoint=False)[:, None]
        a1, a2, a3 = p0 + (p1 - p0) * t / t1, p1 + (p2 - p1) * (t - t1) / (t2 - t1), p2 + (p3 - p2) * (t - t2) / (t3 - t2)
        b1, b2 = a1 + (a2 - a1) * t / t2, a2 + (a3 - a2) * (t - t1) / (t3 - t1)
        parts.append(b1 + (b2 - b1) * (t - t1) / (t2 - t1))
    return np.vstack([*parts, points[-1:]])


def tail(hand: Hand, x: float) -> list:
    deep, wide = hand.tail["deep"], hand.tail["wide"]
    if hand.tail["loop"]:
        return [(x - 0.02, -0.6 * deep), (x - 0.34 * wide, -deep), (x - wide, -0.74 * deep), (x - 0.42 * wide, -0.2 * deep)]
    return [(x - 0.01, -0.62 * deep), (x - 0.3 * wide, -deep), (x - wide, -0.86 * deep)]


def strokes_of(hand: Hand, letter: str) -> tuple[float, bool, list]:
    """The strokes of one letter as lists of (x, y, sharp), before slant and size."""
    try:
        advance, drawing = ALPHABETS[hand.letters][0][letter]
    except KeyError:
        raise ValueError(f"the {hand.letters} alphabet has no {letter!r}") from None
    lifted, strokes = drawing.startswith("^"), []
    for stroke in drawing.lstrip("^").split("/"):
        points, special = [], ""
        for token in stroke.split():
            if token == "~":
                points += [(x, y, False) for x, y in tail(hand, points[-1][0])]
                if not hand.tail["loop"]:
                    break
            elif token in ("=", "."):
                special = token
            else:
                x, y = map(float, token.rstrip("!").split(","))
                points.append((x, y, token.endswith("!")))
        x, y, _ = points[-1]
        if special == "=":
            across, rise = hand.cross["long"], hand.cross["rise"]
            left, y = x + hand.cross["shift"] - across / 2, y * hand.cross["at"]
            points = [(left, y - rise / 2, False), (left + across / 2, y + rise / 9, False), (left + across, y + rise / 2, False)]
        elif special == ".":
            x, y = x + hand.dot["right"], y + hand.dot["up"]
            points = [(x, y, False), (x + hand.dot["long"], y + 0.3 * hand.dot["long"], False)]
        strokes.append([(x, 1 + (y - 1) * hand.tall if y > 1 else y, sharp) for x, y, sharp in points])
    return advance, lifted, strokes


def write_line(hand: Hand, text: str, start: tuple, rng: random.Random) -> tuple[list, list]:
    """Pen strokes in px, each a list of (x, y, sharp), and the box of every letter that shows a trait."""
    lean = np.tan(np.radians(hand.slant)) - ALPHABETS[hand.letters][1]
    strokes, marks, pen = [], [], 0.0
    phase, slope, open_stroke = rng.uniform(0, 6.3), rng.gauss(0, 0.004), None
    for letter in text:
        if letter == " ":
            pen += hand.gap * rng.uniform(0.86, 1.16)
            open_stroke = None
            continue
        advance, lifted, parts = strokes_of(hand, letter)
        grow, tilt = rng.gauss(1, 1.6 * hand.wobble), lean + rng.gauss(0, 0.9 * hand.wobble)
        base = hand.drift * np.sin(0.21 * pen + phase) + slope * pen + rng.gauss(0, hand.wobble)
        placed = []
        for index, part in enumerate(parts):
            if index == 0 and not lifted and open_stroke is None and part[0][1] < 1.4:
                part = [(-0.06, 0.4, False), *part]
            points = [
                (
                    start[0] + hand.size * (pen + grow * x + tilt * grow * y + rng.gauss(0, hand.wobble)),
                    start[1] - hand.size * (base + grow * y + rng.gauss(0, hand.wobble)),
                    sharp,
                )
                for x, y, sharp in part
            ]
            placed += points
            if index == 0 and open_stroke is not None and not lifted:
                open_stroke += points
            else:
                strokes.append(points)
            if index == 0:
                runs_on = hand.joins and part[-1][0] >= advance - 0.03
                open_stroke = strokes[-1] if runs_on else None
        box = np.array([point[:2] for point in placed])
        for trait, letters in (("tail", TAILED), ("cross-stroke", "t"), ("dot", "i"), ("lean", TALL)):
            if letter in letters:
                marks.append((trait, letter, *box.min(axis=0), *box.max(axis=0)))
        pen += advance * hand.tight * rng.gauss(1, 1.4 * hand.wobble)
    return strokes, marks


def stays(name: str, strokes: list, reach: float, size: tuple) -> None:
    """Refuse a line that the pen would finish on the table."""
    points = np.array([point[:2] for stroke in strokes for point in stroke])
    over = [*(reach - points.min(axis=0)), *(points.max(axis=0) + reach - size)]
    far, edge = max(zip(over, ("left", "top", "right", "bottom")))
    if far > 0:
        raise ValueError(f"{name} runs {far * MM:.1f} mm off the {edge} edge of the sheet")


def write(hand: Hand, lines: list, left: float, top: float, pitch: float, seed: int, size: tuple) -> tuple[list, list]:
    rng, strokes, marks = random.Random(seed), [], []
    for row, line in enumerate(lines):
        more, seen = write_line(hand, line, (left + rng.gauss(0, 7), top + row * pitch), rng)
        if more:  # an empty line is a gap
            stays(f"line {row + 1} {line!r}", more, hand.weight, size)
        strokes, marks = strokes + more, marks + seen
    return strokes, marks


def curve(stroke: list, step: float) -> np.ndarray:
    """One pen stroke as close points; a sharp turn ends one curve and begins the next."""
    points, parts, begin = np.array([point[:2] for point in stroke]), [], 0
    for index, (_, _, sharp) in enumerate(stroke):
        if index > begin and (sharp or index == len(stroke) - 1):
            parts.append(smooth(points[begin : index + 1], step))
            begin = index
    return np.vstack(parts) if parts else points


def ink(hand: Hand, strokes: list, size: tuple, seed: int, scale: float = 1.0) -> np.ndarray:
    """How much ink lies on every pixel, 0 to 1. Where two strokes cross there is more of it."""
    rng = np.random.default_rng(seed)
    big = [round(side * scale * FINE) for side in size]
    surface = skia.Surface.MakeRaster(skia.ImageInfo.MakeA8(*big))
    canvas, paint = surface.getCanvas(), skia.Paint(AntiAlias=True, Color=skia.ColorSetARGB(214, 0, 0, 0))
    for stroke in strokes:
        line = curve(stroke, 0.7) * scale * FINE
        way = np.gradient(line, axis=0) if len(line) > 1 else np.zeros((1, 2))
        down = np.clip(way[:, 1] / np.maximum(np.hypot(*way.T), 1e-6), -1, 1)
        ease = np.convolve(np.pad(down, 6, mode="edge"), np.ones(13) / 13, mode="valid")
        along = np.arange(len(line))
        ends = np.minimum(1, hand.point + np.minimum(along, along[::-1]) / 26)
        knots = np.arange(0, len(line) + 40, 40)
        shake = np.interp(along, knots, rng.normal(1, 0.05, len(knots)))
        radius = hand.weight * scale * FINE / 2 * (1 + hand.press * ease) * ends * shake
        path = skia.Path()
        for (x, y), r in zip(line.tolist(), radius.tolist()):
            path.addCircle(x, y, max(r, 0.6))
        canvas.drawPath(path, paint)
    drawn = np.frombuffer(surface.makeImageSnapshot().tobytes(), np.uint8).reshape(big[1], -1)[:, : big[0]] / 255
    return drawn.reshape(big[1] // FINE, FINE, big[0] // FINE, FINE).mean(axis=(1, 3))


def cloud(size: tuple, cells: int, rng: np.random.Generator) -> np.ndarray:
    """Soft noise between -1 and 1 with about this many hills across the sheet."""
    width, height = size
    small = rng.normal(0, 0.45, (max(2, cells * height // width), cells)).clip(-1, 1).astype(np.float32)
    return np.asarray(Image.fromarray(small).resize((width, height), Image.Resampling.BICUBIC))


def sheet(size: tuple, seed: int, ruled: float = 0, first: float = 0) -> np.ndarray:
    """Bare paper: not quite even, with a few darker fibres, and pale lines if the pad has them."""
    rng = np.random.default_rng(seed)
    shade = 1 + 0.007 * cloud(size, 7, rng) + 0.006 * cloud(size, 60, rng) + 0.008 * cloud(size, 300, rng)
    page = np.array(SHEET, dtype=np.float32) * shade[..., None]
    rows = np.arange(size[1], dtype=np.float32)[:, None, None]
    if ruled:
        off = np.abs((rows - first + ruled / 2) % ruled - ruled / 2)
        page *= 1 - np.clip(1.5 - off, 0, 1) * (rows > first - ruled / 2) * np.array([0.27, 0.18, 0.11])
    return page


def inked(page: np.ndarray, cover: np.ndarray, colour: list, seed: int) -> np.ndarray:
    size, rng = cover.shape[::-1], np.random.default_rng(seed)
    grain = 1 + 0.16 * cloud(size, 420, rng) + 0.22 * cloud(size, 26, rng)  # the paper's tooth, and a pen that runs wet and dry
    amount = np.clip(cover * grain, 0, 1)[..., None]
    return page * (1 - amount) + np.array(colour, dtype=np.float32) * amount


def webp(page: np.ndarray, most: int = MOST_BYTES) -> bytes:
    """The best quality that stays inside the limit."""
    picture = Image.fromarray(np.clip(page + 0.5, 0, 255).astype(np.uint8))
    for quality in range(92, 39, -4):
        out = io.BytesIO()
        picture.save(out, "WEBP", quality=quality, method=6)
        if out.tell() <= most:
            return out.getvalue()
    raise ValueError(f"the picture needs more than {most} bytes")


def side(degrees: float) -> str:
    return "stand upright" if abs(degrees) < 6 else f"lean to the {'right' if degrees > 0 else 'left'}"


def traits(hand: Hand) -> dict:
    """What can be seen and what it is worth, both read off the numbers that drew it: id to name, look, value."""
    ending = "swings into a loop and comes back up through the line" if hand.tail["loop"] else "runs down and stops in a short hook"
    height = "close to the top of its stem" if hand.cross["at"] > 0.75 else "low on its stem"
    way = "climbs away to the right" if hand.cross["rise"] > 0.15 else "lies level"
    dot = "a short dash, thrown out to the right" if hand.dot["long"] > 0.12 else "a round point straight above the stem"
    return {
        "tail": ("Tail of the g and the y", f"It {ending}.", hand.tail),
        "cross-stroke": ("Cross-stroke of the t", f"It sits {height} and {way}.", hand.cross),
        "dot": ("Dot of the i", f"It is {dot}.", hand.dot),
        "lean": ("Lean of the tall letters", f"They {side(hand.slant)}.", {"slant": hand.slant}),
    }


def region(*parts: float) -> str:
    """A place on the sheet, in shares of its width and height."""
    return "{ " + ", ".join(f"{name} = {part:.4f}" for name, part in zip(("x", "y", "width", "height"), parts)) + " }"


def headed(file: str, lines: list) -> str:
    """The head of a sheet with the words that every eye reads on it, for whoever hears the picture."""
    return f"[papers.{file}]\nwords = {json.dumps(' '.join(lines) or 'An empty sheet.', ensure_ascii=False)}\n"


def records(file: str, lines: list, hand: Hand, marks: list, size: tuple) -> str:
    """The writer's block for this sheet. Every place is a whole letter, so that a cut letter can be recognised."""
    out, pad = [headed(file, lines)], hand.weight + 3
    for trait, (name, look, numbers) in traits(hand).items():
        places = []
        for _, _, x0, y0, x1, y1 in (mark for mark in marks if mark[0] == trait):
            x, y = max(0, x0 - pad) / size[0], max(0, y0 - pad) / size[1]
            wide, high = (x1 - x0 + 2 * pad) / size[0], (y1 - y0 + 2 * pad) / size[1]
            places.append(f"  {region(x, y, min(wide, 1 - x), min(high, 1 - y))},\n")
        if places:
            value = " ".join(f"{key}={json.dumps(part)}" for key, part in numbers.items())
            fields = {"id": trait, "name": name, "look": look, "value": value}
            lines = "".join(f"{key} = {json.dumps(part)}\n" for key, part in fields.items())
            out.append(f"[[papers.{file}.features]]\n{lines}places = [\n{''.join(places)}]\n")
    return "\n".join(out)


def hands(recipe: dict) -> dict:
    """Every hand of the recipe. "like" takes another hand and changes what stands beside it."""
    known = {}
    for name, numbers in recipe["hand"].items():
        numbers = dict(numbers)
        known[name] = replace(known[numbers.pop("like")], **numbers) if "like" in numbers else Hand(**numbers)
    return known


def note(record: dict, known: dict) -> tuple[bytes, str]:
    hand, size, seed = known[record["hand"]], (WIDTH, record["height"]), record["seed"]
    strokes, marks = write(hand, record["lines"], record["left"], record["top"], record["pitch"], seed, size)
    page = sheet(size, seed, record.get("ruled", 0), record["top"] + 0.12 * hand.size)
    picture = webp(inked(page, ink(hand, strokes, size, seed), hand.ink, seed))
    return picture, records(Path(record["file"]).stem, record["lines"], hand, marks, size)


def save(path: Path, data: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fresh = path.with_name(path.name + ".part")
    fresh.write_bytes(data)
    os.replace(fresh, path)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("recipe", type=Path)
    parser.add_argument("assets", type=Path)
    args = parser.parse_args()
    try:
        recipe = tomllib.loads(args.recipe.read_text("utf-8"))
        known = hands(recipe)
        for record in recipe["note"]:
            picture, words = note(record, known)
            save(args.assets / record["file"], picture)
            save((args.assets / record["file"]).with_suffix(".paper.toml"), words.encode())
            print(f"{record['file']}: {len(picture)} bytes")
    except (OSError, KeyError, TypeError, ValueError) as fault:
        parser.exit(1, f"nothing more written: {fault!r}\n")


if __name__ == "__main__":
    main()
