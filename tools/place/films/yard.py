"""A yard at night with a gate, and a cart that comes in with a lamp and goes out with a crate. `cart.py` films it.

Everything has a name and a place for each frame, and `show` sets one frame without looking at the one before.
"""
import math
import sys
from pathlib import Path

import bpy
from mathutils import Matrix, Vector

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT), str(ROOT / "rooms")]  # house.py and the store room
import house  # noqa: E402
import storeroom  # noqa: E402
from shapes import box, moved, prism, ring  # noqa: E402

FPS = 25
IN, EMPTY, OUT, END = 0, 114, 162, 300  # the first frame of each part, and the end
CLOCK = {IN: "21:04", EMPTY: "21:19", OUT: "21:32"}
DEEP, HIGH = 800, 290  # of the yard, and of its wall
GATE = 380, 260  # its left post and its width, in the north wall
TRAY, WHEEL = 50, 32  # so high lies the load, and so large are the wheels
STRIDE = 128  # two steps: a foot stands still while the coat passes over it
WAY_IN = (500, 985), (505, 640), (470, 470), (225, 240)
WAY_OUT = (262, 300), (430, 470), (508, 620), (500, 960)


def loft(rings, tint):
    """A skin over ovals of (height, half width, half depth), closed at both ends."""
    oval = lambda wide, deep: [(x * wide, y * deep) for x, y in ring((0, 0), 1, 14)]
    faces = [f for (z, *a), (top, *b) in zip(rings, rings[1:]) for f in prism(oval(*a), z, top, tint, oval(*b), False)]
    first, last = rings[0], rings[-1]
    return faces + [([(*p, last[0]) for p in oval(*last[1:])], tint),
                    ([(*p, first[0]) for p in reversed(oval(*first[1:]))], tint)]


def wheel():
    """A disc with three laths on each side, so that one sees it turn. Its axle is the x axis."""
    half = prism(ring((0, 0), WHEEL, 28), 0, 3, "ink") + prism(ring((0, 0), WHEEL - 5, 28), 3, 3.4, "dark_wood")
    for turn in (0, 60, 120):
        half += moved(box((5 - WHEEL, -2.5, 3.4), (2 * WHEEL - 10, 5, 1), "crate_lath"), turn=turn)
    return moved(half + moved(half, tilt=180), turn=90, tilt=90)


def cart():
    faces = box((-42, -62, TRAY - 6), (84, 124, 6), "wood", base=True)
    for x in (-42, 38):
        faces += box((x, -62, TRAY), (4, 124, 7), "crate_lath")
        shaft = box((-2, 0, -2), (4, 66, 4), "crate_lath", base=True)
        faces += moved(shaft, (0.85 * x + 1.7, -58, TRAY - 3), 180, 42)
    faces += box((-38, 58, TRAY), (76, 4, 7), "crate_lath") + box((-46, 2, WHEEL - 2), (92, 4, 4), "steel", base=True)
    faces += box((-36, -112, 93), (72, 4, 4), "steel", base=True)
    return faces + box((-3, 46, 12), (6, 6, TRAY - 18), "steel", base=True)


def coat():
    """Somebody in a long coat with a hood. The face stays in the dark."""
    body = loft([(44, 27, 20), (78, 22, 16), (104, 20, 14), (134, 23, 14), (146, 17, 11), (150, 9, 8)], "slate")
    hood = loft([(146, 11, 10), (158, 12.5, 12.5), (170, 11.5, 12), (178, 7, 8), (181, 2, 3)], "slate")
    return body + hood + moved(loft([(-9, 5, 6), (0, 8, 9), (9, 5, 6)], "ink"), (0, 5.5, 161))


# --- the yard ------------------------------------------------------------------------------------------------------

def solid():
    """Nobody looks at the back of anything here, so the clay need not vanish from behind. It is three times faster."""
    for material in bpy.data.materials:
        nodes = material.node_tree.nodes
        both, out = (next(n for n in nodes if n.type == kind) for kind in ("ADD_SHADER", "OUTPUT_MATERIAL"))
        material.node_tree.links.new(both.outputs[0], out.inputs["Surface"])


