"""Chapter 1 as a reading copy for the owner: every road, every answer and what follows it. usage, from the root of the branch: python3 gen/chapters/pdf/build_pdf.py chapters/e01/e01.txt chapters/e01/open.txt out.html"""
import html, pathlib, re, sys

E = lambda t: html.escape(t, quote=False)
DOT = lambda t: t.replace(":", ".")
IF = {  # flag -> (when set, when not set)
    "GALAT": ('Agar subah "Galat number." likha tha', ""),
    "ABHI1": ("Agar pehle Abhishek ko bataya tha", "Agar pehle Inspector ko bataya tha"),
    "ASKED": ("Agar pehle poochha tha", ""),
    "HOME": ("Agar subah Daksh ko ghar jaane ko kaha tha", ""),
    "ATE": ("Agar sandwich khaya tha", "Agar sandwich nahi khaya tha"),
    "RIG": ("Agar sipahi console par khada kiya", "Agar sipahi kahin aur gaya"),
    "FACE": ("Agar 20.40 par uska chehra dekha tha", "Agar 20.40 par phone dekha tha"),
    "SOJA": ('Agar maa se "So jaiye." kaha tha', 'Agar maa se kaha tha "Main phone karti hoon."'),
    "BLESSED": ('Agar Daksh se kaha tha "Theek kar do"', ""),
    "FORBADE": ('Agar Daksh se kaha tha "Yeh mat karna"', ""),
    "WENT": ("Agar Mysa khud uske paas gayi", "Agar Mysa ne Inspector ko phone kiya"),
    "-BLESSED-FORBADE": ('Agar kaha tha "Kal subah baat karenge."', ""),
}
WHO = {"Judge": "Judge Sahab", "Philo": "Philomena", "Mrs Raizada": "Daksh ki maa", "Vikrant": "Inspector Kadam"}
HOLDER = {"Mysa": "Mysa Sahay", "Abhishek": "Abhishek", "Vikrant": "Inspector Vikrant Kadam"}
TOOL = {"GHADI": "Ghadi milao", "COMPARE": "Saath rakh kar dekho", "TALAASH": "Dhoondho", "JIRAH": "Jirah"}
CHIP = {"HOW: place a call": "Yahan player khud call ka button dabata hai",
        "HOW: object O0101, turn the cap": "Yahan player khud dhakkan ghumata hai"}
MSG = re.compile(r"^(\d{1,2}:\d{2}|\d{1,2} [A-Z][a-z]{2} \d{4}) (.+?): (.*)$")
OPT = re.compile(r"^- \[(ok|x|pin [^\]]+)\] ?(.*?)(?: => (.*))?$")
MEDIA = re.compile(r"^\[(\d+ photos|photo|screenshot|scan|video, [\d.]+)\]\s*(.*)$")


def beats(s):
    out, cur, q, i = [], "", False, 0
    while i < len(s):
        q ^= s[i] == '"'
        if not q and s.startswith(" · ", i):
            out.append(cur)
            cur, i = "", i + 3
            continue
        cur += s[i]
        i += 1
    return [b.strip() for b in out + [cur] if b.strip()]


def struck(t):
    return re.sub(r"~~(.*?)~~", r"<s>\1</s>", E(t))


def bubble(who, text, time, group, me=False, extra="", cls=""):
    name = f'<span class="n">{E(WHO.get(who, who))}</span>' if group and not me else ""
    t = f'<span class="t">{E(DOT(time))}</span>' if time else ""
    court = " court" if who == "~Khata" else ""
    return f'<div class="row{" me" if me else ""}"><div class="b{court}{cls}">{name}{extra}{E(text) if text else ""}{t}</div></div>'


def outcome(out):
    res, prev = [], None
    for b in beats(out):
        m = re.match(r'^(~?[A-Z][\w .\']{0,24}): "(.*)"(.*)$', b)
        if m and not re.search(r" (hai|jaata hai)$", m.group(1)):
            prev = m.group(1)
            res.append(bubble(prev, m.group(2), "", True))
            if m.group(3).strip():
                res.append(f'<p class="ev">{E(m.group(3).strip())}</p>')
        elif b.startswith('"') and b.endswith('"') and prev:
            res.append(bubble(prev, b[1:-1], "", True))
        else:
            res.append(f'<p class="ev">{E(b)}</p>')
    return "".join(res)


