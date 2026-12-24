"""V5 story book PDF -> markdown source (pandoc markdown). Usage: pdf2md.py in.pdf out.md [first_page]"""
import re, sys, collections
import pdfplumber

RED = (0.67, 0.21, 0.13)
L, R = 48, 617


def col(c):
    c = c.get("non_stroking_color")
    return tuple(round(x, 2) for x in c) if isinstance(c, (list, tuple)) else (c,)


def style(w):
    f = w["fontname"].split("+")[-1]
    return f, round(w["size"], 1), w["ncol"]


def words_of(page):
    ws = page.extract_words(x_tolerance=1.5, y_tolerance=2, keep_blank_chars=False, extra_attrs=["fontname", "size"])
    chars = {(round(c["x0"], 1), round(c["top"], 1)): c for c in page.chars}
    for w in ws:
        c = chars.get((round(w["x0"], 1), round(w["top"], 1)))
        w["ncol"] = col(c) if c else (0,)
        w["bold"] = "Bold" in w["fontname"]
        w["red"] = w["ncol"][:1] == (0.67,)
        w["font"] = w["fontname"].split("+")[-1].split("-")[0]
    return ws


def lines_of(ws, gap=None):
    """group words to visual lines; returns list of lists sorted by top then x0"""
    ws = sorted(ws, key=lambda w: (round(w["top"]), w["x0"]))
    out = []
    for w in ws:
        mid = (w["top"] + w["bottom"]) / 2
        for ln in reversed(out[-6:]):
            if ln[0]["top"] - 1 <= mid <= ln[0]["bottom"] + 1:
                ln.append(w)
                break
        else:
            out.append([w])
    for ln in out:
        ln.sort(key=lambda w: w["x0"])
    out.sort(key=lambda ln: ln[0]["top"])
    return out


def text(ws, plain=False):
    """words -> string with **bold** runs"""
    s, run = [], None
    for w in ws:
        b = w["bold"] and not plain
        t = w["text"].replace("|", "\\|").replace("*", "\\*") if not plain else w["text"]
        if b != run:
            if run:
                s[-1] += "**"
            if b:
                t = "**" + t
            run = b
        s.append(t)
    if run:
        s[-1] += "**"
    return " ".join(s).replace("** **", " ")


def cell(ws):
    ws = sorted(ws, key=lambda w: (round(w["top"]), w["x0"]))
    return " ".join(text(ln) for ln in lines_of(ws)).replace("** **", " ")


