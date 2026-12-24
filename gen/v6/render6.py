"""v6.md -> designed HTML -> PDF (two passes, for the page numbers in the contents). Usage: render6.py v6.md outdir"""
import glob, html, pathlib, re, subprocess, sys

src, outdir = sys.argv[1], pathlib.Path(sys.argv[2])
outdir.mkdir(parents=True, exist_ok=True)
F = __import__("os").environ.get("TAREEKH_FONTS", "/home/claude/fonts6/node_modules/@fontsource")  # npm i @fontsource/dm-mono @fontsource/noto-sans-devanagari @fontsource/eczar


def face(family, pkg, subset, weight, style="normal"):
    f = f"{F}/{pkg}/files/{pkg}-{subset}-{weight}-{style}.woff2"
    assert pathlib.Path(f).exists(), f
    return f'@font-face{{font-family:"{family}";font-weight:{weight};font-style:{style};src:url("file://{f}") format("woff2")}}'


FACES = "\n".join([
    face("DM Mono", "dm-mono", "latin", 400), face("DM Mono", "dm-mono", "latin", 500),
    face("Deva", "noto-sans-devanagari", "devanagari", 400), face("Deva", "noto-sans-devanagari", "devanagari", 700),
    face("DevaSerif", "eczar", "devanagari", 600), face("DevaSerif", "eczar", "devanagari", 800),
])
body = subprocess.run(["pandoc", "-f", "markdown+pipe_tables+fenced_divs+bracketed_spans+raw_html-smart", "-t", "html5", "--columns=100000", src],
                      capture_output=True, text=True, check=True).stdout
parts = re.split(r'(?=<h1 )', body)
assert not parts[0].strip(), parts[0][:80]
secs, toc, page_rules = [], [], []
for p in parts[1:]:
    m = re.match(r'<h1 id="([^"]*)">(\d\d) / ([^<]+)</h1>', p)
    num, name = m.group(2), html.unescape(m.group(3))
    h2 = re.search(r"<h2[^>]*>(.*?)</h2>", p, flags=re.S)
    toc.append((num, name, re.sub(r"<[^>]+>", "", h2.group(1)) if h2 else ""))
    p = p.replace(m.group(0), f'<div class="partlabel"><span>{num}</span> / {html.escape(name)}</div>', 1)
    secs.append(f'<section class="part" id="part{num}" style="page:p{num}">{p}</section>')
    page_rules.append(f'@page p{num}{{@top-right{{content:"{num}  /  {name}"}}}}')
