#!/usr/bin/env python3
"""The film and the old photo of titles/_fixtures/p69: a yard at night, a gate, and a cart that comes in and goes out.

One honest thing waits in the film: the cart brings a lamp and leaves without it. The lamp stands in the store room.
usage: cart.py film work-folder [frame ...]     every frame or only these, and cart.json with what can be touched
       cart.py photo photo.webp                 the store room as somebody photographed it, and what can be touched
Then:  ffmpeg -framerate 25 -i work-folder/%03d.png -c:v ffv1 gate.mkv, and gate.mkv through tools/video/intake.py
"""
import json
import sys
from pathlib import Path

import bpy
from bpy_extras.object_utils import world_to_camera_view
from mathutils import Matrix, Vector

import yard  # first, because it knows where the others are
import bake
import house
import pictures
import rules
import storeroom
from shapes import glyph
from sight import sight
from yard import CLOCK, DEEP, EMPTY, END, GATE, HIGH, IN, OUT

SIZE, PHOTO = (960, 540), (960, 720)
CAMERA, AIM, LENS = (745, 95, 300), (450, 640, 75), 27


def studio(size=SIZE, at=CAMERA, aim=AIM, lens=LENS):
    scene = bpy.context.scene
    camera = bpy.data.objects.new("camera", bpy.data.cameras.new("camera"))
    scene.collection.objects.link(camera)
    camera.location = Vector(at) / 100
    camera.rotation_euler = (Vector(aim) - Vector(at)).to_track_quat("-Z", "Y").to_euler()
    camera.data.lens = lens
    scene.camera = camera
    scene.render.engine = "CYCLES"
    scene.cycles.samples, scene.cycles.max_bounces = 8, 2
    scene.cycles.use_adaptive_sampling, scene.cycles.use_denoising, scene.cycles.seed = False, True, 0
    scene.view_settings.view_transform, scene.view_settings.look = "AgX", "AgX - Medium High Contrast"
    scene.view_settings.exposure = 0.9
    scene.render.resolution_x, scene.render.resolution_y = size
    scene.render.use_persistent_data = True
    return scene


def stamp(camera, words):
    """The clock of the camera, in the upper left corner."""
    ink = bpy.data.materials.new("stamp")
    ink.node_tree.nodes.clear()
    glow, out = ink.node_tree.nodes.new("ShaderNodeEmission"), ink.node_tree.nodes.new("ShaderNodeOutputMaterial")
    glow.inputs["Strength"].default_value = 1.4
    ink.node_tree.links.new(glow.outputs[0], out.inputs["Surface"])
    parts = {}
    for first, text in words.items():
        part = house.put("thing", f"clock-{first}", glyph(text, 2.2, "ink"))
        part.data.materials[0] = ink
        part.parent = camera
        part.matrix_basis = Matrix.Translation((-0.555, 0.305, -1))
        part.visible_shadow = part.visible_diffuse = False
        parts[first] = part
    return parts


def seen(scene, corners):
    """The box around these points in the picture as x, y, width and height, or None when less than half is in it."""
    points = [world_to_camera_view(scene, scene.camera, corner) for corner in corners]
    (left, right), (low, high) = (((min(c), max(c)) for c in ([p.x for p in points], [1 - p.y for p in points])))
    box = [max(left, 0), max(low, 0), min(right, 1), min(high, 1)]
    if (box[2] - box[0]) * (box[3] - box[1]) < 0.5 * (right - left) * (high - low) or box[2] <= box[0]:
        return None
    return [round(c, 3) for c in (box[0], box[1], box[2] - box[0], box[3] - box[1])]


def straight(path):
    """Leaves out every place that lies on the line between its neighbours."""
    kept = path[:1]
    for (frame, box), (after, then) in zip(path[1:], path[2:]):
        first, start = kept[-1]
        share = (frame - first) / (after - first)
        if any(abs(a + (b - a) * share - c) > 0.006 for a, b, c in zip(start, then, box)):
            kept.append((frame, box))
    return kept + path[-1:]


def touchable(scene, parts):
    """What a finger can find, with its places from frame to frame."""
    left, wide = GATE
    opening = [Vector((x, DEEP, z)) / 100 for x in (left, left + wide) for z in (0, HIGH - 25)]
    groups = {"cart-in": (IN, EMPTY, "cart wheel wheel-2"), "lamp": (IN, EMPTY, "lamp"),
              "cart-out": (OUT, END, "cart wheel wheel-2 crate"), "light": (IN, END, "shine")}
    found = {}
    for id, (first, end, names) in groups.items():
        path = []
        for frame in [*range(first, end - 1, 6), end - 1]:
            yard.show(parts, frame)
            bpy.context.view_layer.update()
            if box := seen(scene, [parts[name].matrix_world @ v.co for name in names.split()
                                   for v in parts[name].data.vertices]):
                path.append((frame, box))
        found[id] = straight(path) if id != "light" else [path[0], (path[-1][0], path[0][1])]
    found["gate"] = [(EMPTY, seen(scene, opening)), (OUT - 1, seen(scene, opening))]
    return found


def film(folder, only):
    folder.mkdir(parents=True, exist_ok=True)
    parts = yard.yard()
    yard.lights(parts)
    scene = studio()
    clocks = stamp(scene.camera, CLOCK)
    (folder / "cart.json").write_text(json.dumps(touchable(scene, parts)) + "\n")
    for frame in only or range(END):
        yard.show(parts, frame)
        for first, part in clocks.items():
            part.hide_render = first != max(k for k in CLOCK if k <= frame)
        scene.render.filepath = str(folder / f"{frame:03}.png")
        bpy.ops.render.render(write_still=True)


def photo(target):
    """From the corner by the window, held high, without the markers that a scan puts into a room."""
    storeroom.build()
    for part in rules.parts(*rules.ANSWERS):
        bpy.data.objects.remove(part)
    bake.light()
    scene = studio(PHOTO, (505, 366, 188), (175, 0, 62), 21)
    scene.cycles.samples, scene.cycles.transparent_max_bounces = 128, 64
    scene.view_settings.view_transform, scene.view_settings.look, scene.view_settings.exposure = "Standard", "None", 0.4
    bpy.context.view_layer.update()
    up, side = (scene.camera.data.sensor_width / scene.camera.data.lens / 2 * k for k in (PHOTO[1] / PHOTO[0], 1))
    turned = scene.camera.matrix_world.to_3x3()
    way = lambda x, y: (turned @ Vector(((2 * x - 1) * side, (1 - 2 * y) * up, -1))).normalized()
    names = pictures.visible(sight(), scene.camera.matrix_world.translation, way, PHOTO)
    for id in ("square", "crate", "ladder"):
        print(id, [round(c, 2) for c in pictures.region(names[f"thing.{id}"], PHOTO, 0)])
    pictures.render(scene, PHOTO).save(target, quality=80, method=6)


if __name__ == "__main__":
    if len(sys.argv) > 2 and sys.argv[1] == "film":
        film(Path(sys.argv[2]).resolve(), [int(n) for n in sys.argv[3:]])
    elif len(sys.argv) == 3 and sys.argv[1] == "photo":
        photo(Path(sys.argv[2]).resolve())
    else:
        sys.exit(__doc__.split("usage: ")[1])
