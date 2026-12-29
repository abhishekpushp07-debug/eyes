#!/usr/bin/env python3
"""What an episode cost, added up from the records beside its files. Nothing is guessed: unknown stays unknown.

    python3 tools/gold/price.py <folder with *.asset.toml> [--needs needs.toml] [--out build/price.html]

Beside every finished file lies `<name>.asset.toml`. A file without one counts as unknown. Whoever spent something writes it
down there:

    [cost]
    hours = 2.5          # work by hand
    tries = 4            # how many were made for the one that was kept
    seconds = 12.5       # of film, sound or voice that a machine generated for it, the thrown away ones too
    money = "412.50"     # as a text, so that no paisa is lost
    currency = "INR"

`--needs` names what other episodes ask for: a table for each episode, kind = how many.
"""
import argparse
from collections import defaultdict
from decimal import ROUND_CEILING, ROUND_FLOOR, Decimal, InvalidOperation
from html import escape
from pathlib import Path
import sys
import tomllib

FIELDS = ("hours", "tries", "seconds", "money")
KINDS = {"mp4": "film", "webp": "picture", "ogg": "sound", "glb": "object", "toml": "paper"}
RECORD = ".asset.toml"
DEAREST = 10
FEW = 4


class Refused(Exception):
    """One plain sentence for the person who wrote the record."""


def number(record, field, path):
    value = record.get(field)
    if value is None:
        return None
    try:
        found = Decimal(value if field == "money" and isinstance(value, str) else str(value))
    except InvalidOperation:
        raise Refused(f"{path}: {field} is not a number") from None
    if field == "money" and not isinstance(value, str):
        raise Refused(f'{path}: write money as a text, "12.50"')
    if not found.is_finite() or found < 0 or (field == "money" and found != round(found, 2)):
        raise Refused(f"{path}: {field} cannot be {value}")
    return found


def read(folder):
    """One row for each thing: name, kind, bytes and what is known of its cost. A file nobody has a record for is a row too."""
    rows, seen, parts = {}, set(), []
    for path in sorted(Path(folder).rglob("*" + RECORD)):
        name = path.name.removesuffix(RECORD)
        files = [f for f in path.parent.iterdir() if f.name.startswith(name + ".") and f != path]
        seen.update(files)
        told = tomllib.loads(path.read_text("utf-8"))
        rows[path] = row(name, files, told, path)
        if "part_of" in told:
            parts.append((path, told["part_of"]))
    for path, whole in parts:
        # A poster is paid for with its film: its bytes count there, and it is no picture of its own.
        owner = next((up / whole for up in path.parents if (up / whole).is_file()), None)
        kept = owner and rows.get(owner.with_name(owner.name.partition(".")[0] + RECORD))
        if not kept or owner.parent == path.parent:
            raise Refused(f"{path}: there is no {whole} with a record")
        kept["bytes"] += rows.pop(path)["bytes"]
    alone = defaultdict(list)
    for file in sorted(Path(folder).rglob("*.*")):
        if file.suffix[1:] in KINDS and file not in seen and not file.name.endswith(RECORD):
            alone[file.parent / file.name.partition(".")[0]].append(file)
    return [*rows.values()] + [row(path.name, files, {}, path) for path, files in alone.items()]


def row(name, files, told, path):
    kind = told.get("kind") or next((KINDS[f.suffix[1:]] for f in sorted(files) if f.suffix[1:] in KINDS), "other")
    cost = told.get("cost", {})
    found = {"name": name, "kind": kind, "bytes": sum(f.stat().st_size for f in files),
             **{field: number(cost, field, path) for field in FIELDS}, "currency": cost.get("currency")}
    if found["money"] and not found["currency"]:
        raise Refused(f"{path}: money needs its currency")
    return found


def add(rows):
    """Sums of what is known, money by currency, and how many rows say nothing about it."""
    money = defaultdict(Decimal)
    for row in rows:
        if row["money"]:
            money[row["currency"]] += row["money"]
    return {"files": len(rows), "bytes": sum(row["bytes"] for row in rows), "money": dict(sorted(money.items())),
            **{field: sum((row[field] or 0 for row in rows), Decimal()) for field in ("hours", "seconds")},
            "thrown": sum((row["tries"] - 1 for row in rows if row["tries"]), Decimal()),
            "unknown": {field: sum(row[field] is None for row in rows) for field in FIELDS}}


def middle(values):
    """The span in which one more of its kind will probably fall: without the odd ones, once there are enough."""
    ordered = sorted(values)
    cut = len(ordered) // 4 if len(ordered) >= FEW else 0
    return ordered[cut], ordered[-1 - cut]