grid = "".join(f"<i>{n:03d}</i>" for n in range(1, 132))
COVER = f'''<section class="cover"><div class="ctop"><span>STORY BOOK &nbsp;•&nbsp; SIXTH PASS</span><span class="red">SPOILERS</span></div>
<div class="ctitle">TAREEKH</div><div class="chindi">तारीख़</div><div class="csub">Teen phone, ek tareekh</div>
<div class="ctake"><b>TAKE</b> हिंदी <u>·</u> English <u>·</u> Hinglish</div>
<div class="cgridhead"><span>CROSS-EXAMINATION</span><span>COURT ROOM 6</span></div><div class="cgrid">{grid}</div><div class="c132">132.<s></s></div>
<div class="cfoot"><b>MUMBAI</b><span>22 February – 9 March 2028</span></div></section>'''
CSS = FACES + "\n" + "\n".join(page_rules) + '''
@page{size:665pt 904pt;margin:58pt 48pt 54pt 48pt;
 @top-left{content:"TAREEKH";font:700 7.6pt "DM Sans";letter-spacing:.14em;color:#20262a}
 @top-right{font:500 7.6pt "DM Mono";letter-spacing:.1em;color:#ac3522}
 @bottom-left{content:"SIXTH PASS   /   STORY BOOK   •   SPOILERS";font:400 7.4pt "DM Mono";letter-spacing:.1em;color:#6e716b}
 @bottom-right{content:counter(page);font:500 8pt "DM Mono";color:#20262a}}
@page cover{margin:0;@top-left{content:""}@top-right{content:""}@bottom-left{content:""}@bottom-right{content:""}}
@page toc{@top-right{content:"CONTENTS"}}
*{box-sizing:border-box}
html{background:#fff}
body{margin:0;font:400 10.9pt/1.46 "DM Sans","Deva","DejaVu Sans",sans-serif;color:#20262a;-webkit-print-color-adjust:exact;print-color-adjust:exact}
.cover{page:cover;height:904pt;background:#1f2529;color:#f7f4ec;padding:46pt 48pt;position:relative;break-after:page}
.ctop{display:flex;justify-content:space-between;font:700 7.6pt "DM Sans";letter-spacing:.2em}.red{color:#fa684c}
.ctitle{font:700 104pt/1 Lora,serif;letter-spacing:.06em;margin-top:62pt}
.chindi{font:800 46pt/1.15 "DevaSerif";color:#fa684c;margin-top:6pt}
.csub{font:italic 400 25pt Lora,serif;margin-top:16pt;color:#f7f4ec}
.ctake{margin-top:26pt;font:400 12pt "DM Sans","Deva";color:#d2d1c7;letter-spacing:.02em}.ctake b{font:500 8pt "DM Mono";color:#fa684c;letter-spacing:.2em;margin-right:10pt}.ctake u{text-decoration:none;color:#6e716b;margin:0 6pt}
.cgridhead{display:flex;justify-content:space-between;font:400 7.6pt "DM Mono";letter-spacing:.14em;color:#fa684c;margin-top:44pt;border-bottom:.6pt solid #4a5257;padding-bottom:8pt}
.cgrid{display:grid;grid-template-columns:repeat(12,1fr);font:400 9pt "DM Mono";color:#d2d1c7;margin-top:10pt;row-gap:9.5pt}.cgrid i{font-style:normal}
.c132{font:500 11pt "DM Mono";color:#fa684c;margin-top:12pt;display:flex;align-items:flex-end;gap:10pt}.c132 s{flex:1;border-bottom:.8pt solid #fa684c;text-decoration:none}
.cfoot{position:absolute;left:48pt;right:48pt;bottom:40pt;display:flex;justify-content:space-between;font:400 10pt "DM Sans"}.cfoot b{letter-spacing:.2em;font-size:8pt}
.toc{page:toc;break-after:page}.toc h2{font:700 34pt Lora,serif;margin:20pt 0 6pt}.toc p.sm{color:#546067;margin:0 0 22pt}
.toc a{display:grid;grid-template-columns:34pt 1fr 30pt;align-items:baseline;padding:11pt 0;border-top:.6pt solid #d2d1c7;color:inherit;text-decoration:none}
.toc a b{font:500 10.5pt "DM Mono";color:#ac3522}.toc a span{font:400 16pt Lora,serif}.toc a span small{display:block;font:400 9.6pt "DM Sans";color:#546067;margin-top:2pt}.toc a i{font:500 10.5pt "DM Mono";font-style:normal;color:#ac3522;text-align:right}
.part{break-before:page}
.partlabel{font:500 9pt "DM Mono";letter-spacing:.14em;color:#ac3522;margin:0 0 14pt}.partlabel span{font-weight:500}
h2{font:700 24pt/1.2 Lora,"DevaSerif",serif;margin:30pt 0 12pt;break-after:avoid}
.partlabel+h2{margin-top:0}
h2:not(.partlabel+h2){break-before:page}
h3{font:700 18pt/1.25 Lora,"DevaSerif",serif;margin:22pt 0 7pt;break-after:avoid}
h4{font:700 14.4pt/1.3 "DM Sans","Deva",sans-serif;color:#ac3522;margin:18pt 0 6pt;break-after:avoid}
h5{font:700 12.2pt/1.3 "DM Sans","Deva",sans-serif;margin:16pt 0 5pt;break-after:avoid}
p{margin:0 0 7.5pt}li{margin:0 0 4.2pt}ul,ol{margin:0 0 10pt;padding-left:17pt}
ul{list-style:none}ul>li{position:relative}ul>li:before{content:"";position:absolute;left:-13pt;top:.62em;width:4pt;height:3pt;background:#ac3522}
ol>li::marker{font-weight:700;color:#ac3522;font-size:10pt}
code{font:500 12pt "DM Mono";color:#ac3522}
em{color:#546067}
blockquote{margin:0 0 4pt 14pt;font:400 10.9pt/1.5 Lora,"DevaSerif",serif}blockquote p{margin:0 0 5pt}
table{border-collapse:collapse;width:100%;margin:5pt 0 12pt;font-size:9.7pt;line-height:1.4}
thead th{background:#333c40;color:#fffdf8;font:700 9.4pt/1.3 "DM Sans","Deva";text-align:left;padding:6.5pt 8pt;vertical-align:bottom}
td{padding:5.2pt 7pt;vertical-align:top;border-bottom:.5pt solid #d2d1c7}
tbody tr:nth-child(even) td{background:#f7f4ec}
td:first-child strong{color:#ac3522;white-space:nowrap}
tr{break-inside:avoid}
.card{margin:4pt 0 16pt}.card thead{display:none}
.card>p{font:700 13.6pt Lora,serif;background:#f7f4ec;border-left:3pt solid #ac3522;padding:6pt 10pt;margin:0;break-after:avoid}
.card table{margin:0;font-size:10.2pt;border-top:.8pt solid #20262a;border-bottom:.8pt solid #20262a}
.card td{background:transparent!important}.card td:first-child{width:92pt;font:700 9.6pt/1.45 "DM Sans";color:#546067}.card .r{color:#ac3522}
.card td:nth-child(2){font-size:10.5pt;line-height:1.42}
figure.plan{margin:10pt 0 14pt;padding:10pt 10pt 6pt;border:.6pt solid #d2d1c7;background:#fffdf8;break-inside:avoid}figure.plan svg{width:100%;height:auto;display:block}
figcaption{font-size:9.2pt;color:#546067;margin-top:6pt}
:lang(ur),.ur{font-family:"DejaVu Sans"}
'''


