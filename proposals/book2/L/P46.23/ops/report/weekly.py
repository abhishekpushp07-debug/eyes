"""Private weekly page from daily counts and a separate local script line index."""

import argparse
import json
import os
from collections import Counter, defaultdict
from html import escape
from pathlib import Path
from tempfile import NamedTemporaryFile

# Integer seconds, matching EventMapper.
LOW = (0, 5, 15, 30, 60, 120, 300, 900)


def read_input(path):
    def unique(pairs):
        values = dict(pairs)
        if len(values) != len(pairs):
            raise ValueError("Duplicate input field")
        return values

    return json.loads(path.read_text("utf-8"), object_pairs_hook=unique)


def count(n):
    if type(n) is not int or n < 0:
        raise ValueError("Invalid count")
    return n


def number_key(key, low=1, high=4095):
    # JSON object keys must be the canonical decimal IDs emitted by the collector.
    n = int(key)
    if str(n) != key or not low <= n <= high:
        raise ValueError("Invalid aggregate key")
    return n


def bins(values, size):
    if not isinstance(values, list) or len(values) != size:
        raise ValueError("Unexpected histogram")
    return Counter({i: count(v) for i, v in enumerate(values)})


def median_range(hist):
    n = hist.total()
    if not n:
        return "—"

    def bucket(rank):
        for i in range(len(LOW)):
            rank -= hist[i]
            if rank < 0:
                return i
        raise ValueError("Invalid duration")

    a, b = bucket((n - 1) // 2), bucket(n // 2)
    low = (LOW[a] + LOW[b]) / 2
    if b == 7:
        return f"≥{low:g} s"
    high = (LOW[a + 1] + LOW[b + 1]) / 2 - 1
    return f"{low:g}–{high:g} s"


def table(label, columns, rows):
    head = "".join(f"<th>{col}</th>" for col in columns)
    body = "".join("<tr>" + "".join(f"<td>{escape(str(x))}</td>" for x in row) + "</tr>" for row in rows)
    if not body:
        return f"<h2>{label}</h2><p>Unavailable</p>"
    return f"<h2>{label}</h2><table><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table>"


def render(week, index):
    start = count(week["firstDay"])
    scope = (week["title"], count(week["titleVersion"]))
    if scope != (index["title"], count(index["titleVersion"])):
        raise ValueError("Structure version mismatch")
    for key in index["questions"]:
        episode, question = key.split(".")
        number_key(episode, 1, 255)
        number_key(question)
    seen = set()
    lengths, hints, votes = (defaultdict(Counter) for _ in range(3))
    for row in week["daily"]:
        day, ep = count(row["day"]), count(row["episode"])
        if (row["title"], count(row["titleVersion"])) != scope:
            raise ValueError("Wrong aggregate version")
        if not start <= day < start + 7 or not 1 <= ep <= 255:
            raise ValueError("Wrong week or episode")
        if (day, ep) in seen:
            raise ValueError("Duplicate daily snapshot")
        seen.add((day, ep))
        lengths[ep].update(bins(row["lengths"], 8))
        for key, question in row["questions"].items():
            hist = bins(question["hintSteps"], 16)
            if hist.total() != count(question["answered"]):
                raise ValueError("Inconsistent hint counts")
            hints[ep, number_key(key)].update(hist)
        for key, options in row["decisions"].items():
            votes[ep, number_key(key)].update({number_key(i, 0, 255): count(n) for i, n in options.items()})

    episodes = []
    stops = week.get("stops", {})
    for ep in sorted(lengths.keys() | {number_key(k, 1, 255) for k in stops}):
        finished = lengths[ep].total()
        began, detail = "Unavailable", "Unavailable"
        if str(ep) in stops:
            items = sorted((number_key(q), count(n)) for q, n in stops[str(ep)].items())
            began = finished + sum(n for _, n in items)
            detail = ", ".join(f"Q{q} × {n}" for q, n in items) or "0"
        episodes.append((ep, began, finished, detail, median_range(lengths[ep])))

    ranking = []
    for (ep, q), hist in hints.items():
        item = index["questions"][f"{ep}.{q}"]
        last, line = count(item["lastStep"]), count(item["line"])
        if last > 15 or not line or any(n and i > last for i, n in hist.items()):
            raise ValueError("Inconsistent structure map")
        if last and hist[last]:
            ranking.append((hist[last], ep, q, line))
    ranking.sort(key=lambda r: (-r[0], r[1], r[2]))
    choices = [(ep, q, ", ".join(f"#{i} × {n}" for i, n in sorted(split.items())))
               for (ep, q), split in sorted(votes.items())]
    sessions = []
    for version, counts in sorted(week.get("sessions", {}).items()):
        total, crashed = count(counts["total"]), count(counts["crashed"])
        if crashed > total:
            raise ValueError("Invalid session totals")
        free = total - crashed
        sessions.append((version, free, total, f"{free / total:.1%}" if total else "—"))
    supplied = week.get("groups", [])
    if not isinstance(supplied, list):
        raise ValueError("Expected a list of crash groups")
    groups = []
    for group in supplied:
        if not count(group["count"]):
            continue
        frames = group["frames"]
        if (not isinstance(frames, (list, tuple)) or not 1 <= len(frames) <= 2
                or not all(isinstance(frame, str) and frame.strip() for frame in frames)):
            raise ValueError("Expected one or two restored frames")
        groups.append(group)
    groups.sort(key=lambda g: -g["count"])
    return "".join([
        '<!doctype html><html lang="en"><meta charset="utf-8">',
        """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">""",
        "<title>Private weekly review</title><style>body{max-width:58rem;margin:3em auto;padding:0 1rem;",
        "font:16px/1.5 system-ui;color:#202840}h2{margin:1.6em 0 .3em}table{width:100%;border-collapse:collapse}",
        "td,th{text-align:left;padding:.45em;border-bottom:1px solid #ccd2dd;overflow-wrap:anywhere}",
        "th{background:#edf1fa}tr{break-inside:avoid}</style><body>",
        f"<header>Private · Owner and writer only · Days {start}–{start + 6}</header>",
        f"<h1>{escape(scope[0])} · Version {scope[1]}</h1>",
        "<p>Counts are recorded runs. Median bounds reflect time buckets. Missing evidence is unavailable.</p>",
        table("Episode funnel", ["Episode", "Began", "Finished", "Stopped at", "Median duration"], episodes),
        table("Last hint · Top ten", ["Uses", "Episode", "Question", "Script line"], ranking[:10]),
        table("Choice splits", ["Episode", "Question", "Option × votes"], choices),
        table("Crash-free sessions", ["App version", "Crash-free", "Sessions", "Share"], sessions),
        table("Largest crash groups", ["Reports", "Frames"],
              [(g["count"], " → ".join(g["frames"])) for g in groups[:10]]),
        "</body></html>",
    ])


def write_report(week, index, output=Path("build/weekly.html")):
    root = Path.cwd()
    dest = Path(output).absolute()
    folder = root / "build"
    if (dest != folder / "weekly.html" or folder.is_symlink() or dest.is_symlink()
            or {"docs", "titles", "title"} & {p.casefold() for p in root.parts}):
        raise ValueError("Use build/weekly.html from the project root")
    page = render(week, index)
    folder.mkdir(exist_ok=True)
    with NamedTemporaryFile(dir=folder, mode="w", encoding="utf-8", delete=False) as tmp:
        try:
            tmp.write(page)
            tmp.close()
            os.replace(tmp.name, dest)
        finally:
            Path(tmp.name).unlink(missing_ok=True)
    return dest


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("week", type=Path)
    parser.add_argument("index", type=Path)
    args = parser.parse_args()
    try:
        write_report(read_input(args.week), read_input(args.index))
    except (ValueError, KeyError, TypeError, AttributeError, OSError, OverflowError, RecursionError):
        parser.error("Check the weekly counts, local index and private build destination")
