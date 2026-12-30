"""Offline, single-writer intake into a staging directory."""
import argparse
import hashlib
import io
import json
import os
import re
import runpy
import tempfile
from datetime import date, datetime, timezone
from pathlib import Path

import PIL
from PIL import Image, ImageCms, ImageOps, features

LIMIT = 450_000
LADDER = (95, 90, 85, 80, 75, 70, 65, 60, 55, 50, 45, 40, 35, 30, 25, 20, 15, 10, 5, 1)
KINDS = ("photographed", "illustrated", "generated", "stock", "composed")
# P36.03 treats these exact IDs as provenance fields in the decoded pack.
RESERVED = {"source", "maker", "licence", "date", "tool", "model", "input_sha256", "output_sha256", "lock_sha256"}


def encode(raw: bytes) -> tuple[bytes, int | None]:
    if (PIL.__version__, features.version("webp"), features.version("littlecms2")) != ("13.0.0", "1.6.0", "2.19"):
        raise ValueError("check the pinned imaging toolchain")
    with Image.open(io.BytesIO(raw)) as original:
        if getattr(original, "n_frames", 1) != 1:
            raise ValueError("expected one frame")
        image = ImageOps.exif_transpose(original)
    if image.mode in ("I;16", "I;16B", "I;16L"):
        if "transparency" in image.info:
            raise ValueError("convert keyed 16-bit grayscale to RGBA first")
        if image.info.get("icc_profile"):
            raise ValueError("convert profiled 16-bit grayscale to sRGB first")
        # Direct conversion clips all values above 255 rather than scaling the full range.
        image = image.convert("I").point(lambda v: v / 257 + 0.5).convert("L")
    alpha = image.convert("RGBA").getchannel("A") if image.has_transparency_data else None
    profile = image.info.get("icc_profile")
    if profile:
        source = ImageCms.ImageCmsProfile(io.BytesIO(profile))
        if image.mode not in ("CMYK", "L", "LAB", "RGB"):
            image = image.convert("RGB")
        image = ImageCms.profileToProfile(image, source, ImageCms.createProfile("sRGB"), outputMode="RGB")
    elif image.mode in ("RGB", "RGBA", "L", "LA", "P", "1"):
        image = image.convert("RGB")
    else:
        raise ValueError("unsupported colour space without an ICC profile")
    if alpha is not None:
        image.putalpha(alpha)
    image.info.clear()
    image.thumbnail((2048, 2048), Image.Resampling.LANCZOS)
    selected = None
    for quality in LADDER:
        output = io.BytesIO()
        image.save(output, "WEBP", quality=quality, method=4)
        if selected is not None:
            return selected, output.tell()
        if output.tell() <= LIMIT:
            selected = output.getvalue()
    if selected is not None:
        return selected, None
    raise ValueError("image exceeds byte limit even on the lowest rung")


def publish(target: Path, data: bytes, sidecar: Path, credit: bytes) -> None:
    target.parent.mkdir(parents=True, exist_ok=True)
    sidecar.parent.mkdir(parents=True, exist_ok=True)
    with (tempfile.TemporaryDirectory(dir=target.parent) as images,
          tempfile.TemporaryDirectory(dir=sidecar.parent) as records):
        image = Path(images) / "new"
        record = Path(records) / "new"
        previous = Path(records) / "previous"
        image.write_bytes(data)
        record.write_bytes(credit)
        try:
            old = sidecar.read_bytes()
        except FileNotFoundError:
            old = None
        if old is not None:
            previous.write_bytes(old)
        os.replace(record, sidecar)
        try:
            os.replace(image, target)
        except OSError:
            if old is None:
                sidecar.unlink()
            else:
                os.replace(previous, sidecar)
            raise


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("title", type=Path)
    parser.add_argument("file", type=Path)
    parser.add_argument("--as", dest="asset", required=True)
    parser.add_argument("--episode", type=int, default=1)
    parser.add_argument("--source", choices=KINDS, required=True)
    parser.add_argument("--by", required=True)
    parser.add_argument("--licence", required=True)
    parser.add_argument("--date", type=date.fromisoformat)
    parser.add_argument("--tool")
    parser.add_argument("--model")
    args = parser.parse_args()
    if not re.fullmatch(r"[a-z0-9]+(?:[-_][a-z0-9]+)*", args.asset) or args.episode < 1:
        parser.error("expected a lower-case slug and positive episode")
    if args.asset in RESERVED:
        parser.error("asset ID reserved for provenance, choose a different slug")
    fields = dict(source=args.source, maker=args.by.strip(), licence=args.licence.strip())
    if args.source == "generated":
        fields.update(tool=(args.tool or "").strip(), model=(args.model or "").strip())
    if not all(fields.values()):
        parser.error("missing credit, licence or generation details")
    folder = Path("img") / f"e{args.episode}"
    target = args.title / "assets" / folder / f"{args.asset}.webp"
    sidecar = args.title / "provenance" / folder / f"{args.asset}.asset.toml"
    try:
        verifier = Path(__file__).resolve().parents[3] / "P36.23/tools/art/lock.py"
        fields["lock_sha256"] = runpy.run_path(str(verifier))["verify"]()
        if args.file.resolve() in (target.resolve(), sidecar.resolve()):
            parser.error("use a separate original")
        with args.file.open("rb") as handle:
            stamp = args.date or datetime.fromtimestamp(os.fstat(handle.fileno()).st_mtime, timezone.utc).date()
            raw = handle.read()
        data, next_bytes = encode(raw)
        fields.update(date=stamp.isoformat(), input_sha256=hashlib.sha256(raw).hexdigest(),
                      output_sha256=hashlib.sha256(data).hexdigest())
        text = "".join(f"{k} = {json.dumps(v, ensure_ascii=False)}\n" for k, v in fields.items())
        if "\x7f" in text:
            parser.error("invalid credit character")
        publish(target, data, sidecar, text.encode())
        print(json.dumps(dict(path=target.relative_to(args.title).as_posix(), kind="image",
                              size=len(data), sha256=fields["output_sha256"], nextStepBytes=next_bytes)))
    except (ValueError, OSError, ImageCms.PyCMSError, Image.DecompressionBombError, SyntaxError) as exc:
        parser.error(str(exc))


if __name__ == "__main__":
    main()