def convert(path, first=3):
    pdf = pdfplumber.open(path)
    out, section, pend = [], None, None  # pend: open table (head, rows) to merge across pages
    for pn, page in enumerate(pdf.pages, 1):
        if pn < first:
            continue
        ws = words_of(page)
        head = [w for w in ws if w["top"] < 40]
        sec = " ".join(w["text"] for w in sorted(head, key=lambda w: w["x0"]) if w["x0"] > 300)
        ws = [w for w in ws if 40 <= w["top"] and w["bottom"] < 868]
        if sec and sec != section:
            section = sec
            out.append(("sec", sec))
        rects = [r for r in page.rects if r["x1"] - r["x0"] > 400 and r["bottom"] - r["top"] < 400]
        heads = [r for r in rects if col(r)[:1] == (0.2,)]
        bars = [r for r in rects if col(r)[:1] == (0.97,) and any(abs(q["top"] - r["top"]) < 1 and q["x1"] - q["x0"] < 6 for q in page.rects)]
        zebra = [r for r in rects if col(r)[:1] == (0.97,) and r not in bars]
        bullets = [r for r in page.rects if r["x1"] - r["x0"] < 6 and r["bottom"] - r["top"] < 6]
        rules = sorted({round(l["top"], 1) for l in page.lines if l["x1"] - l["x0"] > 300})
        bounds = sorted(set(rules) | {round(r["top"], 1) for r in zebra} | {round(r["bottom"], 1) for r in zebra} | {round(r["bottom"], 1) for r in heads} | {round(r["bottom"], 1) for r in bars})
        # --- items in vertical order
        items = []  # (top, kind, payload)
        used = set()

        def inside(y0, y1):
            return [w for w in ws if id(w) not in used and w["top"] >= y0 - 1.5 and w["bottom"] <= y1 + 1.5]

        for r in heads:
            hw = inside(r["top"], r["bottom"])
            used.update(id(w) for w in hw)
            items.append((r["top"], "thead", hw))
        for r in bars:
            hw = inside(r["top"], r["bottom"])
            used.update(id(w) for w in hw)
            items.append((r["top"], "bar", hw))
        # rows between consecutive bounds, only non-body fonts
        for a, b in zip(bounds, bounds[1:]):
            rw = inside(a, b)
            if not rw or b - a > 330:
                continue
            body = [w for w in rw if abs(w["size"] - 11.2) < 0.06 or w["font"] == "Lora"]
            if len(body) > len(rw) / 2:
                continue
            tops, bots = min(w["top"] for w in rw), max(w["bottom"] for w in rw)
            if tops - a > 16 or b - bots > 16:
                continue
            used.update(id(w) for w in rw)
            items.append((a, "row", rw))
        rest = [w for w in ws if id(w) not in used]
        for ln in lines_of(rest):
            items.append((ln[0]["top"], "line", ln))
        items.sort(key=lambda x: x[0])
        # --- walk
        para = None  # dict(kind, words, last_bottom, x0)

        def flush():
            nonlocal para
            if para:
                out.append((para["kind"], para["words"], para.get("mark")))
            para = None

        cols = None
        for top, kind, payload in items:
            if kind in ("thead", "bar", "row"):
                flush()
            if kind == "thead":
                # column starts from header fragments
                starts = []
                for ln in lines_of(payload):
                    prev = None
                    for w in ln:
                        if prev is None or w["x0"] - prev > 11:
                            starts.append(w["x0"])
                        prev = w["x1"]
                starts.sort()
                cols = []
                for s in starts:
                    if not cols or s - cols[-1] > 6:
                        cols.append(s)
                hd = [cell([w for w in payload if cols[i] - 2 <= w["x0"] and (i + 1 == len(cols) or w["x0"] < cols[i + 1] - 2)]) for i in range(len(cols))]
                hd = [h.replace("**", "") for h in hd]
                last = next((x for x in reversed(out) if x[0] != "pagebreak"), None)
                if last and last[0] == "table" and last[1] == hd and last[3] != pn:
                    pend = last
                    pend[3] = pn
                else:
                    pend = ["table", hd, [], pn]
                    out.append(pend)
            elif kind == "bar":
                cols = None
                t = [w for w in payload if w["font"] != "DMMono"]
                pend = ["card", text(t, plain=True), [], pn]
                out.append(pend)
            elif kind == "row":
                if pend is None or (pend[0] == "table" and cols is None):
                    pend = ["card", "", [], pn]
                    out.append(pend)
                if pend[0] == "table":
                    r = [cell([w for w in payload if cols[i] - 2 <= w["x0"] and (i + 1 == len(cols) or w["x0"] < cols[i + 1] - 2)]) for i in range(len(cols))]
                    stray = [w for w in payload if w["x0"] < cols[0] - 2]
                    if stray:
                        r[0] = cell(stray) + " " + r[0]
                    pend[2].append(r)
                else:
                    lab = [w for w in payload if w["bold"] and w["size"] < 10.5 and w["x0"] < 200 and w["ncol"][:1] in ((0.33,), (0.67,))]
                    val = [w for w in payload if not any(w is q for q in lab)]
                    starts = []
                    for ln in lines_of(lab):
                        if not starts or ln[0]["top"] - prevtop > 15.5:
                            starts.append(ln[0]["top"] - 3)
                        prevtop = ln[0]["top"]
                    starts = (starts or [0]) + [1e9]
                    starts[0] = -1
                    for gi in range(len(starts) - 1):
                        lw = sorted([w for w in lab if starts[gi] <= w["top"] < starts[gi + 1]], key=lambda w: (round(w["top"]), w["x0"]))
                        vw = [w for w in val if starts[gi] <= w["top"] < starts[gi + 1]]
                        lt = text(lw, plain=True)
                        if not lt and pend[2]:
                            pend[2][-1][1] += " " + cell(vw)
                        else:
                            pend[2].append([lt, cell(vw), any(w["red"] for w in lw)])
            else:
                ln = payload
                pend = None if kind == "line" and not (ln[0]["font"] == "DMSans" and abs(ln[0]["size"] - 11.2) > 0.06 and ln[0]["size"] < 12.3 and False) else pend
                f, sz = ln[0]["font"], ln[0]["size"]
                if f == "Lora" and sz > 17.5 or (f == "DMSans" and ln[0]["bold"] and (sz > 15.5 or abs(sz - 12.2) < 0.06) and all(w["bold"] for w in ln)):
                    flush()
                    lvl = 2 if sz > 21 else 3 if f == "Lora" else 4 if sz > 15.5 else 5
                    if out and out[-1][0] == "h" and out[-1][2] == lvl and out[-1][3] == pn and top - out[-1][4] < sz * 1.6:
                        out[-1][1] += " " + text(ln, plain=True)
                        out[-1][4] = top
                    else:
                        out.append(["h", text(ln, plain=True), lvl, pn, top])
                    continue
                bul = any(abs((b["top"] + b["bottom"]) / 2 - (ln[0]["top"] + ln[0]["bottom"]) / 2) < 5 for b in bullets)
                num = ln[0]["red"] and ln[0]["bold"] and re.fullmatch(r"\d+\.?", ln[0]["text"]) and ln[0]["x0"] < 70
                k = "dlg" if f == "Lora" else "p"
                x0 = ln[0]["x0"]
                new = (para is None or bul or num or para["kind"] != k and not (para["mark"] and k == "p") or top - para["bottom"] > sz * 0.75
                       or (para["mark"] is None and abs(x0 - para["x0"]) > 3 and not para["first"]))
                if f == "DMMono":
                    flush()
                    out.append(("mono", ln, None))
                    continue
                if new:
                    flush()
                    mark = "-" if bul else (ln[0]["text"].rstrip(".") + ".") if num else ("  " if x0 > L + 6 and k == "p" else None)
                    para = dict(kind=k, words=list(ln[1:] if num else ln), bottom=ln[0]["bottom"], x0=x0, mark=mark, first=True)
                else:
                    para["words"] += ln
                    para["bottom"] = ln[0]["bottom"]
                    para["first"] = False
        flush()
        out.append(("pagebreak", pn))
    return out


