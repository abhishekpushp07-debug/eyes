"""The assets of Chapter 1 as one PDF for the owner: the same pages as in the repository, in the game's dark look. usage, from the root of the branch: python3 gen/chapters/pdf/build_assets.py out.html"""
import glob, pathlib, re, sys
import bs4, markdown

ROOT = pathlib.Path(__file__).resolve().parents[3] / "chapters"  # the root of the branch, wherever it is cloned
PARTS = [("Poori kahani ke liye", ["TITLE.md", "CAST.md", "RULES.md"]),
         ("Chapter 1 · photo, awaaz, video", ["e01/media.md"]),
         ("Chapter 1 · ishare, aage ka hisaab, jaanch", ["e01/hints.md", "e01/carry.md", "e01/check.md"]),
         ("Chapter 1 · kaagaz", [str(pathlib.Path(p).relative_to(ROOT)) for p in sorted(glob.glob(str(ROOT / "e01/papers/*.md")))])]


def page(rel):
    soup = bs4.BeautifulSoup(markdown.markdown((ROOT / rel).read_text(encoding="utf-8"), extensions=["tables", "fenced_code"]), "html.parser")
    for t in soup.find_all("table"):  # a wide table cannot be read on a phone: every row becomes a small card
        heads = [th.get_text(" ", strip=True) for th in t.find_all("th")]
        box = soup.new_tag("div", attrs={"class": "cards"})
        for tr in t.find_all("tr")[1:]:
            card = soup.new_tag("div", attrs={"class": "rowc"})
            for h, td in zip(heads, tr.find_all("td")):
                if not td.get_text(strip=True):
                    continue
                p = soup.new_tag("p")
                if h:
                    lab = soup.new_tag("span", attrs={"class": "lab"})
                    lab.string = h
                    p.append(lab)
                for c in list(td.contents):
                    p.append(c)
                card.append(p)
            box.append(card)
        t.replace_with(box)
    return f'<article><p class="src">{rel}</p>' + re.sub(r'~~(.+?)~~', r'<s>\1</s>', str(soup)) + '</article>'


body = "".join(f'<section class="phone"><p class="sub">Assets</p><h2>{title}</h2><div class="rule"></div></section>' + "".join(page(r) for r in files) for title, files in PARTS)
css = pathlib.Path(__file__).with_name("pdf.css").read_text(encoding="utf-8") + """
article { padding: 0 2px 18px; break-before: page } article h1 { font: 400 24px/1.2 Cardo, serif; letter-spacing: .02em; margin: 6px 0 12px; color: #d6b56f; text-align: left }
article h2 { font: 400 19px/1.25 Cardo, serif; margin: 22px 0 8px; color: #ecd19a; border-top: 1px solid #3a2f1c; padding-top: 12px; break-after: avoid }
article h3 { font: 600 13px/1.3 Inter, sans-serif; margin: 18px 0 6px; color: #e89b2c; letter-spacing: .03em; break-after: avoid }
article p, article li { font-size: 12.5px; line-height: 1.5; margin: 5px 0; color: #d9d3c5 } article ul, article ol { padding-left: 18px; margin: 4px 0 }
article strong { color: #f3e8cb } article code { font: 12px/1.45 Cardo, serif; font-style: italic; color: #f0dfb4; background: #1b170e; padding: 0 3px; border-radius: 3px; overflow-wrap: anywhere }
article pre { margin: 10px 0; padding: 12px 13px; border-radius: 3px; background: #efe5cf; white-space: pre-wrap; overflow-wrap: anywhere }
article pre code { font: 12.5px/1.5 Cardo, serif; font-style: normal; color: #22201b; background: none; padding: 0 }
article s { color: #9a2f3a } article p s { color: #c9737c }
.src { font: 9px Inter, sans-serif; letter-spacing: .16em; text-transform: uppercase; color: #6f6a5e; margin: 0 }
.rowc { margin: 8px 0; padding: 8px 10px; border: 1px solid #2a2e38; border-radius: 9px; background: #121419; break-inside: avoid }
.rowc p { margin: 2px 0 } .lab { display: inline-block; font: 9px Inter, sans-serif; letter-spacing: .1em; text-transform: uppercase; color: #c9a45c; margin-right: 6px }
"""
doc = f"""<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>Tareekh · Chapter 1 · Assets</title><style>{css}</style></head><body>
<section class="phone cover"><p class="sub">Coding team ke liye</p><h1>TAREEKH</h1><p class="deva">तारीख़</p><div class="rule"></div><p class="sub">Chapter 1 · Assets</p>
<p class="log">Kya banana hai, kaisa dikhna chahiye, aur har cheez ke shabd.</p>
<p class="warn">Isme likha hai ki kya dikhta hai; yeh nahi ki uska matlab kya hai.<br>Phir bhi test khelne walon ko mat dikhaiye.</p></section>
<section class="phone how"><p class="sub">Is PDF me kya hai</p>
<div class="rowc"><p><span class="lab">Roop</span>Aapke shabd: dark, par khoobsurat. Bombay waise dikhe jaise un do show me Paris aur London.</p></div>
<div class="rowc"><p><span class="lab">Log</span>Har kirdaar kaisa dikhta, bolta aur likhta hai, aur har phone me kis naam se save hai.</p></div>
<div class="rowc"><p><span class="lab">Photo</span>12 photo aur stickers ka ek set: har ek me kya dikhe, kya kabhi na dikhe.</p></div>
<div class="rowc"><p><span class="lab">Awaaz</span>9 voice note, har shabd apne second ke saath.</p></div>
<div class="rowc"><p><span class="lab">Video</span>Chhe camera wali deewar, 4 clip, aur 12 second ki title film.</p></div>
<div class="rowc"><p><span class="lab">Kaagaz</span>21 kaagaz, har ek ke poore shabd.</p></div>
<div class="rowc"><p><span class="lab">Ishare</span>24 sawaal, har ek ke do ishare.</p></div>
<div class="rowc"><p><span class="lab">Bhasha</span>Banane walon ke liye English. Player ke shabd Hinglish me, jaise game me dikhenge.</p></div></section>
<main><table class="flow"><thead><tr><td><div class="hs"></div></td></tr></thead><tfoot><tr><td><div class="fs"></div></td></tr></tfoot><tbody><tr><td>{body}</td></tr></tbody></table></main></body></html>"""
pathlib.Path(sys.argv[1]).write_text(doc, encoding="utf-8")
print("assets html:", len(doc), "bytes")
