#!/usr/bin/env python3
"""Rebuild the original box and its two fallback images without third-party libraries."""
import argparse
import json
import math
import struct
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
DESTINATION = ROOT / "titles/_fixtures/mini/assets/models"
# Normal, horizontal tangent and linear RGB. The four vertical faces follow camera yaw.
FACES = [
    ((0, 0, 1), (1, 0, 0), (236, 9, 5)),
    ((1, 0, 0), (0, 0, -1), (4, 193, 14)),
    ((0, 0, -1), (-1, 0, 0), (4, 21, 249)),
    ((-1, 0, 0), (0, 0, 1), (244, 195, 6)),
    ((0, 1, 0), (1, 0, 0), (155, 8, 206)),
    ((0, -1, 0), (1, 0, 0), (4, 186, 204)),
]


def box():
    positions, normals, colours, indices = [], [], [], []
    for face, (normal, tangent, colour) in enumerate(FACES):
        a, b, c = normal
        x, y, z = tangent
        up = (b * z - c * y, c * x - a * z, a * y - b * x)
        for u, v in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
            positions.extend((n + u * t + v * h) / 10 for n, t, h in zip(normal, tangent, up))
            normals.extend(normal)
            colours.extend((*colour, 255))
        indices.extend(face * 4 + index for index in (0, 1, 2, 0, 2, 3))
    data = bytearray()
    views, accessors = [], []

    def attribute(values, code, component, kind, count, **metadata):
        payload = struct.pack(f"<{len(values)}{code}", *values)
        views.append(dict(buffer=0, byteOffset=len(data), byteLength=len(payload)))
        accessors.append(dict(bufferView=len(views) - 1, componentType=component, count=count,
                              type=kind, **metadata))
        data.extend(payload)

    attribute(positions, "f", 5126, "VEC3", 24, min=[-0.1] * 3, max=[0.1] * 3)
    attribute(normals, "f", 5126, "VEC3", 24)
    attribute(colours, "B", 5121, "VEC4", 24, normalized=True)
    attribute(indices, "H", 5123, "SCALAR", 36)
    primitive = dict(attributes=dict(POSITION=0, NORMAL=1, COLOR_0=2), indices=3, material=0)
    scene = dict(
        asset=dict(version="2.0", generator="Studio box"), scene=0, scenes=[dict(nodes=[0])],
        nodes=[dict(name="box", mesh=0, children=[1, 2]),
               dict(name="front", translation=[0, 0, 0.1]), dict(name="back", translation=[0, 0, -0.1])],
        meshes=[dict(primitives=[primitive])],
        materials=[dict(pbrMetallicRoughness=dict(metallicFactor=0.0, roughnessFactor=0.82))],
        buffers=[dict(byteLength=len(data))], bufferViews=views, accessors=accessors,
    )
    metadata = json.dumps(scene, sort_keys=True, separators=(",", ":")).encode()
    metadata += b" " * (-len(metadata) % 4)
    return (struct.pack("<4sIII4s", b"glTF", 2, len(metadata) + len(data) + 28, len(metadata), b"JSON")
            + metadata + struct.pack("<I4s", len(data), b"BIN\0") + data)


def still(rgb, side=256):
    """VP8L simple Huffman codes. Each colour plane needs just two literal symbols."""
    data, bits, count = bytearray(b"\x2f"), 0, 0

    def write(value, width):
        nonlocal bits, count
        bits |= value << count
        count += width
        while count >= 8:
            data.append(bits & 255)
            bits >>= 8
            count -= 8

    write(side - 1, 14)
    write(side - 1, 14)
    write(0, 7)  # opaque, version 0, no transforms, cache or meta-codes
    order = (1, 0, 2)
    background = (33, 37, 45)
    for i in order:
        write(7, 3)  # simple tree, two symbols, first is 8 bits
        write(min(background[i], rgb[i]), 8)
        write(max(background[i], rgb[i]), 8)
    write(5, 3)
    write(255, 8)  # opaque alpha
    write(1, 3)
    write(0, 1)  # unused distances
    # Projection from distance 3.6 radii, 45 degree vertical FOV.
    half = side / (2 * (3.6 * math.sqrt(3) - 1) * math.tan(math.pi / 8))
    for y in range(side):
        for x in range(side):
            inside = max(abs(x + .5 - side / 2), abs(y + .5 - side / 2)) < half
            for i in order:
                write(int(inside == (rgb[i] > background[i])), 1)
    write(0, (-count) % 8)
    chunk = b"VP8L" + struct.pack("<I", len(data)) + data + bytes(len(data) % 2)
    return b"RIFF" + struct.pack("<I", len(chunk) + 4) + b"WEBP" + chunk


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", nargs="?", type=Path, default=DESTINATION)
    destination = parser.parse_args().destination
    destination.mkdir(parents=True, exist_ok=True)
    (destination / "box.glb").write_bytes(box())
    (destination / "box-front.webp").write_bytes(still((219, 49, 39)))
    (destination / "box-back.webp").write_bytes(still((38, 76, 211)))


if __name__ == "__main__":
    main()
