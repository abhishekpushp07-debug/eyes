"""Export a synthetic title into a new standalone folder using the standard episode suffix."""

import argparse
from pathlib import Path
import re
import shutil


def export(source: Path, dest: Path) -> None:
    if dest.exists():
        raise FileExistsError(dest)
    season = dest / "seasons/s1"
    season.mkdir(parents=True)
    shutil.copyfile(source / "cast.toml", dest / "cast.toml")
    manifest = (source / "title.toml").read_text(encoding="utf-8")
    for episode in sorted((source / "seasons/s1").glob("e*.story")):
        if not re.fullmatch(r"e[1-9][0-9]*\.story", episode.name):
            raise ValueError(episode.name)
        name = episode.with_suffix(".txt").name
        shutil.copyfile(episode, season / name)
        manifest = manifest.replace(f'"{episode.name}"', f'"{name}"')
    (dest / "title.toml").write_text(manifest, encoding="utf-8")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("fixture", choices=["mini", "template"])
    cli.add_argument("destination", type=Path)
    args = cli.parse_args()
    root = Path(__file__).resolve().parents[1] / "titles"
    if args.destination.resolve().is_relative_to(root):
        cli.error("Use an empty location outside the protected title tree.")
    export(root / ("_fixtures/mini" if args.fixture == "mini" else "_template"), args.destination)
