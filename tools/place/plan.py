#!/usr/bin/env python3
"""Reads the floor plans, stands, spots and tape points out of a room and writes them as a PlaceRef.

Nobody draws the plan, so it cannot disagree with the model. Labels stay empty: they are words, and words belong to the
title's bind file. Pictures are added by pictures.py.
usage: plan.py room.blend place.json
"""
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Matrix, Vector
from mathutils.geometry import box_fit_2d, convex_hull_2d

import house


def whole(point):
    """Whole centimetres on the plan."""
    return dict(x=round(point[0] * 100), y=round(point[1] * 100))


def degrees(way):
    """Clockwise from the top of the drawing, 0 to 359."""
    return round(math.degrees(math.atan2(way[0], way[1]))) % 360


def points(part):
    return [part.matrix_world @ v.co for v in part.data.vertices]


def wall(part):
    """The line of the inner face, with the room on its left hand, and the holes that are really in it."""
    faces, side = house.sheet_of(part)
    side = (part.matrix_world.to_3x3() @ side).normalized()
    along, corners = Vector((side.y, -side.x, 0)), points(part)
    sheet = [[corners[i] for i in face.vertices] for face in faces]
    ends = [f(p.dot(along) for face in sheet for p in face) for f in (min, max)]
    start, end = (side * sheet[0][0].dot(side) + along * u for u in ends)
    holes = [opening(o, sheet, along, start) for o in part.children if o.name.split(".")[0] in house.OPENINGS]
    return {"id": house.id_of(part), "from": whole(start), "to": whole(end),
            "openings": sorted(holes, key=lambda hole: hole["start"])}


def opening(part, sheet, along, start):
    """The hole around the middle of a door, window or gap."""
    middle = sum(points(part), Vector()) / len(part.data.vertices)
    solid = []
    for face in sheet:
        crossed = [a.lerp(b, (middle.z - a.z) / (b.z - a.z)).dot(along) for a, b in zip(face, face[1:] + face[:1])
                   if (a.z - middle.z) * (b.z - middle.z) < 0]
        solid += [(min(crossed), max(crossed))] if crossed else []
    here = middle.dot(along)
    left, right = max(b for _, b in solid if b < here), min(a for a, _ in solid if a > here)
    zero = round(start.dot(along) * 100)
    return dict(id=house.id_of(part), kind=part.name.split(".")[0], label="", start=round(left * 100) - zero,
                width=round(right * 100) - round(left * 100))


def areas(level, walls):
    """Every closed round of walls is a piece of floor."""
    found, left = [], list(walls)
    while left:
        ring = [left.pop(0)]
        while following := next((w for w in left if w["from"] == ring[-1]["to"]), None):
            left.remove(following)
            ring.append(following)
        if ring[-1]["to"] == ring[0]["from"]:
            name = house.id_of(level) + (f"-{len(found) + 1}" if found else "")
            found.append(dict(id=name, label="", corners=[w["from"] for w in ring]))
    return found


def outline(part):
    """A thing from above: a rectangle where it nearly is one, otherwise the line around it."""
    flat = [p.to_2d() for p in points(part)]
    turn = Vector((1, 0))
    turn.rotate(Matrix.Rotation(-box_fit_2d(flat), 2))
    side = Vector((-turn.y, turn.x))
    (a, b), (c, d) = ([f(p.dot(way) for p in flat) for f in (min, max)] for way in (turn, side))
    hull = [flat[i] for i in convex_hull_2d(flat)]
    if _area(hull) > 0.96 * (b - a) * (d - c):
        hull = [turn * u + side * v for u, v in ((a, c), (b, c), (b, d), (a, d))]
    corners = [whole(p) for p in hull]
    corners = [p for k, p in enumerate(corners) if p != corners[k - 1]]
    return corners if len(corners) > 2 else corners[:1]


def _area(ring):
    return abs(sum(a.x * b.y - a.y * b.x for a, b in zip(ring, ring[1:] + ring[:1]))) / 2


def room_point(part):
    level, place = house.level_of(part), part.matrix_world.translation
    up = round((place.z - level.matrix_world.translation.z) * 100)
    return dict(floor=house.id_of(level), at=whole(place), up=up)


def place(name):
    """The open scene as a PlaceRef."""
    bpy.context.view_layer.update()
    levels = sorted(house.parts("level"), key=lambda level: level.location.z)
    on = lambda level, kind: [p for p in house.parts(kind) if house.level_of(p) == level]
    walls = {level: [wall(p) for p in on(level, "wall")] for level in levels}
    corners = [w[end] for found in walls.values() for w in found for end in ("from", "to")]
    arrow = bpy.data.objects.get("north")
    north = degrees(arrow.matrix_world.to_3x3() @ Vector((0, 1, 0))) if arrow else 0
    floors = [dict(
        id=house.id_of(level),
        frame=dict(width=max(c["x"] for c in corners), depth=max(c["y"] for c in corners), north=north,
                   base=round(level.location.z * 100), height=round(level["height"])),
        walls=walls[level], areas=areas(level, walls[level]),
        marks=[dict(id=house.id_of(p), kind="thing", label="", outline=outline(p), look=None)
               for p in on(level, "thing")],
    ) for level in levels]
    named = lambda kind: [(p, dict(id=house.id_of(p), label="")) for p in house.parts(kind)]
    return dict(
        id=name, label="", floors=floors,
        stands=[head | dict(eye=room_point(p), facing=degrees(p.matrix_world.to_3x3() @ Vector((0, 1, 0))))
                for p, head in named("stand")],
        things=dict(spots=[head | dict(at=room_point(p), reach=round(p["reach"])) for p, head in named("spot")],
                    tape=[head | dict(at=room_point(p)) for p, head in named("tape")]),
    )


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__.rstrip().splitlines()[-1])
    bpy.ops.wm.open_mainfile(filepath=sys.argv[1])
    target = Path(sys.argv[2])
    target.write_text(json.dumps(place(target.stem), indent=1) + "\n")
