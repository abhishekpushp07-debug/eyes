"""The tints of a place and the clay they are made of. A quiet tint tells things apart; only markers shout."""
import bpy

# Colour, how much of it shines by itself, and the pattern on it.
TINTS = dict(
    wall=("#CFC9BF", 0, "clay"), ceiling=("#DFDBD3", 0.12, "ceiling"), concrete=("#A9A59D", 0, "dust"),
    clean=("#77736C", 0, "clay"), plank=("#BBA993", 0, "plank"), board=("#C9C5BC", 0, "clay"),
    cut=("#39434D", 0, "plain"), cut_open=("#8D989F", 0, "plain"), foot=("#7F8488", 0, "plain"),
    wood=("#B08D66", 0, "clay"), dark_wood=("#85664A", 0, "clay"), crate=("#B98462", 0, "clay"),
    crate_lath=("#CB9672", 0, "clay"), steel=("#8397A1", 0, "clay"), sage=("#8E9F86", 0, "clay"),
    sand=("#CDB88E", 0, "clay"), slate=("#66727C", 0, "clay"), rose=("#A56C66", 0, "clay"),
    paper=("#E9E3D3", 0, "clay"), door=("#7E9292", 0, "clay"), frame=("#E4E0D8", 0, "plain"),
    sky=("#DCEBF5", 9, "plain"), bulb=("#FFD9A0", 14, "plain"), shade=("#E7C98F", 0.5, "clay"),
    marker=("#F5BE1B", 0.45, "plain"), ink=("#23272B", 0, "plain"), disc=("#F3F1EC", 0.35, "plain"),
    tape=("#2468E8", 0.6, "plain"),
)


def material(name, colour, shine, pattern):
    """Clay: one tint, a faint grain, and nothing at all when seen from behind."""
    material = bpy.data.materials.new(name)
    material.use_backface_culling = True
    material.use_fake_user = True
    material.node_tree.nodes.clear()
    make, link = material.node_tree.nodes.new, material.node_tree.links.new
    linear = [((c / 255 + 0.055) / 1.055) ** 2.4 for c in bytes.fromhex(colour[1:])]
    tint, grain = make("ShaderNodeRGB"), make("ShaderNodeMixRGB")
    tint.outputs[0].default_value = (*linear, 1)
    grain.blend_type, grain.inputs["Fac"].default_value = "MULTIPLY", 1
    link(tint.outputs[0], grain.inputs["Color1"])
    link(_grain(make, link, pattern), grain.inputs["Color2"])
    clay, glow, both = make("ShaderNodeBsdfDiffuse"), make("ShaderNodeEmission"), make("ShaderNodeAddShader")
    glow.inputs["Strength"].default_value = shine
    link(grain.outputs[0], clay.inputs["Color"])
    link(tint.outputs[0], glow.inputs["Color"])
    link(clay.outputs[0], both.inputs[0])
    link(glow.outputs[0], both.inputs[1])
    side, clear = make("ShaderNodeNewGeometry"), make("ShaderNodeBsdfTransparent")
    seen, out = make("ShaderNodeMixShader"), make("ShaderNodeOutputMaterial")
    link(side.outputs["Backfacing"] if name != "ceiling" else _lid(make, link, side), seen.inputs[0])
    link(both.outputs[0], seen.inputs[1])
    link(clear.outputs[0], seen.inputs[2])
    link(seen.outputs[0], out.inputs["Surface"])


def _lid(make, link, side):
    """A ceiling is air for the light too, as if the lid were off. It is lit by the room below it."""
    ray, any_of = make("ShaderNodeLightPath").outputs, side.outputs["Backfacing"]
    for kind in ("Is Diffuse Ray", "Is Shadow Ray"):
        more = make("ShaderNodeMath")
        more.operation = "MAXIMUM"
        link(any_of, more.inputs[0])
        link(ray[kind], more.inputs[1])
        any_of = more.outputs[0]
    return any_of


def _grain(make, link, pattern):
    """A grey from the place in the room, so that the pattern never repeats and never needs a picture."""
    where = make("ShaderNodeNewGeometry").outputs["Position"]
    if pattern in ("plank", "ceiling"):
        boards = make("ShaderNodeTexBrick")
        greys = (1.07, 0.93, 0.55) if pattern == "plank" else (1.03, 0.98, 0.8)
        values = dict(zip(("Color1", "Color2", "Mortar"), ((g, g, g, 1) for g in greys)))
        values |= {"Scale": 1, "Brick Width": 1.9, "Row Height": 0.18, "Mortar Size": 0.003}
        for name, value in values.items():
            boards.inputs[name].default_value = value
        link(where, boards.inputs["Vector"])
        return boards.outputs["Color"]
    scale, dark, light = dict(plain=(1, 1, 1), clay=(3, 0.95, 1.04), dust=(2.2, 0.86, 1.1))[pattern]
    noise, ramp = make("ShaderNodeTexNoise"), make("ShaderNodeMapRange")
    noise.inputs["Scale"].default_value, noise.inputs["Detail"].default_value = scale, 6
    for name, value in (("From Min", 0.3), ("From Max", 0.7), ("To Min", dark), ("To Max", light)):
        ramp.inputs[name].default_value = value
    link(where, noise.inputs["Vector"])
    link(noise.outputs[0], ramp.inputs["Value"])
    return ramp.outputs[0]
