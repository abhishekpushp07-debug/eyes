#!/usr/bin/env python3
"""Bakes the tints and the soft shadow of a room into one atlas and leaves one mesh for each level.

usage: bake.py room.blend out-folder [side=2048]
Writes atlas.png, baked.blend and raw.glb. Light changes slowly, so it is baked at half the side and then cleaned; the
tints are baked at the full side, so that a figure on a marker stays sharp.
"""
import math
import sys
from pathlib import Path

import bpy
import numpy as np
from PIL import Image

import atlas
import rules

LIGHT_SAMPLES, TINT_SAMPLES = 48, 6
LAP = 0.004  # metres
SKY = (0.93, 0.96, 1.0), 1.0
SUN = (1.0, 0.95, 0.88), 1.15, 34  # colour, strength, and a disc this many degrees wide, so that its shadows are soft
SUN_HEIGHT, SUN_FROM = 52, 325  # degrees above the horizon, and clockwise from the top of the drawing
SHADE = 0.22  # no corner is darker: what stands against a wall is seen from behind once that wall is gone
EXPOSURE, KNEE, DEPTH = 1.15, 0.6, 0.3  # above the knee light bends softly towards white; depth parts light from dark

GREY = 0.74  # paint is grey when its weakest colour has at least so much of its strongest
PLASTER = np.array((3, 2, 0)) * 255 / 31  # the hue of all grey paint, in steps that 5 bits can hold
NEAR, FAR = 10, 48  # light that is this far off that hue is drawn to it, and is left alone, as the glow of a lamp


def light():
    """An open sky over the whole model. Ceilings let it through, as if the lid were off, and are lit by the room."""
    scene = bpy.context.scene
    scene.world = bpy.data.worlds.new("sky")
    sky = scene.world.node_tree.nodes["Background"].inputs
    sky["Color"].default_value, sky["Strength"].default_value = (*SKY[0], 1), SKY[1]
    lamp = bpy.data.lights.new("sun", "SUN")
    lamp.color, lamp.energy, lamp.angle = SUN[0], SUN[1], math.radians(SUN[2])
    sun = bpy.data.objects.new("sun", lamp)
    sun.rotation_euler = math.radians(90 - SUN_HEIGHT), 0, math.radians(180 - SUN_FROM)
    scene.collection.objects.link(sun)
    scene.render.engine = "CYCLES"
    scene.cycles.max_bounces = scene.cycles.diffuse_bounces = 4
    scene.cycles.transparent_max_bounces = 32
    scene.cycles.use_adaptive_sampling = False


def join(name, sources, level):
    """One mesh out of many, standing where its level stands."""
    whole = bpy.data.objects.new(name, bpy.data.meshes.new(name))
    whole.data.materials.append(sources[0].data.materials[0])  # without one it would add a slot that holds nothing
    whole.matrix_world = level.matrix_world
    bpy.context.scene.collection.objects.link(whole)
    with bpy.context.temp_override(active_object=whole, selected_editable_objects=[whole, *sources]):
        bpy.ops.object.join()
    return whole


def lap(part):
    """Remembers how far the edges of a sheet reach past its neighbour, so that no background shines through a corner.
    The edges move after the bake, or they would be lit by the sky outside."""
    kind, moves = part.name.split(".")[0], part.data.attributes.new("lap", "FLOAT_VECTOR", "POINT").data
    if kind not in ("wall", "ceiling"):
        return
    faces = rules.sheet_of(part)[0] if kind == "wall" else part.data.polygons
    places = {i: part.matrix_world @ part.data.vertices[i].co for face in faces for i in face.vertices}
    low, high = ([end(p[k] for p in places.values()) for k in range(3)] for end in (min, max))
    for i, p in places.items():
        moves[i].vector = [LAP * ((p[k] > high[k] - LAP) - (p[k] < low[k] + LAP)) for k in range(3)]