def build(pages):
    rows = "".join(f'<a href="#part{n}"><b>{n}</b><span>{html.escape(name.title())}<small>{html.escape(sub)}</small></span><i>{pages.get(n, "")}</i></a>' for n, name, sub in toc)
    TOC = f'<section class="toc"><h2>Contents</h2><p class="sm">Mumbai, 22 February to 9 March 2028. Fifteen episodes, three phones, three tongues.</p>{rows}</section>'
    doc = f'<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Tareekh · Story Book · Sixth pass</title><style>{CSS}</style></head><body>{COVER}{TOC}{"".join(secs)}</body></html>'
    (outdir / "book.html").write_text(doc, encoding="utf-8")
    subprocess.run(["google-chrome", "--headless", "--no-sandbox", "--disable-gpu", "--no-pdf-header-footer", f"--print-to-pdf={outdir / 'book.pdf'}",
                    f"file://{outdir / 'book.html'}"], capture_output=True, text=True, timeout=300)


build({})
n = int(re.search(r"Pages:\s+(\d+)", subprocess.run(["pdfinfo", str(outdir / "book.pdf")], capture_output=True, text=True).stdout).group(1))
pages = {}
for pg in range(1, n + 1):
    tx = subprocess.run(["pdftotext", "-f", str(pg), "-l", str(pg), "-layout", str(outdir / "book.pdf"), "-"], capture_output=True, text=True).stdout
    for num, name, _ in toc:
        if num not in pages and re.search(rf"^\s*{num}\s+/\s+{re.escape(name)}\s*$", tx, flags=re.M) and pg > 2:
            pages[num] = pg
build(pages)
n2 = int(re.search(r"Pages:\s+(\d+)", subprocess.run(["pdfinfo", str(outdir / "book.pdf")], capture_output=True, text=True).stdout).group(1))
print("pages", n, n2, "| parts", pages)
