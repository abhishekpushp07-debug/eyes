"""Offline comparison of same-scale opaque image pairs."""
import argparse
import json
import math
from pathlib import Path
import tomllib

from PIL import Image, ImageChops, ImageFilter, ImageOps


# Provisional synthetic thresholds. Ignore mild codec noise and isolated specks.
SHIFT = 4  # whole pixels of camera drift
STRONG = 32  # largest channel change on the 8-bit scale
DETAIL = 16  # smaller changes count when they also alter local contrast
MIN_AREA = 9  # connected pixel centres, including diagonal neighbours


def read_image(path):
    with Image.open(path) as source:
        if getattr(source, "n_frames", 1) != 1:
            raise ValueError("expected a single frame for comparison")
        if source.mode in ("I", "F", "I;16", "I;16B", "I;16L"):
            raise ValueError("compare normalized intake outputs to avoid grayscale clipping")
        image = ImageOps.exif_transpose(source).convert("RGBA")
        if image.getchannel("A").getextrema()[0] != 255:
            raise ValueError("flatten transparency before comparison")
        return image.convert("RGB")


def align(a, b):
    w, h = a.size
    if a.size != b.size or min(w, h) <= 2 * SHIFT:
        raise ValueError("expected equal dimensions above the alignment margin")
    core = (SHIFT, SHIFT, w-SHIFT, h-SHIFT)
    reference = a.crop(core)

    def score(offset, fixed=reference, moving=b):
        x, y = offset
        sample = moving.crop((SHIFT+x, SHIFT+y, w-SHIFT+x, h-SHIFT+y))
        histogram = ImageChops.difference(fixed, sample).histogram()
        # Clip changed objects' influence. Prefer no movement on a tie.
        return sum(min(i % 256, STRONG) * n for i, n in enumerate(histogram)), x*x+y*y

    steps = range(-SHIFT, SHIFT+1)
    dx, dy = min(((x, y) for x in steps for y in steps), key=score)
    # A mark leaving the search window alone cannot justify a translation.
    if (dx or dy) and score((-dx, -dy), b.crop(core), a)[0] >= score((0, 0))[0]:
        dx, dy = 0, 0
    return dx, dy, b.crop((dx, dy, w+dx, h+dy))


def detail(channel):
    return ImageChops.subtract(channel, channel.filter(ImageFilter.BoxBlur(1)), 2, 128)


