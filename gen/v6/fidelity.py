import re, sys, collections, subprocess
src = subprocess.run(["pdftotext", "-f", "3", "-l", "86", "-layout", sys.argv[1], "-"], capture_output=True, text=True).stdout
keep = []
for ln in src.splitlines():
    if re.match(r"\s*FIFTH PASS\s+/", ln) or re.match(r"\s*TAREEKH\s{10,}\d\d\s+/", ln):
        continue
    keep.append(ln)
def bag(t):
    t = re.sub(r"\[([^\]]*)\]\{\.r\}", r"\1", t)
    t = t.replace("**", " ").replace("\\|", "|").replace("\\*", "*")
    return collections.Counter(re.findall(r"[^\s|]+", t))
md = open(sys.argv[2], encoding="utf-8").read()
md = re.sub(r"^# \d\d / .*$", "", md, flags=re.M)
md = re.sub(r"^(#+ |::: ?\w*|\|[-|]+\||> ?|- |`)", "", md, flags=re.M).replace("`", "")
a, b = bag("\n".join(keep)), bag(md)
miss, extra = a - b, b - a
print("pdf words", sum(a.values()), "md words", sum(b.values()), "missing", sum(miss.values()), "extra", sum(extra.values()))
print("MISSING", list(miss.items())[:60])
print("EXTRA", list(extra.items())[:60])
