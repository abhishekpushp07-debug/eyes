"""Sawaal 132, sixth pass: one text file -> a three-tongue HTML reader and three PDFs. Usage: sawaal6.py sawaal6.txt outdir"""
import html, json, pathlib, re, subprocess, sys, unicodedata

src, outdir = sys.argv[1], pathlib.Path(sys.argv[2]); outdir.mkdir(parents=True, exist_ok=True)
t = unicodedata.normalize("NFC", open(src, encoding="utf-8").read())
LANGS = [("hi", "हिंदी", "Hindi"), ("en", "English", "English"), ("hg", "Hinglish", "Hinglish")]
head, *scenes = re.split(r"\n=== ", t)
blocks = dict(re.findall(r"@@(\w+)\n(.*?)(?=\n@@|\Z)", head, flags=re.S))
cover = {l.split("|")[0]: l.split("|")[1:] for l in blocks["cover"].strip().split("\n")}


def multi(name):
    out, cur = {}, None
    for l in blocks[name].strip().split("\n"):
        m = re.match(r"(hg|hi|en)\|(.*)", l)
        if m:
            cur = m.group(1); out[cur] = [m.group(2)]
        elif l.strip():
            out[cur].append(l)
    return out


intro, about = multi("intro"), multi("about")
S = []
for sc in scenes:
    lines = sc.strip().split("\n")
    ep, date, time = [x.strip() for x in lines[0].split("|")]
    d = {"ep": ep, "date": date, "time": time}
    cur = None
    for l in lines[1:]:
        if l.startswith("@"):
            cur = l[1:]; d[cur] = {"p": []}
        elif l.startswith("# "):
            d[cur]["title"] = l[2:]
        elif l.startswith("> "):
            d[cur]["setup"] = l[2:]
        elif l.startswith("! "):
            d[cur]["end"] = l[2:]
        elif l.strip():
            d[cur]["p"].append(l)
    S.append(d)
# ---- parity: the three tongues must carry the same scene
fails = []
for d in S:
    n = {k: len(d[k]["p"]) for k in ("hg", "hi", "en")}
    if len(set(n.values())) != 1: fails.append(f"E{d['ep']}: paragraphs {n}")
    for k in ("hg", "hi", "en"):
        for f in ("title", "setup", "end"):
            if f not in d[k]: fails.append(f"E{d['ep']} {k}: no {f}")
    nums = {k: sorted(re.findall(r"\d+(?:\.\d+)?", " ".join([d[k]["setup"], d[k]["end"]] + d[k]["p"]))) for k in ("hg", "hi", "en")}
    if not (nums["hg"] == nums["hi"] == nums["en"]): fails.append(f"E{d['ep']}: numbers differ {nums}")
    for k in ("hi",):
        if re.search(r"[०-९]", json.dumps(d[k], ensure_ascii=False)): fails.append(f"E{d['ep']}: Devanagari digits")
    for kept in ("Received.", "Ms. Sahay. Report attached.", "Thank you"):
        c = {k: json.dumps(d[k], ensure_ascii=False).count(kept) for k in ("hg", "hi", "en")}
        if len(set(c.values())) != 1: fails.append(f"E{d['ep']}: '{kept}' {c}")
words = {k: sum(len(" ".join([d[k]["title"], d[k]["setup"], d[k]["end"]] + d[k]["p"]).split()) for d in S) for k in ("hg", "hi", "en")}
print("scenes", len(S), "| words", words, "| parity fails", len(fails))
for f in fails: print("  -", f)
e = html.escape
F = __import__("os").environ.get("TAREEKH_FONTS", "/home/claude/fonts6/node_modules/@fontsource")  # npm i @fontsource/dm-mono @fontsource/noto-sans-devanagari @fontsource/eczar
face = lambda fam, pkg, sub, w: f'@font-face{{font-family:"{fam}";font-weight:{w};src:url("file://{F}/{pkg}/files/{pkg}-{sub}-{w}-normal.woff2") format("woff2")}}'
LOCAL = "\n".join([face("DM Mono", "dm-mono", "latin", 400), face("Deva", "noto-sans-devanagari", "devanagari", 400), face("Deva", "noto-sans-devanagari", "devanagari", 600),
                   face("DevaSerif", "eczar", "devanagari", 600), face("DevaSerif", "eczar", "devanagari", 800)])
