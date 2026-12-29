#!/usr/bin/env python3
"""House style of a place: names, tints and the calls a room is built from. docs/places.md has the rules.

Every call takes centimetres on the plan: x to the right, y to the top of the drawing, z up from the level's own floor.
usage: house.py template.blend
"""
import math
import re
import sys
from collections import namedtuple

import bpy
import bmesh  # comes with bpy, so it must follow
from mathutils import Matrix, Vector

from clay import TINTS, material
from shapes import box, cells, glyph, inside, moved, prism, ring

CM = 0.01
WALL = 12  # the cut edge a wall shows from above
RECESS = 4  # doors and windows sit this deep, a thin line is all that stays of them from outside
SLAB = 15  # what lies between a ceiling and the floor on top of it
BOARD = 34  # the model stands on a board, this much wider than its lowest walls
LAP = 0.4  # sheets reach a little past each other, so that no light falls through a corner
KINDS = "level floor ceiling wall door window gap thing spot stand tape".split()
OPENINGS = "door", "window", "gap"
ANSWERS = "spot", "stand", "tape"  # what a question can be answered with: these share one list of names
ID = re.compile(r"[a-z0-9]+(-[a-z0-9]+)*")
Opening = namedtuple("Opening", "kind id start width sill top")


# --- names ---------------------------------------------------------------------------------------------------------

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
            (kind == "wall" and not _faces_room(part), f"rule 4: {part.name} must face into the room"),
            (kind == "spot" and part.get("reach", 0) <= 0, f"rule 5: {part.name} needs a reach in centimetres"),
            (any(slot.name not in TINTS for slot in part.material_slots), f"rule 6: {part.name} has a tint of its own"),
        ) if broken]
    twice = sorted({n for n in names if names.count(n) > 1})
    found += [f"rule 1: '{id}' names two things that can be answers" for id in twice]
    return found + ([] if parts("stand") else ["rule 5: a place needs somewhere to stand"])


def sheet_of(wall):
    """The faces of a wall that look into the room, and the direction in which they look."""
    upright = [f for f in wall.data.polygons if abs(f.normal.z) < 0.01]
    side = max(upright, key=lambda f: f.area).normal.copy()
    return [f for f in upright if f.normal.dot(side) > 0.999], side


def _faces_room(wall):
    faces, side = sheet_of(wall)
    middle = sum((f.center for f in faces), Vector()) / len(faces) + side * 0.6  # past the board
    floor = bpy.data.objects.get(f"floor.{id_of(level_of(wall))}") if level_of(wall) else None
    return bool(floor) and floor.ray_cast(floor.matrix_world.inverted() @ wall.matrix_world @ middle, (0, 0, -1))[0]


# --- building ------------------------------------------------------------------------------------------------------

def start():
    """An empty scene in metres."""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.context.scene.unit_settings.system = "METRIC"
    for name, look in TINTS.items():
        material(name, *look)


def put(kind, id, faces, parent=None, at=(0, 0, 0), turn=0, bevel=0):
    """One named part. Its origin is `at`, its own y looks towards `turn`, and `faces` stay where they were given."""
    name = "north" if kind == "north" else named(kind, id)
    if name in bpy.data.objects:
        raise ValueError(f"rule 1: '{name}' is there already. A name stands for exactly one part")
    faces = list(faces)
    mesh = bpy.data.meshes.new(name)
    shape = bmesh.new()
    for corners, _ in faces:
        shape.faces.new([shape.verts.new([c * CM for c in p]) for p in corners])
    tints = sorted({tint for _, tint in faces})
    for face, (_, tint) in zip(shape.faces, faces):
        face.material_index = tints.index(tint)
    bmesh.ops.remove_doubles(shape, verts=shape.verts, dist=CM / 100)
    if bevel:
        sharp = [e for e in shape.edges if len(e.link_faces) == 2 and e.calc_face_angle(0) > math.radians(40)]
        bmesh.ops.bevel(shape, geom=sharp, offset=bevel * CM, segments=1, affect="EDGES", clamp_overlap=True)
    way = Matrix.Translation([c * CM for c in at]) @ Matrix.Rotation(-math.radians(turn), 4, "Z")
    shape.transform(way.inverted())
    shape.to_mesh(mesh)
    shape.free()
    for tint in tints:
        mesh.materials.append(bpy.data.materials[tint])
    part = bpy.data.objects.new(name, mesh if faces else None)
    part["order"] = len(bpy.data.objects)
    part.matrix_basis = way
    part.parent = parent
    bpy.context.scene.collection.objects.link(part)
    return part