def yard():
    """Everything in it by name. What moves is made around the origin and gets its place with every frame."""
    house.start()
    solid()
    place = house.level("yard", (0, 0), (1000, DEEP), height=HIGH)
    left, wide = GATE
    house.wall(place, "north", (1000, DEEP), (0, DEEP), house.gap("gate", 1000 - left - wide, wide, HIGH - 25))
    house.wall(place, "west", (0, DEEP), (0, 0))
    house.wall(place, "east", (1000, 0), (1000, DEEP))
    leaf = [f for k in range(5) for f in box((k * 25, -3, 8), (24, 6, 236), "dark_wood", base=True)]
    leaf += [f for z in (40, 190) for f in box((0, -5, z), (124, 10, 12), "steel", base=True)]
    sheet = [(-11, -8, 0), (11, -8, 0), (11, 8, 0), (-11, 8, 0)]
    planks = [f for k in range(5) for f in box((k * 23, 0, 0), (19, 5, 200 + 13 * (k % 3)), "wood")]
    arm = [(-1.5, -30), (1.5, -30), (1.5, 0), (-1.5, 0)]
    made = dict(
        street=box((-900, DEEP + 12, -9), (2800, 900, 8), "slate"),
        sill=box((left, DEEP - 5, 0), (wide, 24, 1.5), "steel"),
        houses=box((-900, DEEP + 620, 0), (2800, 40, 700), "slate"),
        barrel=prism(ring((905, 700), 30), 0, 88, "sage") + prism(ring((905, 700), 31), 58, 62, "slate", lid=False),
        planks=moved(planks, (170, 768, 0), 0, -7),
        arm=[f for f in moved(prism(arm, 0, 3, "ink"), (670, DEEP, 262))],
        west=leaf, east=moved(leaf, turn=180), cart=cart(), wheel=wheel(), coat=coat(),
        paper=[(sheet, "paper"), (sheet[::-1], "paper")],
        shine=prism(ring((0, 0), 1), -24, 0, "ink", lid=False) + prism(ring((0, 0), 19), -38, -24, "sage",
                                                                      ring((0, 0), 5)) +
        [([(*p, -36) for p in reversed(ring((0, 0), 15))], "bulb")],
        lamp=moved(storeroom.lamp(), (-492, -205, -74)),
        crate=moved(storeroom.crate(), (-storeroom.CRATE_AT[0] - 40, -storeroom.CRATE_AT[1] - 50, 0)),
        leg=prism(ring((0, 0), 6, 8), 0, 100, "ink", ring((0, 0), 8, 8)), boot=box((-5, -8, 0), (10, 26, 9), "ink"),
        sleeve=prism(ring((0, 0), 4.5, 8), 0, 100, "slate", ring((0, 0), 6.5, 8)))
    parts = {id: house.thing(place, id, faces) for id, faces in made.items()}
    for id in ("wheel", "leg", "boot", "sleeve"):
        parts[f"{id}-2"] = parts[id].copy()
        bpy.context.scene.collection.objects.link(parts[f"{id}-2"])
    return parts


def lights(parts):
    """A blue night, a street lamp behind the gate, our light over it, and the lamp on the cart."""
    def light(id, kind, watts, colour, size, at=None, aim=None):
        data = bpy.data.lights.new(id, kind)
        data.energy, data.color = watts, colour
        if kind == "SUN":
            data.angle = size
        else:
            data.shadow_soft_size = size
        part = bpy.data.objects.new(id, data)
        bpy.context.scene.collection.objects.link(part)
        if at:
            part.location = Vector(at) / 100
        if aim:
            part.rotation_euler = (Vector(aim) - Vector(at)).to_track_quat("-Z", "Y").to_euler()
        return part

    light("moon", "SUN", 0.22, (0.55, 0.7, 1), 0.05, (900, -300, 900), (450, 500, 0))
    light("street", "POINT", 260, (0.62, 0.78, 1), 0.25, (640, 1230, 420))
    parts["over"] = light("over", "POINT", 26, (0.93, 0.95, 1), 0.06)
    parts["glow"] = light("glow", "POINT", 34, (1, 0.62, 0.28), 0.05)
    world = bpy.data.worlds.new("night")
    world.node_tree.nodes["Background"].inputs["Color"].default_value = 0.03, 0.05, 0.1, 1
    world.node_tree.nodes["Background"].inputs["Strength"].default_value = 0.6
    bpy.context.scene.world = world


# --- what moves ----------------------------------------------------------------------------------------------------

def bend(way, share):
    """Place and heading, in degrees clockwise from the top of the drawing, after this share of the way's length."""
    def at(t):
        a, b, c, d = (Vector(p) for p in way)
        return a * (1 - t) ** 3 + b * 3 * t * (1 - t) ** 2 + c * 3 * t * t * (1 - t) + d * t ** 3

    steps = [at(k / 200) for k in range(201)]
    gone = [0]
    for a, b in zip(steps, steps[1:]):
        gone.append(gone[-1] + (b - a).length)
    goal = share * gone[-1]
    k = min(next(i for i, g in enumerate(gone) if g >= goal), 199)
    ahead = steps[k + 1] - steps[k]
    part = (goal - gone[k]) / (gone[k + 1] - gone[k])
    return steps[k] + ahead * part, math.degrees(math.atan2(ahead.x, ahead.y)), goal