def season(rows, needs):
    """For each episode the span of money by currency, and the kinds with fewer than two known costs, which make no span."""
    known, asked = defaultdict(list), {}
    for row in rows:
        if row["money"] is not None:
            known[row["kind"]].append((row["currency"], row["money"]))
    for episode, wants in needs.items():
        spans, blind = defaultdict(lambda: [Decimal(), Decimal()]), []
        for kind, count in wants.items():
            if count and len(known[kind]) < 2:
                blind.append(kind)
                continue
            for currency in {name for name, spent in known[kind] if spent}:
                # Each thing was paid once: what cost rupees, or nothing, cost no dollars.
                low, high = middle([spent if name == currency else Decimal() for name, spent in known[kind]])
                spans[currency][0] += low * count
                spans[currency][1] += high * count
        asked[episode] = {k: tuple(spans[k]) for k in sorted(spans) if spans[k][1]}, blind
    return asked


def sums(money):
    return " + ".join(f"{value:,.2f} {currency}" for currency, value in money.items()) or "0"


def known(total, field, text):
    """The sum as a person may believe it: unknown when nobody wrote any of it down, at least when somebody did not."""
    missing = total["unknown"][field]
    return "unknown" if missing == total["files"] else f"at least {text}" if missing else str(text)


def span(low, high, currency):
    return f"{low.to_integral_value(ROUND_FLOOR):,} to {high.to_integral_value(ROUND_CEILING):,} {currency}"


def table(head, lines):
    cells = lambda tag, row: "<tr>" + "".join(f"<{tag}>{escape(str(cell))}</{tag}>" for cell in row) + "</tr>"
    return "<table>" + cells("th", head) + "".join(cells("td", line) for line in lines) + "</table>"


def page(rows, needs):
    total = add(rows)
    least = {field: "at least " if missing else "" for field, missing in total["unknown"].items()}
    kinds = {kind: add([r for r in rows if r["kind"] == kind]) for kind in sorted({r["kind"] for r in rows})}
    dearest = [r for currency in total["money"] for r in
               sorted((r for r in rows if r["money"] and r["currency"] == currency), key=lambda r: -r["money"])[:DEAREST]]
    parts = [f"<h1>{least['money']}{escape(sums(total['money']))}</h1>",
             f"<p>{total['files']} files, {total['bytes'] / 1e6:.1f} MB, {least['hours']}{total['hours']} hours by hand, "
             f"{least['seconds']}{total['seconds']} generated seconds, "
             f"{least['tries']}{total['thrown']} tries thrown away.</p>",
             table(("kind", "files", "MB", "hours", "money"),
                   [(k, t["files"], f"{t['bytes'] / 1e6:.1f}", known(t, "hours", t["hours"]), known(t, "money", sums(t["money"])))
                    for k, t in kinds.items()])]
    silent = {field: [r["name"] for r in rows if r[field] is None] for field in FIELDS}
    for field, names in silent.items():
        if names:
            shown = ", ".join(names[:DEAREST]) + (f" and {len(names) - DEAREST} more" if len(names) > DEAREST else "")
            parts.append(f"<p><b>Nobody wrote down {field}</b> for {len(names)}: {escape(shown)}</p>")
    if dearest:
        parts += ["<h2>The dearest</h2>", table(("name", "kind", "money"),
                                                [(r["name"], r["kind"], sums({r["currency"]: r["money"]})) for r in dearest])]
    if needs:
        lines = [(episode, ("more than " if blind and spans else "") +
                  (" + ".join(span(low, high, c) for c, (low, high) in spans.items()) or ("unknown" if blind else "0")),
                  ", ".join(blind)) for episode, (spans, blind) in season(rows, needs).items()]
        parts += ["<h2>The other episodes, if they cost what these did</h2>", table(("episode", "money", "too little known of"), lines)]
    style = ("body{font:16px/1.5 system-ui;margin:24px auto;max-width:640px;padding:0 16px;color-scheme:light dark}"
             "table{border-collapse:collapse;width:100%;margin:16px 0}td,th{text-align:left;padding:6px 8px;"
             "border-bottom:1px solid #8885;font-variant-numeric:tabular-nums}h1{line-height:1.2}")
    return ("<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'>"
            f"<title>What it cost</title><style>{style}</style>" + "".join(parts) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("folder", type=Path)
    parser.add_argument("--needs", type=Path)
    parser.add_argument("--out", type=Path, default=Path("build/price.html"))
    options = parser.parse_args()
    try:
        rows = read(options.folder)
        needs = tomllib.loads(options.needs.read_text("utf-8")) if options.needs else {}
        text = page(rows, needs)
    except (Refused, OSError, tomllib.TOMLDecodeError) as fault:
        sys.exit(str(fault))
    options.out.parent.mkdir(parents=True, exist_ok=True)
    options.out.write_text(text, "utf-8")
    total = add(rows)
    least = "at least " if total["unknown"]["money"] else ""
    print(f"{total['files']} files, {least}{sums(total['money'])}; nobody wrote down {total['unknown']}; {options.out}")


if __name__ == "__main__":
    main()
