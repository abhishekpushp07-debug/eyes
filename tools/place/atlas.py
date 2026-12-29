"""Unwraps the meshes of a place onto one square and packs the pieces tightly."""
import math

import bpy
import numpy as np
from bpy_extras.mesh_utils import mesh_linked_uv_islands

GAP = 6 / 2048  # between two pieces, as a share of the side
# Texels follow the eye: a figure needs many, a ceiling few.
DENSITY = dict(ceiling=0.35, wall=0.75, floor=1.15, spot=2.2, stand=1.6, tape=0.6, door=0.8, window=0.8, gap=0.6)
TINT_DENSITY = dict(board=0.4, foot=0.4, cut=0.4, cut_open=0.4, sky=0.25, bulb=0.3)


def weigh(part):
    """Every face remembers how many texels it deserves."""
    density = part.data.attributes.new("density", "FLOAT", "FACE").data
    tints = [slot.name for slot in part.material_slots]
    usual = DENSITY.get(part.name.split(".")[0], 1)
    for face, value in zip(part.data.polygons, density):
        value.value = TINT_DENSITY.get(tints[face.material_index], usual)


def unwrap(meshes):
    """One atlas for all of them. Returns how much of it lies under a face."""
    bpy.ops.object.select_all(action="DESELECT")
    for mesh in meshes:
        mesh.select_set(True)
        mesh.data.uv_layers.new(name="atlas")
    bpy.context.view_layer.objects.active = meshes[0]
    bpy.ops.object.mode_set(mode="EDIT")
    bpy.ops.mesh.select_all(action="SELECT")
    bpy.ops.uv.smart_project(angle_limit=math.radians(60), island_margin=0.001)
    bpy.ops.uv.average_islands_scale()
    bpy.ops.object.mode_set(mode="OBJECT")
    pieces = [piece for mesh in meshes for piece in _pieces(mesh.data)]
    corners, scale = pack([np.ptp(uv, axis=0) for _, _, uv in pieces])
    for (layer, loops, uv), corner in zip(pieces, corners):
        for loop, place in zip(loops, (uv - uv.min(axis=0)) * scale + corner):
            layer[loop].vector = place
    return sum(area(mesh.data) for mesh in meshes)


def _pieces(mesh):
    """Islands as (uv layer, loops, corners), weighed and lying down."""
    layer, weight = mesh.uv_layers["atlas"].uv, mesh.attributes["density"].data
    for island in mesh_linked_uv_islands(mesh):
        loops = [loop for face in island for loop in mesh.polygons[face].loop_indices]
        uv = np.array([layer[loop].vector for loop in loops]) * weight[island[0]].value
        wide, high = np.ptp(uv, axis=0)
        yield layer, loops, uv if wide >= high else uv @ np.array([[0, 1], [-1, 0]])


def pack(sizes):
    """Lower left corners in the unit square and the largest scale at which all pieces fit."""
    order = sorted(range(len(sizes)), key=lambda k: (-sizes[k][1], -sizes[k][0], k))
    low, high, best = 0, 1 / math.sqrt(sum(w * h for w, h in sizes)), None
    for _ in range(14):
        scale = (low + high) / 2
        found = _fill([sizes[k] * scale + GAP for k in order])
        low, high = (scale, high) if found else (low, scale)
        best = (found, scale) if found else best
    corners = np.empty((len(sizes), 2))
    corners[order] = np.array(best[0]) + GAP / 2
    return corners, best[1]


def _fill(sizes):
    """Puts each piece where the pile is lowest. The skyline is a list of (left, height)."""
    sky, found = [(0.0, 0.0), (1.0, math.inf)], []
    for wide, high in sizes:
        spots = []
        for k, (left, _) in enumerate(sky[:-1]):
            if left + wide <= 1:
                spots.append((max(top for x, top in sky[k:] if x < left + wide), left))
        if not spots or min(spots)[0] + high > 1:
            return None
        base, left = min(spots)
        right = left + wide
        under = [top for x, top in sky if x <= right][-1]
        sky = [p for p in sky if p[0] < left] + [(left, base + high)] + \
            ([(right, under)] if all(x != right for x, _ in sky) else []) + [p for p in sky if p[0] >= right]
        found.append((left, base))
    return found


def area(mesh):
    """Share of the atlas under the faces of a mesh."""
    layer = mesh.uv_layers["atlas"].uv
    mesh.calc_loop_triangles()
    a, b, c = np.array([[layer[loop].vector for loop in face.loops] for face in mesh.loop_triangles]).transpose(1, 0, 2)
    return float(np.abs((b - a)[:, 0] * (c - a)[:, 1] - (b - a)[:, 1] * (c - a)[:, 0]).sum() / 2)
