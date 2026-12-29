"""What an eye sees first. A face that looks away is air, exactly as on the phone."""
import bpy
from mathutils.bvhtree import BVHTree


def sight():
    """Returns look(eye, way): the name of the first part in sight and the point where it is met, or two Nones."""
    corners, faces, owners = [], [], []
    bpy.context.view_layer.update()
    for part in (o for o in bpy.context.scene.objects if o.type == "MESH"):
        first = len(corners)
        corners += [part.matrix_world @ v.co for v in part.data.vertices]
        faces += [[first + i for i in f.vertices] for f in part.data.polygons]
        owners += [part.name] * len(part.data.polygons)
    tree = BVHTree.FromPolygons(corners, faces)

    def look(eye, way):
        while True:
            point, normal, face, _ = tree.ray_cast(eye, way)
            if face is None or normal.dot(way) < 0:
                return (None, None) if face is None else (owners[face], point)
            eye = point + way * 1e-4

    return look