def together(rooms):
    """All levels as one mesh to bake: each mesh of its own would cost a whole atlas of work."""
    copies = []
    for room in rooms:
        copies.append(room.copy())
        copies[-1].data = room.data.copy()
        bpy.context.scene.collection.objects.link(copies[-1])
        room.hide_render = True
    whole = join("whole", copies, copies[0])
    whole.data.uv_layers.active_index = 0
    bpy.ops.object.select_all(action="DESELECT")
    whole.select_set(True)
    bpy.context.view_layer.objects.active = whole
    return whole


def baked(kind, whole, side, samples, passes):
    """One pass over the whole atlas, linear, top row first."""
    image = bpy.data.images.new(kind, side, side, alpha=True, float_buffer=True, is_data=True)
    image.generated_color = 0, 0, 0, 0
    for material in {slot.material for slot in whole.material_slots}:
        nodes = material.node_tree.nodes
        nodes.active = nodes.get("target") or nodes.new("ShaderNodeTexImage")
        nodes.active.name, nodes.active.image = "target", image
    bpy.context.scene.cycles.samples = samples
    bpy.ops.object.bake(type=kind, pass_filter=passes, margin=round(side * atlas.GAP / 2) + 1, margin_type="EXTEND",
                        use_clear=False)
    return pixels(image)


def pixels(image):
    found = np.empty(image.size[0] * image.size[1] * 4, np.float32)
    image.pixels.foreach_get(found)
    return found.reshape(image.size[1], image.size[0], 4)[::-1]


def cleaned(grainy):
    """The light without the grain that few samples leave, and twice as wide.

    The denoiser belongs to the renderer, so the picture is hung on a wall and photographed once.
    """
    side, scene = len(grainy), bpy.data.scenes.new("clean")
    picture = bpy.data.images.new("light", side, side, float_buffer=True, is_data=True)
    picture.pixels.foreach_set(grainy[::-1].ravel())
    mesh = bpy.data.meshes.new("wall")
    mesh.from_pydata([(0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)], [], [(0, 1, 2, 3)])
    mesh.uv_layers.new().uv.foreach_set("vector", [0, 0, 1, 0, 1, 1, 0, 1])
    mesh.materials.append(glowing("light", picture, "Closest"))
    lens = bpy.data.cameras.new("lens")
    lens.type, lens.ortho_scale = "ORTHO", 1
    camera = scene.camera = bpy.data.objects.new("lens", lens)
    camera.location = 0.5, 0.5, 1
    for part in (bpy.data.objects.new("wall", mesh), camera):
        scene.collection.objects.link(part)
    render = scene.render
    render.engine, render.resolution_x, render.resolution_y = "CYCLES", side, side
    render.image_settings.file_format, render.image_settings.color_depth = "OPEN_EXR", "32"
    render.filepath = str(Path(bpy.app.tempdir) / "light.exr")
    scene.cycles.samples, scene.cycles.pixel_filter_type = 1, "BOX"
    scene.cycles.use_denoising, scene.cycles.denoising_input_passes = True, "RGB"
    path = render.filepath
    bpy.ops.render.render(write_still=True, scene=scene.name)
    bpy.data.scenes.remove(scene)
    clean = pixels(bpy.data.images.load(path))
    wide = [Image.fromarray(clean[..., k].copy()).resize((side * 2, side * 2), Image.BICUBIC) for k in range(3)]
    return np.stack(wide, axis=-1)


def developed(linear):
    """Linear light to the bytes of an sRGB picture, with a soft shoulder instead of burnt windows."""
    lit = np.maximum(linear * EXPOSURE, 0)
    room = 1 - KNEE
    lit = np.where(lit > KNEE, KNEE + room * (1 - np.exp((KNEE - lit) / room)), lit)
    seen = np.where(lit > 0.0031308, 1.055 * lit ** (1 / 2.4) - 0.055, 12.92 * lit)
    return np.round(255 * (seen + DEPTH * (seen * seen * (3 - 2 * seen) - seen))).astype(np.uint8)