BASE = '''
*{box-sizing:border-box}body{margin:0;color:#20262a;font:400 12.2pt/1.62 "DM Sans","Deva","Noto Sans Devanagari",system-ui,sans-serif;-webkit-print-color-adjust:exact;print-color-adjust:exact}
.mono{font-family:"DM Mono",ui-monospace,monospace;letter-spacing:.14em;font-size:7.6pt}.red{color:#ac3522}
.pg{padding:0}.cov{background:#1f2529;color:#f7f4ec}
.cov .top{display:flex;justify-content:space-between}.cov .top .red{color:#fa684c}
.cov h1{font:800 62pt/1.05 Lora,"DevaSerif",serif;margin:44pt 0 0;letter-spacing:.02em}.cov h2{font:600 34pt/1.2 Lora,"DevaSerif",serif;color:#fa684c;margin:10pt 0 0}
.cov .tag{font:400 17pt/1.5 Lora,"DevaSerif",serif;margin-top:56pt;max-width:26em}
.cov .list{margin-top:60pt;font-family:"DM Mono",monospace;font-size:10pt;color:#9aa19b}.cov .list div{border-bottom:.6pt solid #4a5257;padding:9pt 0 5pt}.cov .list div:last-child{color:#fa684c;border-color:#fa684c}
.cov .three{font:400 13pt Lora,"DevaSerif",serif;margin-top:34pt}.cov .foot{color:#fa684c;margin-top:28pt}
.hd{display:flex;justify-content:space-between;border-bottom:.6pt solid #d2d1c7;padding-bottom:8pt;margin-bottom:26pt}
h3{font:700 27pt/1.2 Lora,"DevaSerif",serif;margin:0 0 12pt}
.setup{color:#546067;font-size:11pt;line-height:1.55;margin:0 0 20pt}
p{margin:0 0 9pt}.end{background:#f7f4ec;border-left:3pt solid #ac3522;padding:11pt 14pt;margin-top:20pt;font-weight:600}
.intro p:first-of-type{font:700 22pt/1.3 Lora,"DevaSerif",serif;margin-bottom:18pt}.intro p:last-child{color:#546067;font-size:10.6pt;margin-top:18pt}
'''


def page_scene(d, k):
    x = d[k]
    return (f'<div class="hd mono"><span>T A R E E K H / V.06</span><span class="red">EP. {d["ep"]} / {d["date"]} / {d["time"]}</span></div>'
            f'<h3>{e(x["title"])}</h3><p class="setup">{e(x["setup"])}</p>' + "".join(f"<p>{e(p)}</p>" for p in x["p"]) + f'<div class="end">{e(x["end"])}</div>')


def page_cover(k):
    c = cover[k]
    return (f'<div class="top mono"><span>T A R E E K H / 0 6</span><span class="red">S P O I L E R S</span></div><h1>{e(c[0])}</h1><h2>{e(c[1])}</h2>'
            f'<div class="tag">{e(c[2])}</div><div class="list"><div>129.</div><div>130.</div><div>131.</div><div>132.</div></div><div class="three">{e(c[3])}</div>'
            f'<div class="foot mono">MUMBAI 22 FEB — 09 MAR 2028 &nbsp;·&nbsp; {e(c[4])}</div>')


def page_text(lines, cls, label):
    return f'<div class="hd mono"><span>T A R E E K H / V.06</span><span class="red">{label}</span></div><div class="{cls}">' + (f"<h3>{e(lines[0])}</h3>" if cls == "about" else f"<p>{e(lines[0])}</p>") + "".join(f"<p>{e(p)}</p>" for p in lines[1:]) + "</div>"


# ---- three PDFs
PRINT = LOCAL + BASE + '''
@page{size:482pt 738pt;margin:44pt 40pt 46pt;@bottom-left{content:"SAWAAL 132 / SIXTH PASS / SELECTED SCENES";font:400 7pt "DM Mono";letter-spacing:.12em;color:#6e716b}@bottom-right{content:counter(page);font:400 8pt "DM Mono"}}
@page cover{margin:0;@bottom-left{content:""}@bottom-right{content:""}}
.pg{break-after:page}.pg:last-child{break-after:auto}.cov{page:cover;height:738pt;padding:44pt 40pt}
body{font-size:11.8pt;line-height:1.56}h3{font-size:25pt;margin-bottom:10pt}.setup{font-size:10.6pt;margin-bottom:15pt}p{margin-bottom:8pt}.hd{margin-bottom:20pt}.end{margin-top:15pt;padding:9pt 13pt}
'''
for k, own, eng in LANGS:
    body = f'<section class="pg cov">{page_cover(k)}</section><section class="pg">{page_text(intro[k], "intro", "BEFORE YOU READ")}</section>'
    body += "".join(f'<section class="pg">{page_scene(d, k)}</section>' for d in S) + f'<section class="pg">{page_text(about[k], "about", "ABOUT THIS COPY")}</section>'
    f = outdir / f"sawaal_{k}.html"
    f.write_text(f'<!doctype html><html lang="{"hi" if k != "en" else "en"}"><head><meta charset="utf-8"><title>Tareekh · Sawaal 132 · {eng}</title><style>{PRINT}</style></head><body>{body}</body></html>', encoding="utf-8")
    pdf = outdir / f"Tareekh_V6_Sawaal_132_{eng}.pdf"
    subprocess.run(["google-chrome", "--headless", "--no-sandbox", "--disable-gpu", "--no-pdf-header-footer", f"--print-to-pdf={pdf}", f"file://{f}"], capture_output=True, text=True, timeout=200)
    n = re.search(r"Pages:\s+(\d+)", subprocess.run(["pdfinfo", str(pdf)], capture_output=True, text=True).stdout).group(1)
    print(pdf.name, n, "pages")

