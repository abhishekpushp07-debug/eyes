"""Rebuild the three original Chapter 1 downloads in a local branch checkout."""
import hashlib
from pathlib import Path
import tempfile
import sys

ROOT = Path(__file__).resolve().parent
FILES = {
    "HTML": ("Tareekh-01-Aftercut.html", 5, "52881941c1acfa27b21cc4d5a552a424d46146a4f94ae0baa9f27daee74ff0a1"),
    "Play": ("Tareekh-01-Aftercut-Play.zip", 4, "d92c65565657a55c79105e9e4476315052f063fd3c4fd34d946b8a276b8dff06"),
    "Build": ("Tareekh-01-Aftercut-Build.zip", 8, "40d6d4a1cbe7f13d7dfe2bda89a51bc95d81d0b0b7b892b770c436794281781b"),
}


def restore(key):
    name, count, expected = FILES[key]
    output = ROOT / name
    if output.exists():
        if hashlib.sha256(output.read_bytes()).hexdigest() == expected:
            print("Already verified", name)
            return
        raise SystemExit(f"{name} already exists with different contents. Move it first.")
    digest = hashlib.sha256()
    with tempfile.NamedTemporaryFile(dir=ROOT, delete=False) as handle:
        tmp = Path(handle.name)
    try:
        with tmp.open('wb') as target:
            for i in range(1, count + 1):
                part = ROOT / 'parts' / key / f'{name}.{i:03d}'
                if not part.exists():
                    raise SystemExit(f"Missing file {part}")
                data = part.read_bytes()
                target.write(data)
                digest.update(data)
        if digest.hexdigest() != expected:
            raise SystemExit(f"Verification failed for {name}. Download all parts again.")
        tmp.rename(output)
        print('Verified', name)
    finally:
        if tmp.exists():
            tmp.unlink()


if __name__ == '__main__':
    for selection in sys.argv[1:] or FILES:
        if selection not in FILES:
            raise SystemExit('Use python3 restore.py [HTML] [Play] [Build]')
        restore(selection)