def difference(a, b):
    visible = Image.new("L", a.size)
    for left, right in zip(a.split(), b.split()):
        # Compare signed detail relative to each 3x3 neighbourhood, without
        # spilling a strong edge across a region boundary.
        delta = ImageChops.difference(left, right)
        contrast = ImageChops.difference(detail(left), detail(right))
        edge = ImageChops.darker(delta, contrast.point(lambda n: min(255, n*2)))
        score = ImageChops.lighter(delta, edge.point(lambda n: min(255, n*STRONG//DETAIL)))
        visible = ImageChops.lighter(visible, score)
    return visible.point(lambda n: 255 if n >= STRONG else 0)


def mask(size, region):
    w, h = size
    kind, c = region["shape"], region["coords"]
    if not isinstance(c, list) or not all(type(n) in (int, float) and 0 <= n <= 1 for n in c):
        raise ValueError("invalid normalized coordinates")
    if kind == "rect" and len(c) == 4:
        x, y, width, height = c
        if not width or not height or x+width > 1 or y+height > 1:
            raise ValueError("invalid rectangle")
        c = [x, y, x+width, y, x+width, y+height, x, y+height]
    elif kind == "circle" and len(c) == 3:
        x, y, radius = c
        if not 0 < radius <= min(x, y, 1-x, 1-y) + 1e-12:
            raise ValueError("invalid circle")
    elif kind != "polygon" or len(c) < 6 or len(c) % 2:
        raise ValueError("invalid region shape")

    out = Image.new("L", size)
    points = list(zip(c[::2], c[1::2]))
    for row in range(h):
        v = (row + .5) / h
        if kind == "circle":
            extent = radius**2 - (v-y)**2
            if extent <= 0:
                continue
            d = math.sqrt(extent)
            events = [(x-d, 1), (x+d, -1)]
        else:
            events = sorted((a+(v-b)*(u-a)/(t-b), 1 if t > b else -1)
                            for (a, b), (u, t) in zip(points, points[1:] + points[:1])
                            if min(b, t) <= v < max(b, t))
        winding = 0
        for coord, direction in events:
            pixel = math.ceil(coord*w - .5)
            if not winding:
                start = pixel
            winding += direction
            if not winding and pixel > start:
                out.paste(255, (start, row, pixel, row+1))
    if not out.getbbox():
        raise ValueError("region covers no pixel centres")
    return out


def largest(binary):
    data = bytearray(binary.tobytes())
    w, h = binary.size
    best = dict(area=0, box=None)
    start = data.find(255)
    while start >= 0:
        data[start] = 0
        stack = [start]
        area = 0
        left, top, right, bottom = w, h, 0, 0
        while stack:
            i = stack.pop()
            y, x = divmod(i, w)
            area += 1
            left, top = min(left, x), min(top, y)
            right, bottom = max(right, x+1), max(bottom, y+1)
            for row in range(max(y-1, 0), min(y+2, h)):
                for j in range(row*w+max(x-1, 0), row*w+min(x+2, w)):
                    if data[j]:
                        data[j] = 0
                        stack.append(j)
        if area > best["area"]:
            best = dict(area=area, box=[left, top, right, bottom])
        start = data.find(255, start+1)
    return best


def compare(a, b, regions):
    if not regions:
        raise ValueError("missing regions")
    dx, dy, aligned = align(a, b)
    w, h = a.size
    common = Image.new("L", a.size)
    common.paste(255, (max(0, -dx), max(0, -dy), min(w, w-dx), min(h, h-dy)))
    changes = difference(a, Image.composite(aligned, a, common))
    outside = changes.copy()
    hits = {}
    details = {}
    for region in regions:
        name = region["id"]
        if not isinstance(name, str) or not name.strip() or name in hits:
            raise ValueError("invalid or repeated region id")
        bound = mask(a.size, region)
        if ImageChops.subtract(bound, common).getbbox():
            raise ValueError(f"region cropped by alignment: {name}")
        change = largest(ImageChops.darker(changes, bound))
        hits[name] = change["area"] >= MIN_AREA
        capacity = bound.histogram()[255]
        details[name] = dict(pixels=capacity, largest=change)
        if not hits[name]:
            if capacity < MIN_AREA:
                details[name]["reason"] = "region too small"
            elif not change["area"]:
                details[name]["reason"] = "no visible change"
            else:
                details[name]["reason"] = "change below threshold"
        outside = ImageChops.subtract(outside, bound)
    extra = largest(outside)
    passed = all(hits.values()) and extra["area"] < MIN_AREA
    report = dict(passed=passed, offset=[dx, dy], overlap=common.getbbox(), regions=hits, outside=extra)
    report.update(minArea=MIN_AREA, details=details)
    return report, changes


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("earlier", type=Path)
    parser.add_argument("later", type=Path)
    parser.add_argument("block", type=Path)
    parser.add_argument("--map", type=Path, default=Path("build/pair-diff.png"))
    args = parser.parse_args()
    try:
        art = tomllib.loads(args.block.read_text(encoding="utf-8"))["art"]
        if isinstance(art, list):
            art, = art
        report, changes = compare(read_image(args.earlier), read_image(args.later), art["regions"])
        args.map.parent.mkdir(parents=True, exist_ok=True)
        with args.map.open("xb") as target:
            changes.save(target, format="PNG")
    except (OSError, KeyError, TypeError, ValueError) as error:
        parser.error(str(error))
    print(json.dumps(report, sort_keys=True))
    return int(not report["passed"])


if __name__ == "__main__":
    raise SystemExit(main())
