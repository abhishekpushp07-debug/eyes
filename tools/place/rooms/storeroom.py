#!/usr/bin/env python3
"""The test room: a store room, 5.2 by 3.8 m, and a loft over half of it.

Three facts wait in it. A clean square in the dust is as large as the crate (touch). Only one stand sees what lies
behind the shelf (stand). No side of the crate fits through the hatch above it (measure).
usage: storeroom.py room.blend
"""
import sys
from pathlib import Path

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))  # house.py lies one folder up
from house import ceiling, door, level, north, spot, stand, start, tape, thing, wall, window  # noqa: E402
from shapes import box, moved, prism, ring  # noqa: E402

ROOM = 520, 380
LOFT = (260, 0), (260, 380)
LOFT_BASE = 265
CRATE = 80, 100, 75
CRATE_AT = 425, 12
SQUARE_AT = 40, 165
HATCH = (400, 250), (60, 70)


def shelf():
    """Closed at the back and at both ends: from the door nobody sees behind it."""
    wide, deep, high, thick = 150, 35, 185, 3
    faces = box((0, deep - thick, 0), (wide, thick, high), "sage")
    for x in (0, wide - thick):
        faces += box((x, 0, 0), (thick, deep - thick, high), "sage")
    for z in (8, 50, 92, 134, high - thick):
        faces += box((thick, 1, z), (wide - 2 * thick, deep - thick - 1, thick), "sage", base=True)
    goods = [(8, 11, 38, 26, "sand"), (54, 11, 30, 20, "slate"), (92, 11, 44, 32, "paper"),
             (10, 53, 26, 30, "rose"), (42, 53, 46, 18, "sand"), (104, 53, 34, 28, "steel"),
             (9, 95, 50, 24, "slate"), (70, 95, 24, 31, "paper"), (12, 137, 32, 22, "steel"), (88, 137, 48, 26, "rose")]
    for x, z, w, h, tint in goods:
        faces += box((x, 6, z), (w, 22, h), tint)
    tins = [(110, 95, 7, 17), (127, 95, 7, 17), (58, 137, 6, 20), (72, 137, 6, 14)]
    faces += moved(box((-24, -11, high), (48, 22, 24), "paper"), (38, 19, 0), 6)
    faces += box((96, 7, high), (36, 22, 16), "slate")
    for x, z, radius, h in tins:
        faces += prism(ring((x, 15), radius), z, z + h, "sand" if radius == 6 else "sage")
    return moved(faces, (0, 262, 0))


def crate():
    """Boards between a frame of laths. The laths reach the asked size, the boards lie one centimetre deeper."""
    w, d, h = CRATE
    lath, deep = 8, 1.2
    faces = box((deep, deep, 0), (w - 2 * deep, d - 2 * deep, h - deep), "crate")
    for x in (0, w - lath):
        for y in (0, d - lath):
            faces += box((x, y, 0), (lath, lath, h), "crate_lath")
    for z in (2, h - lath):
        for x in (0, w - lath):
            faces += box((x, lath, z), (lath, d - 2 * lath, lath), "crate_lath", base=True)
        for y in (0, d - lath):
            faces += box((lath, y, z), (w - 2 * lath, lath, lath), "crate_lath", base=True)
    return moved(faces, (*CRATE_AT, 0))


def table():
    faces = box((0, 0, 70), (56, 104, 4), "wood", base=True)
    for x in (3, 48):
        for y in (3, 96):
            faces += box((x, y, 0), (5, 5, 70), "wood")
    faces += box((6, 5, 60), (44, 94, 9), "dark_wood", base=True)
    faces += moved(box((-10, -15, 0), (21, 29, 0.5), "paper"), (20, 32, 74), 12)
    faces += moved(box((-10, -15, 0), (21, 29, 0.5), "paper"), (24, 36, 74.6), -7)
    faces += prism(ring((42, 60), 4.2), 74, 83, "slate")
    return moved(faces, (460, 128, 0))


def lamp():
    x, y, z = 492, 205, 74
    faces = prism(ring((x, y), 9), z, z + 2, "slate") + prism(ring((x, y), 1.4, 8), z + 2, z + 30, "slate", lid=False)
    faces += prism(ring((x, y), 15), z + 26, z + 46, "shade", ring((x, y), 8), lid=False)
    inside = prism(ring((x, y), 14.6), z + 26, z + 46, "bulb", ring((x, y), 7.6))
    return faces + [(corners[::-1], tint) for corners, tint in inside]


def ladder():
    """It leans through the hatch, its feet 75 cm in front of it."""
    faces, high, foot, top = [], 300, 224, 312
    for x in (411, 445):
        faces += prism([(x, foot), (x + 4, foot), (x + 4, foot + 8), (x, foot + 8)], 0, high, "wood",
                       [(x, top - 8), (x + 4, top - 8), (x + 4, top), (x, top)])
    for step in range(1, 11):
        z = step * 27
        faces += box((415, foot + 2 + (top - 8 - foot) * z / high, z), (30, 5, 3), "wood", base=True)
    return faces


def hatch():
    """A frame around the hole and the four cut sides of the floor."""
    (x, y), (w, d) = HATCH
    inner, outer = [[(x - b, y - b), (x + w + b, y - b), (x + w + b, y + d + b), (x - b, y + d + b)] for b in (0, 7)]
    faces = prism(outer, 0, 2, "steel", lid=False)
    for a, b, c, e in zip(outer, outer[1:] + outer[:1], inner[1:] + inner[:1], inner):
        faces.append(([(*a, 2), (*b, 2), (*c, 2), (*e, 2)], "steel"))
        faces.append(([(*c, -15), (*e, -15), (*e, 2), (*c, 2)], "steel"))
    return faces


