"""Offline postprocessing of an aligned, full-size inverse-depth prediction."""
import argparse
from base64 import b64encode
from io import BytesIO
from pathlib import Path
from tempfile import TemporaryDirectory

from PIL import Image, ImageFilter


def png(image):
    buffer = BytesIO()
    image.save(buffer, format="PNG")
    return buffer.getvalue()


def export(image, prediction, destination):
    with Image.open(image) as source, Image.open(prediction) as plane:
        if any(n < 2 or n > 2048 or n % 2 for n in source.size):
            raise ValueError("expected even intake dimensions from 2 to 2048")
        if plane.size != source.size or plane.mode != "L" or plane.format != "PNG":
            raise ValueError("expected an aligned grayscale PNG decoded to L with white near")
        if any(getattr(im, "n_frames", 1) != 1 or im.getexif().get(274, 1) != 1 for im in (source, plane)):
            raise ValueError("use single frames in upright orientation")
        if "transparency" in plane.info:
            raise ValueError("depth must be opaque")
        size = tuple(n // 2 for n in source.size)
        reduced = plane.resize(size, Image.Resampling.BOX).filter(ImageFilter.GaussianBlur(0.7))
        # Rebuild from pixels only. Do not embed input metadata in either output.
        depth = png(Image.frombytes("L", size, reduced.tobytes()))
        photo = png(Image.frombytes("RGBA", source.size, source.convert("RGBA").tobytes()))

    page = Path(__file__).with_name("depth_preview.html").read_text(encoding="utf-8")
    page = page.replace("@PHOTO@", b64encode(photo).decode()).replace("@MAP@", b64encode(depth).decode())
    destination = Path(destination)
    if destination.exists():
        raise FileExistsError("choose a new output directory")
    with TemporaryDirectory(dir=destination.parent) as scratch:
        bundle = Path(scratch) / "bundle"
        bundle.mkdir()
        (bundle / "depth.png").write_bytes(depth)
        (bundle / "preview.html").write_text(page, encoding="utf-8")
        bundle.rename(destination)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image", type=Path)
    parser.add_argument("--near-white", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    args = parser.parse_args()
    try:
        export(args.image, args.near_white, args.out)
    except (OSError, ValueError, Image.DecompressionBombError) as error:
        parser.error(str(error))
