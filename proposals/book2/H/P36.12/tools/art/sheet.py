"""Print a review sheet from an ordered episode manifest in local build storage."""
import argparse
import base64
import hashlib
from html import escape
import io
import json
from pathlib import Path
import re
import tempfile
import tomllib

from PIL import Image
from pair_check import compare, mask, read_image

STYLE = """
body{font:16px system-ui;color:#152332;max-width:72rem;margin:auto;padding:2rem}
article{display:grid;grid-template-columns:1fr 1fr;gap:2rem;border-top:1px solid;padding:1rem 0;break-inside:avoid}
figure{position:relative;margin:0;align-self:start;background:#eef2f6}
img,svg{display:block;width:100%}svg{position:absolute;inset:0;height:100%;fill:none;stroke:#ffb700;stroke-width:.006}
strong{display:block;text-align:center;padding:3rem;color:#912500}
p{white-space:pre-wrap;overflow-wrap:anywhere}label{display:block;margin:.5rem}
details img{width:49%;display:inline}
@media(max-width:640px){article{display:block}}@media print{details{display:none}}
"""


def key(value):
    if not isinstance(value, str) or not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9_.-]*", value):
        raise ValueError("expected a single identifier")
    return value


# Match P36.02 intake even for placeholders that have no staged file yet.
RESERVED = {"source", "maker", "licence", "date", "tool", "model", "input_sha256", "output_sha256", "lock_sha256"}


def picture_id(value):
    if not isinstance(value, str) or not re.fullmatch(r"[a-z0-9]+(?:[-_][a-z0-9]+)*", value) or value in RESERVED:
        raise ValueError("invalid picture id")
    return value


def embed(image, alt):
    image.thumbnail((960, 960))
    buf = io.BytesIO()
    image.save(buf, "PNG")
    data = base64.b64encode(buf.getvalue()).decode()
    return f'<img alt="{escape(alt)}" src="data:image/png;base64,{data}">'


def tilt(image, path):
    with Image.open(path) as depth:
        if depth.mode != "L" or tuple(n * 2 for n in depth.size) != image.size:
            raise ValueError("expected a half-size grayscale depth map")
        source = image.resize(depth.size)
        frames = []
        for direction in (-1, 1):
            frame = source.copy()
            for layer in range(1, 6):
                near = depth.point(lambda n: 255 if n >= layer * 42 else 0)
                frame.paste(source, (direction * layer, 0), near)
            frames.append(embed(frame, "Left tilt" if direction < 0 else "Right tilt"))
    return '<details><summary>Tilt preview</summary>' + ''.join(frames) + '</details>'


def patch_text(patch):
    if not patch["box"]:
        return "0 px"
    x, y, right, bottom = patch["box"]
    return f'{patch["area"]} px at ({x}, {y})–({right}, {bottom})'


def overlay(regions, size, report):
    shapes = []
    labels = []
    for i, region in enumerate(regions, 1):
        mask(size, region)
        x, y, *rest = region["coords"]
        if region["shape"] == "rect":
            shape = f'<rect x="{x}" y="{y}" width="{rest[0]}" height="{rest[1]}"/>'
        elif region["shape"] == "circle":
            shape = f'<circle cx="{x}" cy="{y}" r="{rest[0]}"/>'
        else:
            points = " ".join(map(str, region["coords"]))
            shape = f'<polygon points="{points}"/>'
        shapes.append(shape)
        shapes.append(f'<text x="{min(x,.92)}" y="{max(y,.07)}" fill="black" font-size=".065">{i}</text>')
        label = escape(region["altLabel"])
        if report:
            detail = report["details"][region["id"]]
            label += f' · {escape(detail.get("reason", "changed"))} · {patch_text(detail["largest"])}'
        labels.append(f'<li>{label}</li>')
    svg = '<svg viewBox="0 0 1 1" preserveAspectRatio="none">' + ''.join(shapes) + '</svg>'
    return svg, '<ol>' + ''.join(labels) + '</ol>'


