"""Shapes as lists of (corners, tint), in centimetres, counter-clockwise when seen from the side that is drawn."""
import math

import bpy
from mathutils import Matrix, Vector


def cells(us, vs, tint_at):
    """Rectangles between the cuts. Where tint_at gives nothing there is a hole."""
    us, vs = sorted(set(us)), sorted(set(vs))
    for a, b in zip(us, us[1:]):
        for c, d in zip(vs, vs[1:]):
            if tint := tint_at((a + b) / 2, (c + d) / 2):
                yield [(a, c), (b, c), (b, d), (a, d)], tint


def inside(u, v, corner, size):
    return corner[0] < u < corner[0] + size[0] and corner[1] < v < corner[1] + size[1]


def prism(outline, low, high, tint, top=None, lid=True):
    """Sides and lid over an outline. `top` is the outline at the upper end. The unseen bottom stays open."""
    top = top or outline
    faces = [([(*a, low), (*b, low), (*d, high), (*c, high)], tint)
             for a, b, c, d in zip(outline, outline[1:] + outline[:1], top, top[1:] + top[:1])]
    return faces + ([([(*p, high) for p in top], tint)] if lid else [])


def ring(centre, radius, sides=16):
    angles = [2 * math.pi * k / sides for k in range(sides)]
    return [(centre[0] + radius * math.cos(a), centre[1] + radius * math.sin(a)) for a in angles]


def box(corner, size, tint, base=False):
    (x, y, z), (w, d, h) = corner, size
    outline = [(x, y), (x + w, y), (x + w, y + d), (x, y + d)]
    return prism(outline, z, z + h, tint) + ([([(*p, z) for p in reversed(outline)], tint)] if base else [])


def moved(faces, at=(0, 0, 0), turn=0, tilt=0):
    """Tilts around x, turns clockwise as seen from above, then moves."""
    leant = Matrix.Rotation(math.radians(tilt), 4, "X")
    way = Matrix.Translation(at) @ Matrix.Rotation(-math.radians(turn), 4, "Z") @ leant
    return [([tuple(way @ Vector(p)) for p in corners], tint) for corners, tint in faces]


def glyph(text, height, tint):
    """Letters as flat faces around the origin, looking up."""
    curve = bpy.data.curves.new("glyph", "FONT")
    curve.body, curve.align_x, curve.align_y, curve.resolution_u = text, "CENTER", "CENTER", 3
    source = bpy.data.objects.new("glyph", curve)
    mesh = source.to_mesh()
    tops = [v.co for v in mesh.vertices]
    low, high = [Vector(map(end, zip(*tops))) for end in (min, max)]
    size, middle = height / (high.y - low.y), (low + high) / 2
    faces = [([tuple((tops[i] - middle) * size) for i in face.vertices], tint) for face in mesh.polygons]
    bpy.data.objects.remove(source)
    bpy.data.curves.remove(curve)
    return faces
