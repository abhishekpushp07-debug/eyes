"""Verify the offline Pillow wheel before image intake."""
import argparse
import hashlib
import tomllib
from pathlib import Path

import PIL
from PIL import features

LOCK = Path(__file__).with_name("tools.lock")


def measured():
    root = Path(PIL.__file__).resolve().parent
    libs = root.parent / "pillow.libs"
    encoder = [*root.glob("_webp*.so"), *libs.glob("libwebp*.so*"), *libs.glob("libsharpyuv*.so*")]
    if not any(p.name.startswith("libwebp-") for p in encoder):
        raise ValueError("encoder missing: restore the pinned Pillow wheel with bundled WebP")
    files = [*root.glob("*.py"), *root.glob("*.so"), *libs.glob("*.so*")]

    def fingerprint(paths):
        digest = hashlib.sha256()
        for path in sorted(paths):
            digest.update(path.relative_to(root.parent).as_posix().encode() + b"\0")
            with path.open("rb") as stream:
                digest.update(hashlib.file_digest(stream, "sha256").digest())
        return digest.hexdigest()

    return {
        "encoder": {"version": features.version("webp"), "sha256": fingerprint(encoder)},
        "pillow": {"version": PIL.__version__, "sha256": fingerprint(set(files).difference(encoder))},
    }


def verify(path=LOCK):
    raw = path.read_bytes()
    pins = tomllib.loads(raw.decode())
    if pins.get("scope") != "image-only" or pins.get("depth") != "disabled":
        raise ValueError("depth weights are unavailable: use the reviewed image-only lock")
    if set(pins) != {"scope", "depth", "encoder", "pillow"}:
        raise ValueError("restore the complete reviewed tools.lock")
    for tool, actual in measured().items():
        pin = pins[tool]
        if pin != actual:
            version = pin.get("version") if isinstance(pin, dict) else None
            raise ValueError(f"{tool} differs from {version}: restore the pinned Pillow wheel per README.md")
    return hashlib.sha256(raw).hexdigest()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--verify", required=True, action="store_true")
    parser.parse_args()
    try:
        print("image-only", verify())
    except (ValueError, OSError) as error:
        parser.error(str(error))
