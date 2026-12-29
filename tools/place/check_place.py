#!/usr/bin/env python3
"""Says what keeps a place from being shipped: what is over which limit, for which tier, and what to do about it.

usage: check_place.py folder place-name
The folder holds <place>.glb, <place>.json and the pictures it names. Limits are in budget.json. It needs no Blender.
"""
import json
import struct
import sys
from itertools import combinations
from pathlib import Path

from PIL import Image

BUDGET = json.loads(Path(__file__).with_name("budget.json").read_text())
STILL, ROUND = (1080, 1440), (2880, 800)
FINGER = 0.13  # of the width that a phone shows at once
SHOWN = dict(still=1, round=ROUND[1] * 3 / 4 / ROUND[0])  # the share of the picture that it shows
SHARED = 1 / 3  # so much of the smaller of two spots may lie under the other
KTX = b"\xabKTX 20\xbb\r\n\x1a\n"


def over(who, count, limit, advice):
    return [f"{who} has {count} of {limit} {advice}"] if count > limit else []


def opened(path):
    """The JSON and the binary part of a GLB."""
    data = path.read_bytes()
    magic, _, _, length, _ = struct.unpack_from("<4s4I", data)
    if magic != b"glTF":
        raise ValueError(f"{path.name} is no GLB")
    return json.loads(data[20:20 + length]), data[28 + length:]


def textures(model, binary):
    """Width and height of every texture, or None where it is not Basis in a KTX2 container."""
    for image in model.get("images", []):
        start = model["bufferViews"][image["bufferView"]].get("byteOffset", 0) if "bufferView" in image else 0
        head = binary[start:start + 28]
        # A format number of 0 means that Basis is inside and every phone makes its own format of it.
        basis = image.get("mimeType") == "image/ktx2" and head[:16] == KTX + bytes(4)
        yield struct.unpack_from("<II", head, 20) if basis else None


def full(name, model, binary):
    """The tier that shows the model."""
    parts = [part for mesh in model["meshes"] for part in mesh["primitives"]]
    triangles = sum(model["accessors"][part["indices"]]["count"] for part in parts) // 3
    sides = list(textures(model, binary))
    known = [side for side in sides if side]
    foreign = sorted(set(model.get("extensionsUsed", [])) - set(BUDGET["extensions"]))
    glb = f"FULL: {name}.glb"
    return over(glb, triangles, BUDGET["triangles"], "triangles. Simplify the largest things") + \
        over(glb, len(parts), BUDGET["draws"], "draws. Join parts that share a material") + \
        over(glb, len(model["materials"]), BUDGET["materials"], "materials. Bake them into the atlas") + \
        over(glb, len(sides), BUDGET["textures"], "textures. Bake them into one atlas") + \
        over(glb, max(map(max, known), default=0), BUDGET["textureSide"], "pixels on a side. Bake a smaller atlas") + \
        over(glb, sum(w * h * 16 // 3 for w, h in known), BUDGET["textureMemory"],
             "bytes of textures in memory. Bake a smaller atlas") + \
        [f"{glb} has a texture without KTX2 and Basis. Pack it with place.sh"] * (len(known) < len(sides)) + \
        [f"{glb} uses {e}, which the app does not read. Export without it" for e in foreign]


def names(place, model):
    """The model and the JSON must speak of the same things."""
    spots, tape = place["things"]["spots"], place["things"]["tape"]
    kinds = dict(level=place["floors"], stand=place["stands"], spot=spots, tape=tape)
    told = {f"{kind}.{part['id']}" for kind, parts in kinds.items() for part in parts}
    built = {node.get("name", "without a name") for node in model["nodes"]}
    foreign, lost = sorted(built - told), sorted(told - built)
    return [f"FULL: the model has the unknown name '{n}'. Read the plan out of the room again" for n in foreign] + \
        [f"FULL: the model has no '{n}'. Bake the room again" for n in lost]


def pictures(folder, place):
    """The two tiers without a model."""
    known = {part["id"] for part in place["things"]["spots"] + place["things"]["tape"] + place["stands"]}
    for stand in place["stands"]:
        for kind, size in (("still", STILL), ("round", ROUND)):
            picture = stand.get("pictures", {}).get(kind)
            file = folder / f"{picture['asset']}.webp" if picture else None
            if not file or not file.exists():
                yield f"{kind.upper()}: stand {stand['id']} has no {kind}. Run pictures.py"
                continue
            yield from over(f"{kind.upper()}: {file.name}", file.stat().st_size, BUDGET[f"{kind}Bytes"],
                            "bytes. Save it with less quality")
            if (is_size := Image.open(file).size) != size:
                yield f"{kind.upper()}: {file.name} is {is_size[0]} by {is_size[1]}, not {size[0]} by {size[1]}"
            yield from regions(f"{kind.upper()}: {file.name}", picture["regions"], known, place, FINGER * SHOWN[kind])


def regions(file, found, known, place, finger):
    spots = {spot["id"] for spot in place["things"]["spots"]}
    boxes = {region["id"]: region["coords"] for region in found}
    for id, (x, y, w, h) in boxes.items():
        if id not in known:
            yield f"{file} shows the unknown name '{id}'. Read the plan out of the room again"
        if w < finger - 0.0002:
            yield f"{file} shows '{id}' too small for a finger. Bring the stand nearer"
        if min(x, y) < 0 or max(x + w, y + h) > 1.0002:
            yield f"{file} shows '{id}' outside the picture. Run pictures.py"
    for a, b in combinations(sorted(spots & set(boxes)), 2):
        if shared(boxes[a], boxes[b]) > SHARED:
            yield f"{file} shows '{a}' and '{b}' on top of each other. Move a marker or the stand"


def shared(a, b):
    """The part of the smaller box that the other one covers."""
    wide, high = (max(0, min(a[k] + a[k + 2], b[k] + b[k + 2]) - max(a[k], b[k])) for k in (0, 1))
    return wide * high / min(a[2] * a[3], b[2] * b[3])


def unseen(place):
    """Whatever can be touched in 3D can be touched in the pictures of the two other tiers."""
    for kind in ("still", "round"):
        seen = {region["id"] for stand in place["stands"]
                for region in stand.get("pictures", {}).get(kind, {}).get("regions", [])}
        for part in place["things"]["spots"] + place["things"]["tape"]:
            if part["id"] not in seen:
                yield f"{kind.upper()}: no {kind} shows '{part['id']}'. Move it, its marker or a stand"


def problems(folder, name):
    place = json.loads((folder / f"{name}.json").read_text())
    model, binary = opened(folder / f"{name}.glb")
    shown = [picture["asset"] + ".webp" for stand in place["stands"] for picture in stand.get("pictures", {}).values()]
    files = [folder / file for file in (f"{name}.glb", f"{name}.json", *shown)]
    total = sum(file.stat().st_size for file in files if file.exists())
    return over(f"All tiers: {name}", total, BUDGET["bytes"], "bytes. Bake a smaller atlas") + \
        full(name, model, binary) + names(place, model) + list(pictures(folder, place)) + list(unseen(place))


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__.split("\n\n")[1].splitlines()[0])
    if found := problems(Path(sys.argv[1]), sys.argv[2]):
        sys.exit("\n".join(found))
    print(f"{sys.argv[2]}: nothing over its limit")
