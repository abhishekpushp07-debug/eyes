#!/usr/bin/env python3
"""From every stand one still and one round strip, and for every name the part of the picture where it is really seen.

usage: pictures.py room.blend work-folder place.json
Reads baked.blend and atlas.png from the work folder, writes <place>-<stand>.webp and <place>-<stand>-round.webp there,
and puts the pictures with their regions into the JSON.
"""
import json
import math
import sys
from itertools import combinations
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix, Vector
from PIL import Image

import house
import rules
from check_place import SHARED, shared
from sight import sight

STILL, STILL_HIGH = (1080, 1440), 75  # pixels, and degrees from its lower to its upper edge
ROUND = 2880, 800  # a cylinder: a column is a direction, and upright lines stay straight
ROUND_HIGH = math.tau * ROUND[1] / ROUND[0]  # from its lower to its upper edge, as a tangent
SHOWN = {"still": STILL[0], "round": ROUND[1] * 3 // 4}  # so many pixels lie side by side on the phone
FINGER = 0.13  # of the width that is shown
SEEN = 90  # a name covers at least so many pixels of a still, or as much of the phone in a round, or it is not seen
STEP = 3  # the index pass looks at every third pixel
BACKDROP = "#DDE1E4"
LIMITS = dict(still=150_000, round=250_000)


def ways(kind, facing):
    """A function from a place in the picture, 0 to 1 from its upper left corner, to the direction looked at."""
    turned = Matrix.Rotation(-math.radians(facing), 3, "Z")
    if kind == "still":
        up = math.tan(math.radians(STILL_HIGH / 2))
        side = up * STILL[0] / STILL[1]
        return lambda x, y: (turned @ Vector(((2 * x - 1) * side, 1, 2 * (house.HORIZON - y) * up))).normalized()
    return lambda x, y: (turned @ Vector((math.sin((x - 0.5) * math.tau), math.cos((x - 0.5) * math.tau),
                                          (house.HORIZON - y) * ROUND_HIGH))).normalized()


def place_of(kind, facing, way):
    """The other way round: where in the picture this direction lies, or None when it is not in it."""
    side, ahead, up = Matrix.Rotation(math.radians(facing), 3, "Z") @ way
    if kind == "round":
        away = max(math.hypot(side, ahead), 1e-9)  # what is right under his feet is in no strip
        x, y = math.atan2(side, ahead) / math.tau + 0.5, house.HORIZON - up / away / ROUND_HIGH
    elif ahead <= 0:
        return None
    else:
        high = 2 * math.tan(math.radians(STILL_HIGH / 2))
        x, y = 0.5 + side / ahead / high * STILL[1] / STILL[0], house.HORIZON - up / ahead / high
    return (x, y) if 0 <= x < 1 and 0 <= y < 1 else None


def visible(look, eye, way, size):
    """Which pixels show which name."""
    found = {}
    for row in range(STEP // 2, size[1], STEP):
        for column in range(STEP // 2, size[0], STEP):
            part = look(eye, way((column + 0.5) / size[0], (row + 0.5) / size[1]))[0]
            if part:
                found.setdefault(part, []).append((column, row))
    return {name: np.array(at) for name, at in found.items()}


def region(at, size, finger):
    """The box around the pixels, large enough for a finger, as x, y, width and height from 0 to 1."""
    if size == ROUND and np.ptp(at[:, 0]) > size[0] / 2:  # it lies across the seam: the larger part counts
        left = at[:, 0] < size[0] / 2
        at = at[left] if left.sum() * 2 >= len(at) else at[~left]
    box = []
    for k in (0, 1):
        low, high = at[:, k].min() - STEP, at[:, k].max() + STEP
        grown = min(max(high - low, finger), size[k])
        low = min(max((low + high - grown) / 2, 0), size[k] - grown)
        start = round(float(low / size[k]), 4)
        wide = round(float(grown / size[k]), 4)
        while start + wide > 1:  # the reader adds the two as they are, so the last digit must not carry it over
            wide = round(wide - 0.0001, 4)
        box.append((start, wide))
    return [box[0][0], box[1][0], box[0][1], box[1][1]]


def points(look, eye, kind, facing, spots):
    """The pixel of each spot's own point, if it is in the picture and nothing of another name stands before it."""
    found = {}
    for id, spot in spots.items():
        at = place_of(kind, facing, spot - eye)
        part, met = look(eye, (spot - eye).normalized())
        if at and (part in (f"thing.{id}", f"spot.{id}") or (met - eye).length > (spot - eye).length):
            size = STILL if kind == "still" else ROUND
            found[id] = [[int(a * n) for a, n in zip(at, size)]]
    return found


def regions(names, size, shown, points):
    """What can be touched in one picture, the smallest first, so that a small thing before a large one is met.

    A spot is seen where its marker is, and is touched there and on the thing of its name. A thing that would cover
    another spot, such as a ladder right before the eye, is touched from its marker to its own point.
    """
    least, boxes, plates = SEEN * (shown / STILL[0]) ** 2, {}, {}
    for name, at in names.items():
        kind, _, id = name.partition(".")
        whole = np.concatenate([at, names[f"thing.{id}"]]) if kind == "spot" and f"thing.{id}" in names else at
        if kind in rules.ANSWERS and len(whole) * STEP ** 2 >= least:
            boxes[id] = region(whole, size, shown * FINGER)
            if kind == "spot":
                plates[id] = region(np.concatenate([at, points[id]]) if id in points else at, size, shown * FINGER)
    room = lambda id: (boxes[id][2] * boxes[id][3], id)
    for a, b in combinations(sorted(plates), 2):
        if shared(boxes[a], boxes[b]) > SHARED:
            large = max(a, b, key=room)
            boxes[large] = plates[large]
    return [dict(id=id, shape="rect", coords=boxes[id], altLabel=None) for id in sorted(boxes, key=room)]


def stage(folder):
    """The baked model as it will be seen on the phone: its own light, one side of every face, no other change."""
    bpy.ops.wm.open_mainfile(filepath=str(folder / "baked.blend"))
    scene, nodes = bpy.context.scene, bpy.data.materials["place"].node_tree.nodes
    link, out, image = bpy.data.materials["place"].node_tree.links.new, nodes["Material Output"], nodes["Image Texture"]
    glow, clear = nodes.new("ShaderNodeEmission"), nodes.new("ShaderNodeBsdfTransparent")
    side, both = nodes.new("ShaderNodeNewGeometry"), nodes.new("ShaderNodeMixShader")
    for source, target in ((image.outputs["Color"], glow.inputs["Color"]), (side.outputs["Backfacing"], both.inputs[0]),
                           (glow.outputs[0], both.inputs[1]), (clear.outputs[0], both.inputs[2]),
                           (both.outputs[0], out.inputs["Surface"])):
        link(source, target)
    scene.world = bpy.data.worlds.new("backdrop")
    linear = [((c / 255 + 0.055) / 1.055) ** 2.4 for c in bytes.fromhex(BACKDROP[1:])]
    scene.world.node_tree.nodes["Background"].inputs["Color"].default_value = *linear, 1
    scene.render.engine, scene.view_settings.view_transform = "CYCLES", "Standard"
    scene.cycles.samples, scene.cycles.max_bounces, scene.cycles.transparent_max_bounces = 12, 0, 64
    scene.cycles.use_adaptive_sampling = scene.cycles.use_denoising = False
    scene.camera = bpy.data.objects.new("eye", bpy.data.cameras.new("eye"))
    scene.collection.objects.link(scene.camera)
    scene.camera.data.clip_start, scene.camera.data.sensor_fit = 0.02, "VERTICAL"
    return scene


def shoot(scene, kind, eye, facing):
    """Photographs from a stand."""
    lens = scene.camera.data
    scene.camera.location = eye
    scene.camera.rotation_euler = math.pi / 2, 0, -math.radians(facing)
    lens.shift_y = house.HORIZON - 0.5 if kind == "still" else 0  # the frame moves and the camera stays level
    if kind == "still":
        lens.type, lens.angle = "PERSP", math.radians(STILL_HIGH)
    else:
        lens.type, lens.panorama_type = "PANO", "CENTRAL_CYLINDRICAL"
        lens.central_cylindrical_range_u_min, lens.central_cylindrical_range_u_max = -math.pi, math.pi
        lens.central_cylindrical_range_v_min = (house.HORIZON - 1) * ROUND_HIGH
        lens.central_cylindrical_range_v_max = house.HORIZON * ROUND_HIGH
    return render(scene, STILL if kind == "still" else ROUND)


def render(scene, size):
    scene.render.resolution_x, scene.render.resolution_y = size
    scene.render.filepath = str(Path(bpy.app.tempdir) / "picture.png")
    bpy.ops.render.render(write_still=True)
    return Image.open(scene.render.filepath).convert("RGB")


def save(picture, path, limit):
    """The best quality that stays under the limit."""
    for quality in range(90, 40, -4):
        picture.save(path, quality=quality, method=6)
        if path.stat().st_size <= limit:
            return
    sys.exit(f"{path.name} does not fit into {limit} bytes")


def main(room, folder, target):
    place = json.loads(target.read_text())
    bases = {floor["id"]: floor["frame"]["base"] for floor in place["floors"]}
    bpy.ops.wm.open_mainfile(filepath=str(room))
    look, seen, marks = sight(), {}, {}
    spots = {rules.id_of(spot): spot.matrix_world.translation.copy() for spot in rules.parts("spot")}
    for stand in place["stands"]:
        at = stand["eye"]["at"]
        eye = Vector((at["x"], at["y"], bases[stand["eye"]["floor"]] + stand["eye"]["up"])) / 100
        seen[stand["id"]] = eye, {kind: visible(look, eye, ways(kind, stand["facing"]), size)
                                  for kind, size in (("still", STILL), ("round", ROUND))}
        marks[stand["id"]] = {kind: points(look, eye, kind, stand["facing"], spots) for kind in SHOWN}
    scene = stage(folder)
    for stand in place["stands"]:
        eye, names = seen[stand["id"]]
        stand["pictures"] = {}
        for kind, size in (("still", STILL), ("round", ROUND)):
            asset = f"{place['id']}-{stand['id']}" + ("-round" if kind == "round" else "")
            save(shoot(scene, kind, eye, stand["facing"]), folder / f"{asset}.webp", LIMITS[kind])
            found = regions(names[kind], size, SHOWN[kind], marks[stand["id"]][kind])
            stand["pictures"][kind] = dict(asset=asset, regions=found)
    target.write_text(json.dumps(place, indent=1) + "\n")


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__.split("usage: ")[1].splitlines()[0])
    main(*(Path(name).resolve() for name in sys.argv[1:]))