def pose(at, turn=0, tilt=0, lean=0):
    """Centimetres and degrees: turn clockwise from above, tilt around its own x axis, lean around its own y axis."""
    x, y, z = (math.radians(d) for d in (tilt, lean, -turn))
    return Matrix.Translation([c / 100 for c in at]) @ Matrix.Rotation(z, 4, "Z") @ Matrix.Rotation(
        x, 4, "X") @ Matrix.Rotation(y, 4, "Y")


def limb(a, b):
    """A part of one metre from a to b."""
    a, b = Vector(a) / 100, Vector(b) / 100
    way = b - a
    turned = way.to_track_quat("Z", "X").to_matrix().to_4x4()
    return Matrix.Translation(a) @ turned @ Matrix.Diagonal((1, 1, way.length, 1))


def walker(parts, base, gone):
    """Coat, legs and arms of whoever walks along `base`, `gone` centimetres into the walk."""
    beat = gone / STRIDE * math.tau
    bob = 2.2 * abs(math.cos(beat))
    parts["coat"].matrix_world = base @ pose((0, 0, bob - 1), tilt=-5, lean=1.6 * math.sin(beat))
    for side, id in ((-1, ""), (1, "-2")):
        turn = (gone / STRIDE + (side > 0) / 2) % 1
        stands = turn < 0.5
        swing = (turn - 0.5) * 2
        y = STRIDE / 4 * (1 - 4 * turn) if stands else STRIDE / 4 * (2 * swing * swing * (3 - 2 * swing) - 1)
        z = 0 if stands else 13 * math.sin(math.pi * swing)
        tip = 0 if stands else -26 * math.sin(math.pi * swing)
        parts["leg" + id].matrix_world = base @ limb((9 * side, y, z + 7), (8 * side, 0, 84))
        parts["boot" + id].matrix_world = base @ pose((9 * side, y, z), tilt=tip)


def show(parts, frame):
    """Sets the scene for one frame. It depends on the frame alone, never on the one before."""
    second = frame / FPS
    first = max(k for k in CLOCK if k <= frame)
    wind = math.sin(second * 1.9) + 0.4 * math.sin(second * 4.3 + 1)
    left, wide = GATE
    parts["west"].matrix_world = pose((left, DEEP + 14, 0), -(97 + 1.6 * wind))
    parts["east"].matrix_world = pose((left + wide, DEEP + 14, 0), 101 + 1.3 * wind)
    parts["shine"].matrix_world = pose((670, DEEP - 28, 262), tilt=3 * wind, lean=2.2 * math.sin(second * 2.3))
    parts["over"].matrix_world = parts["shine"].matrix_world @ pose((0, 0, -46))
    drift = (frame - EMPTY) / (OUT - EMPTY)
    parts["paper"].matrix_world = pose((700 - 330 * drift + 25 * math.sin(drift * 9), 590 - 60 * drift,
                                        4 + 15 * abs(math.sin(drift * 11))), 300 * drift, 60 * math.sin(drift * 14))
    parts["paper"].hide_render = first != EMPTY
    going = [id for id in parts if id.split("-")[0] in ("cart", "wheel", "coat", "leg", "boot", "sleeve")]
    absent = {EMPTY: [*going, "lamp", "glow", "crate"], IN: ["crate"], OUT: ["lamp", "glow"]}
    for id in absent[EMPTY]:
        parts[id].hide_render = id in absent[first]
    if first == EMPTY:
        return
    way, last = (WAY_IN, EMPTY) if first == IN else (WAY_OUT, END)
    at, heading, gone = bend(way, (frame - first) / (last - first))
    push = 1 if first == IN else -1  # in: from behind the cart. out: from before it, and the load is seen
    jolt = 0.5 * math.sin(gone * 0.21) + 0.3 * math.sin(gone * 0.47)
    whole = pose((*at, 0), heading if push > 0 else heading + 180)
    parts["cart"].matrix_world = body = whole @ pose((0, 0, jolt), lean=0.4 * jolt)
    for side, id in ((-1, ""), (1, "-2")):
        parts["wheel" + id].matrix_world = whole @ pose((49 * side, 4, WHEEL), tilt=-push * math.degrees(gone / WHEEL))
        bar = body @ Vector((0.24 * side, -1.1, 0.95))
        base = whole @ pose((0, -152, 0), 0 if push > 0 else 180)
        shoulder = base @ Vector((0.21 * side * push, 0.02, 1.34))
        parts["sleeve" + id].matrix_world = limb(bar * 100, shoulder * 100)
    walker(parts, base, gone)
    parts["lamp"].matrix_world = body @ pose((14, 30, TRAY), tilt=0.8 * jolt)
    parts["glow"].matrix_world = parts["lamp"].matrix_world @ pose((0, 0, 40))
    parts["crate"].matrix_world = body @ pose((0, 0, TRAY), 4)
