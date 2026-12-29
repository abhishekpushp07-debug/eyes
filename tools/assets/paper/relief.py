#!/usr/bin/env python3
"""Press the words of the page above into a sheet, and light it from three sides with the phone's own shader.

    python3 tools/assets/paper/relief.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
"""

import argparse
from dataclasses import replace
import io
import json
import math
from pathlib import Path
import re
import tomllib

import numpy as np
from PIL import Image, ImageFilter
import skia

import hand

REPO = Path(__file__).parents[3]
SHADER = REPO / "render/fx/src/main/kotlin/studio/render/fx/relief/relief.agsl"
RULE = (REPO / "script/model/src/main/kotlin/studio/script/model/story/PaperLight.kt").read_text("utf-8")
START, CLEAR, SEEN = (float(re.search(rf"val {name} = ([0-9.]+)f", RULE)[1]) for name in ("START", "CLEAR", "SEEN"))  # LampSpot
LAMPS = {"left": (-1.0, 0.0), "top": (0.0, -1.0), "right": (1.0, 0.0)}  # LampSpot.of
MAP = 512  # px across the height picture
MAP_BYTES, STILL_BYTES = 60_000, 110_000
SHOWS, FLAT = 1.6, 1.2  # how much livelier than bare paper a dent is where it shows, and where it must not
UNSEEN = 0.012  # nobody sees less contrast than this
LEVEL = 0.72  # height of the untouched sheet


def shows(way: float) -> float:
    """LampSpot.shows: how much of the dents a sheet shows with the lamp this far on its way to the rim."""
    rest = 1 - min(max((way - START) / (CLEAR - START), 0), 1)
    return 1.0 - rest * rest


LOW = START + (CLEAR - START) * (1 - math.sqrt(1 - SEEN))  # LampSpot.low: from here on a dent can be touched, so it must be seen


def blur(field: np.ndarray, radius: float) -> np.ndarray:
    """A soft blur; beyond the edge the sheet goes on as it ends."""
    reach = int(3 * radius) + 1
    kernel = np.exp(-0.5 * (np.arange(-reach, reach + 1) / radius) ** 2)
    kernel /= kernel.sum()
    for _ in range(2):
        padded = np.pad(field, ((0, 0), (reach, reach)), mode="edge")
        field = np.apply_along_axis(np.convolve, 1, padded, kernel, "valid").T
    return field


def groove(cover: np.ndarray, rng: np.random.Generator) -> np.ndarray:
    """What a pen leaves one page further down: a rounded trench, a wide shallow dip, a hand that pressed unevenly."""
    uneven = 0.86 + 0.22 * hand.cloud(cover.shape[::-1], 14, rng)
    return (0.50 * blur(cover, 0.85) + 0.14 * blur(cover, 3.4)) * uneven


def height_picture(own: np.ndarray, dents: list, seed: int) -> np.ndarray:
    """One height field for each side of the lamp, in the order red, green, blue. A dent is missing where its side is not named."""
    rng = np.random.default_rng(seed)
    small = own.shape[::-1]
    bare = LEVEL + 0.10 * hand.cloud(small, 4, rng) + 0.02 * hand.cloud(small, 22, rng) - 0.45 * groove(own, rng)
    pressed = [(groove(cover, rng), sides) for cover, sides in dents]
    fields = [bare - sum((field for field, sides in pressed if side in sides), np.zeros_like(bare)) for side in LAMPS]
    return (np.clip(np.stack(fields, axis=-1), 0, 1) * 255 + 0.5).astype(np.uint8)


def exact(picture: np.ndarray, most: int = MAP_BYTES) -> bytes:
    """A height is not a colour: every bit of it is kept."""
    out = io.BytesIO()
    Image.fromarray(picture).save(out, "WEBP", lossless=True, quality=100, method=6)
    if out.tell() > most:
        raise ValueError(f"the height picture needs {out.tell()} of {most} bytes")
    return out.getvalue()


def opened(data: bytes) -> np.ndarray:
    return np.asarray(Image.open(io.BytesIO(data)).convert("RGB"))


def light(heights: np.ndarray, size: tuple, lamp: tuple) -> np.ndarray:
    """The phone's own shader: the share of light on every pixel of a sheet of this size."""
    effect = skia.RuntimeEffect.MakeForShader(SHADER.read_text("utf-8"))
    rgba = np.ascontiguousarray(np.dstack([heights, np.full(heights.shape[:2], 255, np.uint8)]))
    picture = skia.Image.fromarray(rgba, skia.ColorType.kRGBA_8888_ColorType)
    shader = skia.RuntimeShaderBuilder(effect)
    shader.setChild("heights", picture.makeRawShader(samplingOptions=skia.SamplingOptions(skia.FilterMode.kLinear)))
    shader.setUniform("size", [float(side) for side in size])
    shader.setUniform("mapSize", [float(side) for side in heights.shape[1::-1]])
    shader.setUniform("lamp", [float(place) for place in lamp])
    shader.setUniform("shows", shows(math.hypot(*lamp)))
    surface = skia.Surface.MakeRasterN32Premul(*size)
    surface.getCanvas().drawPaint(skia.Paint(Shader=shader.makeShader()))
    return surface.makeImageSnapshot().toarray(colorType=skia.ColorType.kRGBA_8888_ColorType)[..., :3] / 255


def liveliness(share: np.ndarray, box: tuple) -> float:
    """How much light and shadow play inside a box, after the slow fall of the lamp is taken off."""
    x0, y0, x1, y1 = box
    cut = share[y0:y1, x0:x1]
    even = cut / blur(cut, 24)
    return float(blur(even, 0.8).std())