def emit(blocks):
    md, prev_table = [], None
    for b in blocks:
        k = b[0]
        if k == "pagebreak":
            continue
        if k == "sec":
            md.append(f"\n# {b[1]}\n")
        elif k == "h":
            md.append("\n" + "#" * b[2] + " " + b[1] + "\n")
        elif k == "table":
            n = len(b[1])
            md.append("\n| " + " | ".join(b[1]) + " |\n|" + "---|" * n)
            for r in b[2]:
                md.append("| " + " | ".join(r) + " |")
            md.append("")
        elif k == "card":
            md.append(f"\n::: card\n" + (f"**{b[1]}**\n" if b[1] else "") + "\n|  |  |\n|---|---|")
            for lab, val, red in b[2]:
                md.append(f"| {'[' + lab + ']{.r}' if red else lab} | {val} |")
            md.append("\n:::\n")
        elif k == "mono":
            md.append("\n`" + text(b[1], plain=True) + "`\n")
        else:
            s = text(b[1])
            mark = b[2]
            if k == "dlg":
                md.append(("\n" if not (md and md[-1].startswith("> ")) else ">\n") + "> " + s)
            elif mark == "-":
                md.append("- " + s)
            elif mark and mark.strip():
                md.append(mark + " " + s)
            elif mark:
                md.append("\n::: in\n" + s + "\n:::")
            else:
                md.append("\n" + s + "\n")
    t = "\n".join(md)
    t = re.sub(r"\n{3,}", "\n\n", t)
    return t


if __name__ == "__main__":
    blocks = convert(sys.argv[1], int(sys.argv[3]) if len(sys.argv) > 3 else 3)
    t = emit(blocks)
    open(sys.argv[2], "w", encoding="utf-8").write(t)
    c = collections.Counter(b[0] for b in blocks)
    print(dict(c), len(t.split()), "words")
