#!/usr/bin/env python3
"""Draw films from numbers: make_film.py films.toml <out folder> [name ...]. The same numbers give the same pictures."""
import argparse
import math
from pathlib import Path
import random
import subprocess
import sys
import tomllib

import numpy as np
from PIL import Image, ImageChops, ImageDraw

from figures import BODY, BACK, FINE, FIGURES, FRONT, Pen, Piece, Pose, UNIT
from scenes import DARK, GLASS, GLOW, HIGH, SCENES, WIDE, WOOD, Way, window

SIZE = (WIDE * UNIT, HIGH * UNIT)
STEP = .42  # One step, in heights of the person who takes it.
CELLS, BITS = 32, 12  # The number: white, black, twelve bits and four check bits, each a 32nd of the width.
KNOWN = {"scene", "frames", "fps", "seed", "number", "missing", "dark", "actors", "like"}


def spot(scene, name):
    if isinstance(name, list):
        return tuple(name)
    if name not in scene.ways and name not in scene.spots:
        raise ValueError(f"there is no place called {name} here, only {', '.join([*scene.ways, *scene.spots])}")
    return scene.ways.get(name) or scene.spots[name]


def leg(scene, who, a, b):
    """The points from one place to the next, each with the hole that hides what lies beyond."""
    points = []
    for place, share in ((a, FRONT), (b, BACK)):
        if not isinstance(place, Way):
            points.append((place, None))
            continue
        edge = place.x + place.side * share.get(who, BODY) * scene.tall(place.y), place.y
        ends = [(edge, place)] + [(place.via, None)] * bool(place.via and a != place.via)
        points += ends if place is a else ends[::-1]
    if isinstance(a, Way) and isinstance(b, Way) and a.hole and a.hole == b.hole:
        points = [points[0], points[-1]]
    return points


def pieces(scene, actor):
    """Straight walks between moments, each leg at one speed and in whole steps, so that he arrives on both feet."""
    way, done = 1, []
    stops = [(at, spot(scene, name)) for at, name in actor["path"]]
    if isinstance(stops[0][1], Way):
        stops[0] = stops[0][0] - 1, stops[0][1]  # One frame before he is seen he stands just outside.
    for (start, a), (end, b) in zip(stops, stops[1:]):
        points = leg(scene, actor["who"], a, b)
        ground = [scene.walk(*p) for p, _ in points]
        spans = [math.dist(p, q) for p, q in zip(ground, ground[1:])]
        total = sum(spans)
        turn = max(1, round(total / STEP)) * math.pi if total else 0
        gone = 0
        for (p, hole_p), (q, hole_q), g, h, span in zip(points, points[1:], ground, ground[1:], spans):
            share = [part / total if total else i for i, part in enumerate((gone, gone + span))]
            way = way if abs(q[0] - p[0]) < .05 else (1 if q[0] > p[0] else -1)
            hole = hole_p or hole_q
            done.append(Piece(*(start + (end - start) * s for s in share), g, h, hole and hole.hole,
                              bool(hole and hole.door), [turn * s for s in share], way,
                              max(.35, abs(h[0] - g[0]) / span) if span else 0))
            gone += span
    return done


def pose(scene, walk, at):
    piece = next(p for p in walk if at <= p.end)
    t = (at - piece.start) / (piece.end - piece.start) if piece.end > piece.start else 1
    x, y = scene.spot(*(g + (h - g) * t for g, h in zip(piece.a, piece.b)))
    phase = piece.phases[0] + (piece.phases[1] - piece.phases[0]) * t
    return Pose(x, y, scene.tall(y), piece.way, phase, piece.across, piece.hole, piece.inside)


class Film:
    def __init__(self, films, name):
        row = films[name]
        row = {"fps": 15, "seed": 1, "number": True, "missing": [], "dark": {}, "actors": [],
               **films.get(row.get("like"), {}), **row}
        if row.keys() - KNOWN or row["scene"] not in SCENES or not 0 < row["frames"] < 1 << BITS:
            raise ValueError(f"{name}: unknown word, unknown scene or no fair number of frames")
        if any(actor["who"] not in FIGURES or len(actor["path"]) < 2 for actor in row["actors"]):
            raise ValueError(f"{name}: somebody is unknown or has no way to walk")
        self.row, self.scene, self.frames, self.fps = row, SCENES[row["scene"]], row["frames"], row["fps"]
        self.walks = [(actor["who"], actor["path"], pieces(self.scene, actor)) for actor in row["actors"]]
        self.lights = {}
        self.back = Image.new("RGB", (WIDE * FINE, HIGH * FINE))
        pen = Pen(self.back)
        self.scene.paint(pen, random.Random(row["seed"]), row["missing"])
        for way in self.scene.ways.values():
            if way.door:
                x0, y0, x1, y1 = way.hole
                pen.box(DARK, x0 - .15, y0 - .15, x1 + .15, y1)
                self.leaf(pen, way, 0)

    def leaf(self, pen, way, wide_open):
        x0, y0, x1, y1 = way.hole
        pen.box(GLOW, x0, y0, x1, y1)
        pen.box((196, 150, 96), x0, y1 - .35, x1, y1)
        edge = x1 - (x1 - x0) * wide_open
        pen.box(WOOD, x0, y0, edge, y1)
        pen.box((206, 196, 170), edge - .3, (y0 + y1) / 2, edge - .15, (y0 + y1) / 2 + .15)

    def doors(self, at):
        """How far each door stands open: it opens before him and closes behind him."""
        swing, state = max(1, round(self.fps * .27)), {}
        for who, path, walk in self.walks:
            for name, way in self.scene.ways.items():
                spans = [p for p in walk if p.inside and p.hole == way.hole]
                for piece in spans:
                    wide = min((at - piece.start) / swing + 2, (piece.end - at) / swing + 1, 1)
                    state[name] = max(state.get(name, 0), wide, 0)
        return {name: wide for name, wide in state.items() if wide > 0}

    def light(self, dark, doors):
        key = tuple(sorted(dark)), tuple(sorted(doors.items()))
        if key not in self.lights:
            self.lights[key] = glow(self.scene, dark, doors)
        return self.lights[key]

    def picture(self, at):
        image, doors = self.back.copy(), self.doors(at)
        dark = [name for name, first in self.row["dark"].items() if at >= first]
        pen = Pen(image)
        for name in dark:
            window(pen, *self.scene.windows[name], GLASS)
        for name, wide in doors.items():
            self.leaf(pen, self.scene.ways[name], wide)
        there = [(pose(self.scene, walk, at), who) for who, path, walk in self.walks
                 if path[0][0] <= at < path[-1][0] + (not isinstance(spot(self.scene, path[-1][1]), Way))]
        for where, who in sorted(there, key=lambda one: one[0].y):
            act(image, where, who)
        image = ImageChops.multiply(image.reduce(2), self.light(dark, doors))
        if self.row["number"]:
            stamp(image, at)
        return image