def ledger():
    """An open book on a stool. The place behind the shelf is the only one where it can lie."""
    faces = box((20, 320, 0), (36, 36, 38), "dark_wood") + box((17, 317, 38), (42, 42, 3), "wood", base=True)
    book = box((-20, -14, 0), (40, 28, 1), "rose")
    for x in (-19, 0.6):
        book += box((x, -13, 1), (18.4, 26, 2.2), "paper")
    return faces + moved(book, (38, 338, 41), 100)


def trunk():
    faces = box((0, 0, 0), (92, 46, 38), "slate") + box((-1, -1, 38), (94, 48, 9), "slate", base=True)
    for x in (14, 72):
        faces += box((x, -1.8, 0), (6, 3, 47.6), "sand") + box((x, -1.8, 47), (6, 49, 0.9), "sand")
    return moved(faces, (274, 328, 0))


def chair():
    faces = box((-21, -20, 43), (42, 40, 4), "wood", base=True)
    for x in (-20, 16):
        faces += box((x, -19, 0), (4, 4, 43), "wood") + box((x, 15, 0), (4, 4, 92), "wood")
    for z in (60, 80):
        faces += box((-16, 16, z), (32, 2, 10), "wood", base=True)
    return moved(faces, (482, 205, 0), 62)


def stack():
    faces = box((462, 20, 0), (50, 62, 40), "crate_lath")
    faces += moved(box((-22, -26, 40), (44, 52, 30), "sand"), (487, 50, 0), 9)
    return faces + moved(box((-14, -18, 70), (28, 36, 20), "sage"), (485, 48, 0), -14)


def notices():
    """Papers on the west wall. What hangs on a wall is drawn from the room's side only, as the wall itself."""
    sheets = [(150, 112, 84, 62, "dark_wood"), (156, 134, 21, 30, "paper"), (182, 128, 21, 30, "paper"),
              (208, 142, 20, 26, "sand"), (209, 118, 18, 20, "paper"), (157, 117, 17, 13, "rose")]
    return [([(0.8 * k, y, z), (0.8 * k, y + w, z), (0.8 * k, y + w, z + h), (0.8 * k, y, z + h)], tint)
            for k, (y, z, w, h, tint) in ((1 + (n > 0), sheet) for n, sheet in enumerate(sheets))]


def ground_floor():
    ground = level("ground", (0, 0), ROOM)
    ceiling(ground, (0, 0), ROOM, [HATCH])
    wall(ground, "south", (0, 0), (520, 0), door("entry", 270, 90))
    wall(ground, "east", (520, 0), (520, 380))
    wall(ground, "north", (520, 380), (0, 380), window("yard", 290, 100, 95, 205))
    wall(ground, "west", (0, 380), (0, 0))
    (x, y), (d, w, high) = SQUARE_AT, CRATE
    thing(ground, "square", [([(x, y, 0.3), (x + w, y, 0.3), (x + w, y + d, 0.3), (x, y + d, 0.3)], "clean")])
    for make in (shelf, crate, table, lamp, ladder, ledger, notices):
        thing(ground, make.__name__, make())
    stand(ground, "a", (315, 35), 318)
    stand(ground, "b", (45, 60), 77)
    stand(ground, "c", (352, 336), 262)
    spot(ground, "square", (90, 205, 0), 60, (160, 196, 0), 150)
    spot(ground, "crate", (465, 62, 40), 70, (405, 118, 0), 280)
    spot(ground, "ledger", (38, 338, 43), 40, (80, 332, 0), 90)
    spot(ground, "lamp", (492, 205, 100), 35, (470, 180, 74), 270)
    spot(ground, "ladder", (430, 235, 60), 45, (398, 222, 0), 250)
    x, y = CRATE_AT
    for name, at in dict(a=(x, y + w, high), b=(x, y, high), c=(x, y, 0)).items():
        tape(ground, f"crate-{name}", at)
    x, y = SQUARE_AT
    for name, at in dict(a=(x, y, 0), b=(x + w, y, 0), c=(x + w, y + d, 0)).items():
        tape(ground, f"square-{name}", at)
    for name, x in dict(a=130, b=230).items():
        tape(ground, f"window-{name}", (x, 380, 95))
    north(ground, (-23, -20, 0))


def loft():
    top = level("loft", *LOFT, base=LOFT_BASE, height=200, floor="plank", holes=[HATCH])
    ceiling(top, *LOFT)
    wall(top, "loft-south", (260, 0), (520, 0))
    wall(top, "loft-east", (520, 0), (520, 380), window("gable", 118, 60, 75, 145))
    wall(top, "loft-north", (520, 380), (260, 380))
    wall(top, "loft-west", (260, 380), (260, 0))
    for make in (hatch, trunk, chair, stack):
        thing(top, make.__name__, make())
    stand(top, "d", (300, 45), 27, eye=150)
    spot(top, "hatch", (430, 285, 0), 60, (368, 262, 0), 205)
    spot(top, "trunk", (320, 350, 25), 60, (382, 345, 0), 190)
    (x, y), (w, d) = HATCH
    for name, at in dict(a=(x + w, y, 2), b=(x, y, 2), c=(x, y + d, 2)).items():
        tape(top, f"hatch-{name}", at)


def build():
    start()
    ground_floor()
    loft()


if __name__ == "__main__":
    build()
    bpy.ops.wm.save_as_mainfile(filepath=sys.argv[1])