def render(lines):
    o, thread, hints, seen, kind, i = [], "", [], "", "", 0
    group = lambda: thread.startswith(("GROUP", "CALL"))
    while i < len(lines):
        s = lines[i].strip()
        i += 1
        if not s or s.startswith("= EP"):
            continue
        if s.startswith("# "):
            t = s[2:]
            if m := re.match(r"PHONE: (\w+), from (\d\d:\d\d)", t):
                o.append(f'<section class="phone"><p class="sub">Ab haath me</p><h2>{HOLDER[m.group(1)]} ka phone</h2><div class="rule"></div><p class="lock">{DOT(m.group(2))}</p></section>')
                thread = ""
            elif m := re.match(r"AWAY: (\S+) to (\S+)", t):
                o.append(f'<p class="band">Jab yeh phone door tha · {DOT(m.group(1))} se {DOT(m.group(2))}</p>')
            elif t == "AWAY END":
                o.append('<p class="band">Ab</p>')
            elif m := re.match(r"REAL TIME: from (\S+) to (\S+)", t):
                o.append(f'<p class="band live">Asli ghadi · {DOT(m.group(1))} se {DOT(m.group(2))} · har minute ek kaam</p>')
            elif m := re.match(r"HINT \d: (.*)", t):
                hints.append(m.group(1))
            elif m := re.match(r"SEEN: (\S+)", t):
                seen = f'<span class="seen">pehle hi khola ja chuka · {DOT(m.group(1))}</span>'
            elif t == "HOW: phone or face":
                kind = "Phone ya chehra"
            elif t in CHIP:
                o.append(f'<p class="chip">{CHIP[t]}</p>')
            continue
        if s.startswith("@ "):
            thread = s[2:].strip()
            o.append(f'<p class="thr">{E(thread)}</p>')
        elif s.startswith("* "):
            t = re.sub(r"^(\d{1,2}):(\d{2}) · ", r"\1.\2 · ", s[2:])
            if m := re.match(r'^(?:(\d{1,2}\.\d{2}) · )?([A-Z][\w ]{1,24}): "(.*)"$', t):
                o.append(f'<p class="scene"><b>{E(m.group(2))}</b> “{E(m.group(3))}”</p>')
            else:
                o.append(f'<p class="ev">{E(t)}</p>')
        elif s.startswith("+ "):
            pid, title, desc = [x.strip() for x in s[2:].split("|", 2)]
            o.append(f'<div class="pin"><h4>{E(title)}</h4>{"".join(f"<p>{struck(b)}</p>" for b in beats(desc))}</div>')
        elif s.startswith("? "):
            opts = []
            while i < len(lines) and lines[i].strip().startswith("- ["):
                opts.append(OPT.match(lines[i].strip()).groups())
                i += 1
            prompt, proof = s[2:], any(t.startswith("pin") for t, _, _ in opts)
            tool = re.match(r"^(GHADI|COMPARE|TALAASH|JIRAH) · (.*)$", prompt)
            marks = proof or any(t == "x" for t, _, _ in opts)
            head = kind or (TOOL[tool.group(1)] if tool else "Saboot lagao" if proof else "Faisla")
            rows = []
            for tag, label, out in opts:
                bad, near = tag == "x" or tag.endswith(" x"), tag.endswith(" ~")
                mark = ("✗" if bad else "≈" if near else "✓") if marks else "•"
                out = re.sub(r"\s*\{[A-Z0-9_+\-]+\}", "", out or "")
                rows.append(f'<div class="opt"><p class="ol"><i class="{"bad" if bad else "near" if near else "ok"}">{mark}</i>{E(label)}</p>{outcome(out)}</div>')
            hint = "".join(f'<p class="hint">Ishara {n}: {E(h)}</p>' for n, h in enumerate(hints, 1))
            o.append(f'<div class="q"><p class="k">{head}</p><p class="p">{E(tool.group(2) if tool else prompt)}</p>{hint}{"".join(rows)}</div>')
            hints, kind = [], ""
        elif s.startswith("% IF "):
            name = s[5:].split("|")[0].strip()
            lab = IF[name][0] if name in IF else IF[name[1:]][1] if name.startswith("-") and name[1:] in IF else None
            assert lab, name
            o.append(f'<div class="if"><p class="ifl">{E(lab)}</p>')
        elif s.startswith("% END"):
            o.append("</div>")
        elif s.startswith("! "):
            p = s[2:].split(" · ")
            o.append(f'<section class="phone end"><p class="lock">{DOT(p[0])}</p><div class="card"><small>{E(" · ".join(p[1:3]))}</small>{E(" · ".join(p[3:]))}</div><p class="sub" style="margin-top:46px">Chapter 1 yahan khatm hota hai</p><p class="fin">Iske baad title film, 12 second. Phir Chapter 2.</p></section>')
        elif m := MSG.match(s):
            time, who, text = m.groups()
            me, extra = who == "ME", seen
            seen = ""
            if text.startswith("[forwarded]"):
                text, extra = text[11:].strip(), extra + '<span class="tag">forwarded</span>'
            vn = re.match(r"^\[voice note, (\d+\.\d\d)\]", text)
            nxt = MSG.match(lines[i].strip()) if i < len(lines) else None
            if vn and nxt and re.fullmatch(r'".*"', nxt.group(3)):
                i += 1
                o.append(bubble(who, "", time, group(), me, extra + f'<span class="vn">▶ <u></u> {vn.group(1)}</span><em>{E(nxt.group(3)[1:-1])}</em>'))
            elif md := MEDIA.match(text):
                k = md.group(1)
                cap = "Video · " + k.split(", ")[1] if k.startswith("video") else k.replace("photos", "photo").capitalize()
                o.append(bubble(who, md.group(2), time, group(), me, extra + f'<span class="media">▧ {cap}</span>'))
            else:
                o.append(bubble(who, text, time, group(), me, extra, " old" if " " in time else ""))
    return "\n".join(o)


