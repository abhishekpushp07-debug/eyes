"""Draw a sheet and what a lamp behind it brings up, from the hands of hand.py.

Usage: python3 tools/assets/paper/layers.py <recipe.toml> <asset-folder>"""

import argparse
from dataclasses import replace
import json
from pathlib import Path
import tomllib

import numpy as np
from PIL import Image, ImageFilter
import skia

import hand

THROUGH = ("watermark", "rubbed-out")  # thinner paper lets more light through: laid over the page with screen. Ink is laid on with multiply.
LET = {"watermark": (150, 134, 104), "rubbed-out": (176, 160, 130)}  # the light that comes through
STOPS = {"second-ink": (118, 48, 40), "back": (150, 140, 130)}  # what is left of the light


def wheel(radius: float, middle: tuple, size: tuple) -> np.ndarray:
    """A mark as a mill bends it out of wire: two rims, a hub and six spokes."""
    surface = skia.Surface.MakeRaster(skia.ImageInfo.MakeA8(*size))
    canvas = surface.getCanvas()
    paint = skia.Paint(AntiAlias=True, Style=skia.Paint.kStroke_Style, StrokeWidth=9)
    for part in (1.0, 0.86, 0.2):
        canvas.drawCircle(*middle, radius * part, paint)
    for turn in np.radians(np.arange(0, 360, 60) + 8):
        way = np.array([np.cos(turn), np.sin(turn)]) * radius
        canvas.drawLine(*(middle + 0.2 * way).tolist(), *(middle + 0.86 * way).tolist(), paint)
    return np.frombuffer(surface.makeImageSnapshot().tobytes(), np.uint8).reshape(size[1], -1)[:, : size[0]] / 255


def soft(cover: np.ndarray, by: float) -> np.ndarray:
    return np.asarray(Image.fromarray((cover * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(by))) / 255


def cover_of(layer: dict, known: dict, size: tuple) -> np.ndarray:
    if "wheel" in layer:
        return soft(wheel(layer["wheel"], np.array([layer["left"], layer["top"]]), size), 3)
    writer = replace(known[layer["hand"]], **layer.get("change", {}))
    strokes, _ = hand.write(writer, [layer["write"]], layer["left"], layer["top"], 0, layer["seed"], size)
    cover = hand.ink(writer, strokes, size, layer["seed"])
    if layer["kind"] != "rubbed-out":
        return cover
    rubbed = np.clip(6 * soft(cover, 22), 0, 1)  # the rubber went over more than the line
    return np.clip(soft(cover, 1.5) + 0.22 * rubbed * (1 + hand.cloud(size, 200, np.random.default_rng(layer["seed"]))), 0, 1)


def picture(kind: str, cover: np.ndarray) -> np.ndarray:
    """Black where screen changes nothing, white where multiply changes nothing."""
    if kind in THROUGH:
        return cover[..., None] * np.array(LET[kind])
    return 255 - cover[..., None] * (255 - np.array(STOPS[kind]))


def held(record: dict, known: dict) -> dict:
    """All files of one sheet: the sheet, one picture of the same size for each layer, and the writer's block."""
    stem, size = record["file"].removesuffix(".webp"), (hand.WIDTH, record["height"])
    writer, name, files = replace(known[record["hand"]], **record.get("change", {})), Path(stem).name, {}
    strokes, _ = hand.write(writer, record["lines"], record["left"], record["top"], record["pitch"], record["seed"], size)
    ink = hand.ink(writer, strokes, size, record["seed"])
    out = [f'[[paper]]\nfile = "{name}"\n']
    for layer in record["layer"]:
        cover = cover_of(layer, known, size)
        files[f"{stem}-{layer['id']}.webp"] = hand.webp(picture(layer["kind"], cover))
        rows, columns = np.nonzero(cover > 0.3)
        x0, y0 = max(0, columns.min() - 14), max(0, rows.min() - 14)
        x1, y1 = min(size[0], columns.max() + 14), min(size[1], rows.max() + 14)
        place = (x0 / size[0], y0 / size[1], (x1 - x0) / size[0], (y1 - y0) / size[1])
        fields = {"id": layer["id"], "kind": layer["kind"], "picture": f"{name}-{layer['id']}", "text": layer["text"]}
        lines = "".join(f"{key} = {json.dumps(part)}\n" for key, part in fields.items())
        numbers = f"place = [{', '.join(f'{part:.4f}' for part in place)}]\nfrom = {layer['from']}\nclear = {layer['clear']}\n"
        out.append(f"[[paper.layer]]\n{lines}{numbers}")
    page = hand.sheet(size, record["seed"], record.get("ruled", 0), record["top"])
    files[f"{stem}.webp"] = hand.webp(hand.inked(page, ink, writer.ink, record["seed"]))
    files[f"{stem}.paper.toml"] = "\n".join(out).encode()
    return files


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("recipe", type=Path)
    parser.add_argument("assets", type=Path)
    args = parser.parse_args()
    try:
        recipe = tomllib.loads(args.recipe.read_text("utf-8"))
        for record in recipe["held"]:
            for file, data in held(record, hand.hands(recipe)).items():
                hand.save(args.assets / file, data)
                print(f"{file}: {len(data)} bytes")
    except (OSError, KeyError, TypeError, ValueError) as fault:
        parser.exit(1, f"nothing more written: {fault!r}\n")


if __name__ == "__main__":
    main()
