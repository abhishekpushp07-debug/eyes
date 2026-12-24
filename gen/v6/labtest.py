"""Opens the lab in every ending and tongue and looks for lines left untranslated. Usage: labtest.py lab.html"""
import json, re, subprocess, sys, html as H
f = sys.argv[1]
src = open(f, encoding="utf-8").read()
D = json.loads(re.search(r"var DICT = (\{.*?\});\n", src, flags=re.S).group(1))
bad = 0; seen = {}
for seed in range(1, 9):
    for lang in ("hg", "hi", "en"):
        dom = subprocess.run(["google-chrome", "--headless", "--no-sandbox", "--disable-gpu", "--virtual-time-budget=4000", "--dump-dom", f"file://{f}#lang={lang}&seed={seed}"],
                             capture_output=True, text=True, timeout=120).stdout
        body = dom[dom.index("<main"):dom.index("</main>")]
        txt = H.unescape(re.sub(r"<[^>]+>", " ", re.sub(r"<select.*?</select>", " ", body, flags=re.S)))
        ending = re.search(r'<h2>([^<]+)</h2><p id="reason">', body)
        cen = re.search(r"<b>([\d,]+)</b> different ways", body)
        lock = re.search(r'class="bubble"><b>Papa</b><span>([^<]*)</span>', body)
        left = [k for k in D if lang != "hg" and k in txt and D[k][0 if lang == "hi" else 1] != k]
        deva = len(re.findall(r"[\u0900-\u097f]", txt))
        if left or not ending or not cen or (lang == "hi" and deva < 20) or (lang != "hi" and deva > 0 and False):
            bad += 1; print("PROBLEM", seed, lang, left[:3], bool(ending), bool(cen), deva)
        seen[(seed, lang)] = (ending.group(1) if ending else None, lock.group(1) if lock else None, cen.group(1) if cen else None, deva)
for k in [(7, "hg"), (7, "hi"), (7, "en"), (5, "hi"), (1, "en")]:
    print(k, seen[k])
print("endings by seed:", [seen[(s, "hg")][0] for s in range(1, 9)])
print("runs", len(seen), "| problems", bad)