ch = pathlib.Path(sys.argv[1]).read_text(encoding="utf-8").splitlines()
n, title, date, log = [x.strip() for x in ch[0][4:].split("|", 3)]
locks = [l[2:].split(" · ", 1)[1] for l in pathlib.Path(sys.argv[2]).read_text(encoding="utf-8").splitlines() if l.startswith("* 20:57")]
cards = "".join(f'<div class="card">{"<small>Sai</small>" + E(c[5:]) if c.startswith("Sai: ") else E(c.replace(chr(34), ""))}</div>' for c in locks)
css = pathlib.Path(__file__).with_name("pdf.css").read_text(encoding="utf-8")
doc = f"""<!DOCTYPE html><html lang="hi-Latn"><head><meta charset="utf-8"><title>Tareekh · Chapter 1</title><style>{css}</style></head><body>
<section class="phone cover"><p class="sub">Ek kahani · teen phone</p><h1>TAREEKH</h1><p class="deva">तारीख़</p><div class="rule"></div>
<p class="sub">Chapter 1</p><p class="date">Mangalvaar, 22 February 2028</p><p class="log">{E(log)}</p>
<p class="warn">Padhne ki copy · Hinglish<br>Isme saare raaste aur unke nateeje hain.<br>Jo log test khelenge, unhe yeh mat dikhaiye.</p></section>
<section class="phone how"><p class="sub">Kaise padhein</p>
<p class="thr">Chat ka naam</p><p class="hl">Jis naam se us phone me number save hai.</p>
{bubble("Ira", "Saamne wale ka message", "09.55", False)}{bubble("ME", "Jiske haath me phone hai, uska message", "09.56", False, True)}
<p class="ev">Jo screen par hota hai, par message nahi hai</p>
<div class="pin"><h4>Kaagaz</h4><p>Jo cheez player apne paas rakh leta hai aur baad me saboot ki tarah lagata hai.</p></div>
<div class="q"><p class="k">Faisla</p><p class="p">Player ka sawaal. Neeche har jawab, aur uske baad kya hota hai.</p><div class="opt"><p class="ol"><i class="ok">✓</i>sahi jawab</p></div><div class="opt"><p class="ol"><i class="bad">✗</i>galat jawab</p></div></div>
<div class="if"><p class="ifl">Agar …</p><p class="ev">Yeh lines sirf usi raaste par dikhti hain.</p></div></section>
<section class="phone"><p class="sub">9 March 2028</p><p class="lock">20.57</p>{cards}<p class="sub" style="margin-top:30px">paanch second · ek tap se aage</p><h2 style="margin-top:34px">Solah din pehle.</h2></section>
<main><table class="flow"><thead><tr><td><div class="hs"></div></td></tr></thead><tfoot><tr><td><div class="fs"></div></td></tr></tfoot><tbody><tr><td>{render(ch)}</td></tr></tbody></table></main></body></html>"""
pathlib.Path(sys.argv[3]).write_text(doc, encoding="utf-8")
print("html written:", len(doc), "bytes")
