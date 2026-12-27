"""Match the raw release pack bytes read by the shippingSeason JVM producer."""
import hashlib
import json
from pathlib import Path
import re
import zlib


_LIMIT = 4 * 1024 * 1024
_HEADER = b"STPK\x01" + bytes.fromhex("1f8b08000000000000ff")
_SLUG = re.compile(r"[a-z0-9]+(?:-[a-z0-9]+)*")


def _require(valid):
    if not valid:
        raise ValueError


def _unique(pairs):
    obj = dict(pairs)
    _require(len(obj) == len(pairs))
    return obj


def _json(raw):
    return json.loads(raw.decode("utf-8"), object_pairs_hook=_unique)


def _open(path):
    _require(path.is_file() and path.resolve(strict=True) == path.absolute())
    return path.open("rb")


def _read(path):
    with _open(path) as stream:
        raw = stream.read(_LIMIT + 1)
    _require(0 < len(raw) <= _LIMIT)
    return raw


def _episodes(raw, selected):
    # PackHeader.kt V1. zlib checks CRC and ISIZE. Require exactly one bounded member.
    size = int.from_bytes(raw[-4:], "little")
    _require(raw.startswith(_HEADER) and 0 < size <= _LIMIT)
    member = zlib.decompressobj(16 + zlib.MAX_WBITS)
    payload = member.decompress(raw[5:], size + 1)
    _require(member.eof and not member.unused_data and not member.unconsumed_tail and len(payload) == size)
    title = _json(payload)
    manifest = title["manifest"]
    _require(title["release"] is True and manifest["id"] == selected)
    _require(isinstance(manifest["seasons"], list))
    seasons, paths = set(), []
    for season in manifest["seasons"]:
        name = season["id"]
        _require(len(name) <= 48 and _SLUG.fullmatch(name) and name not in seasons)
        seasons.add(name)
        episodes = season["episodes"]
        _require(isinstance(episodes, list))
        # The simulator resets carry at a season boundary. Empty seasons add no packs.
        _require(not episodes or not paths)
        for expected, entry in enumerate(episodes, start=1):
            number = entry["number"]
            _require(type(number) is int and number == expected)
            paths.append(f"{name}/e{number:02}.pack")
    _require(len(paths) == len(set(paths)) == 6)
    return paths


def _pack_names(folder):
    # Release files live at the root or one level below it. Never follow a link.
    for path in folder.iterdir():
        _require(not path.is_symlink())
        for leaf in path.iterdir() if path.is_dir() else (path,):
            _require(not leaf.is_symlink() and leaf.is_file())
            if leaf.name.lower().endswith(".pack"):
                yield leaf.relative_to(folder).as_posix()


def selected_packs(root: Path) -> dict[str, str]:
    """Map archive paths to digests in title and manifest order."""
    try:
        with _open(root / "script/model/src/test/fixtures/catalog-ids.txt") as stream:
            selected = stream.readline(51).removesuffix(b"\n").removesuffix(b"\r").decode("ascii")
        _require(len(selected) <= 48 and _SLUG.fullmatch(selected))
        folder = root / "build/releaseTitles" / selected
        index = _json(_read(folder / "index.json"))
        _require(index["title"] == selected and isinstance(index["files"], list))
        entries = _unique([(item["path"], item) for item in index["files"]])
        title = _read(folder / "title.pack")
        order = ["title.pack", *_episodes(title, selected)]
        _require(set(_pack_names(folder)) == set(order))
        for name in entries:
            _require(name in order or name == "catalog.days" or re.fullmatch(r"assets/[a-f0-9]{64}", name))
        digests = {}
        for name in order:
            row = entries[name]
            raw = title if name == "title.pack" else _read(folder / name)
            digest = hashlib.sha256(raw).hexdigest()
            _require(type(row["size"]) is int and row["size"] == len(raw) and row["sha256"] == digest)
            digests[f"assets/titles/{selected}/{name}"] = digest
        return digests
    except (OSError, ValueError, TypeError, KeyError, RuntimeError, zlib.error):
        raise ValueError("Invalid campaign pack inventory") from None