def level(id, corner, size, base=0, height=250, floor="concrete", holes=()):
    """A floor with a ceiling. `holes` are (corner, size) in its floor; pass the ones above in `ceiling`."""
    part = put("level", id, [], at=(0, 0, base))
    part["height"] = height
    (x, y), (w, d) = corner, size
    cuts = [[c for at, wide in ((corner, size), *holes) for c in (at[k], at[k] + wide[k])] for k in (0, 1)]
    ground = cells(*cuts, lambda u, v: not any(inside(u, v, *h) for h in holes) and floor)
    faces = [([(*p, 0) for p in q], tint) for q, tint in ground]
    grow = lambda by: [(x - by, y - by), (x + w + by, y - by), (x + w + by, y + d + by), (x - by, y + d + by)]
    if base:
        faces += prism(grow(WALL), -SLAB, 0, "cut_open", lid=False)
    else:
        outer, inner = grow(BOARD), grow(WALL)
        faces += prism(outer, -6, 0, "foot", lid=False)
        faces += [([(*a, 0), (*b, 0), (*c, 0), (*e, 0)], "board")
                  for a, b, c, e in zip(outer, outer[1:] + outer[:1], inner[1:] + inner[:1], inner)]
    put("floor", id, faces, part)
    return part


def ceiling(level, corner, size, holes=()):
    low, high = [c - LAP for c in corner], [c + s + LAP for c, s in zip(corner, size)]
    cuts = [[low[k], high[k], *(c for at, wide in holes for c in (at[k], at[k] + wide[k]))] for k in (0, 1)]
    sheet = cells(*cuts, lambda u, v: not any(inside(u, v, *h) for h in holes) and "ceiling")
    return put("ceiling", id_of(level), [([(*p, level["height"]) for p in reversed(q)], t) for q, t in sheet], level)


def door(id, start, width, top=205):
    return Opening("door", id, start, width, 0, top)


def window(id, start, width, sill, top):
    return Opening("window", id, start, width, sill, top)


def gap(id, start, width, top=215):
    return Opening("gap", id, start, width, 0, top)


def wall(level, id, start, end, *openings):
    """One sheet with the room on its left hand, drawn from the room's side only, and the cut edge on top."""
    start, high = Vector(start), level["height"]
    along = Vector(end) - start
    length, along = along.length, along.normalized()
    left = Vector((-along.y, along.x))

    def at(u, v, out=0):
        return (*(start + along * u - left * out), v)

    def hole(u, v=None):
        here = [o for o in openings if o.start < u < o.start + o.width and (v is None or o.sill < v < o.top)]
        return here[0] if here else None

    cuts = [0, length, *(c for o in openings for c in (o.start, o.start + o.width))]
    rows = [-LAP, high + LAP, *(c for o in openings for c in (o.sill or -LAP, o.top))]
    sheet = cells([-LAP, length + LAP, *cuts[2:]], rows, lambda u, v: not hole(u, v) and "wall")
    faces = [([at(*p) for p in reversed(q)], tint) for q, tint in sheet]
    cuts = sorted(set(cuts))
    for a, b in zip(cuts, cuts[1:]):
        opening = hole((a + b) / 2)
        far = b + WALL * (b == length), a - WALL * (a == 0)
        edge = [(b, 0), (a, 0), (far[1], WALL), (far[0], WALL)]
        passed = opening and opening.kind != "window"
        faces.append(([at(u, high, out) for u, out in edge], "cut_open" if opening else "cut"))
        faces.append(([at(u, 0, out) for u, out in edge], "board" if passed else "foot"))
    part = put("wall", id, faces, level)
    for opening in openings:
        put(opening.kind, opening.id, _fill(opening, at), part)
    return part


def thing(level, id, faces, bevel=0.8):
    return put("thing", id, faces, level, bevel=bevel)


def spot(level, id, at, reach, marker, facing=180):
    """A thing that can be touched within `reach` of `at`. Its numbered marker looks to `facing`."""
    number = str(len(parts("spot")) + 1)
    wide, deep, high = 17, 12, 19
    lean = math.degrees(math.atan2(high, deep / 2))
    x, y = wide / 2, deep / 2
    tent = [([(-x, -y, 0), (x, -y, 0), (x, 0, high), (-x, 0, high)], "marker"),
            ([(x, -y, 0), (x, y, 0), (x, 0, high)], "marker")]
    sign = moved(glyph(number, 12, "ink"), (0, -deep / 4 - 0.25, high * 0.49), tilt=lean)
    half = tent + sign
    part = put("spot", id, moved(half + moved(half, turn=180), marker, facing - 180), level, at=at)
    part["reach"] = reach
    return part