def act(image, where, who):
    draw = FIGURES[who]
    if not where.hole:
        return draw(Pen(image), who, where)
    layer, box = image.copy(), [round(v * FINE) for v in where.hole]
    draw(Pen(layer), who, where)
    image.paste(layer.crop(box), box)


def glow(scene, dark, doors):
    """The light of the night. Only plus and times, so that every computer rounds alike."""
    y, x = np.mgrid[0:SIZE[1], 0:SIZE[0]] / UNIT
    lamps = list(scene.lamps)
    lit = [spot for name, spot in scene.windows.items() if name not in dark]
    lamps += [((x0 + x1) / 2, y1 + 2, 2.6, 2.4, (.22, .18, .10)) for x0, _, x1, y1 in lit]
    lit += [(x0 + (x1 - x0) * (1 - doors[n]), y0, x1, y1) for n in doors for x0, y0, x1, y1 in [scene.ways[n].hole]]
    light = np.empty((*x.shape, 3))
    light[:] = scene.night
    for cx, cy, wide, tall, colour in lamps:
        fall = np.maximum(0, 1 - ((x - cx) / wide) * ((x - cx) / wide) - ((y - cy) / tall) * ((y - cy) / tall))
        light += (fall * fall)[..., None] * np.array(colour)
    far = ((x - 8) / 8) * ((x - 8) / 8) + ((y - 4.5) / 4.5) * ((y - 4.5) / 4.5)
    light *= (1 - .16 * far)[..., None]
    for x0, y0, x1, y1 in lit:
        light[round(y0 * UNIT):round(y1 * UNIT), round(x0 * UNIT):round(x1 * UNIT)] = 1
    return Image.fromarray(np.rint(np.minimum(light, 1) * 255).astype(np.uint8))


def signs(number):
    check = (number ^ number >> 4 ^ number >> 8) & 15
    return [1, 0, *(number >> i & 1 for i in range(BITS)), *(check >> i & 1 for i in range(4))]


def stamp(image, number):
    cell, pen = image.width // CELLS, ImageDraw.Draw(image)
    for i, sign in enumerate(signs(number)):
        pen.rectangle([i * cell, image.height - cell, (i + 1) * cell - 1, image.height - 1], (255 * sign,) * 3)


def read_number(image):
    """The frame number that stamp left along the lower edge, or None when the squares do not add up."""
    grey = np.asarray(image.convert("L"), dtype=float)
    cell = image.width / CELLS
    rows = grey[round(image.height - .7 * cell):round(image.height - .3 * cell)]
    means = [rows[:, round((i + .3) * cell):round((i + .7) * cell)].mean() for i in range(BITS + 6)]
    if means[0] - means[1] < 100:
        return None
    seen = [int(m > (means[0] + means[1]) / 2) for m in means]
    number = sum(bit << i for i, bit in enumerate(seen[2:BITS + 2]))
    return number if seen == signs(number) else None


def write(film, target):
    """A film without loss, the source for intake.py."""
    command = ["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", "%dx%d" % SIZE,
               "-r", str(film.fps), "-i", "-", "-vf", "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p",
               "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv",
               "-c:v", "libx264", "-preset", "ultrafast", "-qp", "0", str(target)]
    with subprocess.Popen(command, stdin=subprocess.PIPE) as coder:
        for at in range(film.frames):
            coder.stdin.write(film.picture(at).tobytes())
        coder.stdin.close()
    if coder.returncode:
        raise ValueError(f"ffmpeg could not write {target}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("films", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("names", nargs="*")
    args = parser.parse_args()
    try:
        films = tomllib.loads(args.films.read_text("utf-8"))
        args.out.mkdir(parents=True, exist_ok=True)
        for name in args.names or films:
            film = Film(films, name)
            write(film, args.out / f"{name}.mp4")
            print(f"{name}: {film.frames} frames at {film.fps} a second")
    except (OSError, KeyError, ValueError) as fault:
        sys.exit(f"make_film: {fault}")


if __name__ == "__main__":
    main()