def sheet(title, episode, output=None, expected_lock=None):
    if expected_lock is not None and not re.fullmatch(r"[0-9a-f]{64}", expected_lock):
        raise ValueError("expected a lowercase SHA-256 of the reviewed tools.lock")
    root = Path.cwd()
    build = root / "build"
    if {"docs", "titles"}.intersection(p.lower() for p in root.parts) or build.is_symlink():
        raise ValueError("run at project root with a local build directory")
    if episode < 1:
        raise ValueError("expected a positive episode")
    stage = build / "art" / key(title)
    target = build / f"{title}-e{episode}.html"
    if output is not None and output.absolute() != target:
        raise ValueError(f"output restricted to {target}")
    rows = json.loads((stage / f"e{episode}.json").read_text(encoding="utf-8"))
    if not isinstance(rows, list) or not rows:
        raise ValueError("expected ordered pictures")
    folder = Path("img") / f"e{episode}"
    assets = stage / "assets" / folder
    paths = {picture_id(row["id"]): assets / (row["id"] + ".webp") for row in rows}
    if len(paths) != len(rows):
        raise ValueError("duplicate picture")
    heading = f"{title} · Episode {episode}"
    parts = [f'<!doctype html><html lang="en"><meta charset="utf-8"><title>{heading}</title>',
             f'<style>{STYLE}</style><h1>{heading}</h1>']
    for row in rows:
        name = row["id"]
        path = paths[name]
        regions = row.get("regions", [])
        alt = row["alt"]
        image = None
        info = "Size, source and licence pending"
        if path.exists():
            data = path.read_bytes()
            image = read_image(io.BytesIO(data))
            record = stage / "provenance" / folder / (name + ".asset.toml")
            source = "Unverified provenance"
            meta = tomllib.loads(record.read_text(encoding="utf-8")) if record.exists() else {}
            if meta.get("lock_sha256") != expected_lock:
                raise ValueError(f"{name}: intake lock mismatch, check the batch and --expected-lock")
            if meta.get("output_sha256") == hashlib.sha256(data).hexdigest():
                credits = [meta.get(k) for k in ("source", "maker", "licence")]
                if all(isinstance(v, str) and v.strip() for v in credits):
                    source = " · ".join(map(escape, credits))
            if expected_lock and source == "Unverified provenance":
                raise ValueError(f"{name}: check the image bytes and credits before review")
            over = len(data) > 450000 or max(image.size) > 2048
            status = "over budget" if over else "within budget"
            info = (f"{len(data)} / 450000 bytes · {image.width} × {image.height} px "
                    f"(max side 2048) · {status}<p>{source}</p>")
            if row.get("depth"):
                info += tilt(image, assets / (name + ".depth.png"))
        report = None
        if "pair" in row:
            other = paths[row["pair"]]
            if other == path:
                raise ValueError("self pair")
            result = "owed"
            if image and other.exists():
                report, _ = compare(image, read_image(other), regions)
                result = "pass" if report["passed"] else "mismatch"
            info += f'<p>Pair with {row["pair"]} · {result}</p>'
            if report:
                extra = report["outside"]
                status = "unexpected change" if extra["area"] >= report["minArea"] else "clear"
                info += (f'<p>Largest connected edits · minimum {report["minArea"]} px'
                         f'<br>Outside regions · {status} · {patch_text(extra)}</p>')
        svg, labels = overlay(regions, image.size if image else (960, 540), report)
        picture = embed(image, alt) if image else '<strong>OWED</strong>'
        parts.append(f'<article><figure>{picture}{svg}</figure><section><h2>{name}</h2>'
                     f'<p>{escape(row["brief"])}</p><p>Alt · {escape(alt)}</p>{info}{labels}</section></article>')
    parts.append('<h2>Review checklist</h2>')
    parts.extend(f'<label><input type="checkbox"> {name}</label>' for name in paths)
    parts.append('</html>')
    with tempfile.NamedTemporaryFile(dir=build, delete=False) as tmp:
        pending = Path(tmp.name)
    try:
        pending.write_text("\n".join(parts), encoding="utf-8")
        pending.replace(target)
    finally:
        pending.unlink(missing_ok=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("title")
    parser.add_argument("episode", type=int)
    parser.add_argument("--output", type=Path)
    parser.add_argument("--expected-lock", help="SHA-256 of reviewed tools.lock for the whole batch")
    args = parser.parse_args()
    try:
        sheet(args.title, args.episode, args.output, args.expected_lock)
    except (OSError, ValueError, TypeError, KeyError, AttributeError, IndexError, OverflowError) as error:
        parser.error(str(error))