def stand(level, id, at, facing, eye=160):
    """Somewhere to look from. The letter on the floor is upright for whoever stands on it."""
    letter = chr(ord("A") + len(parts("stand")))
    disc = [([(*p, 0.5) for p in ring((0, 0), 23, 32)], "ink"), ([(*p, 0.8) for p in ring((0, 0), 20.5, 32)], "disc")]
    arrow = [([(-7, 25, 0.5), (7, 25, 0.5), (0, 34, 0.5)], "ink")]
    faces = disc + arrow + moved(glyph(letter, 22, "ink"), (0, 0, 1.1))
    return put("stand", id, moved(faces, (*at, 0), facing), level, at=(*at, eye), turn=facing)


def tape(level, id, at):
    """A point where the measuring tape holds: a small cross that reads from every side."""
    long, thin = 5.5, 0.8
    bars = [[long if axis == k else thin for axis in range(3)] for k in range(3)]
    faces = [f for bar in bars for f in box([-c for c in bar], [2 * c for c in bar], "tape", base=True)]
    return put("tape", id, moved(faces, at), level, at=at)


def north(level, at, degrees=0):
    """The arrow on the board. `degrees` clockwise from the top of the drawing."""
    half = [(0, 14, 0.4), (0, -5, 0.4)]
    arrow = [([half[0], (-7, -11, 0.4), half[1]], "ink"), ([half[1], (7, -11, 0.4), half[0]], "cut_open")]
    return put("north", "", moved(arrow, at, degrees), level, at=at, turn=degrees)


def _fill(opening, at):
    """What stands in an opening. It looks into the room only, so that it leaves together with its wall."""
    a, b, low, top = opening.start, opening.start + opening.width, opening.sill, opening.top
    deep = WALL if opening.kind == "gap" else RECESS
    quad = lambda u, w, v, x, out, tint: ([at(w, v, out), at(u, v, out), at(u, x, out), at(w, x, out)], tint)
    corners = [(a, low), (b, low), (b, top), (a, top)]
    faces = [([at(*p), at(*q), at(*q, deep), at(*p, deep)], "wall") for p, q in zip(corners, corners[1:] + corners[:1])]
    if opening.kind == "door":
        faces = faces[1:]
        faces += [quad(a, b, low, top, deep, "door")]
        for v, x in ((14, 92), (104, top - 14)):
            faces += [quad(a + 13, b - 13, v, x, deep - 0.6, "steel")]
        faces += [quad(b - 9, b - 5, 96, 112, deep - 1.2, "ink")]
    if opening.kind == "window":
        middle, bar = (a + b) / 2, 2.5
        faces += [quad(a, b, low, top, deep, "sky"), quad(middle - bar, middle + bar, low, top, deep - 0.8, "frame")]
        faces += [quad(a, b, v - bar, v + bar, deep - 0.6, "frame") for v in (low + bar, (low + top) / 2, top - bar)]
        faces += [quad(u - bar, u + bar, low, top, deep - 0.6, "frame") for u in (a + bar, b - bar)]
    return faces


def template():
    """A small room to start from: one of everything, named as the rules ask."""
    start()
    size = 400, 300
    room = level("ground", (0, 0), size)
    ceiling(room, (0, 0), size)
    wall(room, "south", (0, 0), (400, 0), door("entry", 60, 90))
    wall(room, "east", (400, 0), (400, 300))
    wall(room, "north", (400, 300), (0, 300), window("yard", 140, 120, 95, 205))
    wall(room, "west", (0, 300), (0, 0))
    thing(room, "box", box((280, 200, 0), (60, 60, 50), "wood"))
    spot(room, "box", (310, 230, 25), 50, (262, 214, 0))
    stand(room, "a", (105, 40), 30)
    tape(room, "box-a", (280, 200, 50))
    tape(room, "box-b", (340, 200, 50))
    north(room, (-23, -20, 0))


if __name__ == "__main__":
    if len(sys.argv) != 2 or not sys.argv[1].endswith(".blend"):
        sys.exit(__doc__.splitlines()[-1])
    template()
    bpy.ops.wm.save_as_mainfile(filepath=sys.argv[1])