def beside(box: tuple, taken: np.ndarray) -> tuple:
    """The nearest place of the same size with nothing on it and nothing in it."""
    x0, y0, x1, y1 = box
    wide, high = x1 - x0, y1 - y0
    spots = [
        (abs(x - x0) + abs(y - y0), x, y)
        for y in range(0, taken.shape[0] - high + 1, 10)
        for x in range(0, taken.shape[1] - wide + 1, 10)
        if not taken[y : y + high, x : x + wide].any()
    ]
    if not spots:
        raise ValueError("there is no bare paper left to compare with")
    _, x, y = min(spots)
    return x, y, x + wide, y + high


def play(share: np.ndarray, box: tuple, bare: tuple) -> float:
    """How many times livelier a box is than the bare paper beside it."""
    return (liveliness(share, box) + UNSEEN) / (liveliness(share, bare) + UNSEEN)


def judge(name: str, found: float, named: bool, least: float = SHOWS) -> None:
    """Refuse a dent that hides where the binding says it shows, or shows where the binding says nothing."""
    if found < least if named else found > FLAT:
        raise ValueError(f"dent {name}: {found:.2f} times bare paper, but the side is {'' if named else 'not '}named")
    print(f"{name}: {found:.2f}")


def pressed(record: dict, known: dict) -> dict:
    """All files of one sheet: the sheet, its height picture, three stills and the writer's block."""
    stem, size, seed = record["file"].removesuffix(".webp"), (hand.WIDTH, record["height"]), record["seed"]
    small, shrink = (MAP, round(MAP * size[1] / size[0])), MAP / size[0]
    page = hand.sheet(size, seed, record.get("ruled", 0), record["top"])
    own, taken = np.zeros(small[::-1]), np.zeros(size[::-1], bool)

    def press(writer: hand.Hand, strokes: list) -> np.ndarray:
        """The same strokes on the height picture; the paper gives way a little wider than the ink runs."""
        return hand.ink(replace(writer, weight=1.3 * writer.weight), strokes, (small[0] / shrink, small[1] / shrink), seed, shrink)

    if record.get("lines"):
        writer = known[record["hand"]]
        strokes, _ = hand.write(writer, record["lines"], record["left"], record["top"], record["pitch"], seed)
        cover = hand.ink(writer, strokes, size, seed)
        page, own, taken = hand.inked(page, cover, writer.ink, seed), press(writer, strokes), cover > 0
    dents, boxes = [], {}
    for dent in record["dent"]:
        writer = replace(known[dent["hand"]], **dent.get("change", {}))
        strokes, _ = hand.write(writer, [dent["text"]], dent["left"], dent["top"], 0, dent["seed"])
        points = np.array([point[:2] for stroke in strokes for point in stroke])
        low, high = points.min(axis=0) - 14, points.max(axis=0) + 14
        boxes[dent["id"]] = tuple(np.clip([*low, *high], 0, [*size, *size]).round().astype(int).tolist())
        dents.append((press(writer, strokes), dent["sides"]))
    for x0, y0, x1, y1 in boxes.values():
        taken[y0:y1, x0:x1] = True
    bare = {dent: beside(box, taken) for dent, box in boxes.items()}
    heights = height_picture(own, dents, seed)
    files = {f"{stem}.webp": hand.webp(page), f"{stem}-heights.webp": exact(heights)}
    clean = opened(files[f"{stem}.webp"]).astype(float)
    for side, lamp in LAMPS.items():
        files[f"{stem}-{side}.webp"] = hand.webp(clean * light(heights, size, lamp), STILL_BYTES)
        still = opened(files[f"{stem}-{side}.webp"]).mean(axis=2) / np.maximum(clean.mean(axis=2), 1)
        edge = light(heights, size, tuple(LOW * place for place in lamp)).mean(axis=2)
        for dent in record["dent"]:
            for road, share, least in (("still", still, SHOWS), ("edge of low", edge, FLAT)):
                found = play(share, boxes[dent["id"]], bare[dent["id"]])
                judge(f"{dent['id']!r}, {side}, {road}", found, side in dent["sides"], least)
    files[f"{stem}.paper.toml"] = block(stem, record, boxes, size).encode()
    return files


def block(stem: str, record: dict, boxes: dict, size: tuple) -> str:
    """The writer's block for this sheet."""
    name = Path(stem).name
    pictures = "".join(f'{key} = "{name}-{part}"\n' for key, part in (("map", "heights"), *((side, side) for side in LAMPS)))
    out = [f'[[paper]]\nfile = "{name}"\n', f"[paper.light]\n{pictures}"]
    for dent in record["dent"]:
        x0, y0, x1, y1 = boxes[dent["id"]]
        place = (x0 / size[0], y0 / size[1], (x1 - x0) / size[0], (y1 - y0) / size[1])
        out.append(
            f"[[paper.light.dent]]\nid = {json.dumps(dent['id'])}\ntext = {json.dumps(dent['text'])}\n"
            f"place = [{', '.join(f'{part:.4f}' for part in place)}]\nsides = {json.dumps(dent['sides'])}\n"
        )
    return "\n".join(out)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("recipe", type=Path)
    parser.add_argument("assets", type=Path)
    args = parser.parse_args()
    try:
        recipe = tomllib.loads(args.recipe.read_text("utf-8"))
        known = hand.hands(recipe)
        for record in recipe["pressed"]:
            for file, data in pressed(record, known).items():
                hand.save(args.assets / file, data)
                print(f"{file}: {len(data)} bytes")
    except (OSError, KeyError, TypeError, ValueError) as fault:
        parser.exit(1, f"nothing more written: {fault!r}\n")


if __name__ == "__main__":
    main()
