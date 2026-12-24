"""Three plan drawings for the sixth pass. Each returns an SVG string."""
INK, RED, GREY, PAPER, SOFT = "#20262a", "#ac3522", "#6e716b", "#fffdf8", "#f1eee6"
T = 'font-family="DM Sans, sans-serif"'


def txt(x, y, s, size=9.5, fill=INK, anchor="start", weight="400", extra=""):
    return f'<text x="{x}" y="{y}" {T} font-size="{size}" fill="{fill}" text-anchor="{anchor}" font-weight="{weight}" {extra}>{s}</text>'


def crate():
    out = [f'<svg viewBox="0 0 570 172" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="The crate at three times">']
    states = [("19.30 and 20.54", {4}, {12}, "11 sealed · well 4 empty"), ("20.56", {12}, set(), "11 sealed · well 12 empty"),
              ("Midnight", {4, 12}, set(), "10 sealed · 4 and 12 empty")]
    for k, (title, empty, slash, note) in enumerate(states):
        x0 = 6 + k * 190
        out.append(txt(x0, 14, title, 11, INK, weight="700"))
        out.append(f'<rect x="{x0}" y="24" width="172" height="62" fill="{SOFT}" stroke="{INK}" stroke-width="1"/>')
        for n in range(1, 13):
            cx = x0 + 16 + ((n - 1) % 6) * 28; cy = 41 + ((n - 1) // 6) * 28
            out.append(f'<rect x="{cx - 11}" y="{cy - 11}" width="22" height="22" fill="{PAPER}" stroke="{GREY}" stroke-width=".6"/>')
            if n not in empty:
                out.append(f'<circle cx="{cx}" cy="{cy}" r="8" fill="{INK}"/>')
                if n in slash:
                    out.append(f'<line x1="{cx - 6}" y1="{cy + 6}" x2="{cx + 6}" y2="{cy - 6}" stroke="{PAPER}" stroke-width="2.4"/>')
                if n == 5:
                    out.append(txt(cx, cy + 3, "R", 8, PAPER, "middle", "700"))
            else:
                out.append(f'<rect x="{cx - 11}" y="{cy - 11}" width="22" height="22" fill="none" stroke="{RED}" stroke-width="1.6"/>')
            out.append(txt(cx - 10, cy - 13 if n <= 6 else cy + 19, str(n), 6.5, GREY) if False else "")
        out.append(txt(x0, 100, note, 9.5, GREY))
        out.append(txt(x0, 113, "wells 1 to 6 above, 7 to 12 below", 8, GREY))
    out.append(f'<circle cx="528" cy="140" r="8" fill="none" stroke="{INK}" stroke-width="1.4"/>')
    out.append(txt(514, 143, "one opened, from the lawn, bagged apart", 9.5, INK, "end"))
    out.append(f'<circle cx="16" cy="140" r="8" fill="{INK}"/><line x1="10" y1="146" x2="22" y2="134" stroke="{PAPER}" stroke-width="2.4"/>')
    out.append(txt(30, 143, "the reserve, marked with a black diagonal", 9.5))
    out.append(f'<rect x="5" y="154" width="14" height="14" fill="{PAPER}" stroke="{RED}" stroke-width="1.6"/>')
    out.append(txt(30, 165, "an empty well. The count stays at eleven. Only the white patch moves.", 9.5))
    return "".join(out) + "</svg>"


def room():
    o = [f'<svg viewBox="0 0 570 250" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="The room in Worli, seen from above">']
    o.append(f'<rect x="20" y="16" width="380" height="216" fill="{SOFT}" stroke="{INK}" stroke-width="1.2"/>')
    # wardrobe with mirror, left wall
    o.append(f'<rect x="20" y="40" width="14" height="96" fill="{INK}"/>' + txt(40, 52, "wardrobe, mirror door", 8.5, GREY))
    # green cross + Sai
    o.append(f'<path d="M78 96 l14 14 M92 96 l-14 14" stroke="#2e7d4f" stroke-width="2.4"/>' + txt(62, 124, "green tape: Sai", 8.5, GREY))
    # phone filming Sai
    o.append(f'<rect x="150" y="150" width="9" height="15" fill="{INK}"/>' + txt(118, 178, "her father's phone,", 8.5, GREY) + txt(118, 188, "eight seconds", 8.5, GREY))
    o.append(f'<path d="M150 154 L96 108" stroke="{GREY}" stroke-width=".7" stroke-dasharray="3 3"/><path d="M34 88 L262 150" stroke="#2e7d4f" stroke-width=".9" stroke-dasharray="2 3"/>')
    # table
    o.append(f'<rect x="196" y="70" width="150" height="46" fill="{PAPER}" stroke="{INK}" stroke-width="1"/>' + txt(202, 110, "table, her page", 8.5, GREY))
    # chairs
    o.append(f'<circle cx="262" cy="50" r="11" fill="none" stroke="{INK}" stroke-width="1"/>' + txt(262, 53, "R", 8.5, INK, "middle", "700"))
    o.append(f'<circle cx="300" cy="50" r="7" fill="none" stroke="{GREY}" stroke-width="1" stroke-dasharray="2 2"/>' + txt(312, 46, "small chair,", 8, GREY) + txt(312, 55, "moved out", 8, GREY))
    # camera and frame
    o.append(f'<rect x="254" y="196" width="16" height="11" fill="{INK}"/>' + txt(196, 222, "the Live", 8.5, GREY))
    o.append(f'<path d="M262 196 L206 70 M262 196 L312 70" stroke="{INK}" stroke-width=".8" stroke-dasharray="4 3"/>')
    # light stand and hands
    o.append(f'<circle cx="338" cy="150" r="9" fill="none" stroke="{INK}" stroke-width="1.6"/><circle cx="338" cy="150" r="2" fill="{INK}"/>' + txt(352, 146, "light,", 8.5, GREY) + txt(352, 156, "both his hands", 8.5, GREY))
    # glass old / new
    o.append(f'<circle cx="296" cy="100" r="5" fill="none" stroke="{GREY}" stroke-width="1" stroke-dasharray="2 2"/><circle cx="326" cy="100" r="5" fill="{RED}"/>')
    o.append(f'<path d="M302 100 L319 100" stroke="{RED}" stroke-width="1.2" marker-end="url(#a)"/><defs><marker id="a" markerWidth="6" markerHeight="6" refX="5" refY="3" orient="auto"><path d="M0 0 L6 3 L0 6z" fill="{RED}"/></marker></defs>')
    o.append(txt(311, 113, "10 cm", 8, RED, "middle", "700"))
    # pen hand
    o.append(f'<path d="M384 84 L333 98" stroke="{RED}" stroke-width="1.6"/>' + txt(318, 64, "a left hand, a pen", 8.5, RED))
    # door on right wall
    o.append(f'<rect x="398" y="176" width="6" height="34" fill="{PAPER}" stroke="{INK}" stroke-width="1"/>' + txt(410, 190, "door · PC Tambe,", 8.5, GREY) + txt(410, 200, "the visitor sheet", 8.5, GREY))
    o.append(f'<path d="M400 190 L326 100" stroke="{GREY}" stroke-width=".7" stroke-dasharray="3 3"/>')
    notes = ["1 The Live frame ends between the", "   two places of the glass.", "2 From the door the light stand", "   covers the new place.",
             "3 The mirror holds the light stand.", "4 The phone on Sai holds the mirror.", "5 No camera looks straight at", "   the rim."]
    for i, s in enumerate(notes):
        o.append(txt(416, 30 + i * 12, s, 8.6, INK))
    return "".join(o) + "</svg>"


def hall():
    o = [f'<svg viewBox="0 0 570 262" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Court Room 6 at nine, seen from above">']
    o.append(f'<rect x="20" y="14" width="390" height="236" fill="{SOFT}" stroke="{INK}" stroke-width="1.2"/>')
    o.append(f'<rect x="20" y="14" width="390" height="58" fill="{PAPER}" stroke="{INK}" stroke-width="1"/>' + txt(28, 27, "the dais", 8.5, GREY))
    # lectern, lamp, switch, brass return
    o.append(f'<rect x="196" y="34" width="46" height="26" fill="{INK}"/>' + txt(219, 30, "lectern", 8.5, GREY, "middle"))
    o.append(f'<circle cx="250" cy="40" r="5" fill="{RED}"/>' + txt(260, 38, "lamp and its switch,", 8.5, RED) + txt(260, 48, "under her right hand", 8.5, RED))
    o.append(f'<rect x="170" y="52" width="22" height="7" fill="#b98a2e"/>' + txt(166, 50, "brass: her phone", 8.5, GREY, "end"))
    # steps + usher
    o.append(f'<rect x="60" y="64" width="34" height="16" fill="{PAPER}" stroke="{INK}" stroke-width=".8"/>' + txt(58, 92, "steps · usher, four pages", 8.5, GREY))
    # floor mic
    o.append(f'<circle cx="150" cy="92" r="5" fill="none" stroke="{INK}" stroke-width="1.6"/><path d="M150 87 L176 60" stroke="{INK}" stroke-width=".8"/>' + txt(160, 104, "floor microphone, unlit", 8.5, INK))
    # rows
    for r in range(6):
        y = 124 + r * 20
        o.append(f'<line x1="44" y1="{y}" x2="196" y2="{y}" stroke="{GREY}" stroke-width="3" stroke-dasharray="9 3"/><line x1="234" y1="{y}" x2="386" y2="{y}" stroke="{GREY}" stroke-width="3" stroke-dasharray="9 3"/>')
    o.append(f'<circle cx="182" cy="124" r="6" fill="{INK}"/>' + txt(170, 119, "Maa", 8.5, INK, "end", "700"))
    o.append(f'<circle cx="342" cy="164" r="6" fill="{RED}"/>' + txt(332, 160, "third row, seat nine", 8.5, RED, "end", "700"))
    o.append(f'<circle cx="215" cy="224" r="6" fill="{INK}"/>' + txt(226, 240, "last row, middle: the detective, if he was told", 8.5, INK))
    o.append(f'<rect x="206" y="246" width="18" height="6" fill="{PAPER}" stroke="{INK}" stroke-width="1"/>' + txt(40, 244, "door · PC Tambe, the Inspector", 8.5, GREY))
    o.append(f'<rect x="388" y="96" width="12" height="9" fill="{INK}"/>' + txt(384, 92, "camera", 8.5, GREY, "end"))
    # paths
    o.append(f'<path d="M219 60 L215 214" stroke="{INK}" stroke-width=".8" stroke-dasharray="4 3"/><path d="M219 62 L336 160" stroke="{RED}" stroke-width=".9" stroke-dasharray="4 3"/><path d="M212 60 L156 88" stroke="{INK}" stroke-width=".8" stroke-dasharray="4 3"/>')
    notes = ["Four ways off the printed page", "", "1 Down to the floor microphone:", "   the lamp is out of reach.", "2 Into the third row: a name,", "   then one question.",
             "3 Down the aisle to the door:", "   a page, or four receipts.", "4 Away from the switch, and a", "   name said to the room.", "", "The printed page keeps her right", "hand on the switch and her", "mother's hand coming."]
    for i, s in enumerate(notes):
        o.append(txt(420, 28 + i * 12, s, 8.6, INK, weight="700" if i == 0 else "400"))
    return "".join(o) + "</svg>"


FIGS = {"crate": (crate, "The crate, from above, at the three counts. Drawn from the timetable above."),
        "room": (room, "One staging of the room in Worli that keeps all five facts true. A set may differ if the five still hold."),
        "hall": (hall, "Court Room 6 at 20.59, from above. Positions are from the hour table; distances are the designer's.")}