# ---- one reader with a switch (for a phone)
WEB = BASE + '''
:root{color-scheme:light}body{background:#ece9df;font-size:17px;line-height:1.7}
.mono{font-size:10px}.wrap{max-width:640px;margin:0 auto;background:#fffdf8;min-height:100vh}
.bar{position:sticky;top:0;z-index:5;background:#1f2529;color:#f7f4ec;display:flex;align-items:center;justify-content:space-between;gap:8px;padding:10px 14px}
.bar b{font:700 12px "DM Sans",sans-serif;letter-spacing:.18em}.bar div{display:flex;gap:6px}
.bar button{font:600 14px "DM Sans","Noto Sans Devanagari",system-ui,sans-serif;color:#f7f4ec;background:transparent;border:1px solid #6e716b;border-radius:999px;padding:7px 13px;min-height:40px;cursor:pointer}
.bar button[aria-pressed=true]{background:#fa684c;border-color:#fa684c;color:#1f2529}
.pg{padding:30px 22px 34px;border-bottom:10px solid #ece9df}.cov{padding:34px 22px 40px}
.cov h1{font-size:54px;margin-top:30px}.cov h2{font-size:30px}.cov .tag{font-size:19px;margin-top:34px}.cov .list{margin-top:36px;font-size:13px}.cov .three{font-size:16px}
h3{font-size:30px}.setup{font-size:15.5px}.end{font-size:16.5px}.intro p:first-of-type{font-size:25px}.intro p:last-child{font-size:14.5px}
[data-l]{display:none}body[data-lang=hi] [data-l=hi],body[data-lang=en] [data-l=en],body[data-lang=hg] [data-l=hg]{display:block}
@media print{.bar{display:none}body{background:#fff}.pg{break-after:page;border:0}}
'''
sec = lambda cls, fn: f'<section class="pg {cls}">' + "".join(f'<div data-l="{k}" lang="{"hi" if k == "hi" else "en"}">{fn(k)}</div>' for k, _, _ in LANGS) + "</section>"
body = sec("cov", page_cover) + sec("", lambda k: page_text(intro[k], "intro", "BEFORE YOU READ"))
body += "".join(sec("", lambda k, d=d: page_scene(d, k)) for d in S) + sec("", lambda k: page_text(about[k], "about", "ABOUT THIS COPY"))
btn = "".join(f'<button type="button" data-set="{k}" aria-pressed="false">{own}</button>' for k, own, _ in LANGS)
JS = '''(function(){var b=document.body,bs=document.querySelectorAll('[data-set]');function set(l,keep){var y=null,a=null;if(keep){var ps=document.querySelectorAll('.pg');for(var i=0;i<ps.length;i++){var r=ps[i].getBoundingClientRect();if(r.bottom>60){a=ps[i];y=r.top;break}}}
b.setAttribute('data-lang',l);document.documentElement.lang=l==='en'?'en':'hi';for(var i=0;i<bs.length;i++)bs[i].setAttribute('aria-pressed',String(bs[i].getAttribute('data-set')===l));
if(a)window.scrollBy(0,a.getBoundingClientRect().top-y);try{localStorage.setItem('tareekh-sawaal-lang',l)}catch(e){}}
var l=null;try{l=localStorage.getItem('tareekh-sawaal-lang')}catch(e){}var h=(location.hash||'').replace('#','');if(['hi','en','hg'].indexOf(h)>=0)l=h;
if(!l)l=(navigator.language||'').toLowerCase().indexOf('hi')===0?'hi':'hg';set(l,false);for(var i=0;i<bs.length;i++)bs[i].onclick=function(){set(this.getAttribute('data-set'),true)};})();'''
web = (f'<!doctype html><html lang="hi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Tareekh · Sawaal 132 · तीन भाषा</title>'
       f'<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/@fontsource/lora@5/700.css"><link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/@fontsource/eczar@5/devanagari-800.css">'
       f'<style>{WEB}</style></head><body data-lang="hg"><div class="wrap"><div class="bar"><b>TAREEKH</b><div role="group" aria-label="Bhasha / भाषा / Language">{btn}</div></div>{body}</div><script>{JS}</script></body></html>')
(outdir / "Tareekh_V6_Sawaal_132.html").write_text(web, encoding="utf-8")
print("reader", len(web) // 1024, "KB")