def quieted(picture, tint):
    """Gives grey paint one hue. Phones keep 5 bits for each colour of a small block of the atlas, so a grey between two
    steps would jump from block to block, and a calm ceiling would have green and pink patches."""
    brightness = picture.mean(axis=-1, keepdims=True)
    plaster = brightness + PLASTER - PLASTER.mean()
    off = picture - plaster
    kept = np.clip((np.linalg.norm(off, axis=-1, keepdims=True) - NEAR) / (FAR - NEAR), 0, 1)
    kept = kept * kept * (3 - 2 * kept)
    grey = tint.min(axis=-1, keepdims=True) > GREY * tint.max(axis=-1, keepdims=True)
    return np.where(grey, np.round(np.clip(plaster + off * kept, 0, 255)), picture).astype(np.uint8)


def filled(picture, covered):
    """Between the pieces lies their mean tint, so that small copies of the atlas do not darken at the seams."""
    picture[~covered] = picture[covered].mean(axis=0)
    return picture


def levels():
    """One mesh for each level, with the named points in it."""
    found = []
    for level in rules.parts("level"):
        inside = [p for p in bpy.context.scene.objects if p.type == "MESH" and rules.level_of(p) == level]
        points = {p.name: p.matrix_world.copy() for p in rules.parts(*rules.ANSWERS) if rules.level_of(p) == level}
        for part in inside:
            atlas.weigh(part)
            lap(part)
        found.append((level, join("room", inside, level), points))
    return found


def ship(level, room, points):
    """The mesh takes the name of its level, and empty nodes keep the named points. They stand beside it and not under
    it: packing moves a mesh out of a node with children, and then hiding the level by its name would hide nothing."""
    name, room.hide_render = level.name, False
    bpy.data.objects.remove(level)
    room.name = name
    room.data.materials.clear()
    room.data.materials.append(bpy.data.materials["place"])
    room.data.polygons.foreach_set("material_index", [0] * len(room.data.polygons))
    for vertex, move in zip(room.data.vertices, room.data.attributes["lap"].data):
        vertex.co += move.vector
    for name in ("lap", "density"):
        room.data.attributes.remove(room.data.attributes[name])
    for point, place in points.items():
        node = bpy.data.objects.new(point, None)
        node.matrix_world = place
        bpy.context.scene.collection.objects.link(node)


def glowing(name, picture, interpolation="Linear"):
    """The light is in the picture, so the picture is all there is."""
    made = bpy.data.materials.new(name)
    made.use_backface_culling = True
    nodes = made.node_tree.nodes
    nodes.clear()
    image, out = nodes.new("ShaderNodeTexImage"), nodes.new("ShaderNodeOutputMaterial")
    image.image, image.interpolation = picture, interpolation
    made.node_tree.links.new(image.outputs["Color"], out.inputs["Surface"])
    return made


def main(source, folder, side):
    bpy.ops.wm.open_mainfile(filepath=str(source))
    if broken := rules.faults():
        sys.exit("\n".join(broken))
    folder.mkdir(parents=True, exist_ok=True)
    light()
    floors = levels()
    used = atlas.unwrap([room for _, room, _ in floors])
    whole = together([room for _, room, _ in floors])
    lit = np.hypot(cleaned(baked("DIFFUSE", whole, side // 2, LIGHT_SAMPLES, {"DIRECT", "INDIRECT"})), SHADE)
    tint = baked("DIFFUSE", whole, side, TINT_SAMPLES, {"COLOR"})
    shine = baked("EMIT", whole, side, TINT_SAMPLES, {"EMIT"})
    bpy.data.objects.remove(whole)
    picture = quieted(developed(tint[..., :3] * lit + shine[..., :3]), tint[..., :3])
    picture = filled(picture, tint[..., 3] > 0)
    Image.fromarray(picture).save(folder / "atlas.png")
    glowing("place", bpy.data.images.load(str(folder / "atlas.png")))
    for floor in floors:
        ship(*floor)
    bpy.data.objects.remove(bpy.data.objects["sun"])
    bpy.ops.wm.save_as_mainfile(filepath=str(folder / "baked.blend"))
    bpy.ops.export_scene.gltf(filepath=str(folder / "raw.glb"), export_format="GLB", export_normals=False,
                              use_active_scene=True)
    print(f"atlas {side} px, {used:.0%} used")


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        sys.exit(__doc__.split("\n\n")[1].splitlines()[0])
    main(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), int((sys.argv + ["2048"])[3]))
