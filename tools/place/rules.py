"""The names of a place and the rules of docs/places.md. A scene is asked with faults() before anything is baked."""
import re
from itertools import combinations

import bpy
from mathutils import Vector

from clay import TINTS

KINDS = "level floor ceiling wall door window gap thing spot stand tape".split()
OPENINGS = "door", "window", "gap"
ANSWERS = "spot", "stand", "tape"  # what a question can be answered with: these share one list of names
ID = re.compile(r"[a-z0-9]+(-[a-z0-9]+)*")


def named(kind, id):
    if kind not in KINDS:
        raise ValueError(f"rule 1: '{kind}' is no kind of part. Use one of {', '.join(KINDS)}")
    if not ID.fullmatch(id):
        raise ValueError(f"rule 1: '{id}' is no name. Use small letters, digits and single dashes")
    return f"{kind}.{id}"


def parts(*kinds):
    """The named objects of these kinds in the order in which they were made. This order numbers the markers."""
    found = [o for o in bpy.context.scene.objects if o.name.split(".")[0] in kinds]
    return sorted(found, key=lambda o: (o.get("order", len(bpy.data.objects)), o.name))


def id_of(part):
    return part.name.partition(".")[2]


def level_of(part):
    while part and not part.name.startswith("level."):
        part = part.parent
    return part


def faults():
    """What keeps the open scene from being a place, each with the rule of docs/places.md it breaks."""
    bpy.context.view_layer.update()
    found, names = [], [id_of(p) for p in parts(*ANSWERS)]
    for part in (o for o in bpy.context.scene.objects if o.type in ("MESH", "EMPTY") and o.name != "north"):
        kind, _, id = part.name.partition(".")
        try:
            named(kind, id)
        except ValueError as broken:
            found.append(str(broken))
            continue
        holder = "wall." if kind in OPENINGS else "level."
        found += [text for broken, text in (
            (kind != "level" and not (part.parent and part.parent.name.startswith(holder)),
             f"rule 2: {part.name} must hang under a {holder[:-1]}"),
            (max(abs(s - 1) for s in part.matrix_world.to_scale()) > 1e-4, f"rule 3: apply the scale of {part.name}"),
            (kind == "level" and part.get("height", 0) <= 0, f"rule 3: {part.name} needs a height in centimetres"),
            (part.type == "EMPTY" and kind not in ("level", *ANSWERS), f"rule 1: {part.name} has no shape"),
            (kind == "wall" and part.type == "MESH" and not _faces_room(part),
             f"rule 4: {part.name} must stand upright and face into the room"),
            (kind == "spot" and part.get("reach", 0) <= 0, f"rule 5: {part.name} needs a reach in centimetres"),
            (part.type == "MESH" and not part.material_slots, f"rule 6: {part.name} has no tint"),
            (any(slot.name not in TINTS for slot in part.material_slots), f"rule 6: {part.name} has a tint of its own"),
        ) if broken]
        if kind == "wall" and sheet_of(part)[0]:
            found += _misfits_in(part)
    twice = sorted({n for n in names if names.count(n) > 1})
    found += [f"rule 1: '{id}' names two things that can be answers" for id in twice]
    found += [] if parts("north") else ["rule 1: a place needs its north"]
    return found + ([] if parts("stand") else ["rule 5: a place needs somewhere to stand"])


def sheet_of(wall):
    """The faces of a wall that look into the room, and the direction in which they look."""
    upright = [f for f in wall.data.polygons if abs(f.normal.z) < 0.01] if wall.type == "MESH" else []
    side = max(upright, key=lambda f: f.area).normal.copy() if upright else Vector()
    return [f for f in upright if f.normal.dot(side) > 0.999], side


def misfits(wall, length, high, boxes):
    """The openings that leave their wall or lie on each other. A box is (from, to, sill, top) in centimetres."""
    out = [f"rule 4: {name} does not fit into {wall}, {length:.0f} by {high:.0f} cm"
           for name, (a, b, low, top) in boxes.items() if not (0 <= a < b <= length + 0.1 and 0 <= low < top <= high)]
    return out + [f"rule 4: {one} and {two} overlap" for (one, p), (two, q) in combinations(boxes.items(), 2)
                  if max(p[0], q[0]) < min(p[1], q[1]) and max(p[2], q[2]) < min(p[3], q[3])]


def _faces_room(wall):
    faces, side = sheet_of(wall)
    level = level_of(wall)
    floor = bpy.data.objects.get(f"floor.{id_of(level)}") if level else None
    if not faces or not floor or floor.type != "MESH":
        return False
    middle = sum((f.center for f in faces), Vector()) / len(faces) + side * 0.6  # past the board
    return floor.ray_cast(floor.matrix_world.inverted() @ wall.matrix_world @ middle, (0, 0, -1))[0]


def _misfits_in(wall):
    """The same question to a wall made by hand. Its cut edge counts as wall, so the first 12 cm beyond go unnoticed."""
    up = Vector((0, 0, 1))
    along = up.cross(sheet_of(wall)[1])

    def span(part):
        way = wall.matrix_world.inverted() @ part.matrix_world
        points = [way @ v.co for v in part.data.vertices]
        return [round(end(p.dot(axis) for p in points) * 100) for axis in (along, up) for end in (min, max)]

    left, right, foot, high = span(wall)
    boxes = {o.name: span(o) for o in sorted(wall.children, key=lambda o: o.name)
             if o.type == "MESH" and len(o.data.vertices)}
    return misfits(wall.name, right - left, high - foot,
                   {name: (a - left, b - left, low - foot, top - foot) for name, (a, b, low, top) in boxes.items()})
